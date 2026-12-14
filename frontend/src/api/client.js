import axios from 'axios';

export const API_ORIGIN = (import.meta.env.VITE_API_URL || 'http://localhost:9093').replace(/\/$/, '');

export const api = axios.create({
  baseURL: `${API_ORIGIN}/api`,
  timeout: 15000,
});

function isPublic(url) {
  return url?.startsWith('/catalog/') || (url?.startsWith('/auth/') && url !== '/auth/me');
}

api.interceptors.request.use((config) => {
  if (isPublic(config.url)) return config;
  const token = sessionStorage.getItem('stockflow.accessToken');
  if (token) config.headers.set('Authorization', `Bearer ${token}`);
  return config;
});

let refreshPromise;

api.interceptors.response.use(
  (response) => response,
  async (error) => {
    const request = error.config;
    if (error.response?.status !== 401 || !request || isPublic(request.url)) {
      return Promise.reject(error);
    }

    if (request._retried) {
      sessionStorage.removeItem('stockflow.accessToken');
      sessionStorage.removeItem('stockflow.refreshToken');
      sessionStorage.removeItem('stockflow.user');
      window.dispatchEvent(new Event('stockflow:session-expired'));
      return Promise.reject(error);
    }

    const refreshToken = sessionStorage.getItem('stockflow.refreshToken');
    if (!refreshToken) {
      sessionStorage.removeItem('stockflow.accessToken');
      sessionStorage.removeItem('stockflow.user');
      window.dispatchEvent(new Event('stockflow:session-expired'));
      return Promise.reject(error);
    }

    request._retried = true;
    refreshPromise ??= axios.post(`${API_ORIGIN}/api/auth/refresh`, { refreshToken })
      .then(({ data }) => {
        if (sessionStorage.getItem('stockflow.refreshToken') !== refreshToken) throw error;
        sessionStorage.setItem('stockflow.accessToken', data.accessToken);
        sessionStorage.setItem('stockflow.refreshToken', data.refreshToken);
        return data.accessToken;
      })
      .catch((refreshError) => {
        if ([401,403].includes(refreshError.response?.status) && sessionStorage.getItem('stockflow.refreshToken') === refreshToken) {
          sessionStorage.removeItem('stockflow.accessToken');
          sessionStorage.removeItem('stockflow.refreshToken');
          sessionStorage.removeItem('stockflow.user');
          window.dispatchEvent(new Event('stockflow:session-expired'));
        }
        throw refreshError;
      })
      .finally(() => { refreshPromise = undefined; });

    const token = await refreshPromise;
    const headers = request.headers?.toJSON?.() ?? { ...request.headers };
    return api.request({
      ...request,
      headers: { ...headers, Authorization: `Bearer ${token}` },
      _retried: true,
    });
  },
);

export function getErrorMessage(error, fallback = 'Something went wrong. Please try again.') {
  return error?.response?.data?.detail
    || error?.response?.data?.message
    || error?.message
    || fallback;
}

export function getImageUrl(path) {
  if (!path) return null;
  if (/^https?:\/\//i.test(path)) return path;
  return `${API_ORIGIN}${path.startsWith('/') ? path : `/${path}`}`;
}
