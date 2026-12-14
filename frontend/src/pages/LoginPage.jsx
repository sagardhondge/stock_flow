import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { api, getErrorMessage } from '../api/client.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { AuthFrame, Field, Notice } from '../components/Common.jsx';

function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [form, setForm] = useState({ email: '', password: '' });
  const [needsVerification,setNeedsVerification] = useState(false);
  const [showPassword, setShowPassword] = useState(false);
  const [notice,setNotice] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit(event) {
    event.preventDefault();
    setBusy(true);
    setError('');
    try {
      const data = await login(form);
      const roles = data.user?.roles || [];
      const from=location.state?.from;
      if (typeof from==='string' && /^\/(?![\/\\])/.test(from)) {
        navigate(from,{replace:true,state:location.state.returnState});
        return;
      }
      navigate(roles.includes('ADMIN') || roles.includes('ROLE_ADMIN') ? '/admin' : roles.includes('SELLER') || roles.includes('ROLE_SELLER') ? '/seller' : '/');
    } catch (err) { setNeedsVerification(err.response?.status===403); setError(getErrorMessage(err, 'Could not sign in. Check your details and verify your email.')); }
    finally { setBusy(false); }
  }

  async function renewVerification() {
    setBusy(true);
    try {
      const {data}=await api.post('/auth/renew-verification',form);
      if (data.verificationToken) navigate('/verify#token='+encodeURIComponent(data.verificationToken));
      else {setError('');setNotice('Check your inbox for a verification link.');}
    } catch(err) {setError(getErrorMessage(err));}
    finally {setBusy(false);}
  }

  return <AuthFrame eyebrow="WELCOME BACK" title="Good to see you." subtitle="Sign in to continue to your StockFlow account.">
    <Notice message={location.state?.message} kind="success" />
    <Notice message={notice} kind="success"/>
    <Notice message={error} />
    <form onSubmit={submit}>
      <Field label="Email address" type="email" value={form.email} onChange={(value) => setForm({ ...form, email: value })} required />
      <div className="mb-3"><label className="form-label">Password</label><div className="password-input-wrap"><input className="form-control" type={showPassword ? 'text' : 'password'} autoComplete="current-password" value={form.password} onChange={(event) => setForm({ ...form, password: event.target.value })} required /><button type="button" className="password-toggle" onClick={() => setShowPassword((value) => !value)} aria-label={showPassword ? 'Hide password' : 'Show password'}>{showPassword ? 'Hide' : 'Show'}</button></div></div>
      <button disabled={busy} className="btn btn-dark w-100 rounded-pill py-3 mt-2">{busy ? 'Signing in…' : 'Sign in'} <span className="float-end">↗</span></button>
    </form>
    {needsVerification && <button type="button" className="btn btn-outline-dark w-100 rounded-pill mt-3" disabled={busy} onClick={renewVerification}>Verify account</button>}
    <Link className="d-block mt-3" to="/forgot-password">Forgot password?</Link>
    <p className="auth-switch">New to StockFlow? <Link to="/register">Create an account</Link></p>
  </AuthFrame>;
}

export default LoginPage;
