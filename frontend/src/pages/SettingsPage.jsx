import { startTransition, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api, getErrorMessage } from '../api/client.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { Field, Modal, Notice } from '../components/Common.jsx';
import { useTheme } from '../theme/ThemeContext.jsx';

const SETTINGS = [
  ['personal', 'Personal details', 'Name and phone'],
  ['addresses', 'Addresses', 'Delivery locations'],
  ['email', 'Email address', 'Sign-in email'],
  ['security', 'Password & security', 'Protect your account'],
  ['appearance', 'Appearance', 'Light, dark or system'],
  ['delete', 'Delete account', 'Close your account'],
];

const blankAddress = { fullName: '', phone: '', line1: '', line2: '', city: '', state: '', postalCode: '', country: 'India', defaultAddress: false };

function SettingsPage() {
  const { theme, chooseTheme } = useTheme();
  const { user, updateUser, verifyEmail, clearSession } = useAuth();
  const navigate = useNavigate();
  const [section, setSection] = useState('personal');
  const [profile, setProfile] = useState({ firstName: user.firstName || '', lastName: user.lastName || '', phone: user.phone || '' });
  const [emailForm, setEmailForm] = useState({ newEmail: '', currentPassword: '' });
  const [passwordForm, setPasswordForm] = useState({ currentPassword: '', newPassword: '' });
  const [deleteForm, setDeleteForm] = useState({ currentPassword: '', confirmation: '' });
  const [addresses, setAddresses] = useState([]);
  const [addressForm, setAddressForm] = useState(blankAddress);
  const [editingAddress, setEditingAddress] = useState(null);
  const [showAddressModal, setShowAddressModal] = useState(false);
  const [pendingEmail, setPendingEmail] = useState('');
  const [verificationToken, setVerificationToken] = useState('');
  const [notice, setNotice] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (section === 'addresses') loadAddresses();
  }, [section]);

  async function loadAddresses() {
    try { const { data } = await api.get('/users/me/addresses'); setAddresses(data); }
    catch (err) { setError(getErrorMessage(err)); }
  }

  function openAddress(address = null) {
    setEditingAddress(address?.id || null);
    setAddressForm(address ? {
      fullName: address.fullName, phone: address.phone, line1: address.line1, line2: address.line2 || '',
      city: address.city, state: address.state, postalCode: address.postalCode, country: address.country,
      defaultAddress: Boolean(address.defaultAddress),
    } : { ...blankAddress, defaultAddress: addresses.length === 0 });
    setShowAddressModal(true);
  }

  async function saveProfile(event) {
    event.preventDefault(); setBusy(true); setError(''); setNotice('');
    try { const { data } = await api.put('/users/me/profile', profile); updateUser(data); setNotice('Personal details saved.'); }
    catch (err) { setError(getErrorMessage(err)); }
    finally { setBusy(false); }
  }

  async function saveAddress(event) {
    event.preventDefault(); setBusy(true); setError(''); setNotice('');
    try {
      if (editingAddress) await api.put(`/users/me/addresses/${editingAddress}`, addressForm);
      else await api.post('/users/me/addresses', addressForm);
      setShowAddressModal(false); setNotice('Address saved.'); await loadAddresses();
    } catch (err) { setError(getErrorMessage(err)); }
    finally { setBusy(false); }
  }

  async function removeAddress(address) {
    if (!window.confirm(`Remove the address in ${address.city}?`)) return;
    try { await api.delete(`/users/me/addresses/${address.id}`); setNotice('Address removed.'); await loadAddresses(); }
    catch (err) { setError(getErrorMessage(err)); }
  }

  function returnToLogin(message) {
    startTransition(() => {
      clearSession();
      navigate('/login', { replace: true, state: {message} });
    });
  }

  async function changeEmail(event) {
    event.preventDefault(); setBusy(true); setError(''); setNotice('');
    try {
      const { data } = await api.patch('/users/me/email', emailForm);
      setPendingEmail(data.email); setVerificationToken(data.verificationToken || ''); setEmailForm({ newEmail: '', currentPassword: '' });
      if (data.verificationToken) setNotice('Verify the new email address below.');
      else { returnToLogin('Email updated. Verify it before signing in with the new address.'); }
    } catch (err) { setError(getErrorMessage(err)); }
    finally { setBusy(false); }
  }

  async function confirmEmail(event) {
    event.preventDefault(); setBusy(true); setError('');
    try { await verifyEmail(verificationToken); returnToLogin(`Email ${pendingEmail} verified. Sign in with your new email.`); }
    catch (err) { setError(getErrorMessage(err)); }
    finally { setBusy(false); }
  }

  async function changePassword(event) {
    event.preventDefault(); setBusy(true); setError(''); setNotice('');
    try { await api.patch('/users/me/password', passwordForm); returnToLogin('Password changed. Sign in with your new password.'); }
    catch (err) { setError(getErrorMessage(err)); }
    finally { setBusy(false); }
  }

  async function deleteAccount(event) {
    event.preventDefault(); setBusy(true); setError('');
    try {
      await api.delete('/users/me', { data: deleteForm });
      returnToLogin('Your account has been deleted.');
    } catch (err) { setError(getErrorMessage(err)); }
    finally { setBusy(false); }
  }

  const currentSection = SETTINGS.find(([key]) => key === section);

  return <section className="container page-wrap settings-page">
    <div className="page-heading"><div><span className="eyebrow muted">ACCOUNT PREFERENCES</span><h1>Settings<span className="brand-dot">.</span></h1><p className="settings-intro">Manage your personal information, delivery addresses, and account security.</p></div><Link to="/" className="back-link">← Back to shop</Link></div>
    <Notice message={notice} kind="success" onClose={() => setNotice('')} /><Notice message={error} onClose={() => setError('')} />
    <div className="settings-account"><span className="settings-account-avatar">{(user.firstName || user.email || 'U').slice(0, 1).toUpperCase()}</span><div><b>{user.firstName} {user.lastName}</b><small>{user.email}</small></div><span className="settings-role">{(user.roles || []).map((role) => role.replace('ROLE_', '')).join(' · ')}</span></div>
    <div className="settings-layout">
      <nav className="settings-menu" aria-label="Account settings">{SETTINGS.map(([key, title, detail], index) => <button key={key} type="button" className={`${section === key ? 'active' : ''} ${key === 'delete' ? 'delete-setting-link' : ''}`} onClick={() => { setSection(key); setError(''); setNotice(''); }}><span className="settings-menu-number">{String(index + 1).padStart(2, '0')}</span><span><b>{title}</b><small>{detail}</small></span><span className="settings-menu-arrow">›</span></button>)}</nav>
      <main className={`settings-content ${section === 'delete' ? 'settings-content-danger' : ''}`}>
        <div className="settings-content-heading"><span className="eyebrow muted">{currentSection?.[2]}</span><h2>{currentSection?.[1]}</h2></div>
        {section === 'appearance' && <div className="settings-form">
          <p className="settings-help">Choose how StockFlow looks. Your choice is saved on this browser.</p>
          <fieldset className="theme-options">
            <legend className="visually-hidden">Color theme</legend>
            {[
              ['light', 'Light', 'A light background with dark text.'],
              ['dark', 'Dark', 'A dark background with light text.'],
              ['system', 'System default', 'Follow your device’s appearance setting.'],
            ].map(([value, title, description]) => <label key={value} className={`theme-option ${theme === value ? 'selected' : ''}`}>
              <input type="radio" name="theme" value={value} checked={theme === value} onChange={() => chooseTheme(value)} />
              <span><strong>{title}</strong><small>{description}</small></span>
            </label>)}
          </fieldset>
        </div>}
        {section === 'personal' && <form onSubmit={saveProfile} className="settings-form"><p className="settings-help">Update the name and phone number used for your account.</p><Field label="First name" value={profile.firstName} onChange={(value) => setProfile({ ...profile, firstName: value })} required /><Field label="Last name" value={profile.lastName} onChange={(value) => setProfile({ ...profile, lastName: value })} required /><Field label="Phone" value={profile.phone} onChange={(value) => setProfile({ ...profile, phone: value })} /><button className="btn btn-dark rounded-pill px-4" disabled={busy}>{busy ? 'Saving…' : 'Save personal details'}</button></form>}

        {section === 'addresses' && <div className="settings-form"><div className="settings-section-top"><p className="settings-help">Save and edit the places where your orders are delivered.</p><button type="button" className="btn btn-dark rounded-pill px-3" onClick={() => openAddress()}>＋ Add address</button></div>{addresses.length ? <div className="saved-addresses">{addresses.map((address) => <article className="saved-address" key={address.id}><div className="saved-address-top"><b>{address.fullName}</b>{address.defaultAddress && <span className="default-address-badge">DEFAULT</span>}</div><p>{address.line1}{address.line2 ? `, ${address.line2}` : ''}<br />{address.city}, {address.state} {address.postalCode}<br />{address.country} · {address.phone}</p><div className="address-actions"><button type="button" className="text-button" onClick={() => openAddress(address)}>Edit</button><button type="button" className="text-button text-danger" onClick={() => removeAddress(address)}>Remove</button>{!address.defaultAddress && <button type="button" className="text-button" onClick={() => { setAddressForm({ ...address, defaultAddress: true }); api.put(`/users/me/addresses/${address.id}`, { ...address, defaultAddress: true }).then(() => { setNotice('Default address updated.'); loadAddresses(); }).catch((err) => setError(getErrorMessage(err))); }}>Set as default</button>}</div></article>)}</div> : <div className="settings-empty">No saved addresses yet. Add one to make checkout faster.</div>}</div>}

        {section === 'email' && <div className="settings-form"><p className="settings-help">Current email: <b>{user.email}</b>. You’ll need to verify a new email before using it to sign in.</p><form onSubmit={changeEmail}><Field label="New email address" type="email" value={emailForm.newEmail} onChange={(value) => setEmailForm({ ...emailForm, newEmail: value })} required /><Field label="Current password" type="password" value={emailForm.currentPassword} onChange={(value) => setEmailForm({ ...emailForm, currentPassword: value })} required /><button className="btn btn-dark rounded-pill px-4" disabled={busy}>{busy ? 'Updating…' : 'Update email'}</button></form>{pendingEmail && verificationToken && <form className="settings-verification" onSubmit={confirmEmail}><div className="settings-help">Verification token for {pendingEmail}</div><Field label="Verification token" value={verificationToken} onChange={setVerificationToken} required /><button className="btn btn-outline-dark rounded-pill px-4" disabled={busy}>Verify new email</button></form>}</div>}

        {section === 'security' && <form onSubmit={changePassword} className="settings-form"><p className="settings-help">Choose a strong password you don’t use on other sites. You’ll sign in again after changing it.</p><Field label="Current password" type="password" value={passwordForm.currentPassword} onChange={(value) => setPasswordForm({ ...passwordForm, currentPassword: value })} required /><Field label="New password" type="password" value={passwordForm.newPassword} onChange={(value) => setPasswordForm({ ...passwordForm, newPassword: value })} required /><small className="form-hint d-block mb-3">Use at least 8 characters.</small><button className="btn btn-dark rounded-pill px-4" disabled={busy}>{busy ? 'Updating…' : 'Change password'}</button></form>}

        {section === 'delete' && <div className="settings-form"><div className="delete-account-warning"><b>Delete this account?</b><p>This closes your sign-in, removes saved addresses and bag items, and hides any products you sell. Order records are retained for their order history and references.</p></div><form onSubmit={deleteAccount}><Field label="Current password" type="password" value={deleteForm.currentPassword} onChange={(value) => setDeleteForm({ ...deleteForm, currentPassword: value })} required /><Field label="Type DELETE to confirm" value={deleteForm.confirmation} onChange={(value) => setDeleteForm({ ...deleteForm, confirmation: value })} required placeholder="DELETE" /><button className="btn btn-danger rounded-pill px-4" disabled={busy || deleteForm.confirmation !== 'DELETE'}>{busy ? 'Deleting account…' : 'Delete my account'}</button></form></div>}
      </main>
    </div>
    {showAddressModal && <Modal title={editingAddress ? 'Edit address' : 'Add an address'} onClose={() => setShowAddressModal(false)}><form onSubmit={saveAddress}><Field label="Full name" value={addressForm.fullName} onChange={(value) => setAddressForm({ ...addressForm, fullName: value })} required /><Field label="Phone" value={addressForm.phone} onChange={(value) => setAddressForm({ ...addressForm, phone: value })} required /><Field label="Address line 1" value={addressForm.line1} onChange={(value) => setAddressForm({ ...addressForm, line1: value })} required /><Field label="Address line 2" value={addressForm.line2} onChange={(value) => setAddressForm({ ...addressForm, line2: value })} /><div className="row"><div className="col"><Field label="City" value={addressForm.city} onChange={(value) => setAddressForm({ ...addressForm, city: value })} required /></div><div className="col"><Field label="State" value={addressForm.state} onChange={(value) => setAddressForm({ ...addressForm, state: value })} required /></div></div><div className="row"><div className="col"><Field label="Postal code" value={addressForm.postalCode} onChange={(value) => setAddressForm({ ...addressForm, postalCode: value })} required /></div><div className="col"><Field label="Country" value={addressForm.country} onChange={(value) => setAddressForm({ ...addressForm, country: value })} /></div></div><label className="settings-checkbox"><input type="checkbox" checked={addressForm.defaultAddress} onChange={(event) => setAddressForm({ ...addressForm, defaultAddress: event.target.checked })} /> Set as default address</label><button className="btn btn-dark rounded-pill px-4" disabled={busy}>{busy ? 'Saving…' : 'Save address'}</button></form></Modal>}
  </section>;
}

export default SettingsPage;
