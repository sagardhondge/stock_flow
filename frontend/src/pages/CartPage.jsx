import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api, getErrorMessage } from '../api/client.js';
import { Empty, money, Notice } from '../components/Common.jsx';

function CartPage() {
  const [cart, setCart] = useState(null);
  const [notice, setNotice] = useState('');
  const [updating, setUpdating] = useState(null);
  const navigate = useNavigate();

  async function reload() {
    try { const { data } = await api.get('/cart'); setCart(data); }
    catch (error) { setNotice(getErrorMessage(error)); }
  }
  useEffect(() => { reload(); }, []);

  async function setQuantity(item, quantity) {
    if (quantity < 1 || quantity > item.availableQuantity) return;
    setUpdating(item.productId);
    try {
      await api.put(`/cart/items/${item.productId}`, { quantity });
      window.dispatchEvent(new Event('stockflow:cart-updated'));
      await reload();
    } catch (error) { setNotice(getErrorMessage(error)); }
    finally { setUpdating(null); }
  }

  async function remove(productId) {
    try {
      await api.delete(`/cart/items/${productId}`);
      window.dispatchEvent(new Event('stockflow:cart-updated'));
      await reload();
    } catch (error) { setNotice(getErrorMessage(error)); }
  }

  const items = cart?.items || [];
  const savings = items.reduce((sum,item)=>sum+Math.max(0,(item.listPrice??item.unitPrice)-item.unitPrice)*item.quantity,0);
  return <section className="container page-wrap">
    <div className="page-heading"><div><span className="eyebrow muted">YOUR SELECTION</span><h1>Your bag<span className="brand-dot">.</span></h1></div><Link to="/" className="back-link">← Keep exploring</Link></div>
    <Notice message={notice} onClose={() => setNotice('')} />
    {!cart ? <div className="loading-row">Loading your bag…</div> : !items.length ? <Empty title="Your bag is taking a little break">Browse the collection and add something you love.</Empty> :
      <div className="cart-layout">
        <div className="cart-items">{items.map((item) => <article className="cart-item" key={item.productId}>
          <div className="cart-thumb"><span>{item.productName?.slice(0, 1)}</span></div>
          <div className="cart-item-info"><span className="product-category">STOCKFLOW PICK</span><h3>{item.productName}</h3><span>{money(item.unitPrice)}</span><button className="text-button" onClick={() => remove(item.productId)}>Remove</button></div>
          <div className="quantity-stepper cart-stepper" aria-label={`Quantity for ${item.productName}`}>
            <button type="button" aria-label="Decrease quantity" disabled={item.quantity <= 1 || updating === item.productId} onClick={() => setQuantity(item, item.quantity - 1)}>−</button>
            <span>{item.quantity}</span>
            <button type="button" aria-label="Increase quantity" disabled={item.quantity >= item.availableQuantity || updating === item.productId} onClick={() => setQuantity(item, item.quantity + 1)}>+</button>
          </div>
          <strong>{money(item.lineTotal)}</strong>
        </article>)}</div>
        <aside className="checkout-card"><span className="eyebrow muted">ORDER SUMMARY</span><h2>A good choice.</h2>
          <div className="summary-row"><span>Items</span><span>{items.reduce((n, item) => n + item.quantity, 0)}</span></div>
          <div className="summary-row"><span>Subtotal</span><b>{money(Number(cart.total)+savings)}</b></div>
          {savings>0 && <div className="summary-row"><span>Discount</span><b>−{money(savings)}</b></div>}
          <div className="summary-row"><span>Shipping</span><span className="free-label">Complimentary</span></div><hr />
          <div className="summary-row total-row"><b>Total</b><b>{money(cart.total)}</b></div>
          <button className="btn btn-dark w-100 rounded-pill py-3 mt-3" onClick={() => navigate('/checkout')}>Continue to checkout <span className="float-end">↗</span></button>
        </aside>
      </div>}
  </section>;
}

export default CartPage;
