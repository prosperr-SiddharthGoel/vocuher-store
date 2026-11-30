// Decides which URLs stay inside the Hubble WebView and which go to the OS (UPI apps, phone, mail, ...).
// Hubble docs: keep *.myhubble.money and *.razorpay.com in the WebView, hand everything else to the OS.
// Matching only the SDK base URL breaks Razorpay payments.

const IN_WEBVIEW_HOSTS = ['myhubble.money', 'razorpay.com'];
const ALWAYS_ALLOWED_SCHEMES = ['about:', 'data:', 'blob:', 'javascript:'];

export function hostOf(url) {
  const match = /^[a-z][a-z0-9+.-]*:\/\/([^/?#:@]+@)?([^/?#:]+)/i.exec(url || '');
  return match ? match[2].toLowerCase() : null;
}

export function isHubbleOrPaymentHost(url) {
  const host = hostOf(url);
  if (!host || !/^https?:/i.test(url)) {
    return false;
  }
  return IN_WEBVIEW_HOSTS.some((allowed) => host === allowed || host.endsWith(`.${allowed}`));
}

/**
 * @returns {'webview' | 'external'}
 *  webview  - let the WebView load it
 *  external - cancel and open with Linking (UPI intents, other websites)
 */
export function decideNavigation(url, isTopFrame = true) {
  const lower = (url || '').toLowerCase();
  if (!lower || ALWAYS_ALLOWED_SCHEMES.some((scheme) => lower.startsWith(scheme))) {
    return 'webview';
  }
  const isHttp = lower.startsWith('http://') || lower.startsWith('https://');
  // Sub-frames (bank 3-D Secure pages, captcha, payment widgets) must load inside the page.
  if (isHttp && !isTopFrame) {
    return 'webview';
  }
  if (isHttp && isHubbleOrPaymentHost(url)) {
    return 'webview';
  }
  return 'external';
}

/**
 * Android "intent://" URLs cannot be opened by Linking directly. Convert
 * intent://pay?pa=x#Intent;scheme=upi;package=com.phonepe.app;end  ->  upi://pay?pa=x
 * Falls back to S.browser_fallback_url when no scheme is present.
 */
export function toOpenableUrl(url) {
  if (!url || !url.toLowerCase().startsWith('intent://')) {
    return url;
  }
  const hashIndex = url.indexOf('#Intent;');
  const target = hashIndex >= 0 ? url.slice('intent://'.length, hashIndex) : url.slice('intent://'.length);
  const extras = hashIndex >= 0 ? url.slice(hashIndex + '#Intent;'.length).split(';') : [];
  const scheme = extras.find((part) => part.startsWith('scheme='))?.slice('scheme='.length);
  if (scheme) {
    return `${scheme}://${target}`;
  }
  const fallback = extras.find((part) => part.startsWith('S.browser_fallback_url='));
  return fallback ? decodeURIComponent(fallback.slice('S.browser_fallback_url='.length)) : url;
}

/** Parses a bridge message. Returns null for anything unrecognised. */
export function parseBridgeMessage(raw) {
  let data = raw;
  if (typeof raw === 'string') {
    try {
      data = JSON.parse(raw);
    } catch {
      return null;
    }
  }
  if (!data || typeof data !== 'object') {
    return null;
  }
  if (data.type === 'close') {
    return { kind: 'action', action: 'close' }; // legacy format
  }
  if (data.type === 'action' && typeof data.action === 'string') {
    return { kind: 'action', action: data.action };
  }
  if (data.type === 'analytics' && typeof data.event === 'string') {
    let properties = data.properties ?? null;
    if (typeof properties === 'string') {
      try {
        properties = JSON.parse(properties);
      } catch {
        properties = { raw: properties };
      }
    }
    return { kind: 'analytics', event: data.event, properties };
  }
  return null;
}
