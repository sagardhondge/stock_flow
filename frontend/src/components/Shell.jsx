import { useEffect, useState } from 'react';
import { Link, NavLink, useLocation, useNavigate } from 'react-router-dom';
import { api } from '../api/client.js';
import { useAuth } from '../auth/AuthContext.jsx';

function Shell({ children }) {
  const { user, logout, hasRole } = useAuth();
  const [cartCount, setCartCount] = useState(0);
  const navigate = useNavigate();
  const { search } = useLocation();
  const [query, setQuery] = useState('');
  useEffect(() => {
    setQuery(new URLSearchParams(search).get('q') || '');
  }, [search]);
  useEffect(() => {
    if (!user || !hasRole('CUSTOMER')) {
      setCartCount(0);
      return;
    }
    let live = true;
    const refresh = () =>
      api
        .get('/cart')
        .then(({ data }) => {
          if (live) setCartCount(data.items.reduce((sum, item) => sum + item.quantity, 0));
        })
        .catch(() => {});
    refresh();
    window.addEventListener('stockflow:cart-updated', refresh);
    return () => {
      live = false;
      window.removeEventListener('stockflow:cart-updated', refresh);
    };
  }, [user, hasRole]);

  return (
    <>
      <header className="topbar">
        <div className="container nav-inner">
          <Link className="brand" to="/">
            <span className="brand-mark">S</span>stockflow<span className="brand-dot">.</span>
          </Link>
          <nav className="main-nav">
            <NavLink to="/">Shop</NavLink>
            {user && hasRole('SELLER') && <NavLink to="/seller">Seller studio</NavLink>}
            {user && hasRole('ADMIN') && <NavLink to="/admin">Admin</NavLink>}
          </nav>
          <form
            role="search"
            className="nav-search"
            onSubmit={(e) => {
              e.preventDefault();
              navigate(
                '/?' + new URLSearchParams(query.trim() ? { q: query.trim() } : {}).toString() + '#collection',
              );
              requestAnimationFrame(() => document.getElementById('collection')?.scrollIntoView());
            }}
          >
            <button type="submit" aria-label="Search products">
              ⌕
            </button>
            <input
              type="search"
              aria-label="Search the catalog"
              placeholder="Search products"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
            />
          </form>
          <div className="nav-actions">
            {user ? (
              <>
                <NavLink className="orders-link" to="/orders">
                  Orders
                </NavLink>
                <NavLink to="/notifications" title="Notifications" aria-label="Notifications">
                  Alerts
                </NavLink>
                {hasRole('CUSTOMER') && (
                  <NavLink className="cart-link" to="/cart">
                    Bag <span>{cartCount}</span>
                  </NavLink>
                )}
                <NavLink className="avatar" title="Account settings" aria-label="Account settings" to="/settings">
                  ⚙
                </NavLink>
                <button className="btn btn-sm btn-outline-secondary rounded-pill px-3" onClick={logout}>
                  Sign out
                </button>
              </>
            ) : (
              <>
                <Link className="orders-link" to="/login">
                  Sign in
                </Link>
                <Link className="btn btn-dark btn-sm rounded-pill px-3" to="/register">
                  Create account
                </Link>
              </>
            )}
          </div>
        </div>
      </header>
      <main>{children}</main>
      <footer className="footer">
        <div className="container footer-inner">
          <Link className="brand small-brand" to="/">
            <span className="brand-mark">S</span>stockflow<span className="brand-dot">.</span>
          </Link>
          <span>Thoughtful essentials, delivered simply.</span>
        </div>
      </footer>
    </>
  );
}

export default Shell;
