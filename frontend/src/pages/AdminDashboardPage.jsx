import OperationsPanel from '../components/OperationsPanel';
import { useEffect, useState } from 'react';
import { api, getErrorMessage } from '../api/client.js';
import { Field, Notice, Stat } from '../components/Common.jsx';

function AdminDashboard() {
  const [categoryFeedback, setCategoryFeedback] = useState(null);
  async function removeCategory(category) {
    if (
      !window.confirm(
        'Delete “' +
          category.name +
          '”? Products will move to General. Subcategories will become top-level categories.',
      )
    )
      return;
    setBusy(true);
    setCategoryFeedback(null);
    try {
      const { data } = await api.delete('/admin/categories/' + category.id);
      if (form.id === category.id || form.parentId === category.id) setForm({ name: '', description: '' });
      setCategoryFeedback({
        kind: 'success',
        message:
          category.name +
          ' deleted. Products moved to General: ' +
          data.movedProducts +
          '. Subcategories promoted: ' +
          data.promotedCategories +
          '.',
      });
      await load();
    } catch (e) {
      setCategoryFeedback({ kind: 'danger', message: getErrorMessage(e) });
    } finally {
      setBusy(false);
    }
  }
  const [pending, setPending] = useState([]);
  const [categories, setCategories] = useState([]);
  const [notice, setNotice] = useState('');
  const [form, setForm] = useState({ name: '', description: '' });
  const [busy, setBusy] = useState(false);
  const load = () =>
    Promise.all([
      api.get('/admin/sellers/pending').then((r) => setPending(r.data)),
      api.get('/admin/categories').then((r) => setCategories(r.data)),
    ]).catch((e) => setNotice(getErrorMessage(e)));
  useEffect(() => {
    load();
  }, []);
  async function approve(id, approved) {
    try {
      await api.patch(`/admin/sellers/${id}/approval`, { approved });
      await load();
    } catch (e) {
      setNotice(getErrorMessage(e));
    }
  }
  async function create(e) {
    e.preventDefault();
    setCategoryFeedback(null);
    setBusy(true);
    try {
      const payload = {
        name: form.name,
        description: form.description,
        parentId: form.parentId || null,
        active: form.active ?? true,
      };
      if (form.id) await api.put('/admin/categories/' + form.id, payload);
      else await api.post('/admin/categories', payload);
      setForm({ name: '', description: '' });
      setNotice('Category saved.');
      await load();
    } catch (e) {
      setNotice(getErrorMessage(e));
    } finally {
      setBusy(false);
    }
  }
  return (
    <section className="container page-wrap dashboard-wrap">
      <div className="dashboard-heading">
        <div>
          <span className="eyebrow muted">PLATFORM OVERVIEW</span>
          <h1>
            Good morning,
            <br />
            <em>administrator.</em>
          </h1>
        </div>
        <span className="admin-tag">✳ StockFlow admin</span>
      </div>
      <Notice
        message={notice}
        kind={notice.includes('saved') ? 'success' : 'danger'}
        onClose={() => setNotice('')}
      />
      <div className="stats-grid">
        <Stat label="Pending sellers" value={pending.length} note="Awaiting approval" />
        <Stat label="Product categories" value={categories.length} note="Available to sellers" />
        <Stat label="Account" value="Admin" note="Platform management" />
      </div>
      <div className="admin-columns">
        <div className="panel-card">
          <div className="panel-heading">
            <div>
              <span className="eyebrow muted">SELLER ACCESS</span>
              <h2>Seller applications</h2>
            </div>
            <span className="count-badge">{pending.length}</span>
          </div>
          {pending.length ? (
            pending.map((s) => (
              <div className="seller-row" key={s.id}>
                <div className="seller-avatar">{(s.firstName || s.email).slice(0, 1).toUpperCase()}</div>
                <div className="seller-info">
                  <b>
                    {s.firstName} {s.lastName}
                  </b>
                  <small>{s.email}</small>
                </div>
                <button className="btn btn-sm btn-dark rounded-pill px-3" onClick={() => approve(s.id, true)}>
                  Approve
                </button>
                <button
                  className="btn btn-sm btn-outline-secondary rounded-pill px-3"
                  onClick={() => approve(s.id, false)}
                >
                  Decline
                </button>
              </div>
            ))
          ) : (
            <div className="empty-inline">No sellers are waiting for approval.</div>
          )}
        </div>
        <div className="panel-card">
          <span className="eyebrow muted">ORGANIZE THE SHOP</span>
          <h2>{form.id ? 'Edit category' : 'Create a category'}</h2>
          <form onSubmit={create}>
            <Field
              label="Category name"
              value={form.name}
              onChange={(v) => setForm({ ...form, name: v })}
              required
            />
            <label>
              Parent category
              <select
                className="form-select mb-3"
                value={form.parentId || ''}
                onChange={(e) => setForm({ ...form, parentId: Number(e.target.value) || null })}
              >
                <option value="">Top-level category</option>
                {categories
                  .filter((c) => c.active && !c.parentId && c.id !== form.id)
                  .map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.name}
                    </option>
                  ))}
              </select>
            </label>
            <Field
              label="Short description"
              value={form.description || ''}
              onChange={(v) => setForm({ ...form, description: v })}
            />
            <label className="d-block mb-3">
              <input
                type="checkbox"
                checked={form.active ?? true}
                onChange={(e) => setForm({ ...form, active: e.target.checked })}
              />{' '}
              Active
            </label>
            {form.id && (
              <button type="button" className="btn" onClick={() => setForm({ name: '', description: '' })}>
                Cancel edit
              </button>
            )}
            <button disabled={busy} className="btn btn-dark rounded-pill px-4">
              {busy ? 'Saving…' : 'Save category'}
            </button>
          </form>
          <div className="category-list">
            <b>Current categories</b>
            {categoryFeedback && <Notice {...categoryFeedback} onClose={() => setCategoryFeedback(null)} />}
            {categories.map((c) => (
              <div key={c.id} className="d-flex align-items-center flex-wrap gap-2">
                <span className="me-auto">
                  {c.name} <small>{c.active ? 'Active' : 'Hidden'}</small>
                </span>
                {c.name.toLowerCase() === 'general' ? (
                  <small>Fallback category</small>
                ) : (
                  <>
                    <button
                      disabled={busy}
                      aria-label={'Edit ' + c.name}
                      className="btn btn-sm btn-outline-secondary"
                      onClick={() => setForm(c)}
                    >
                      Edit
                    </button>
                    <button
                      disabled={busy}
                      aria-label={'Delete ' + c.name}
                      className="btn btn-sm btn-outline-danger"
                      onClick={() => removeCategory(c)}
                    >
                      Delete
                    </button>
                  </>
                )}
              </div>
            ))}
          </div>
        </div>
      </div>
      <OperationsPanel admin />
    </section>
  );
}

export default AdminDashboard;
