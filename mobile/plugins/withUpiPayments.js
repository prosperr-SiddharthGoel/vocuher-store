/**
 * Expo config plugin: native settings Hubble's SDK needs for UPI intent payments.
 *  - Android 11+: declare a <queries> intent for the "upi" scheme so UPI apps are visible.
 *  - iOS: LSApplicationQueriesSchemes for the UPI apps the SDK can hand off to.
 * Applied on `npx expo prebuild` / `npx expo run:android|ios`.
 */
const { withAndroidManifest, withInfoPlist } = require('expo/config-plugins');

const IOS_UPI_SCHEMES = ['upi', 'phonepe', 'tez', 'gpay', 'paytmmp', 'paytm', 'cred', 'bhim'];

function withUpiAndroid(config) {
  return withAndroidManifest(config, (mod) => {
    const manifest = mod.modResults.manifest;
    const queries = manifest.queries ?? [];
    const alreadyDeclared = queries.some((query) =>
      (query.intent ?? []).some((intent) =>
        (intent.data ?? []).some((data) => data.$?.['android:scheme'] === 'upi'),
      ),
    );
    if (!alreadyDeclared) {
      queries.push({
        intent: [
          {
            action: [{ $: { 'android:name': 'android.intent.action.VIEW' } }],
            data: [{ $: { 'android:scheme': 'upi' } }],
          },
        ],
      });
    }
    manifest.queries = queries;
    return mod;
  });
}

function withUpiIos(config) {
  return withInfoPlist(config, (mod) => {
    const existing = mod.modResults.LSApplicationQueriesSchemes ?? [];
    mod.modResults.LSApplicationQueriesSchemes = Array.from(new Set([...existing, ...IOS_UPI_SCHEMES]));
    return mod;
  });
}

module.exports = function withUpiPayments(config) {
  return withUpiIos(withUpiAndroid(config));
};
