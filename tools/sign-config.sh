#!/bin/sh
# Sign a skipperkit-config payload with the maintainer key.
#
#   tools/sign-config.sh config.json [config-signing-key.pem]
#
# Writes config.json.sig (base64 DER, ECDSA P-256 / SHA-256 over the EXACT
# file bytes — sign the file you publish, byte for byte). The app fetches
# <configUrl>.sig and refuses any config whose signature does not verify
# against config/ConfigSignature.PUBLIC_KEY_B64.
set -eu
CONFIG="$1"
: "${SKIPPERKIT_SIGNING_KEY:=$HOME/.config/skipperkit/signing/config-signing-key.pem}"
KEY="${2:-$SKIPPERKIT_SIGNING_KEY}"
if grep -q "ENCRYPTED" "$KEY" 2>/dev/null; then
  if [ -z "${SKIPPERKIT_SIGNING_PASSPHRASE:-}" ]; then
    echo "error: SKIPPERKIT_SIGNING_PASSPHRASE not set and key is encrypted" >&2
    exit 1
  fi
  PASSIN="-passin env:SKIPPERKIT_SIGNING_PASSPHRASE"
else
  PASSIN=""
fi
openssl dgst -sha256 -sign "$KEY" $PASSIN "$CONFIG" | openssl base64 -A > "$CONFIG.sig"
echo "Wrote $CONFIG.sig"
