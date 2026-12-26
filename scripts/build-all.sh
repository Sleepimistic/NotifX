#!/usr/bin/env bash
# Build NotifX for every supported Minecraft target.
# Output jars are collected in build/release/.
set -euo pipefail

cd "$(dirname "$0")/.."
OUT="build/release"
mkdir -p "$OUT"

for target in 26.2 26.3 26.4; do
    echo "=== Building NotifX for Minecraft ${target} ==="
    ./gradlew clean build -Ptarget="${target}" --no-daemon --console=plain
    cp build/libs/notifx-*-mc"${target}".jar "$OUT/"
done

echo "=== Done. Release jars: ==="
ls -1 "$OUT"
