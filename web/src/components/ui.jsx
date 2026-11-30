import { useNavigate } from 'react-router-dom';

export function formatInr(amount) {
  if (amount === null || amount === undefined || Number.isNaN(Number(amount))) {
    return '—';
  }
  return `₹${Number(amount).toLocaleString('en-IN', { maximumFractionDigits: 2 })}`;
}

export function Card({ title, children, className = '' }) {
  return (
    <section className={`card ${className}`}>
      {title ? <h2 className="card-title">{title}</h2> : null}
      {children}
    </section>
  );
}

/** Promo banner that opens the Hubble voucher store. */
export function VoucherBanner({ title, subtitle, cta = 'Explore vouchers', onClick, compact = false }) {
  return (
    <button type="button" className={`voucher-banner ${compact ? 'compact' : ''}`} onClick={onClick}>
      <span className="eyebrow">VOUCHER STORE</span>
      <span className="banner-title">{title}</span>
      {subtitle ? <span className="banner-subtitle">{subtitle}</span> : null}
      <span className="banner-cta">{cta} →</span>
    </button>
  );
}

export function PageHeader({ title, back = true }) {
  const navigate = useNavigate();
  return (
    <header className="page-header">
      {back ? (
        <button type="button" className="back-button" onClick={() => navigate(-1)} aria-label="Back">
          ‹
        </button>
      ) : null}
      <h1>{title}</h1>
    </header>
  );
}
