import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { api, getErrorMessage, getImageUrl } from '../api/client.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { Empty, money, Notice } from '../components/Common.jsx';

function CatalogPage() {
  const { user, hasRole } = useAuth();
  const [searchParams] = useSearchParams();
  const urlQuery = searchParams.get('q') || '';
  const [products, setProducts] = useState([]);
  const [categories, setCategories] = useState([]);
  const [category, setCategory] = useState('');
  const [query, setQuery] = useState(urlQuery);
  const [sort, setSort] = useState('newest');
  const [busy, setBusy] = useState(true);
  const [notice, setNotice] = useState('');
  const [adding, setAdding] = useState(null);
  useEffect(() => setQuery(urlQuery), [urlQuery]);
  useEffect(() => {
    api
      .get('/catalog/categories')
      .then(({ data }) => setCategories(data))
      .catch(() => {});
  }, []);
  const [page, setPage] = useState(0);
  const [pages, setPages] = useState(0);
  const [total, setTotal] = useState(0);
  const [min, setMin] = useState('');
  const [max, setMax] = useState('');
  const [inStock, setInStock] = useState(false);
  useEffect(() => {
    setPage(0);
  }, [query, category, min, max, inStock, sort]);
  useEffect(() => {
    let active = true;
    setBusy(true);
    setNotice('');
    api
      .get('/catalog/products', {
        params: {
          page,
          size: 24,
          categoryId: category || undefined,
          search: query || undefined,
          min: min || undefined,
          max: max || undefined,
          inStock,
          sort,
        },
      })
      .then(({ data }) => {
        if (active) {
          setProducts(data.content);
          setPages(data.totalPages ?? data.page?.totalPages ?? 0);
          setTotal(data.totalElements ?? data.page?.totalElements ?? 0);
        }
      })
      .catch((e) => {
        if (active) {
          setNotice(getErrorMessage(e));
          setProducts([]);
          setTotal(0);
          setPages(0);
        }
      })
      .finally(() => active && setBusy(false));
    return () => {
      active = false;
    };
  }, [page, category, query, min, max, inStock, sort]);
  async function add(product) {
    if (!user) {
      window.location.href = '/login';
      return;
    }
    if (!hasRole('CUSTOMER')) {
      setNotice('Sign in with a customer account to add items to your bag.');
      return;
    }
    setAdding(product.id);
    setNotice('');
    try {
      await api.post(`/cart/items/${product.id}`, { quantity: 1 });
      window.dispatchEvent(new Event('stockflow:cart-updated'));
      setNotice(`${product.name} added to your bag.`);
    } catch (e) {
      setNotice(getErrorMessage(e));
    } finally {
      setAdding(null);
    }
  }
  return (
    <>
      <section className="hero">
        <div className="container hero-grid">
          <div className="hero-copy">
            <span className="eyebrow">
              <i /> THE EVERYDAY EDIT
            </span>
            <h1>
              Good things.
              <br />
              <em>Better living.</em>
            </h1>
            <p>Discover useful, well-made essentials for your home and daily routine.</p>
            <a className="btn btn-dark rounded-pill px-4 py-2" href="#collection">
              Explore the collection <span className="ms-2">↘</span>
            </a>
            <div className="hero-proof">
              <span>✦ Carefully selected</span>
              <span>↗ Easy ordering</span>
            </div>
          </div>
          <div className="hero-art">
            <div className="hero-orbit orbit-one" />
            <div className="hero-orbit orbit-two" />
            <div className="hero-plant">✿</div>
            <div className="hero-cube">
              <span>SF</span>
            </div>
            <div className="hero-caption">
              A little more
              <br />
              considered.
            </div>
            <div className="hero-spark">✳</div>
          </div>
        </div>
      </section>
      <section id="collection" className="container collection-section">
        <div className="section-heading">
          <div>
            <span className="eyebrow muted">MADE FOR YOUR EVERYDAY</span>
            <h2>Find your next favorite.</h2>
          </div>
          <span className="product-count">{total} items</span>
        </div>
        <div className="toolbar">
          <div className="category-pills">
            <button className={!category ? 'active' : ''} onClick={() => setCategory('')}>
              All products
            </button>
            {categories.map((c) => (
              <button
                key={c.id}
                className={String(c.id) === category ? 'active' : ''}
                onClick={() => setCategory(String(c.id))}
              >
                {c.name}
              </button>
            ))}
          </div>
          <div className="catalog-controls">
            <select className="form-select form-select-sm" value={sort} onChange={(e) => setSort(e.target.value)}>
              <option value="newest">Latest</option>
              <option value="price,asc">Price: low to high</option>
              <option value="price,desc">Price: high to low</option>
            </select>
          </div>
        </div>
        <div className="d-flex flex-wrap align-items-center gap-2 mb-3">
          <label>
            Minimum ₹ <input type="number" min="0" value={min} onChange={(e) => setMin(e.target.value)} />
          </label>
          <label>
            Maximum ₹ <input type="number" min="0" value={max} onChange={(e) => setMax(e.target.value)} />
          </label>
          <label>
            <input type="checkbox" checked={inStock} onChange={(e) => setInStock(e.target.checked)} /> In stock
            only
          </label>
        </div>
        <Notice
          message={notice}
          kind={notice.includes('added') ? 'success' : 'danger'}
          onClose={() => setNotice('')}
        />
        {busy ? (
          <div className="loading-row">
            <span className="spinner-border spinner-border-sm text-success" /> Loading collection…
          </div>
        ) : products.length ? (
          <div className="product-grid">
            {products.map((p, i) => (
              <article className="product-card" key={p.id}>
                <Link to={`/products/${p.id}`} className={`product-visual visual-${i % 6}`}>
                  {p.imageUrl ? (
                    <img src={getImageUrl(p.imageUrl)} alt={p.name} />
                  ) : (
                    <div className="image-placeholder">
                      <span>{p.categoryName?.slice(0, 1) || 'S'}</span>
                      <small>STOCKFLOW</small>
                    </div>
                  )}
                  {p.availableQuantity <= 0 && <span className="out-badge">Sold out</span>}
                  <button
                    className="quick-add"
                    disabled={adding === p.id || p.availableQuantity < 1}
                    aria-label={`Add ${p.name} to bag`}
                    onClick={(e) => {
                      e.preventDefault();
                      add(p);
                    }}
                  >
                    +
                  </button>
                </Link>
                <div className="product-meta">
                  <div>
                    <span className="product-category">{p.categoryName || 'ESSENTIALS'}</span>
                    <h3>{p.name}</h3>
                  </div>
                  <strong>
                    {p.listPrice > p.price && <del>{money(p.listPrice)} </del>}
                    {money(p.price)}
                  </strong>
                </div>
                <p className="product-description">
                  {p.description || 'A considered essential, made for everyday use.'}
                </p>
                <Link className="product-details-link" to={`/products/${p.id}`} aria-label={`View details for ${p.name}`}>
                  View details ↗
                </Link>
              </article>
            ))}
          </div>
        ) : (
          !notice && <Empty title="No matching products">Try a different search or change the filters.</Empty>
        )}

        {pages > 1 && (
          <nav className="d-flex gap-3 align-items-center mt-4">
            <button disabled={!page} onClick={() => setPage(page - 1)}>
              Previous
            </button>
            Page {page + 1} of {pages}
            <button disabled={page + 1 >= pages} onClick={() => setPage(page + 1)}>
              Next
            </button>
          </nav>
        )}
      </section>
    </>
  );
}

export default CatalogPage;
