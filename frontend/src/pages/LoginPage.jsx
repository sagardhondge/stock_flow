import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { getErrorMessage } from '../api/client.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { AuthFrame, Field, Notice } from '../components/Common.jsx';

function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [form, setForm] = useState({ email: '', password: '' });
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit(event) {
    event.preventDefault();
    setBusy(true);
    setError('');
    try {
      const data = await login(form);
      const roles = data.user?.roles || [];
      navigate(roles.includes('ADMIN') || roles.includes('ROLE_ADMIN') ? '/admin' : roles.includes('SELLER') || roles.includes('ROLE_SELLER') ? '/seller' : '/');
    } catch (err) { setError(getErrorMessage(err, 'Could not sign in. Check your details and verify your email.')); }
    finally { setBusy(false); }
  }

  return <AuthFrame eyebrow="WELCOME BACK" title="Good to see you." subtitle="Sign in to continue to your StockFlow account.">
    <Notice message={location.state?.message} kind="success" />
    <Notice message={error} />
    <form onSubmit={submit}>
      <Field label="Email address" type="email" value={form.email} onChange={(value) => setForm({ ...form, email: value })} required />
      <div className="mb-3"><label className="form-label">Password</label><div className="password-input-wrap"><input className="form-control" type={showPassword ? 'text' : 'password'} autoComplete="current-password" value={form.password} onChange={(event) => setForm({ ...form, password: event.target.value })} required /><button type="button" className="password-toggle" onClick={() => setShowPassword((value) => !value)} aria-label={showPassword ? 'Hide password' : 'Show password'}>{showPassword ? 'Hide' : 'Show'}</button></div></div>
      <button disabled={busy} className="btn btn-dark w-100 rounded-pill py-3 mt-2">{busy ? 'Signing in…' : 'Sign in'} <span className="float-end">↗</span></button>
    </form>
    <p className="auth-switch">New to StockFlow? <Link to="/register">Create an account</Link></p>
  </AuthFrame>;
}

export default LoginPage;
