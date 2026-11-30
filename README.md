# Prosperr Voucher Store (Hubble SDK demo)

A voucher store inside the Prosperr Benefits app, built on Hubble's hosted SDK. Hubble runs the store UI, payments and voucher delivery inside a WebView. This repo provides:

- **Backend:** Spring Boot, Java 17+. It signs the JWT SSO tokens, builds the SDK URL, receives Hubble's webhooks, stores orders and SDK analytics, and serves voucher history.
- **Mobile:** React Native with Expo (dev build). It hosts the SDK in a WebView, opens UPI apps, forwards SDK events, and shows the three PRD entry points: the home banner, the category banner and the category Vouchers tab.

```text
App ──POST /api/sdk/session──▶ Backend ──signs RS256 JWT (60s)──▶ returns SDK URL
App ──loads URL in WebView──▶ sdk.dev.myhubble.money (Hubble verifies JWT with our public key)
Hubble ──POST /api/webhooks/hubble/* (X-Verify HMAC)──▶ Backend ──▶ H2 (orders, events)
```

## Secrets: never commit these

| What | Where |
|---|---|
| `HUBBLE_CLIENT_ID`, `HUBBLE_APP_SECRET`, `HUBBLE_WEBHOOK_SECRET`, `HUBBLE_PARTNER_SECRET` | `backend/.env` (gitignored; template in `backend/.env.example`) |
| JWT private key | `backend/keys/` (gitignored). Only `public_key.pem` is uploaded to the Hubble portal |
| ngrok auth token | ngrok's own config (`ngrok config add-authtoken`), never in this repo |

## One-time setup

1. **Keys.** `backend/scripts/gen-keys.sh` creates `backend/keys/`. Upload `keys/public_key.pem` in the integration portal with SSO type JWT.
2. **Backend env.** Fill in `backend/.env` from `backend/.env.example`.
3. **Webhooks.** In the portal, set the following, where `<public-url>` is your ngrok URL:
   - Brand Updates: `<public-url>/api/webhooks/hubble/brand-updated`
   - Partner Discount Updates: `<public-url>/api/webhooks/hubble/partner-discount`
   - Transaction Status Updates: `<public-url>/api/webhooks/hubble/transaction-status`
   - Signature Secret: copy it into `HUBBLE_WEBHOOK_SECRET`.
4. **Mobile env.** In `mobile/.env`, set `EXPO_PUBLIC_API_BASE_URL` to the ngrok URL. It works from any emulator or phone. See `mobile/.env.example` for local alternatives.

## Run the web demo (no Android Studio or Xcode needed)

`web/` is a React (Vite) version of the app. It embeds the SDK in an iframe, using Hubble's web integration and its `postMessage` events. Vite proxies `/api` to the backend, so no CORS setup is needed.

```bash
cd backend && mvn spring-boot:run                          # terminal 1
ngrok http --url=<your-ngrok-domain> 8080                  # terminal 2 (webhooks only)
cd web && npm install && npm run dev                       # terminal 3 → http://localhost:5173
```

## Run the native app (three terminals)

```bash
# 1. Backend (reads backend/.env)
cd backend && mvn spring-boot:run

# 2. Public HTTPS tunnel (needed for webhooks and for the app when using the ngrok URL)
ngrok http --url=<your-ngrok-domain> 8080

# 3. App: needs a native dev build (Expo Go can't carry the UPI config). Requires Android Studio or Xcode.
cd mobile && npm install && npx expo run:android   # or: npx expo run:ios
```

After the first native build, `npx expo start --dev-client` is enough for JS changes. The native build is needed again only after changing `app.json` or native packages.

## Backend API

| Method & path | Purpose |
|---|---|
| `GET /api/employees` | Demo employees (seeded on first start; edit `DemoEmployeeSeeder`, delete `backend/data/` to reseed) |
| `POST /api/sdk/session` `{employeeId, route?, params?}` | Fresh SDK URL. Routes: `/`, `/search` (`category`), `/buy/{brandId}` (`amount`, `denominations`, `coupon`, …), `/transactions`, `/transaction/{id}`, `/help` |
| `POST /api/sdk/logout` `{employeeId}` | Ends the Hubble session (needs `HUBBLE_PARTNER_SECRET`, otherwise skipped) |
| `POST /api/webhooks/hubble/transaction-status` | Order COMPLETED / FAILED / REVERSED. HMAC-verified and idempotent on `transactionReferenceId` |
| `POST /api/webhooks/hubble/brand-updated`, `/partner-discount` | Catalog events, stored as received |
| `GET /api/webhooks/hubble/catalog-events` | Last 50 catalog events |
| `GET /api/orders?employeeId=` · `GET /api/orders/{ref}` | Voucher history (card numbers masked, PINs never returned) |
| `POST /api/events` · `GET /api/events/summary` · `GET /api/events/recent` | SDK analytics. The summary shows the payment success rate and alert flag |

Order state rules: a repeated delivery is a no-op, REVERSED is final, and COMPLETED is never downgraded to FAILED.

## Testing

```bash
cd backend && mvn test                                                    # unit + API tests
backend/scripts/send-test-webhook.sh http://localhost:8080 COMPLETED T-1  # signed sample webhook
```

Staging scenarios from Hubble:
- Flipkart: COMPLETED
- Myntra: FAILED
- EatSure at ₹813: payment fails
- EatSure or Nykaa: zero-discount path

Staging has no fraud checks, so emulators work.

## Category mapping

`mobile/src/config/categoryMap.js` maps FBP categories to Hubble category keys (`/search?category=`) and optional brand IDs (`/buy/{brandId}`). Confirm the category keys and brand IDs for your client in the Hubble portal and update the file. Fuel (WIP) and Telephone (out of scope) have no voucher entry.

## Going to production

1. Get production credentials and generate a new key pair.
2. Register production webhook URLs on a real HTTPS host.
3. Set `HUBBLE_ENV=production`, `HUBBLE_SDK_BASE_URL=https://sdk.myhubble.money` and `HUBBLE_API_BASE_URL=https://api.myhubble.money`.
4. Whitelist up to 10 internal testers.
5. Do one small real purchase.

Coins, per-user brand caps and card payments are out of scope for v1.
