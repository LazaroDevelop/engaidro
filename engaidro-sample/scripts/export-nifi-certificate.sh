#!/usr/bin/env sh
# Saves the TLS certificate of a running NiFi as a PEM file, so the sample can trust it.
#
# NiFi generates a self-signed certificate on first start. This script reads it once (without validating it)
# and writes it to engaidro-sample/config/nifi.pem, which the "local" profile uses as the trust store of the
# "nifi" SSL bundle. Compare the printed fingerprint with the one shown by your browser if you want to be sure you
# trust the right server. Requires openssl.
#
#   ./engaidro-sample/scripts/export-nifi-certificate.sh [host] [port] [out-file]
#   ./engaidro-sample/scripts/export-nifi-certificate.sh nifi.example.com 9443 src/main/resources/nifi.pem
set -eu

host="${1:-localhost}"
port="${2:-8443}"
out="${3:-$(dirname "$0")/../config/nifi.pem}"

mkdir -p "$(dirname "$out")"
openssl s_client -connect "$host:$port" -servername "$host" </dev/null 2>/dev/null | openssl x509 -outform PEM > "$out"

echo "Saved $(openssl x509 -in "$out" -noout -subject) to $out"
openssl x509 -in "$out" -noout -fingerprint -sha256
