import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { api } from '../api/client.js';

const AuthContext = createContext(null);

function readStoredUser() {
  try {
    return JSON.parse(sessionStorage.getItem('stockflow.user') || 'null');
  } catch {
    return null;
  }
}

export function AuthProvider({ children }) {
  const [user, setUser] = useState(readStoredUser);
  const [loading, setLoading] = useState(Boolean(sessionStorage.getItem('stockflow.accessToken')));

  const saveSession = useCallback((data) => {
    sessionStorage.setItem('stockflow.accessToken', data.accessToken);
    sessionStorage.setItem('stockflow.refreshToken', data.refreshToken);
    sessionStorage.setItem('stockflow.user', JSON.stringify(data.user));
    setUser(data.user);
  }, []);

  const clearSession = useCallback(() => {
    sessionStorage.removeItem('stockflow.accessToken');
    sessionStorage.removeItem('stockflow.refreshToken');
    sessionStorage.removeItem('stockflow.user');
    setUser(null);
  }, []);

  const updateUser = useCallback((nextUser) => {
    sessionStorage.setItem('stockflow.user', JSON.stringify(nextUser));
    setUser(nextUser);
  }, []);

  useEffect(() => {
    let active = true;
    const token = sessionStorage.getItem('stockflow.accessToken');
    if (!token) {
      setLoading(false);
      return undefined;
    }
    api.get('/auth/me')
      .then(({ data }) => {
        if (!active) return;
        setUser(data);
        sessionStorage.setItem('stockflow.user', JSON.stringify(data));
      })
      .catch(error => { if (active && error.response?.status === 401) clearSession(); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [clearSession]);

  useEffect(() => {
    const onExpired = () => clearSession();
    window.addEventListener('stockflow:session-expired', onExpired);
    return () => window.removeEventListener('stockflow:session-expired', onExpired);
  }, [clearSession]);

  const login = useCallback(async (credentials) => {
    const { data } = await api.post('/auth/login', {...credentials,email:credentials.email.trim()});
    saveSession(data);
    return data;
  }, [saveSession]);

  const register = useCallback(async (details) => {
    const { data } = await api.post('/auth/register', details);
    return data;
  }, []);

  const verifyEmail = useCallback((verificationToken) =>
    api.post('/auth/verify-email', { verificationToken:verificationToken.trim() }), []);

  const logout = useCallback(async () => {
    const refreshToken = sessionStorage.getItem('stockflow.refreshToken');
    try {
      if (refreshToken) await api.post('/auth/logout', { refreshToken });
    } finally {
      clearSession();
    }
  }, [clearSession]);

  const value = useMemo(() => ({
    user,
    loading,
    login,
    register,
    verifyEmail,
    logout,
    clearSession,
    updateUser,
    hasRole: (role) => user?.roles?.some((value) => value === role || value === `ROLE_${role}`) ?? false,
  }), [user, loading, login, register, verifyEmail, logout, clearSession, updateUser]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) throw new Error('useAuth must be used inside AuthProvider');
  return context;
}
