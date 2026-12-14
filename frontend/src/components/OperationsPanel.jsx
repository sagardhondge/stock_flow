import { useEffect, useState } from 'react';
import { api, getErrorMessage } from '../api/client';
import { money, Notice } from './Common';

const sections = {
  inventory: 'Stock history',
  'low-stock': 'Low stock',
  sales: 'Daily sales',
  users: 'Users',
  listings: 'Listings',
  orders: 'Orders',
  payments: 'Payments',
};
const columns = {
  inventory: { name: 'Product', reason: 'Change', onHand: 'On hand', reserved: 'Reserved', recorded: 'Recorded' },
  'low-stock': { name: 'Product', sku: 'SKU', available: 'Available' },
  sales: { day: 'Date', orders: 'Paid orders', revenue: 'Sales' },
  users: { email: 'Email', firstName: 'First name', lastName: 'Last name', roles: 'Roles', enabled: 'Enabled' },
  listings: { name: 'Product', sku: 'SKU', price: 'Price', onHand: 'On hand', active: 'Active' },
  orders: { orderNumber: 'Order', status: 'Fulfillment', payment: 'Payment', amount: 'Total' },
  payments: {
    orderNumber: 'Order',
    payment: 'Payment',
    method: 'Method',
    reference: 'Reference',
    amount: 'Total',
  },
};
const next = { PENDING: 'CONFIRMED', CONFIRMED: 'PROCESSING', PROCESSING: 'SHIPPED', SHIPPED: 'DELIVERED' };

function display(key, value) {
  if (['amount', 'revenue', 'price'].includes(key)) return money(value);
  if (['enabled', 'active'].includes(key)) return value ? 'Yes' : 'No';
  if (key === 'recorded') return new Date(value).toLocaleString();
  if (key === 'day') return String(value).slice(0, 10);
  return value ?? '—';
}

