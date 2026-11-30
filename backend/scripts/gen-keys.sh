#!/usr/bin/env bash
# Generates the RSA key pair for Hubble JWT SSO into backend/keys/ (gitignored).
# Upload keys/public_key.pem to the Hubble integration portal; never share the private keys.
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p keys
if [ -f keys/private_key_pkcs8.pem ]; then
  echo "keys/private_key_pkcs8.pem already exists; delete it first to rotate keys." >&2
  exit 1
fi
openssl genrsa -out keys/private_key.pem 2048
openssl pkcs8 -topk8 -nocrypt -in keys/private_key.pem -out keys/private_key_pkcs8.pem
openssl rsa -in keys/private_key.pem -pubout -out keys/public_key.pem
chmod 600 keys/private_key.pem keys/private_key_pkcs8.pem
echo "Done. Upload this public key to the Hubble integration portal:"
cat keys/public_key.pem
