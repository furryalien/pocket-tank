#!/bin/sh
# Fetch the SDL2 source the Android 4.1 app (apktank/legacy) builds against into apktank/third_party/SDL2.
# 2.26.x is the last SDL2 for API 16 (2.28 needs Android 4.4). The Java glue in
# legacy/android/app/src/main/java/org/libsdl/app comes from the same release: keep them in step.
set -e
VER="${1:-2.26.5}"
TP="$(cd "$(dirname "$0")/../.." && pwd)/third_party"
mkdir -p "$TP"
curl -sSL -o "$TP/SDL2-$VER.tar.gz" "https://github.com/libsdl-org/SDL/releases/download/release-$VER/SDL2-$VER.tar.gz"
rm -rf "$TP/SDL2" "$TP/SDL2-$VER"
tar xzf "$TP/SDL2-$VER.tar.gz" -C "$TP"
mv "$TP/SDL2-$VER" "$TP/SDL2"
rm "$TP/SDL2-$VER.tar.gz"
echo "SDL2 $VER in $TP/SDL2"
