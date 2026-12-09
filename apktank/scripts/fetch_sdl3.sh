#!/bin/sh
# Fetch the SDL3 source the app builds against into apktank/third_party/SDL3.
# The Java glue in android/app/src/main/java/org/libsdl/app comes from the same release: keep them in step.
set -e
VER="${1:-3.4.22}"
TP="$(cd "$(dirname "$0")/.." && pwd)/third_party"
mkdir -p "$TP"
curl -sSL -o "$TP/SDL3-$VER.tar.gz" "https://github.com/libsdl-org/SDL/releases/download/release-$VER/SDL3-$VER.tar.gz"
rm -rf "$TP/SDL3" "$TP/SDL3-$VER"
tar xzf "$TP/SDL3-$VER.tar.gz" -C "$TP"
mv "$TP/SDL3-$VER" "$TP/SDL3"
rm "$TP/SDL3-$VER.tar.gz"
echo "SDL3 $VER in $TP/SDL3"
