import assert from 'node:assert/strict';
import { test } from 'node:test';
import { isHubbleOrigin, parseBridgeMessage, readStoreTarget, storePath } from './bridge.js';

test('accepts only Hubble https origins', () => {
  assert.equal(isHubbleOrigin('https://sdk.dev.myhubble.money'), true);
  assert.equal(isHubbleOrigin('https://sdk.myhubble.money'), true);
  assert.equal(isHubbleOrigin('http://sdk.myhubble.money'), false);
  assert.equal(isHubbleOrigin('https://myhubble.money.evil.com'), false);
  assert.equal(isHubbleOrigin('https://evilmyhubble.money'), false);
  assert.equal(isHubbleOrigin('null'), false);
});

test('parses action, legacy close and analytics messages', () => {
  assert.deepEqual(parseBridgeMessage({ type: 'action', action: 'app_ready' }), { kind: 'action', action: 'app_ready' });
  assert.deepEqual(parseBridgeMessage('{"type":"action","action":"close"}'), { kind: 'action', action: 'close' });
  assert.deepEqual(parseBridgeMessage({ type: 'close' }), { kind: 'action', action: 'close' });
  assert.deepEqual(parseBridgeMessage({ type: 'analytics', event: 'payment_success', properties: { amount: 5 } }), {
    kind: 'analytics',
    event: 'payment_success',
    properties: { amount: 5 },
  });
  assert.deepEqual(parseBridgeMessage({ type: 'analytics', event: 'x', properties: '{"a":1}' }).properties, { a: 1 });
  assert.equal(parseBridgeMessage('not json'), null);
  assert.equal(parseBridgeMessage({ type: 'webpackOk' }), null);
});

test('store path round-trips route and params', () => {
  const path = storePath('/search', { category: 'FOOD' });
  assert.equal(path, '/store?route=%2Fsearch&category=FOOD');
  const target = readStoreTarget(new URLSearchParams(path.split('?')[1]));
  assert.deepEqual(target, { route: '/search', params: { category: 'FOOD' } });
  assert.deepEqual(readStoreTarget(new URLSearchParams('')), { route: '/', params: undefined });
});
