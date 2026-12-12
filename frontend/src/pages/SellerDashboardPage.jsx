import { useEffect, useState } from 'react';
import { api, getErrorMessage, getImageUrl } from '../api/client.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { Empty, Field, Modal, money, Notice, Stat } from '../components/Common.jsx';

const NEXT_ORDER_ACTION = {
  PENDING: { status: 'CONFIRMED', label: 'Confirm order' },
  CONFIRMED: { status: 'PROCESSING', label: 'Start processing' },
  PROCESSING: { status: 'SHIPPED', label: 'Mark shipped' },
  SHIPPED: { status: 'DELIVERED', label: 'Mark delivered' },
};

const emptyForm = { categoryId: '', sku: '', name: '', description: '', price: '', quantityOnHand: 0, active: true };

function SellerDashboardPage() {
  const { user } = useAuth();
  const [tab, setTab] = useState('products');
  const [products, setProducts] = useState([]);
  const [categories, setCategories] = useState([]);
  const [orders, setOrders] = useState([]);
  const [notice, setNotice] = useState('');
  const [showForm, setShowForm] = useState(false);
  const [form, setForm] = useState(emptyForm);
  const [files, setFiles] = useState([]);
  const [photoProduct, setPhotoProduct] = useState(null);
  const [additionalFiles, setAdditionalFiles] = useState([]);
  const [busy, setBusy] = useState(false);

  async function loadProducts() {
    try {
      const [{ data: productData }, { data: categoryData }] = await Promise.all([
        api.get('/seller/products', { params: { page: 0, size: 100 } }),
        api.get('/catalog/categories'),
      ]);
      setProducts(productData.content || productData);
      setCategories(categoryData);
    } catch (error) { setNotice(getErrorMessage(error)); }
  }

  async function loadOrders() {
    try {
      const { data } = await api.get('/seller/orders', { params: { page: 0, size: 100 } });
      setOrders(data.content || data);
    } catch (error) { setNotice(getErrorMessage(error)); }
  }

  useEffect(() => { loadProducts(); }, []);
  useEffect(() => { if (tab === 'orders') loadOrders(); }, [tab]);

  async function createProduct(event) {
    event.preventDefault();
    setBusy(true);
    setNotice('');
    try {
      const { data } = await api.post('/seller/products', {
        ...form,
        categoryId: Number(form.categoryId),
        price: Number(form.price),
        quantityOnHand: Number(form.quantityOnHand),
      });
      if (files.length) {
        const body = new FormData();
        files.forEach((file) => body.append('images', file));
        await api.post(`/seller/products/${data.id}/images`, body);
      }
      setShowForm(false);
      setForm(emptyForm);
      setFiles([]);
      setNotice('Product listed successfully.');
      await loadProducts();
    } catch (error) { setNotice(getErrorMessage(error)); }
    finally { setBusy(false); }
  }

  async function uploadMorePhotos(event) {
    event.preventDefault();
    if (!photoProduct || !additionalFiles.length) return;
    setBusy(true);
    setNotice('');
    try {
      const body = new FormData();
      additionalFiles.forEach((file) => body.append('images', file));
      await api.post(`/seller/products/${photoProduct.id}/images`, body);
      setPhotoProduct(null);
      setAdditionalFiles([]);
      setNotice('Product photos updated.');
      await loadProducts();
    } catch (error) { setNotice(getErrorMessage(error)); }
    finally { setBusy(false); }
  }

  async function updateStock(product, value) {
    try {
      await api.patch(`/seller/products/${product.id}/inventory`, { quantityOnHand: Number(value) });
      await loadProducts();
    } catch (error) { setNotice(getErrorMessage(error)); }
  }

  async function toggle(product) {
    try {
      await api.patch(`/seller/products/${product.id}/status`, { active: !product.active });
      await loadProducts();
    } catch (error) { setNotice(getErrorMessage(error)); }
  }

  async function updateOrder(order, status) {
    try {
      await api.patch(`/seller/orders/${order.id}/status`, { status });
      await loadOrders();
      setNotice(`Order updated to ${status}.`);
    } catch (error) { setNotice(getErrorMessage(error)); }
  }

  const imageCount = (product) => product.imageUrls?.length || (product.imageUrl ? 1 : 0);

  return <section className="container page-wrap dashboard-wrap">
    <div className="dashboard-heading"><div><span className="eyebrow muted">SELLER STUDIO</span><h1>Your little corner<br /><em>of the marketplace.</em></h1></div><button className="btn btn-dark rounded-pill px-4" disabled={!user?.sellerApproved} onClick={() => setShowForm(true)}>{user?.sellerApproved ? '+ Add product' : 'Awaiting approval'}</button></div>
    <Notice message={!user?.sellerApproved ? 'Your seller account is waiting for administrator approval. You can create listings once it is approved.' : ''} kind="warning" />
    <Notice message={notice} kind={notice.includes('successfully') || notice.includes('updated') ? 'success' : 'danger'} onClose={() => setNotice('')} />
    <div className="stats-grid"><Stat label="Your products" value={products.length} note="In your collection" /><Stat label="Active listings" value={products.filter((product) => product.active).length} note="Visible to customers" /><Stat label="Stock on hand" value={products.reduce((count, product) => count + product.availableQuantity, 0)} note="Across your products" /></div>
    <div className="dashboard-tabs"><button className={tab === 'products' ? 'active' : ''} onClick={() => setTab('products')}>Products</button><button className={tab === 'orders' ? 'active' : ''} onClick={() => setTab('orders')}>Orders</button></div>

    {tab === 'products' ? <div className="table-card table-responsive"><table className="table align-middle"><thead><tr><th>Product</th><th>Price</th><th>Available stock</th><th>Photos</th><th>Listing</th></tr></thead><tbody>{products.map((product) => <tr key={product.id}>
      <td><div className="table-product"><div className="table-thumb">{product.imageUrl ? <img src={getImageUrl(product.imageUrl)} alt="" /> : <span>{product.name?.slice(0, 1)}</span>}</div><div><b>{product.name}</b><small>{product.sku} · {product.categoryName}</small></div></div></td>
      <td>{money(product.price)}</td><td><input aria-label={`Stock for ${product.name}`} className="form-control stock-input" type="number" min="0" defaultValue={product.availableQuantity} onBlur={(event) => Number(event.target.value) !== product.availableQuantity && updateStock(product, event.target.value)} /></td>
      <td><button className="btn btn-sm btn-outline-dark rounded-pill" disabled={!user?.sellerApproved || imageCount(product) >= 5} onClick={() => { setPhotoProduct(product); setAdditionalFiles([]); }}>Manage {imageCount(product)}/5</button></td>
      <td><button className={`listing-toggle ${product.active ? 'enabled' : ''}`} onClick={() => toggle(product)}>{product.active ? 'Active' : 'Hidden'} · change</button></td>
    </tr>)}</tbody></table>{!products.length && <Empty title="Your shelf is waiting">Add your first product to start your shop.</Empty>}</div> : <div className="table-card table-responsive"><table className="table align-middle"><thead><tr><th>Order</th><th>Placed</th><th>Items</th><th>Total</th><th>Status</th><th>Update</th></tr></thead><tbody>{orders.map((order) => { const action = NEXT_ORDER_ACTION[order.status]; return <tr key={order.id}>
      <td><b>{order.orderNumber}</b><small className="d-block">#{order.id}</small></td><td>{new Date(order.createdAt).toLocaleDateString()}</td><td>{order.items?.map((item) => `${item.productName} ×${item.quantity}`).join(', ')}</td><td>{money(order.totalAmount)}</td>
      <td><span className={`status-pill status-${String(order.status).toLowerCase()}`}>{order.status}</span><small className="d-block mt-1">Payment: {order.paymentStatus}</small></td>
      <td>{action ? <button className="btn btn-sm btn-outline-dark rounded-pill" disabled={order.status === 'PENDING' && order.paymentStatus !== 'PAID'} onClick={() => updateOrder(order, action.status)}>{order.status === 'PENDING' && order.paymentStatus !== 'PAID' ? 'Awaiting payment' : action.label}</button> : <span>—</span>}</td>
    </tr>; })}</tbody></table>{!orders.length && <Empty title="No orders yet">Orders containing your products will appear here.</Empty>}</div>}

    {showForm && <Modal title="Add to your collection" onClose={() => { setShowForm(false); setFiles([]); }}><form onSubmit={createProduct}>
      <Field label="Product name" value={form.name} onChange={(value) => setForm({ ...form, name: value })} required />
      <Field label="SKU" value={form.sku} onChange={(value) => setForm({ ...form, sku: value })} required placeholder="Any text, spaces, or symbols" />
      <small className="form-hint d-block mb-3">The SKU must be unique and no longer than 80 characters.</small>
      <label className="form-label">Category</label><select className="form-select mb-2" value={form.categoryId} required disabled={!categories.length} onChange={(event) => setForm({ ...form, categoryId: event.target.value })}><option value="">{categories.length ? 'Choose a category' : 'No active categories are available yet'}</option>{categories.map((category) => <option key={category.id} value={category.id}>{category.name}</option>)}</select>
      {!categories.length && <small className="form-hint d-block mb-3">Restart the backend so the starter categories can be added, then reopen this form.</small>}
      <Field label="Description" value={form.description} onChange={(value) => setForm({ ...form, description: value })} />
      <div className="row"><div className="col"><Field label="Price (INR)" type="number" value={form.price} onChange={(value) => setForm({ ...form, price: value })} required /></div><div className="col"><Field label="Starting stock" type="number" value={form.quantityOnHand} onChange={(value) => setForm({ ...form, quantityOnHand: value })} required /></div></div>
      <label className="form-label">Product photos (up to 5)</label><input className="form-control mb-2" type="file" multiple accept="image/png,image/jpeg,image/webp" onChange={(event) => setFiles(Array.from(event.target.files || []).slice(0, 5))} />
      <small className="form-hint d-block mb-3">Choose JPG, PNG, or WebP images · up to 5 MB each{files.length ? ` · ${files.length} selected` : ''}</small>
      <button disabled={busy || !categories.length || !user?.sellerApproved} className="btn btn-dark rounded-pill px-4">{busy ? 'Saving…' : 'Create listing ↗'}</button>
    </form></Modal>}

    {photoProduct && <Modal title={`Product photos · ${photoProduct.name}`} onClose={() => { setPhotoProduct(null); setAdditionalFiles([]); }}>
      <div className="product-photo-grid">{(photoProduct.imageUrls?.length ? photoProduct.imageUrls : photoProduct.imageUrl ? [photoProduct.imageUrl] : []).map((url) => <img key={url} src={getImageUrl(url)} alt={`${photoProduct.name}`} />)}</div>
      {imageCount(photoProduct) < 5 ? <form onSubmit={uploadMorePhotos}><label className="form-label">Add photos</label><input className="form-control mb-2" type="file" multiple accept="image/png,image/jpeg,image/webp" onChange={(event) => setAdditionalFiles(Array.from(event.target.files || []).slice(0, 5 - imageCount(photoProduct)))} /><small className="form-hint d-block mb-3">Choose up to {5 - imageCount(photoProduct)} more · 5 MB each{additionalFiles.length ? ` · ${additionalFiles.length} selected` : ''}</small><button className="btn btn-dark rounded-pill px-4" disabled={busy || !additionalFiles.length}>{busy ? 'Uploading…' : 'Save photos'}</button></form> : <p className="form-hint mb-0">This product has reached the five-photo limit.</p>}
    </Modal>}
  </section>;
}

export default SellerDashboardPage;
