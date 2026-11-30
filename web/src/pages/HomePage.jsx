import { Link, useNavigate } from 'react-router-dom';
import { Card, formatInr, VoucherBanner } from '../components/ui.jsx';
import { FBP_CATEGORIES } from '../config/categoryMap.js';
import { useEmployee } from '../EmployeeContext.jsx';
import { storePath } from '../sdk/bridge.js';

export default function HomePage() {
  const navigate = useNavigate();
  const { employees, employee, switchEmployee, loading, error, reload } = useEmployee();

  if (loading && !employee) {
    return <div className="centered muted">Loading…</div>;
  }

  if (error && !employee) {
    return (
      <div className="centered">
        <h2>Cannot reach the backend</h2>
        <p className="error-text">{error}</p>
        <button type="button" className="primary-button" onClick={reload}>
          Retry
        </button>
      </div>
    );
  }

  const totalLimit = FBP_CATEGORIES.reduce((sum, category) => sum + category.monthlyLimit, 0);
  const totalClaimed = FBP_CATEGORIES.reduce((sum, category) => sum + category.claimed, 0);
  const firstName = employee?.name?.split(' ')[0] ?? 'there';

  return (
    <main className="page">
      {/* Welcome header */}
      <header className="welcome">
        <p className="brand">Prosperr Benefits</p>
        <h1>Hi {firstName} 👋</h1>
        <p className="muted">{employee?.company}</p>
      </header>

      {/* Demo only: choose which employee is "logged in" */}
      <div className="picker">
        <span className="label">Demo employee</span>
        <div className="chips">
          {employees.map((item) => (
            <button
              key={item.id}
              type="button"
              className={`chip ${item.id === employee?.id ? 'selected' : ''}`}
              onClick={() => switchEmployee(item)}
            >
              {item.name}
            </button>
          ))}
        </div>
      </div>

      {/* Entry point 1: promo slot below the welcome header, above the monthly FBP summary */}
      <VoucherBanner
        title="Shop brand vouchers at a discount"
        subtitle="Amazon, Flipkart, Myntra, Zomato, MakeMyTrip and more. Pay by UPI, get the voucher instantly."
        onClick={() => navigate(storePath('/'))}
      />

      <Card title="Monthly FBP summary">
        <div className="summary-row">
          <div>
            <div className="summary-value">{formatInr(totalClaimed)}</div>
            <div className="muted small">claimed this month</div>
          </div>
          <div className="align-right">
            <div className="summary-value">{formatInr(totalLimit - totalClaimed)}</div>
            <div className="muted small">left to claim</div>
          </div>
        </div>
        <div className="progress">
          <div className="progress-fill" style={{ width: `${Math.round((totalClaimed / totalLimit) * 100)}%` }} />
        </div>
      </Card>

      <Card title="FBP categories">
        {FBP_CATEGORIES.map((category) => (
          <Link key={category.key} to={`/category/${category.key}`} className="list-row">
            <div>
              <div className="row-title">{category.title}</div>
              <div className="muted small">
                {formatInr(category.claimed)} of {formatInr(category.monthlyLimit)}
                {category.hubbleCategory ? ' · Vouchers available' : ''}
              </div>
            </div>
            <span className="chevron">›</span>
          </Link>
        ))}
      </Card>

      <Link to="/vouchers" className="card list-row standalone">
        <span className="row-title">My vouchers</span>
        <span className="chevron">›</span>
      </Link>
    </main>
  );
}
