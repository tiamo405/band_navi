#!/bin/bash
# Builds the app for the Xiaomi Smart Band 10, app/out/band.rpk, inside Docker. Signed with the key of
# the phone app: Mi Fitness passes messages only between two apps with the same package and key.
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
app=$(dirname "$root")/app
[ -f "$app/debug.keystore" ] || { echo "run app/build.sh first: it makes the key" >&2; exit 1; }
mkdir -p "$app/out"
docker build -q -t band-navi-rpk "$root" > /dev/null
docker run --rm --network none -v "$root/src:/src:ro" -v "$app/debug.keystore:/key:ro" -v "$app/out:/out" \
    -e OWNER="$(id -u):$(id -g)" band-navi-rpk bash -euo pipefail -c '
    cp -r /src src
    mkdir -p sign/release
    openssl pkcs12 -in /key -passin pass:android -nodes -nocerts 2>/dev/null | openssl pkcs8 -topk8 -nocrypt -out sign/release/private.pem
    openssl pkcs12 -in /key -passin pass:android -nokeys -clcerts 2>/dev/null | openssl x509 -out sign/release/certificate.pem
    npx aiot release > log 2>&1 || { cat log; exit 1; }
    rpk=$(ls dist/*.rpk)
    # Without a key of its own the packer quietly takes one it brings along.
    openssl x509 -in sign/release/certificate.pem -outform DER -out cert.der
    node -e "const f=require(\"fs\"); if (!f.readFileSync(process.argv[1]).includes(f.readFileSync(\"cert.der\"))) { console.error(\"signed with another key\"); process.exit(1) }" "$rpk"
    cp "$rpk" /out/band.rpk
    chown "$OWNER" /out/band.rpk'
echo "built app/out/band.rpk, $(stat -c %s "$app/out/band.rpk") bytes"
