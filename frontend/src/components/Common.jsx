import { Link } from 'react-router-dom';

export function Notice({ message, kind = 'danger', onClose })
 { return message ? <div className={`alert alert-${kind} alert-dismissible fade show`}
  role="alert">{message}{onClose && <button type="button" className="btn-close" aria-label="Close" onClick={onClose}
   />}</div> : null; 
   }

export function money(amount)
 { return new Intl.NumberFormat('en-IN', 
	{ style: 'currency', currency: 'INR', maximumFractionDigits: 2 }).
	format(Number(amount || 0)); 
}

export function Empty({ title, children }) { return <div className="empty-state"><div className="empty-icon">✳</div><h3>{title}</h3><p>{children}</p></div>; }

export function Field({label, value, onChange, type='text', required=false, placeholder='', step, min, minLength, maxLength}) {
  return <label className="d-block mb-3">
    <span className="form-label d-block">{label}</span>
    <input className="form-control" type={type} value={value ?? ''} placeholder={placeholder}
      required={required} step={step} min={min} minLength={minLength} maxLength={maxLength} onChange={e=>onChange(e.target.value)} />
  </label>;
}

export function AuthFrame({eyebrow,title,subtitle,children}){return <section className="auth-wrap"><div className="auth-card"><Link to="/" className="back-link">← Back to shopping</Link><span className="eyebrow muted d-block mt-5">{eyebrow}</span><h1>{title}</h1><p className="auth-subtitle">{subtitle}</p>{children}</div><div className="auth-aside"><div className="auth-aside-blob">✳</div><span>GOOD THINGS, IN GOOD COMPANY</span><h2>Everyday living,<br/><em>a little lighter.</em></h2><p>Find useful, well-made essentials from the StockFlow community.</p></div></section>}

export function Modal({title,children,onClose}){return <div className="modal-backdrop-custom" onMouseDown={onClose}><div className="modal-card" role="dialog" aria-modal="true" aria-label={title} onMouseDown={e=>e.stopPropagation()}><div className="modal-head"><h2>{title}</h2><button className="btn-close" aria-label="Close" onClick={onClose}/></div>{children}</div></div>}

export function Stat({label,value,note}){return <div className="stat-card"><span>{label}</span><strong>{value}</strong><small>{note}</small></div>}
