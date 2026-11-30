import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { getOrders } from '../api.js';
import { Card, formatInr, PageHeader } from '../components/ui.jsx';
import { useEmployee } from '../EmployeeContext.jsx';
import { storePath } from '../sdk/bridge.js';

const STATUS = {
  COMPLETED: { label: 'Delivered', className: 'badge success' },
  FAILED: { label: 'Failed', className: 'badge danger' },
  REVERSED: { label: 'Refunded', className: 'badge warning' },
};

/** Orders recorded by our backend from Hubble's transaction-status webhooks. */
export default function HistoryPage() {
  const navigate = useNavigate();
  const { employee } = useEmployee();
  const [orders, setOrders] = useState([]);
  const [state, setState] = useState({ loading: true, error: null });

  const load = useCallback(async () => {
    if (!employee) {
      return;
    }
    setState((current) => ({ ...current, loading: true }));
    try {
      setOrders(await getOrders(employee.id));
      setState({ loading: false, error: null });
    } catch (error) {
      setState({ loading: false, error: error.message });
    }
  }, [employee]);

  useEffect(() => {
    load();
    // Refresh when the tab regains focus (e.g. after paying in another app).
    window.addEventListener('focus', load);
    return () => window.removeEventListener('focus', load);
  }, [load]);

  return (
    <main className="page">
      <PageHeader title="My vouchers" />

      <button
        type="button"
        className="primary-button wide"
        onClick={() => navigate(storePath('/transactions', { exitOnBack: 'true' }))}
      >
        View codes &amp; PINs in the voucher store
      </button>
      <button type="button" className="secondary-button wide" onClick={load} disabled={state.loading}>
        {state.loading ? 'Refreshing…' : 'Refresh'}
      </button>

      {state.error ? <p className="error-text">{state.error}</p> : null}
      {!state.loading && !state.error && orders.length === 0 ? (
        <p className="muted center">No vouchers yet. Purchases appear here once Hubble confirms them.</p>
      ) : null}

      {orders.map((order) => {
        const status = STATUS[order.status] ?? { label: order.status, className: 'badge' };
        return (
          <Card key={order.transactionReferenceId}>
            <div className="order-head">
              <span className="row-title">{order.brandName ?? 'Voucher'}</span>
              <span className={status.className}>{status.label}</span>
            </div>
            <div className="order-line">
              <span className="muted">Amount</span>
              <span>{formatInr(order.amount)}</span>
            </div>
            {order.discountAmount ? (
              <div className="order-line">
                <span className="muted">You saved</span>
                <span className="saved">{formatInr(order.discountAmount)}</span>
              </div>
            ) : null}
            {order.vouchers.map((voucher) => (
              <div key={voucher.id ?? voucher.cardNumberMasked} className="voucher-chip">
                <strong>{voucher.cardNumberMasked ?? 'Voucher'}</strong> · {formatInr(voucher.amount)}
                {voucher.validTill ? <div className="muted small">Valid till {voucher.validTill}</div> : null}
              </div>
            ))}
            <div className="muted tiny">
              Ref {order.transactionReferenceId} · {new Date(order.createdAt).toLocaleString('en-IN')}
            </div>
          </Card>
        );
      })}
    </main>
  );
}
