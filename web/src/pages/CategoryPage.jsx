import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { Card, formatInr, PageHeader, VoucherBanner } from '../components/ui.jsx';
import { findCategory, storeTargetFor } from '../config/categoryMap.js';
import { storePath } from '../sdk/bridge.js';

// Mock logbook entries so the page resembles the real FBP category screen.
const MOCK_LOGBOOK = [
  { id: '1', title: 'Bill uploaded', date: '22 Nov', amount: 650 },
  { id: '2', title: 'Bill uploaded', date: '14 Nov', amount: 480 },
  { id: '3', title: 'Bill uploaded', date: '03 Nov', amount: 320 },
];

export default function CategoryPage() {
  const navigate = useNavigate();
  const { categoryKey } = useParams();
  const category = findCategory(categoryKey);
  const [tab, setTab] = useState('logbook');

  if (!category) {
    return (
      <main className="page">
        <PageHeader title="Category" />
        <p className="muted">Unknown category.</p>
      </main>
    );
  }

  const hasVouchers = Boolean(category.hubbleCategory);
  const remaining = category.monthlyLimit - category.claimed;
  const openStore = (brand) => {
    const { route, params } = storeTargetFor(category, brand);
    navigate(storePath(route, params));
  };

  return (
    <main className="page">
      <PageHeader title={category.title} />

      <Card>
        <div className="label">Monthly limit</div>
        <div className="limit-value">{formatInr(category.monthlyLimit)}</div>
        <div className="muted small">
          {formatInr(category.claimed)} claimed · {formatInr(remaining)} left
        </div>
      </Card>

      {/* Claim reminder */}
      <div className="reminder">
        <strong>Claim reminder</strong>
        <p>Upload bills worth {formatInr(remaining)} before month end to save tax on this category.</p>
      </div>

      {/* Entry point 2: voucher banner below the claim reminder */}
      {hasVouchers ? (
        <VoucherBanner compact title={category.voucherPitch} cta="Buy vouchers" onClick={() => openStore()} />
      ) : null}

      {/* Entry point 3: a Vouchers tab next to Logbook */}
      <div className="tabs" role="tablist">
        <button type="button" role="tab" className={tab === 'logbook' ? 'active' : ''} onClick={() => setTab('logbook')}>
          Logbook
        </button>
        {hasVouchers ? (
          <button type="button" role="tab" className={tab === 'vouchers' ? 'active' : ''} onClick={() => setTab('vouchers')}>
            Vouchers
          </button>
        ) : null}
      </div>

      {tab === 'logbook' || !hasVouchers ? (
        <Card>
          {MOCK_LOGBOOK.map((entry) => (
            <div key={entry.id} className="log-row">
              <div>
                <div className="row-title">{entry.title}</div>
                <div className="muted small">{entry.date}</div>
              </div>
              <strong>{formatInr(entry.amount)}</strong>
            </div>
          ))}
          {!hasVouchers ? <p className="muted small">Vouchers are not available for this category yet.</p> : null}
        </Card>
      ) : (
        <Card title={`${category.title} vouchers`}>
          {category.brands.map((brand) => (
            <button key={brand.name} type="button" className="list-row as-button" onClick={() => openStore(brand)}>
              <span className="row-title">{brand.name}</span>
              <span className="link">{brand.brandId ? 'Buy' : 'View'} ›</span>
            </button>
          ))}
          <button type="button" className="soft-button" onClick={() => openStore()}>
            See all {category.title.toLowerCase()} vouchers
          </button>
          <Link to="/vouchers" className="link center">
            My vouchers ›
          </Link>
        </Card>
      )}
    </main>
  );
}
