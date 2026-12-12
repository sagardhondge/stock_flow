import { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api, getErrorMessage, getImageUrl } from '../api/client.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { money, Notice } from '../components/Common.jsx';

function ProductPage() {
  const { user } = useAuth();
  const { id } = useParams();
  const navigate = useNavigate();
  const [product, setProduct] = useState(null);
  const [error, setError] = useState('');
  const [done, setDone] = useState(false);
  const [quantity, setQuantity] = useState(1);
  const [activeImage, setActiveImage] = useState(0);

  useEffect(() => {
    api.get(`/catalog/products/${id}`).then(({ data }) => setProduct(data)).catch((e) => setError(getErrorMessage(e)));
  }, [id]);

  const images = useMemo(() => {
    if (!product) return [];
    const urls = product.imageUrls?.length ? product.imageUrls : product.imageUrl ? [product.imageUrl] : [];
    return urls.map(getImageUrl);
  }, [product]);

  async function addToBag() {
    if (!user) { navigate('/login'); return; }
    setError('');
    try {
      const { data: cart } = await api.get('/cart');
      const existing = cart.items?.find((item) => item.productId === Number(id))?.quantity || 0;
      const nextQuantity = existing + quantity;
      if (nextQuantity > available) throw new Error(`Only ${available} units are currently available.`);
      await api.put(`/cart/items/${id}`, { quantity: nextQuantity });
      window.dispatchEvent(new Event('stockflow:cart-updated'));
      setDone(true);
    } catch (e) { setError(getErrorMessage(e)); }
  }

  function orderNow() {
    if (!user) { navigate('/login'); return; }
    navigate('/checkout', { state: { buyNow: { productId: Number(id), quantity } } });
  }

  if (error && !product) return <div className="container page-wrap"><Notice message={error} /></div>;
  if (!product) return <div className="container page-wrap">Loading product…</div>;
  const available = product.availableQuantity || 0;

  return <section className="container detail-grid page-wrap">
    <div className="detail-gallery">
      <div className="detail-image">
        {images.length ? <img src={images[activeImage] || images[0]} alt={`${product.name} photo ${activeImage + 1}`} /> : <div className="image-placeholder"><span>{product.categoryName?.slice(0, 1) || 'S'}</span><small>STOCKFLOW</small></div>}
        {images.length > 1 && <>
          <button className="gallery-arrow gallery-prev" type="button" aria-label="Previous image" onClick={() => setActiveImage((activeImage + images.length - 1) % images.length)}>‹</button>
          <button className="gallery-arrow gallery-next" type="button" aria-label="Next image" onClick={() => setActiveImage((activeImage + 1) % images.length)}>›</button>
        </>}
      </div>
      {images.length > 1 && <div className="gallery-thumbnails">{images.map((image, index) => <button key={image} className={index === activeImage ? 'active' : ''} type="button" onClick={() => setActiveImage(index)} aria-label={`View product image ${index + 1}`}><img src={image} alt="" /></button>)}</div>}
    </div>
    <div className="detail-copy">
      <Link to="/" className="back-link">← Back to collection</Link>
      <span className="eyebrow muted mt-5 d-block">{product.categoryName}</span>
      <h1>{product.name}</h1>
      <div className="detail-price">{money(product.price)}</div>
      <p>{product.description || 'A considered essential, made for everyday use.'}</p>
      <div className="stock-line"><span className="stock-dot" /> {available > 0 ? `${available} available` : 'Currently unavailable'}</div>
      {available > 0 && <div className="product-purchase-row">
        <div className="quantity-stepper" aria-label="Choose quantity">
          <button type="button" aria-label="Decrease quantity" disabled={quantity <= 1} onClick={() => setQuantity((value) => Math.max(1, value - 1))}>−</button>
          <span>{quantity}</span>
          <button type="button" aria-label="Increase quantity" disabled={quantity >= available} onClick={() => setQuantity((value) => Math.min(available, value + 1))}>+</button>
        </div>
        <small>{available} in stock</small>
      </div>}
      <div className="product-actions">
        <button className="btn btn-outline-dark rounded-pill" disabled={available < 1} onClick={addToBag}>Add to bag</button>
        <button className="btn btn-dark rounded-pill" disabled={available < 1} onClick={orderNow}>Order now <span className="ms-3">↗</span></button>
      </div>
      {done && <div className="text-success mt-3">{quantity} {quantity === 1 ? 'item' : 'items'} added to your bag.</div>}
      <Notice message={error} />
      <div className="detail-benefits"><span>✓ Secure checkout</span><span>✓ Easy order tracking</span></div>
    </div>
  </section>;
}

export default ProductPage;
