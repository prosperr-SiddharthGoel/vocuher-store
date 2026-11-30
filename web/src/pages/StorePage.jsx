import { useCallback, useEffect, useRef, useState } from 'react';
import { useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import { createSdkSession, sendAnalyticsEvent } from '../api.js';
import { useEmployee } from '../EmployeeContext.jsx';
import { isHubbleOrigin, parseBridgeMessage, readStoreTarget } from '../sdk/bridge.js';

const READY_FALLBACK_MS = 4000;

/**
 * Hosts Hubble's SDK in an iframe (Hubble's documented web integration).
 * A fresh session URL (60s single-use JWT) is fetched on every open and every retry.
 */
export default function StorePage() {
  const navigate = useNavigate();
  const location = useLocation();
  const [searchParams] = useSearchParams();
  const { employee, loading: employeeLoading } = useEmployee();
  const { route, params } = readStoreTarget(searchParams);
  const paramsKey = JSON.stringify(params ?? null);

  const iframeRef = useRef(null);
  const readyTimer = useRef(null);
  const [sessionUrl, setSessionUrl] = useState(null);
  const [attempt, setAttempt] = useState(0);
  const [phase, setPhase] = useState('session'); // session | loading | ready | error
  const [errorMessage, setErrorMessage] = useState('');

  const close = useCallback(() => {
    // location.key is "default" when the store was opened directly (no in-app page to go back to).
    if (location.key !== 'default') {
      navigate(-1);
    } else {
      navigate('/', { replace: true });
    }
  }, [location.key, navigate]);

  const retry = useCallback(() => {
    setErrorMessage('');
    setAttempt((value) => value + 1);
  }, []);

  // Fetch a brand-new SDK URL whenever the page opens, the target changes or the user retries.
  useEffect(() => {
    if (employeeLoading) {
      return undefined;
    }
    if (!employee) {
      setPhase('error');
      setErrorMessage('No employee selected.');
      return undefined;
    }
    let cancelled = false;
    setPhase('session');
    setSessionUrl(null);
    createSdkSession(employee.id, route, params)
      .then((session) => {
        if (!cancelled) {
          setSessionUrl(session.url);
          setPhase('loading');
        }
      })
      .catch((error) => {
        if (!cancelled) {
          setErrorMessage(error.message);
          setPhase('error');
        }
      });
    return () => {
      cancelled = true;
    };
    // params is rebuilt every render; paramsKey keeps the effect stable.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [employee, employeeLoading, route, paramsKey, attempt]);

  // Listen for the SDK's postMessage events.
  useEffect(() => {
    const onMessage = (event) => {
      const fromOurIframe = iframeRef.current && event.source === iframeRef.current.contentWindow;
      if (!fromOurIframe || !isHubbleOrigin(event.origin)) {
        return;
      }
      const message = parseBridgeMessage(event.data);
      if (!message) {
        return;
      }
      if (message.kind === 'analytics') {
        sendAnalyticsEvent(employee?.id, message.event, message.properties).catch(() => {});
        return;
      }
      if (message.action === 'app_ready') {
        clearTimeout(readyTimer.current);
        setPhase('ready');
      } else if (message.action === 'close') {
        close();
      } else if (message.action === 'error') {
        setErrorMessage('The voucher store reported an error. Retry to start a new session.');
        setPhase('error');
      }
    };
    window.addEventListener('message', onMessage);
    return () => window.removeEventListener('message', onMessage);
  }, [close, employee]);

  useEffect(() => () => clearTimeout(readyTimer.current), []);

  const onIframeLoad = () => {
    // app_ready normally arrives first; this only unblocks the UI if it never does.
    clearTimeout(readyTimer.current);
    readyTimer.current = setTimeout(() => {
      setPhase((current) => (current === 'loading' ? 'ready' : current));
    }, READY_FALLBACK_MS);
  };

  return (
    <main className="store-page">
      <div className="store-bar">
        <button type="button" className="back-button" onClick={close} aria-label="Close voucher store">
          ‹
        </button>
        <span>Voucher Store</span>
        {employee ? <span className="muted small store-user">{employee.name}</span> : null}
      </div>

      <div className="store-body">
        {sessionUrl && phase !== 'error' ? (
          <iframe
            // A new key per attempt forces a fresh iframe and session.
            key={`hubble-${attempt}`}
            ref={iframeRef}
            title="Hubble voucher store"
            src={sessionUrl}
            className="store-iframe"
            allow="payment *; clipboard-read; clipboard-write; web-share"
            onLoad={onIframeLoad}
          />
        ) : null}

        {phase === 'session' || phase === 'loading' ? (
          <div className="store-overlay">
            <div className="spinner" />
            <span className="muted">Opening voucher store…</span>
          </div>
        ) : null}

        {phase === 'error' ? (
          <div className="store-overlay">
            <h2>Voucher store unavailable</h2>
            <p className="muted center">{errorMessage}</p>
            <div className="button-row">
              <button type="button" className="primary-button" onClick={retry}>
                Retry
              </button>
              <button type="button" className="secondary-button" onClick={close}>
                Close
              </button>
            </div>
          </div>
        ) : null}
      </div>
    </main>
  );
}
