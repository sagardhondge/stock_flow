import { useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { api, getErrorMessage } from '../api/client';
import { AuthFrame, Field, Notice } from '../components/Common';

export default function RecoveryPage() {
  const { pathname, hash, search } = useLocation();
  const verify = pathname === '/verify';
  const forgot = pathname === '/forgot-password';
  const token = (new URLSearchParams(hash.slice(1)).get('token') || new URLSearchParams(search).get('token'))?.trim();
  const title = verify ? 'Verify your email' : forgot ? 'Forgot password' : 'Reset password';
  const [input, setInput] = useState('');
  const [done, setDone] = useState(false);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    setError('');
    try {
      if (forgot) await api.post('/auth/forgot-password', { email: input.trim() });
      else if (verify) await api.post('/auth/verify-email', { verificationToken: token });
      else await api.post('/auth/reset-password', { token, password: input });
      setDone(true);
      setInput('');
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setBusy(false);
    }
  }
  return (
    <AuthFrame title={title}>
      <Notice message={error} />
      {!forgot && !token && <Notice message="This link is missing its verification code. Request a new link from the sign-in page."/>}
      {done ? (
        <Notice
          kind="success"
          message={
            forgot
              ? 'If an enabled account matches that email, check your inbox for a reset link. Check spam too.'
              : 'You can now sign in.'
          }
        />
      ) : (
        <form onSubmit={submit}>
          {!verify && (
            <Field
              label={forgot ? 'Email address' : 'New password (8 characters or more)'}
              type={forgot ? 'email' : 'password'}
              value={input}
              onChange={setInput}
              minLength={forgot ? undefined : 8}
              maxLength={forgot ? 150 : 72}
              required
            />
          )}
          <button className="btn btn-dark" disabled={busy || (!forgot && !token)}>
            {forgot ? 'Send reset link' : title}
          </button>
        </form>
      )}
      <Link className="d-block mt-3" to="/login">
        Back to sign in
      </Link>
    </AuthFrame>
  );
}
