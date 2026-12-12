import { useEffect, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { api, getErrorMessage } from '../api/client.js';
import { Field, Modal, money, Notice } from '../components/Common.jsx';

const blankAddress = { fullName: '', phone: '', line1: '', line2: '', city: '', state: '', postalCode: '', country: 'India', defaultAddress: true };

function CheckoutPage() {
  const location = useLocation();
  const navigate = useNavigate();
  const buyNow = location.state?.buyNow;
  const [cart, setCart] = useState(null);
  const [product, setProduct] = useState(null);
  const [addresses, setAddresses] = useState([]);
  const [addressId, setAddressId] = useState('');
  const [ordersToPay, setOrdersToPay] = useState(null);
  const [method, setMethod] = useState('CARD');
  const [card, setCard] = useState({ name: '', number: '', expiry: '', cvv: '' });
  const [upiId, setUpiId] = useState('');
  const [notice, setNotice] = useState('');
  const [busy, setBusy] = useState(false);
  const [showAddress, setShowAddress] = useState(false);
  const [newAddress, setNewAddress] = useState(blankAddress);

  useEffect(() => {
    api.get('/users/me/addresses').then(({ data }) => {
      setAddresses(data);
      const preferred = data.find((address) => address.defaultAddress) || data[0];
      if (preferred) setAddressId(String(preferred.id));
    }).catch((error) => setNotice(getErrorMessage(error)));
    if (buyNow) {
      api.get(`/catalog/products/${buyNow.productId}`).then(({ data }) => setProduct(data)).catch((error) => setNotice(getErrorMessage(error)));
    } else {
      api.get('/cart').then(({ data }) => setCart(data)).catch((error) => setNotice(getErrorMessage(error)));
    }
  }, []);

  async function saveAddress(event) {
    event.preventDefault();
    try {
      const { data } = await api.post('/users/me/addresses', newAddress);
      setAddresses((current) => [...current, data]);
      setAddressId(String(data.id));
      setNewAddress(blankAddress);
      setShowAddress(false);
    } catch (error) { setNotice(getErrorMessage(error)); }
  }

  async function createOrder(event) {
    event.preventDefault();
    if (!addressId) { setNotice('Choose or add a delivery address.'); return; }
    setBusy(true);
    setNotice('');
    try {
      if (buyNow) {
        const { data } = await api.post('/orders/buy-now', { productId: buyNow.productId, quantity: buyNow.quantity, addressId: Number(addressId) });
        setOrdersToPay([data]);
      } else {
        const { data } = await api.post('/orders', { addressId: Number(addressId) });
        setOrdersToPay(Array.isArray(data) ? data : [data]);
        window.dispatchEvent(new Event('stockflow:cart-updated'));
      }
    } catch (error) { setNotice(getErrorMessage(error)); }
    finally { setBusy(false); }
  }

  async function pay(event) {
    event.preventDefault();
    setBusy(true);
    setNotice('');
    const digits = card.number.replace(/\D/g, '');
    const outcome = method === 'CARD'
      ? (digits.endsWith('0000') ? 'FAILURE' : 'SUCCESS')
      : (upiId.trim().toLowerCase().startsWith('declined@') ? 'FAILURE' : 'SUCCESS');
    try {
      await new Promise((resolve) => setTimeout(resolve, 800));
      await Promise.all(ordersToPay.map((order) => api.post(`/payments/orders/${order.id}/dummy`, { outcome, method })));
      if (outcome === 'FAILURE') navigate('/orders', { state: { paymentFailed: true } });
      else navigate('/orders', { state: { checkoutComplete: true } });
    } catch (error) { setNotice(getErrorMessage(error)); }
    finally { setBusy(false); }
  }

  const itemCount = buyNow ? buyNow.quantity : (cart?.items || []).reduce((count, item) => count + item.quantity, 0);
  const total = ordersToPay
    ? ordersToPay.reduce((sum, order) => sum + Number(order.totalAmount), 0)
    : buyNow ? Number(product?.price || 0) * buyNow.quantity : Number(cart?.total || 0);
  const ready = buyNow ? Boolean(product) : Boolean(cart);

  return <section className="container page-wrap checkout-page">
    <div className="page-heading"><div><span className="eyebrow muted">{ordersToPay ? 'PAYMENT' : 'DELIVERY'}</span><h1>{ordersToPay ? 'Payment details' : 'Checkout'}<span className="brand-dot">.</span></h1></div><Link to={ordersToPay ? '/orders' : '/cart'} className="back-link">← {ordersToPay ? 'View orders' : 'Back to bag'}</Link></div>
    <Notice message={notice} onClose={() => setNotice('')} />
    {!ready ? <div className="loading-row">Preparing checkout…</div> : <div className="checkout-layout">
      <main className="checkout-main">
        {!ordersToPay ? <form className="checkout-panel" onSubmit={createOrder}>
          <div className="checkout-step-heading"><span className="checkout-step-number">1</span><div><h2>Delivery address</h2><p>Where should we send your order?</p></div></div>
          {addresses.length ? <div className="address-options">{addresses.map((address) => <label className={`address-option ${String(address.id) === addressId ? 'selected' : ''}`} key={address.id}><input type="radio" name="address" value={address.id} checked={String(address.id) === addressId} onChange={() => setAddressId(String(address.id))} /><span><b>{address.fullName}</b><small>{address.line1}{address.line2 ? `, ${address.line2}` : ''}, {address.city}, {address.state} {address.postalCode}</small><small>{address.phone}</small></span></label>)}</div> : <p className="checkout-empty-address">Add a delivery address to continue.</p>}
          <button type="button" className="btn btn-outline-dark rounded-pill" onClick={() => setShowAddress(true)}>＋ Add a new address</button>
          <button className="btn btn-dark rounded-pill w-100 py-3 mt-4" disabled={busy || !addresses.length || itemCount < 1}>{busy ? 'Preparing order…' : 'Continue to payment'} <span className="float-end">↗</span></button>
        </form> : <form className="checkout-panel" onSubmit={pay}>
          <div className="checkout-step-heading"><span className="checkout-step-number">2</span><div><h2>Payment method</h2><p>Choose how you’d like to pay.</p></div></div>
          <div className="payment-methods">
            <button type="button" className={`payment-method ${method === 'CARD' ? 'selected' : ''}`} onClick={() => setMethod('CARD')}><span className="payment-icon">▰</span><span><b>Credit / Debit Card</b><small>Visa · Mastercard · RuPay</small></span><i>{method === 'CARD' ? '●' : '○'}</i></button>
            <button type="button" className={`payment-method ${method === 'UPI' ? 'selected' : ''}`} onClick={() => setMethod('UPI')}><span className="payment-icon upi-icon">U</span><span><b>UPI</b><small>Google Pay · PhonePe · BHIM</small></span><i>{method === 'UPI' ? '●' : '○'}</i></button>
          </div>
          {method === 'CARD' ? <div className="payment-fields">
            <div className="card-preview"><span>STOCKFLOW</span><b>•••• &nbsp;•••• &nbsp;•••• &nbsp;{card.number.replace(/\D/g, '').slice(-4).padStart(4, '•')}</b><small>{card.name || 'CARDHOLDER NAME'} <span>{card.expiry || 'MM/YY'}</span></small></div>
            <Field label="Name on card" value={card.name} onChange={(value) => setCard({ ...card, name: value })} required />
            <label className="form-label">Card number</label><input className="form-control mb-3" inputMode="numeric" autoComplete="off" maxLength="23" value={card.number} onChange={(event) => setCard({ ...card, number: event.target.value })} placeholder="1234 5678 9012 3456" required pattern="[0-9 ]{12,23}" title="Enter a card number using digits only" />
            <div className="row"><div className="col"><label className="form-label">Expiry date</label><input className="form-control mb-3" autoComplete="off" maxLength="5" placeholder="MM/YY" value={card.expiry} onChange={(event) => setCard({ ...card, expiry: event.target.value })} required pattern="(0[1-9]|1[0-2])/[0-9]{2}" title="Use MM/YY format" /></div><div className="col"><label className="form-label">CVV</label><input className="form-control mb-3" inputMode="numeric" autoComplete="off" type="password" maxLength="4" placeholder="•••" value={card.cvv} onChange={(event) => setCard({ ...card, cvv: event.target.value.replace(/\D/g, '') })} required pattern="[0-9]{3,4}" title="Enter 3 or 4 digits" /></div></div>
          </div> : <div className="payment-fields"><label className="form-label">UPI ID</label><input className="form-control mb-2" type="text" autoComplete="off" value={upiId} onChange={(event) => setUpiId(event.target.value)} placeholder="name@bank" required pattern="[^\s@]+@[^\s@]+" title="Enter a valid UPI ID" /><small className="form-hint">Enter your UPI ID to continue.</small><div className="upi-apps"><span>GPay</span><span>PhonePe</span><span>Paytm</span><span>BHIM</span></div></div>}
          <div className="secure-checkout-note"><span>▣</span><small>Secure checkout · This local test environment won’t charge money. Please use fictional payment details.</small></div>
          <button className="btn btn-dark rounded-pill w-100 py-3 mt-3" disabled={busy}>{busy ? 'Processing payment…' : `Pay ${money(total)}`} <span className="float-end">🔒</span></button>
        </form>}
      </main>
      <aside className="checkout-card checkout-summary"><span className="eyebrow muted">ORDER SUMMARY</span><h2>Almost yours.</h2>
        {buyNow && product ? <div className="checkout-product-line"><span>{product.name} × {buyNow.quantity}</span><b>{money(Number(product.price) * buyNow.quantity)}</b></div> : (cart?.items || []).map((item) => <div className="checkout-product-line" key={item.productId}><span>{item.productName} × {item.quantity}</span><b>{money(item.lineTotal)}</b></div>)}
        <div className="summary-row mt-3"><span>Items</span><span>{itemCount}</span></div><div className="summary-row"><span>Shipping</span><span className="free-label">Complimentary</span></div><hr /><div className="summary-row total-row"><b>Total</b><b>{money(total)}</b></div>
        <div className="checkout-trust"><span>✓ Payment details are not stored</span><span>✓ Order tracking</span></div>
      </aside>
    </div>}
    {showAddress && <Modal title="Add a delivery address" onClose={() => setShowAddress(false)}><form onSubmit={saveAddress}><Field label="Full name" value={newAddress.fullName} onChange={(value) => setNewAddress({ ...newAddress, fullName: value })} required /><Field label="Phone" value={newAddress.phone} onChange={(value) => setNewAddress({ ...newAddress, phone: value })} required /><Field label="Address line" value={newAddress.line1} onChange={(value) => setNewAddress({ ...newAddress, line1: value })} required /><Field label="Address line 2" value={newAddress.line2} onChange={(value) => setNewAddress({ ...newAddress, line2: value })} /><div className="row"><div className="col"><Field label="City" value={newAddress.city} onChange={(value) => setNewAddress({ ...newAddress, city: value })} required /></div><div className="col"><Field label="State" value={newAddress.state} onChange={(value) => setNewAddress({ ...newAddress, state: value })} required /></div></div><div className="row"><div className="col"><Field label="Postal code" value={newAddress.postalCode} onChange={(value) => setNewAddress({ ...newAddress, postalCode: value })} required /></div><div className="col"><Field label="Country" value={newAddress.country} onChange={(value) => setNewAddress({ ...newAddress, country: value })} /></div></div><button className="btn btn-dark rounded-pill px-4">Save address</button></form></Modal>}
  </section>;
}

export default CheckoutPage;
