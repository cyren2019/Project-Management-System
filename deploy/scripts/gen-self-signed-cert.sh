#!/bin/sh
# Generates a self-signed certificate for initial/internal testing only.
# Replace with a real certificate (or internal CA) before production rollout.
set -eu

DIR="$(cd "$(dirname "$0")/../certs" && pwd)"
mkdir -p "$DIR"

openssl req -x509 -nodes -newkey rsa:2048 -days 365 \
  -keyout "$DIR/privkey.pem" \
  -out "$DIR/fullchain.pem" \
  -subj "/C=CN/O=DT/CN=pms.internal"

echo "Self-signed certificate written to $DIR"
