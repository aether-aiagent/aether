#!/usr/bin/env bash
set -euo pipefail
umask 077
version=2.0.4
sha=0a8a733aeec4da28f0a22375606ee1c7d8b9c7125babd707a9a0d4e3a3975087
dir="$HOME/.cache/aether-speech"
mkdir -p "$dir"
file="$dir/sherpa-onnx-$version-static.aar"
verify() { [[ -f "$1" && ! -L "$1" ]] && printf '%s  %s\n' "$sha" "$1" | sha256sum --status -c -; }
if ! verify "$file"; then
  tmp=$(mktemp "$dir/.sherpa.XXXXXX")
  trap 'rm -f -- "$tmp"' EXIT
  curl -fL --proto '=https' --proto-redir '=https' --retry 2 --max-time 240 \
    "https://github.com/k2-fsa/sherpa-onnx/releases/download/v$version/sherpa-onnx-static-link-onnxruntime-$version.aar" -o "$tmp"
  verify "$tmp" || { echo "Sherpa Android AAR checksum mismatch" >&2; exit 1; }
  mv -f -- "$tmp" "$file"
fi
printf '%s\n' "$file"
