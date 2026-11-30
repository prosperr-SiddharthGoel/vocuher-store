#!/usr/bin/env bash
# Sends a signed sample transaction-status webhook, exactly as Hubble would.
# Usage: scripts/send-test-webhook.sh [base-url] [status] [transactionReferenceId]
#   e.g. scripts/send-test-webhook.sh http://localhost:8080 COMPLETED TEST-1
set -euo pipefail
cd "$(dirname "$0")/.."
BASE_URL="${1:-http://localhost:8080}"
STATUS="${2:-COMPLETED}"
REF="${3:-TEST-$(date +%s)}"
SECRET="${HUBBLE_WEBHOOK_SECRET:-$(grep -E '^HUBBLE_WEBHOOK_SECRET=' .env | cut -d= -f2-)}"
if [ -z "$SECRET" ]; then echo "HUBBLE_WEBHOOK_SECRET is not set in backend/.env" >&2; exit 1; fi

if [ "$STATUS" = "COMPLETED" ]; then
  VOUCHERS='[{"id":"v-1","brandId":"demo-brand","brandName":"Flipkart","cardType":"CARD_NO_AND_PIN","cardNumber":"1111222233334444","cardPin":"123456","validTill":"2027-12-31","amount":500,"shareImageUrl":null,"brandRetailModes":null}]'
else
  VOUCHERS='[]'
fi
BODY=$(printf '{"transactionReferenceId":"%s","partnerCoinTransactionId":null,"partnerCoinReversalTransactionId":null,"partnerCoinsDebited":0,"amount":500,"discountAmount":6.25,"timestamp":"%s","userId":"emp-001","vouchers":%s,"brandName":"Flipkart","orderStatus":"%s"}' \
  "$REF" "$(date -u +%Y-%m-%dT%H:%M:%SZ)" "$VOUCHERS" "$STATUS")
SIGNATURE=$(printf '%s' "$BODY" | openssl dgst -sha256 -hmac "$SECRET" -binary | base64)

curl -sS -w '\nHTTP %{http_code}\n' -X POST "$BASE_URL/api/webhooks/hubble/transaction-status" \
  -H 'Content-Type: application/json' -H "X-Verify: $SIGNATURE" --data-raw "$BODY"
