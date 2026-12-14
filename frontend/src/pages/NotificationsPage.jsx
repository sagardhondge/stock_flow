import { useEffect, useState } from 'react';
import { api, getErrorMessage } from '../api/client';
import { Notice } from '../components/Common';

export default function NotificationsPage() {
  const [rows, setRows] = useState([]);
  const [page, setPage] = useState(0);
  const [notice, setNotice] = useState('');
  const [loading, setLoading] = useState(true);
  useEffect(() => {
    let live = true;
    setLoading(true);
    setNotice('');
    api
      .get('/users/me/notifications', { params: { page } })
      .then(({ data }) => {
        if (live) setRows(data);
      })
      .catch((e) => {
        if (live) setNotice(getErrorMessage(e));
      })
      .finally(() => {
        if (live) setLoading(false);
      });
    return () => {
      live = false;
    };
  }, [page]);
  async function markRead(id) {
    try {
      await api.patch('/users/me/notifications/' + id + '/read');
      setRows((old) => old.map((row) => (row.id === id ? { ...row, readAt: new Date() } : row)));
    } catch (e) {
      setNotice(getErrorMessage(e));
    }
  }
  return (
    <section className="container page-wrap">
      <h1>Notifications</h1>
      <Notice message={notice} />
      {loading ? (
        <p>Loading…</p>
      ) : (
        !notice && (
          <>
            {!rows.length && <p>No notifications on this page.</p>}
            {rows.map((row) => (
              <article className="panel-card my-2" key={row.id}>
                <h2>{row.subject}</h2>
                <p>{row.body}</p>
                <small>{new Date(row.createdAt).toLocaleString()}</small>
                {!row.readAt && (
                  <button className="btn btn-sm btn-outline-secondary ms-3" onClick={() => markRead(row.id)}>
                    Mark as read
                  </button>
                )}
              </article>
            ))}
          </>
        )
      )}
      <div className="d-flex align-items-center gap-3">
        <button disabled={!page || loading} onClick={() => setPage((p) => p - 1)}>
          Previous
        </button>
        Page {page + 1}
        <button disabled={rows.length < 20 || loading} onClick={() => setPage((p) => p + 1)}>
          Next
        </button>
      </div>
    </section>
  );
}