export default function OperationsPanel({ admin = false, revisionKey = 0 }) {
  const base = admin ? '/admin' : '/seller';
  const [section, setSection] = useState('sales');
  const [page, setPage] = useState(0);
  const [revision, setRevision] = useState(0);
  const [report, setReport] = useState(null);
  const [rows, setRows] = useState([]);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  useEffect(() => {
    let live = true;
    setLoading(true);
    setError('');
    Promise.all([
      api.get(base + '/reports'),
      section === 'sales' ? Promise.resolve(null) : api.get(base + '/reports/' + section, { params: { page } }),
    ])
      .then(([totals, data]) => {
        if (live) {
          setReport(totals.data);
          setRows(data ? data.data : totals.data.sales);
        }
      })
      .catch((e) => {
        if (live) setError(getErrorMessage(e));
      })
      .finally(() => {
        if (live) setLoading(false);
      });
    return () => {
      live = false;
    };
  }, [base, section, page, revision, revisionKey]);

  async function change(url, body) {
    setBusy(true);
    try {
      await api.patch(base + url, body);
      setRevision((i) => i + 1);
    } catch (e) {
      setError(getErrorMessage(e));
    } finally {
      setBusy(false);
    }
  }
  const actions = admin && ['users', 'listings', 'orders', 'payments'].includes(section);
  function controls(row) {
    if (section === 'users')
      return (
        <>
          <button
            disabled={busy}
            onClick={() => change('/users/' + row.id + '/status', { enabled: !row.enabled })}
          >
            {row.enabled ? 'Disable' : 'Enable'}
          </button>
          {row.roles?.includes('ROLE_SELLER') && (
            <button
              disabled={busy}
              onClick={() => change('/sellers/' + row.id + '/approval', { approved: !row.approved })}
            >
              {row.approved ? 'Revoke seller approval' : 'Approve seller'}
            </button>
          )}
        </>
      );
    if (section === 'listings')
      return (
        <>
          <button
            disabled={busy}
            onClick={() => change('/products/' + row.id + '/status', { active: !row.active })}
          >
            {row.active ? 'Hide' : 'Publish'}
          </button>
          <form
            className="d-inline-flex"
            onSubmit={(e) => {
              e.preventDefault();
              change('/products/' + row.id + '/inventory', {
                quantityOnHand: Number(e.currentTarget.elements.quantity.value),
              });
            }}
          >
            <input
              name="quantity"
              aria-label={'Set stock for ' + row.name}
              type="number"
              min="0"
              step="1"
              required
              className="form-control stock-input"
              key={row.onHand}
              defaultValue={row.onHand}
            />
            <button disabled={busy}>Set stock</button>
          </form>
        </>
      );
    const eligible = ['PENDING', 'CONFIRMED'].includes(row.status);
    return (
      <>
        {section === 'orders' && next[row.status] && row.payment === 'PAID' && (
          <button
            disabled={busy}
            onClick={() => change('/orders/' + row.id + '/status', { status: next[row.status] })}
          >
            Mark {next[row.status].toLowerCase()}
          </button>
        )}
        {eligible && (section === 'orders' || row.payment === 'PAID') && (
          <button
            disabled={busy}
            onClick={() => {
              if (window.confirm('Cancel this order and refund any recorded payment?'))
                change('/orders/' + row.id + '/status', { status: 'CANCELLED' });
            }}
          >
            {row.payment === 'PAID' ? 'Cancel and refund' : 'Cancel order'}
          </button>
        )}
      </>
    );
  }
  return (
    <section className="panel-card my-4">
      <div className="panel-heading">
        <h2>Sales and operations</h2>
        <button className="btn btn-sm btn-outline-secondary" onClick={() => setRevision((i) => i + 1)}>
          Refresh
        </button>
      </div>
      {report && (
        <dl className="d-flex flex-wrap gap-4 my-3">
          {Object.entries({
            revenue: 'Paid revenue',
            orders: 'Orders',
            pending: 'Pending orders',
            products: 'Products',
            lowStock: 'Low-stock products',
            ...(admin ? { customers: 'Customers', sellers: 'Sellers' } : {}),
          }).map(([key, label]) => (
            <div key={key}>
              <dt>{label}</dt>
              <dd>{display(key, report[key])}</dd>
            </div>
          ))}
        </dl>
      )}
      <label className="form-label">
        Report
        <select
          className="form-select"
          value={section}
          onChange={(e) => {
            setSection(e.target.value);
            setPage(0);
          }}
        >
          {Object.entries(sections)
            .filter(([key]) => admin || ['inventory', 'low-stock', 'sales'].includes(key))
            .map(([key, label]) => (
              <option key={key} value={key}>
                {label}
              </option>
            ))}
        </select>
      </label>
      {section === 'sales' && <p>Paid orders placed in the last 30 days. Refunded orders are excluded.</p>}
      <Notice message={error} />
      {loading ? (
        <p>Loading…</p>
      ) : (
        !error && (
          <>
            <div className="table-responsive">
              <table className="table align-middle">
                <thead>
                  <tr>
                    {Object.values(columns[section]).map((label) => (
                      <th key={label}>{label}</th>
                    ))}
                    {actions && <th>Action</th>}
                  </tr>
                </thead>
                <tbody>
                  {rows.map((row) => (
                    <tr key={row.id ?? row.day}>
                      {Object.keys(columns[section]).map((key) => (
                        <td key={key}>{display(key, row[key])}</td>
                      ))}
                      {actions && <td className="operations-actions">{controls(row)}</td>}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            {!rows.length && <p>No records for this report.</p>}
            {section !== 'sales' && (
              <div className="d-flex gap-3 align-items-center">
                <button
                  className="btn btn-sm btn-outline-secondary"
                  disabled={!page}
                  onClick={() => setPage((p) => p - 1)}
                >
                  Previous
                </button>
                Page {page + 1}
                <button
                  className="btn btn-sm btn-outline-secondary"
                  disabled={rows.length < 20}
                  onClick={() => setPage((p) => p + 1)}
                >
                  Next
                </button>
              </div>
            )}
          </>
        )
      )}
    </section>
  );
}
