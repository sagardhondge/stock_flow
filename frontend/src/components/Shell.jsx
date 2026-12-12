import { useEffect, useState } from 'react';
import { Link, NavLink } from 'react-router-dom';
import { api } from '../api/client.js';
import { useAuth } from '../auth/AuthContext.jsx';

function Shell({ children }) {
  const { user, logout, hasRole } = useAuth();
  const [cartCount, setCartCount] = useState(0);
  useEffect(() => {
    const refresh = () => api.get('/cart').
	then(({ data }) => setCartCount(data.items?.
		reduce((sum, item) => sum + item.quantity, 0) || 0)).catch(() => {});
		
    window.addEventListener('stockflow:cart-updated', refresh);
    return () => window.removeEventListener('stockflow:cart-updated', refresh);
  }, []);
  useEffect(() => {
    if (!user || !hasRole('CUSTOMER')) { setCartCount(0); return; }
    api.get('/cart').then(({ data }) => setCartCount(data.items?.
		reduce((sum, item) => sum + item.quantity, 0) || 0)).catch(() => {});
  }, [user, hasRole]);
  
  return <><header className="topbar"><div className="container nav-inner">
    <Link className="brand" to="/"><span className="brand-mark">S</span>stockflow<span className="brand-dot">.</span></Link>
    <nav className="main-nav"><NavLink to="/">Shop</NavLink>
	{user && hasRole('SELLER') && <NavLink to="/seller">Seller studio</NavLink>}
	{user && hasRole('ADMIN') && <NavLink to="/admin">Admin</NavLink>}
	</nav>
    <div className="nav-actions">{user ? <>
		<NavLink className="orders-link" to="/orders">Orders</NavLink>
		<NavLink className="profile-nav-link" to="/profile">Profile</NavLink>
		{hasRole('CUSTOMER') && <NavLink className="cart-link" to="/cart">Bag <span>{cartCount}</span>
		</NavLink>}<NavLink className="avatar" title="Your profile" aria-label="Your profile" to="/profile">
		{(user.firstName || user.email || 'U').slice(0,1).toUpperCase()}</NavLink>
		<button className="btn btn-sm btn-outline-secondary rounded-pill px-3" onClick={logout}>Sign out</button></> : <>
		<Link className="orders-link" to="/login">Sign in</Link>
		<Link className="btn btn-dark btn-sm rounded-pill px-3" to="/register">Create account</Link></>}</div>
  </div>
  </header>
  <main>{children}</main>
  <footer className="footer">
  <div className="container footer-inner">
  <Link className="brand small-brand" to="/">
  <span className="brand-mark">S</span>stockflow<span className="brand-dot">.</span>
  </Link><span>Thoughtful essentials, delivered simply.</span></div></footer></>;
}

export default Shell;
