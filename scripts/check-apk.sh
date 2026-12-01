#!/usr/bin/env bash
# Verifies an APK's signature and manifest policy using SDK build-tools.
# Usage: scripts/check-apk.sh path/to.apk [expected-cert-sha256]
set -euo pipefail
apk="$1"
expected="${2:-}"
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
[ -n "$sdk" ] || { echo "ANDROID_HOME is not set" >&2; exit 2; }
bt="$(ls -d "$sdk"/build-tools/* | sort -V | tail -1)"

echo "== apksigner ($bt)"
certs="$("$bt/apksigner" verify --verbose --print-certs "$apk" 2>/dev/null)"
echo "$certs" | grep -E 'Verified using v[1-3] |certificate (DN|SHA-256)'
# Output differs between build-tools versions ("Signer #1 certificate ..." / "V2 Signer: certificate ...").
mapfile -t digests < <(echo "$certs" | sed -n 's/^.*[Ss]igner.*certificate SHA-256 digest: //p' | sort -u)
[ "${#digests[@]}" -eq 1 ] || { echo "Expected exactly one signing certificate, got ${#digests[@]}" >&2; exit 1; }
actual="${digests[0]}"
if [ -n "$expected" ] && [ "$actual" != "$expected" ]; then
  echo "Signing certificate mismatch: got $actual, expected $expected" >&2
  exit 1
fi

echo "== aapt2 badging"
badging="$("$bt/aapt2" dump badging "$apk")"
echo "$badging" | grep -E "^(package|sdkVersion|targetSdkVersion|application-label):"
if echo "$badging" | grep -q '^uses-permission'; then
  echo "APK requests permissions; policy forbids any:" >&2
  echo "$badging" | grep '^uses-permission' >&2
  exit 1
fi
echo "OK: no uses-permission entries"
