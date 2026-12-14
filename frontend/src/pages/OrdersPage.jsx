import { useEffect, useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { api, getErrorMessage } from '../api/client.js';
import { Empty, money, Notice } from '../components/Common.jsx';

const ORDER_LABELS = {
  PENDING: ['Awaiting seller confirmation', 'Payment and order are separate: the seller still needs to confirm your order.'],
  CONFIRMED: ['Confirmed by seller', 'The seller has accepted your order.'],
  PROCESSING: ['Being prepared', 'The seller is preparing your items.'],
  SHIPPED: ['On the way', 'Your order has been shipped.'],
  DELIVERED: ['Delivered', 'Your order has been delivered.'],
  CANCELLED: ['Cancelled', 'This order is no longer active.'],
};

function paymentDetails(order) {
  const method = order.paymentMethod === 'CARD' ? ' by card' : order.paymentMethod === 'UPI' ? ' by UPI' : '';
  if (order.paymentStatus === 'PAID') return [`Paid${method}`, 'Payment successful. No payment is pending.'];
  if (order.status === 'CANCELLED' && order.paymentStatus === 'UNPAID') return ['No payment due', 'This order was cancelled before payment.'];
  if (order.paymentStatus === 'UNPAID') return ['Payment pending', 'Payment has not been completed yet.'];
  if (order.paymentStatus === 'FAILED') return ['Payment failed', 'No successful payment was recorded.'];
  if (order.paymentStatus === 'REFUNDED') return ['Refunded', 'The payment was refunded.'];
  return [order.paymentStatus || 'Unknown', ''];
}

function OrdersPage() {
  const [orders, setOrders] = useState([]);
  const [notice, setNotice] = useState('');
  const [page,setPage]=useState(0);
  const [pages,setPages]=useState(0);
  const location = useLocation();
  const load = () => api.get('/orders',{params:{page}}).then(({ data }) => {setOrders(data.content || data);setPages(data.totalPages??data.page?.totalPages??0);}).catch((error) => setNotice(getErrorMessage(error)));
  useEffect(() => { load(); }, [page]);

  async function cancel(order) {
    try { await api.delete(`/orders/${order.id}`); await load(); }
    catch (error) { setNotice(getErrorMessage(error)); }
  }

  return <section className="container page-wrap">
    <div className="page-heading"><div><span className="eyebrow muted">YOUR STOCKFLOW JOURNEY</span><h1>Your orders<span className="brand-dot">.</span></h1></div><Link to="/" className="btn btn-dark rounded-pill px-4">Shop collection ↗</Link></div>
    {location.state?.checkoutComplete && <Notice message="Payment complete. Your order is awaiting seller confirmation." kind="success" />}
    {location.state?.paymentFailed && <Notice message="Payment could not be completed. No amount was charged; the cancelled order is shown below." kind="warning" />}
    {location.state?.reviewPayments && <Notice kind="warning" message="Check each order below. You can resume any unpaid order." />}
    <Notice message={notice} />
    {orders.length ? <div className="orders-list">{orders.map((order) => {
      const [orderTitle, orderDescription] = ORDER_LABELS[order.status] || [order.status, ''];
      const [paymentTitle, paymentDescription] = paymentDetails(order);
      return <article className="order-card" key={order.id}>
        <div className="order-top"><div><span className="product-category">ORDER {order.orderNumber}</span><h3>{new Date(order.createdAt).toLocaleDateString()}</h3></div></div>
        <div className="order-status-grid">
          <section className={`order-status-tile order-progress-${String(order.status).toLowerCase()}`}><span>ORDER STATUS</span><strong>{orderTitle}</strong><small>{orderDescription}</small></section>
          <section className={`order-status-tile payment-progress-${String(order.paymentStatus).toLowerCase()}`}><span>PAYMENT STATUS</span><strong>{paymentTitle}</strong><small>{paymentDescription}</small>
            {order.paymentReference && <small>Reference: {order.paymentReference}</small>}
            {order.status === 'PENDING' && order.paymentStatus === 'UNPAID' && <Link className="btn btn-dark rounded-pill" to={`/checkout?order=${order.id}`}>Pay now</Link>}</section>
        </div>
        <div className="order-lines">{order.items?.map((item) => <div key={item.id || item.productId}><span>{item.productName} × {item.quantity}{item.shippedQuantity > 0 && ` · ${item.shippedQuantity} shipped`}</span><b>{money(item.lineTotal)}</b></div>)}</div>
        <div className="order-bottom"><span>Delivering to {order.shippingAddress?.city}, {order.shippingAddress?.state}</span><b>{money(order.totalAmount)}</b>{['PENDING', 'CONFIRMED'].includes(order.status) && <button className="text-button text-danger" onClick={() => cancel(order)}>Cancel order</button>}</div>
      </article>;
    })}</div> : <Empty title="No orders just yet">Your purchases will be here when you place your first order.</Empty>}
    {pages>1 && <nav className="d-flex gap-3 align-items-center mt-3"><button disabled={!page} onClick={()=>setPage(page-1)}>Previous</button>Page {page+1} of {pages}<button disabled={page+1>=pages} onClick={()=>setPage(page+1)}>Next</button></nav>}
  </section>;
}

export default OrdersPage;
