import { useState } from 'react';
import { Link } from 'react-router-dom';
import { getErrorMessage } from '../api/client.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { AuthFrame, Field, Notice } from '../components/Common.jsx';

function RegisterPage() {
  const { register, verifyEmail } = useAuth();
  const [form, setForm] = useState({
    firstName: '',
    lastName: '',
    email: '',
    password: '',
    accountType: 'CUSTOMER',
  });
  const [token, setToken] = useState('');
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    setError('');
    try {
      if (new TextEncoder().encode(form.password).length > 72)
        throw new Error('Password must be at most 72 UTF-8 bytes.');
      const data = await register({
        ...form,
        firstName: form.firstName.trim(),
        lastName: form.lastName.trim(),
        email: form.email.trim(),
      });
      setToken(data.verificationToken || '');
      setMessage(
        data.message || 'Account created. Verify your email to continue.',
      );
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setBusy(false);
    }
  }
  async function verify() {
    setBusy(true);
    setError('');
    try {
      await verifyEmail(token);
      setMessage('Email verified. You can now sign in.');
      setToken('');
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setBusy(false);
    }
  }
  return (
    <AuthFrame
      eyebrow="START SOMETHING GOOD"
      title="Make yourself at home."
      subtitle="Create a customer or seller account to get started."
    >
      {message && <Notice message={message} kind="success" />}
      {error && <Notice message={error} />}
      {token ? (
        <div className="verify-box">
          <h3>Verify your email</h3>
          <p>Enter the verification token for the new account.</p>
          <label className="form-label">Verification token</label>
          <input
            className="form-control mb-3"
            value={token}
            onChange={(e) => setToken(e.target.value)}
          />
          <button
            className="btn btn-dark rounded-pill px-4"
            disabled={busy}
            onClick={verify}
          >
            Verify email â†—
          </button>
        </div>
      ) : message ? (
        <p>
          Check your inbox and spam folder. If you need a new link, sign in and
          select Verify account.
        </p>
      ) : (
        <form onSubmit={submit}>
          <div className="row g-3">
            <div className="col-6">
              <Field
                label="First name"
                maxLength={50}
                value={form.firstName}
                onChange={(v) => setForm({ ...form, firstName: v })}
                required
              />
            </div>
            <div className="col-6">
              <Field
                label="Last name"
                maxLength={50}
                value={form.lastName}
                onChange={(v) => setForm({ ...form, lastName: v })}
                required
              />
            </div>
          </div>
          <Field
            label="Email address"
            maxLength={150}
            type="email"
            value={form.email}
            onChange={(v) => setForm({ ...form, email: v })}
            required
          />
          <Field
            label="Password (8–72 characters)"
            minLength={8}
            maxLength={72}
            type="password"
            value={form.password}
            onChange={(v) => setForm({ ...form, password: v })}
            required
          />
          <label className="form-label">Account type</label>
          <select
            className="form-select mb-3"
            value={form.accountType}
            onChange={(e) => setForm({ ...form, accountType: e.target.value })}
          >
            <option value="CUSTOMER">Customer</option>
            <option value="SELLER">Seller</option>
          </select>
          <small className="form-hint">
            Seller accounts need admin approval before listing products.
          </small>
          <button
            disabled={busy}
            className="btn btn-dark w-100 rounded-pill py-3 mt-3"
          >
            {busy ? 'Creating accountâ€¦' : 'Create account'}{' '}
            <span className="float-end">â†—</span>
          </button>
        </form>
      )}
      <p className="auth-switch">
        Already have an account? <Link to="/login">Sign in</Link>
      </p>
    </AuthFrame>
  );
}

export default RegisterPage;
