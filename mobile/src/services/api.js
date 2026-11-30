// Client for the Prosperr backend. The app never talks to Hubble's APIs directly and never holds Hubble secrets.
const API_BASE_URL = (process.env.EXPO_PUBLIC_API_BASE_URL || 'http://localhost:8080').replace(/\/$/, '');
const TIMEOUT_MS = 15000;

async function request(path, { method = 'GET', body } = {}) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), TIMEOUT_MS);
  try {
    const response = await fetch(`${API_BASE_URL}${path}`, {
      method,
      headers: {
        Accept: 'application/json',
        ...(body ? { 'Content-Type': 'application/json' } : {}),
        // Lets requests through an ngrok free tunnel without its browser warning page.
        'ngrok-skip-browser-warning': 'true',
      },
      body: body ? JSON.stringify(body) : undefined,
      signal: controller.signal,
    });
    const text = await response.text();
    const data = text ? safeParse(text) : null;
    if (!response.ok) {
      const message = data?.message || data?.error || `Request failed (${response.status})`;
      throw new Error(message);
    }
    return data;
  } catch (error) {
    if (error.name === 'AbortError') {
      throw new Error(`Backend did not respond at ${API_BASE_URL}`);
    }
    if (error instanceof TypeError) {
      throw new Error(`Cannot reach backend at ${API_BASE_URL}`);
    }
    throw error;
  } finally {
    clearTimeout(timer);
  }
}

function safeParse(text) {
  try {
    return JSON.parse(text);
  } catch {
    return { message: text };
  }
}

export const apiBaseUrl = API_BASE_URL;

export function getEmployees() {
  return request('/api/employees');
}

/** Returns { url, expiresInSeconds }. Always request a new one right before loading the store. */
export function createSdkSession(employeeId, route = '/', params = undefined) {
  return request('/api/sdk/session', { method: 'POST', body: { employeeId, route, params } });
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
