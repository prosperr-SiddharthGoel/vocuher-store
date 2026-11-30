# Prosperr Voucher Store (Hubble SDK integration)

A voucher store inside the Prosperr Benefits app, built on **Hubble's hosted SDK**. Employees of enrolled companies buy brand vouchers (Amazon, Flipkart, Myntra, Zomato, MakeMyTrip, …) at a discount.

Hubble runs the store UI, payments and voucher delivery. We embed their store and do three things around it:

1. **Log the employee in**: sign a short-lived token so they land in the store already logged in.
2. **Host the store**: show Hubble's page in an iframe (web) or WebView (app) and react to its events.
3. **Record orders**: receive Hubble's webhooks and keep our own voucher history.

This repo is a working demo of all three, with a Spring Boot backend, a React web app and a React Native app.

---

## Contents

- [How it works](#how-it-works)
- [Repository layout](#repository-layout)
- [Quick start (local)](#quick-start-local)
- [Hubble portal setup](#hubble-portal-setup)
- [Configuration reference](#configuration-reference)
- [Deploying (Render + Vercel)](#deploying-render--vercel)
- [Integrating into another app](#integrating-into-another-app)
- [Backend API reference](#backend-api-reference)
- [Testing](#testing)
- [Troubleshooting](#troubleshooting)
- [Security notes](#security-notes)
- [Going to production](#going-to-production)

---

## How it works

```text
 ┌────────────┐  1. POST /api/sdk/session      ┌──────────────┐
 │  Web / App │ ─────────────────────────────▶ │   Backend    │  signs RS256 JWT (60 s) with our
 │  (Prosperr)│ ◀───────────────────────────── │ (Spring Boot)│  private key, builds the SDK URL
 └─────┬──────┘     { url }                    └──────▲───────┘
       │ 2. load url in iframe / WebView              │ 5. POST /api/webhooks/hubble/transaction-status
       ▼                                              │    (signed with X-Verify HMAC)
 ┌──────────────────────────────┐                     │
 │  Hubble SDK (sdk.myhubble…)  │ ────────────────────┘
 │  3. verifies JWT with our    │
 │     public key, shows store  │ 4. employee pays (Razorpay / UPI); Hubble issues the voucher
 └──────────────────────────────┘
```

1. **Session.** When the employee opens the store, the app asks our backend for a session. The backend signs a JWT that identifies the employee, valid for 60 seconds and used once. It returns the full SDK URL: `clientId`, `appSecret` and `token`.
2. **Store.** The app loads that URL. Hubble checks the token against the **public key** we registered in their portal, so the employee is logged in with no login screen.
3. **Events.** While the store is open, Hubble posts messages to the host page:
   - `app_ready`: hide the loader.
   - `close`: go back.
   - `error`: show a retry.
   - analytics such as `payment_success`.
4. **Payment.** The employee pays inside Hubble's page. **Our code never touches money or card details.**
5. **Webhook.** Hubble calls our backend with the order result: `COMPLETED`, `FAILED` or `REVERSED`. We verify the signature and store the order. That's what the **My vouchers** screen shows.

---

## Repository layout

| Path | What it is |
|---|---|
| `backend/` | Spring Boot 4 (Java 17+). Signs JWTs, builds SDK URLs, handles webhooks, stores orders and events (H2). |
| `backend/src/main/java/com/prosperr/voucherstore/sso/` | `JwtSigner` (token), `SdkUrlBuilder` (URL and route allowlist), `SdkSessionController` |
| `backend/src/main/java/com/prosperr/voucherstore/webhook/` | `WebhookSignatureVerifier` (HMAC), `HubbleWebhookController`, payload parser |
| `backend/src/main/java/com/prosperr/voucherstore/order/` | Order entity, idempotent state rules, `/api/orders` |
| `backend/scripts/` | `gen-keys.sh` (RSA key pair), `send-test-webhook.sh` (signed sample webhook) |
| `backend/Dockerfile`, `render.yaml` | Container build and Render deployment |
| `web/` | React + Vite demo. Embeds the SDK in an **iframe**. Deployable to Vercel (`web/vercel.json`). |
| `web/src/pages/StorePage.jsx` | The iframe host: session fetch, `postMessage` handling, retry |
| `mobile/` | React Native (Expo) app. Embeds the SDK in a **WebView**, opens UPI apps. Needs a native build. |
| `mobile/src/screens/VoucherStoreScreen.js` | The WebView host: navigation rules, UPI handoff, bridge events |
| `*/src/config/categoryMap.js` | Maps FBP categories to Hubble categories and brands (the PRD's entry points) |

The web and mobile apps show the same three entry points from the PRD:
- A **banner on Home**, below the welcome header and above the monthly FBP summary.
- A **banner on the FBP category screen**, below the claim reminder.
- A **Vouchers tab** next to Logbook on the same screen.

---

## Quick start (local)

**Prerequisites:**
- Java 17+ and Maven 3.6.3+
- Node.js 22+
- Hubble **staging** credentials from the [integration portal](https://integrations.myhubble.money/)

```bash
git clone https://github.com/prosperr-SiddharthGoel/vocuher-store.git
cd vocuher-store

# 1. Create the RSA key pair (written to backend/keys/, which is gitignored)
backend/scripts/gen-keys.sh
#    → upload backend/keys/public_key.pem in the Hubble portal (see "Hubble portal setup")

# 2. Add your credentials
cp backend/.env.example backend/.env
#    → fill HUBBLE_CLIENT_ID, HUBBLE_APP_SECRET, HUBBLE_WEBHOOK_SECRET, and save

# 3. Start the backend (terminal 1)
cd backend && mvn spring-boot:run          # http://localhost:8080

# 4. Start the web app (terminal 2)
cd web && npm install && npm run dev       # http://localhost:5173
```

Open http://localhost:5173, pick a demo employee and click the voucher banner. The staging store opens with the employee already logged in.

**Receiving webhooks locally.** Hubble can't reach `localhost`. Expose port 8080 with a tunnel such as ngrok, and register that URL as the webhook URL in the portal:
```bash
ngrok http 8080            # or: ngrok http --url=<your-static-domain> 8080
```

**The React Native app (optional)** needs Android Studio or Xcode:
```bash
cd mobile && npm install
cp .env.example .env       # set EXPO_PUBLIC_API_BASE_URL to a URL the device can reach
npx expo run:android       # or: npx expo run:ios
```
`npx expo start --go` runs it in Expo Go without a native build. Everything works except handing off to UPI apps.

---

## Hubble portal setup

Do this once per environment (staging and production are separate) in the [integration portal](https://integrations.myhubble.money/).

| Portal section | What to enter |
|---|---|
| **SSO** | Type **JWT**, then paste the contents of `backend/keys/public_key.pem`, including the `BEGIN` and `END` lines. |
| **Webhooks → Transaction Status Updates** | `https://<backend>/api/webhooks/hubble/transaction-status` |
| **Webhooks → Brand Updates** | `https://<backend>/api/webhooks/hubble/brand-updated` |
| **Webhooks → Partner Discount Updates** | `https://<backend>/api/webhooks/hubble/partner-discount` |
| **Webhooks → Signature Secret** | Copy it into `HUBBLE_WEBHOOK_SECRET` |
| **Theme** (optional) | Logo, colours and fonts. No code change is needed. |

`<backend>` is your public HTTPS backend URL: an ngrok URL locally, or your Render URL when deployed.

---

## Configuration reference

The backend reads environment variables. Locally it also reads `backend/.env`. Real environment variables take precedence.

| Variable | Required | Description |
|---|---|---|
| `HUBBLE_CLIENT_ID` | ✅ | Hubble client ID. Also the JWT `iss` claim. |
| `HUBBLE_APP_SECRET` | ✅ | Passed in the SDK URL so the SDK can load its config. |
| `HUBBLE_WEBHOOK_SECRET` | ✅ | Webhook signature secret. Webhooks are rejected while it's unset. |
| `HUBBLE_JWT_PRIVATE_KEY_PATH` | one of these two | Path to the PKCS#8 private key file. Default `keys/private_key_pkcs8.pem`. |
| `HUBBLE_JWT_PRIVATE_KEY` | one of these two | The key **contents**, used on hosts like Render. Takes precedence over the path. Literal `\n` is accepted. |
| `HUBBLE_ENV` | | `staging` (default) or `production` |
| `HUBBLE_SDK_BASE_URL` | | `https://sdk.dev.myhubble.money` (staging, the default) or `https://sdk.myhubble.money` |
| `HUBBLE_API_BASE_URL` | | `https://api.dev.myhubble.money` (staging, the default) or `https://api.myhubble.money` |
| `HUBBLE_PARTNER_SECRET` | | Optional. Lets `/api/sdk/logout` end a user's Hubble session. |
| `PORT` | | HTTP port. Default 8080. Set automatically by Render. |

When the backend starts, it logs which settings are missing, never their values.

**Web app:** the Vite dev server proxies `/api` to `http://localhost:8080`. Set `BACKEND_URL` in `web/.env` to point it elsewhere. In production, `web/vercel.json` rewrites `/api/*` to the deployed backend.

**Mobile app:** `EXPO_PUBLIC_API_BASE_URL` in `mobile/.env`.

---

## Deploying (Render + Vercel)

### Backend on Render
1. In Render, choose **New → Web Service** and pick this repo.
   - **Runtime:** Docker
   - **Root Directory:** `backend`
   - **Dockerfile Path:** `./Dockerfile`
   - **Health Check Path:** `/api/employees`

   Alternatively, **New → Blueprint** uses `render.yaml`.
2. Add the environment variables: `HUBBLE_CLIENT_ID`, `HUBBLE_APP_SECRET`, `HUBBLE_WEBHOOK_SECRET` and `HUBBLE_JWT_PRIVATE_KEY`. For the key, copy it as a single line so it can't get truncated:
   ```bash
   awk 'NF {printf "%s\\n", $0}' backend/keys/private_key_pkcs8.pem | pbcopy
   ```
3. Deploy. `https://<service>.onrender.com/api/employees` should list the demo employees.
4. Point the three webhook URLs in the Hubble portal at `https://<service>.onrender.com/...`.

> **Free tier:** the service sleeps after about 15 minutes idle, and the first request then takes 30–60 s. The H2 database lives on temporary disk, so order history resets on every deploy or restart. Use a paid instance and a real database (for example Postgres) for anything lasting.

### Web app on Vercel
1. Set the `/api` destination in `web/vercel.json` to your backend URL and push.
2. In Vercel, choose **Add New → Project**, pick this repo and set **Root Directory** to `web`. No environment variables are needed.
3. Deploy. `vercel.json` also routes page URLs like `/store` and `/category/food` to the app.

---

## Integrating into another app

To add this store to a different frontend, or to the real Prosperr app, you need the same three pieces. This repo has a working reference for each.

### 1. A session endpoint (backend)
Sign a fresh JWT **every time** the store opens. Never cache or reuse it.

| Claim | Value |
|---|---|
| `alg` (header) | `RS256` |
| `iss` | Your Hubble `clientId` |
| `sub` | A stable internal user ID. It comes back as `userId` in webhooks. |
| `iat` / `exp` | Now / now + **60 s** |
| `phoneNumber` | 10 digits, no country code (required) |
| `name`, `email` | Optional |

Then build the URL:
```text
https://sdk.dev.myhubble.money/{route}?clientId=…&appSecret=…&token=<url-encoded JWT>[&wrap-plt=rn]
```
`wrap-plt` is only for native wrappers (`rn`, `an`, `ios`, `flutter`); leave it out for web.

**Supported routes (deep links):**

| Route | Params | Use |
|---|---|---|
| `/` | | Store home |
| `/search` | `category` | Category listing (FBP category entry points) |
| `/buy/{brandId}` | `amount`, `denominations`, `coupon`, `skipToPayment`, `showBackButton`, `exitOnBack` | A brand's purchase page |
| `/transactions`, `/transaction/{id}` | `showBackButton`, `exitOnBack` | The user's vouchers, with codes and PINs |
| `/help` | | Support |

Reference: [`JwtSigner.java`](backend/src/main/java/com/prosperr/voucherstore/sso/JwtSigner.java), [`SdkUrlBuilder.java`](backend/src/main/java/com/prosperr/voucherstore/sso/SdkUrlBuilder.java).

### 2. A host for the store (frontend)
**Web (iframe):** listen for `postMessage` and accept only Hubble's origin.
```js
window.addEventListener('message', (event) => {
  if (!new URL(event.origin).hostname.endsWith('.myhubble.money')) return;
  const msg = typeof event.data === 'string' ? JSON.parse(event.data) : event.data;
  if (msg.type === 'action' && msg.action === 'app_ready') hideLoader();
  if ((msg.type === 'action' && msg.action === 'close') || msg.type === 'close') goBack();
  if (msg.type === 'action' && msg.action === 'error') showRetry();      // retry = new session
  if (msg.type === 'analytics') track(msg.event, msg.properties);         // e.g. payment_success
});
```
Reference: [`web/src/pages/StorePage.jsx`](web/src/pages/StorePage.jsx).

**React Native (WebView):** use `react-native-webview` and handle `onMessage` the same way.
- **Which URLs stay inside:** keep `*.myhubble.money` and `*.razorpay.com` in the WebView. Send everything else, including `upi://`, `tez://` and `phonepe://`, to `Linking.openURL`.
- **Android 11+:** needs a `<queries>` entry for the `upi` scheme.
- **iOS:** needs `LSApplicationQueriesSchemes`.

Both native settings are added by [`mobile/plugins/withUpiPayments.js`](mobile/plugins/withUpiPayments.js). Reference: [`VoucherStoreScreen.js`](mobile/src/screens/VoucherStoreScreen.js) and [`navigationPolicy.js`](mobile/src/sdk/navigationPolicy.js).

### 3. A webhook endpoint (backend)
- **Verify the signature:** `X-Verify` must equal `Base64(HMAC-SHA256(rawBody, signatureSecret))`. Compute it over the **raw bytes** you received, never over re-serialized JSON. Reject a mismatch with 401.
- **Be idempotent:** Hubble retries. Key orders on `transactionReferenceId` and treat a repeated delivery as a no-op.
- **Handle the statuses:**
  - `COMPLETED`: `vouchers` is populated.
  - `FAILED`: no vouchers.
  - `REVERSED`: refunded, and final.

  A late `FAILED` never overrides `COMPLETED`.
- **Respond:** return **200** quickly.

Reference: [`WebhookSignatureVerifier.java`](backend/src/main/java/com/prosperr/voucherstore/webhook/WebhookSignatureVerifier.java), [`VoucherOrderService.java`](backend/src/main/java/com/prosperr/voucherstore/order/VoucherOrderService.java).

---

## Backend API reference

| Method & path | Description |
|---|---|
| `GET /api/employees` | Demo employees. Seeded on first start from `DemoEmployeeSeeder`. |
| `POST /api/sdk/session` | Body `{ employeeId, route?, params?, platform? }`, where `platform` is `"web"` or `"rn"` (the default). Returns `{ url, expiresInSeconds }`. |
| `POST /api/sdk/logout` | Body `{ employeeId }`. Ends the Hubble session. Skipped unless `HUBBLE_PARTNER_SECRET` is set. |
| `POST /api/webhooks/hubble/transaction-status` | Order updates. Signature-verified and idempotent. |
| `POST /api/webhooks/hubble/brand-updated` | Brand events (`NEW_BRAND_CREATED`, `BRAND_DISABLED`, …), stored as received. |
| `POST /api/webhooks/hubble/partner-discount` | `PARTNER_DISCOUNT_UPDATED` events, stored as received. |
| `GET /api/webhooks/hubble/catalog-events` | The last 50 brand and discount events. |
| `GET /api/orders?employeeId=` | Voucher history. Card numbers are masked and PINs are never returned. |
| `GET /api/orders/{transactionReferenceId}` | A single order. |
| `POST /api/events` | Body `{ employeeId, event, properties }`. SDK analytics forwarded by the frontend. |
| `GET /api/events/summary` | Event counts, the payment success rate (`payment_success / payment_initiated`) and an alert flag (below 80% after 5+ attempts). |
| `GET /api/events/recent` | The last 50 analytics events. |

Errors come back as `{ "error": "<CODE>", "message": "…" }`. A `503 NOT_CONFIGURED` means a credential or the key is missing.

---

## Testing

```bash
cd backend && mvn test        # JWT signing, URL builder, HMAC, webhook idempotency, API tests
cd web && npm test            # postMessage bridge parsing and origin checks

# Send a correctly signed sample webhook (reads the secret from backend/.env)
backend/scripts/send-test-webhook.sh http://localhost:8080 COMPLETED TEST-1
backend/scripts/send-test-webhook.sh http://localhost:8080 REVERSED  TEST-1
```

**Staging scenarios** (from Hubble's docs):

| Brand | Result |
|---|---|
| Flipkart | Order completes and a `COMPLETED` webhook arrives |
| Myntra | Payment succeeds, the voucher fails, and a `FAILED` webhook arrives |
| EatSure at ₹813 | Payment fails immediately |
| EatSure or Nykaa | Zero-discount path |

Staging has no fraud checks, so emulators and desktop browsers work. Ask Hubble how to complete a payment in staging, for example which test UPI ID to use.

---

## Troubleshooting

| Symptom | Cause and fix |
|---|---|
| `HUBBLE_CLIENT_ID is not set` | `backend/.env` isn't saved or is empty. Save it and **restart** the backend; it only reads `.env` at startup. |
| `JWT private key is not a PKCS#8 PEM` | The key value is incomplete, which is common when pasting multi-line values into a host's dashboard. Paste the one-line `\n` version (see [Deploying](#deploying-render--vercel)). |
| `JWT private key is in PKCS#1 format` | Convert it: `openssl pkcs8 -topk8 -nocrypt -in private_key.pem -out private_key_pkcs8.pem` |
| The store shows an SSO or login error | The portal's public key doesn't match your private key. Check with `openssl pkey -in backend/keys/private_key_pkcs8.pem -pubout \| diff - backend/keys/public_key.pem`. No output means they match. |
| Purchases don't appear in **My vouchers** | Webhooks aren't arriving. Check the portal URLs and that the backend is publicly reachable. Look in the backend logs: `invalid or missing X-Verify signature` means the signature secret doesn't match. |
| A category opens an empty search | The `hubbleCategory` key in `categoryMap.js` doesn't match your Hubble client's categories. Confirm the keys in the portal. |
| The web app says "Cannot reach the backend" | Locally, the backend isn't running on 8080. On Vercel, check the `/api` destination in `web/vercel.json`. |
| The first request on Render is very slow | The free instance is waking from sleep. Open the site a minute before a demo. |
| Orders vanish after a Render deploy | The free tier's disk is temporary. Use a persistent database. |

---

## Security notes

- **Never commit secrets.** `.env`, `backend/keys/` and `backend/data/` are gitignored. Only the `.env.example` templates are committed.
- **Keep the private key on the backend.** It never goes into the web or mobile app. Only the public key goes to Hubble. If the private key ever leaks, generate a new pair and re-upload the public key.
- **The apps never call Hubble's APIs directly** and hold no secrets. The backend builds the SDK URL.
- **Webhooks are trusted only after signature verification.** Voucher PINs are never returned by our API.
- **This demo has no login.** Anyone who can reach it can pick a demo employee. In the real app, `/api/sdk/session` must use the authenticated user's identity and not accept an `employeeId` from the client.

---

## Going to production

1. Request **production** credentials from Hubble and generate a **new** key pair for production.
2. Host the backend on a permanent HTTPS URL with a persistent database, and register the production webhook URLs. Staging registrations don't carry over.
3. Set `HUBBLE_ENV=production`, `HUBBLE_SDK_BASE_URL=https://sdk.myhubble.money` and `HUBBLE_API_BASE_URL=https://api.myhubble.money`.
4. Replace the demo employees with real authentication.
5. In the portal, whitelist up to 10 internal testers under Fraud Analysis. Production fraud checks block emulators, rooted devices and VPNs.
6. Make one real small purchase. Confirm the voucher is delivered, the webhook arrives and the analytics events show up.

**Out of scope for v1:** coins, per-user brand caps (Amazon, Flipkart, Myntra), card payments, and the Fuel and Telephone categories.

**Sources:**
- [Hubble SDK docs](https://docs.myhubble.money/sdk)
- [SDK demo](https://sdk.myhubble.money/studio)
- [Integration portal](https://integrations.myhubble.money/)
