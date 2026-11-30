// Client for the Prosperr backend (proxied at /api by Vite). Hubble secrets stay on the backend.
const TIMEOUT_MS = 15000;

async function request(path, { method = 'GET', body } = {}) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), TIMEOUT_MS);
  try {
    const response = await fetch(path, {
      method,
      headers: {
        Accept: 'application/json',
        ...(body ? { 'Content-Type': 'application/json' } : {}),
        // When the backend sits behind an ngrok free tunnel (Vercel rewrites /api to it),
        // this skips ngrok's browser warning page. Harmless for any other backend.
        'ngrok-skip-browser-warning': 'true',
      },
      body: body ? JSON.stringify(body) : undefined,
      signal: controller.signal,
    });
    const text = await response.text();
    let data = null;
    if (text) {
      try {
        data = JSON.parse(text);
      } catch {
        data = { message: text };
      }
    }
    if (!response.ok) {
      if (response.status === 502 || response.status === 504) {
        throw new Error('Backend is not running on http://localhost:8080. Start it with: cd backend && mvn spring-boot:run');
      }
      throw new Error(data?.message || data?.error || `Request failed (${response.status})`);
    }
    return data;
  } catch (error) {
    if (error.name === 'AbortError') {
      throw new Error('Backend did not respond in time.');
    }
    throw error;
  } finally {
    clearTimeout(timer);
  }
}

export function getEmployees() {
  return request('/api/employees');
}

/** Returns { url, expiresInSeconds }. The URL holds a 60s single-use token: fetch it right before loading. */
export function createSdkSession(employeeId, route = '/', params = undefined) {
  return request('/api/sdk/session', { method: 'POST', body: { employeeId, route, params, platform: 'web' } });
}

export function logoutSdkSession(employeeId) {
  return request('/api/sdk/logout', { method: 'POST', body: { employeeId } });
}

export function getOrders(employeeId) {
  return request(`/api/orders?employeeId=${encodeURIComponent(employeeId)}`);
}

export function sendAnalyticsEvent(employeeId, event, properties) {
  return request('/api/events', { method: 'POST', body: { employeeId, event, properties } });
}
