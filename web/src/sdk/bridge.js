// Hubble SDK web bridge: inside an iframe the SDK calls window.parent.postMessage with
//   {type:"action", action:"app_ready"|"close"|"error"}
//   {type:"analytics", event:"payment_success", properties:{...}}
// plus the legacy {type:"close"}.

const HUBBLE_HOST_SUFFIX = 'myhubble.money';

/** Only accept messages from Hubble's own origin. */
export function isHubbleOrigin(origin) {
  try {
    const { protocol, hostname } = new URL(origin);
    return protocol === 'https:' && (hostname === HUBBLE_HOST_SUFFIX || hostname.endsWith(`.${HUBBLE_HOST_SUFFIX}`));
  } catch {
    return false;
  }
}

/** Parses a bridge message (object or JSON string). Returns null for anything unrecognised. */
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
    return { kind: 'action', action: 'close' };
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

/** Store page query string <-> SDK route + params. */
export function storePath(route = '/', params = undefined) {
  const query = new URLSearchParams({ route });
  Object.entries(params ?? {}).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') {
      query.set(key, String(value));
    }
  });
  return `/store?${query.toString()}`;
}

export function readStoreTarget(searchParams) {
  const route = searchParams.get('route') || '/';
  const params = {};
  searchParams.forEach((value, key) => {
    if (key !== 'route') {
      params[key] = value;
    }
  });
  return { route, params: Object.keys(params).length ? params : undefined };
}
