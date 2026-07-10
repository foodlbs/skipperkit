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
KEY="${2:-config-signing-key.pem}"
openssl dgst -sha256 -sign "$KEY" "$CONFIG" | openssl base64 -A > "$CONFIG.sig"
echo "Wrote $CONFIG.sig"
