#!/usr/bin/env bash
set -euo pipefail
umask 077
: "${1:?Output assets directory required}"
target="$1/aether-models"
mkdir -p -- "$target"
model="$target/qwen3-06b.gguf"
sha=9acfc1e001311f34b4252001b626f2e466d592a42065f66571bff3790d4e1b14
verify() {
  [[ -f "$1" && ! -L "$1" && "$(wc -c < "$1")" = 484220320 ]] &&
  printf '%s  %s\n' "$sha" "$1" | sha256sum --status -c -
}
if ! verify "$model"; then
  tmp="$(mktemp "$target/.model.XXXXXX")"
  trap 'rm -f -- "$tmp"' EXIT
  curl -fLsS --proto '=https' --proto-redir '=https' --retry 2 --max-time 480 --max-filesize 490000000 \
    'https://huggingface.co/bartowski/Qwen_Qwen3-0.6B-GGUF/resolve/60b85c0e3d8fe0f6474f406922a26d12aca4550d/Qwen_Qwen3-0.6B-Q4_K_M.gguf' -o "$tmp"
  verify "$tmp" || { echo 'Bundled Qwen model did not match pinned metadata' >&2; exit 1; }
  mv -f -- "$tmp" "$model"
fi
license="$target/Qwen3-LICENSE"
curl -fLsS --proto '=https' --proto-redir '=https' --retry 2 --max-time 60 --max-filesize 20000 \
  'https://huggingface.co/Qwen/Qwen3-0.6B-GGUF/raw/23749fefcc72300e3a2ad315e1317431b06b590a/LICENSE' -o "$license"
grep -Fq 'Apache License' "$license"
cat > "$target/NOTICE.txt" <<'NOTE'
Qwen 3 0.6B. Original weights by the Qwen project, Apache-2.0.
Q4_K_M GGUF quantization by bartowski; the weights have been converted and quantized.
Pinned distribution: https://huggingface.co/bartowski/Qwen_Qwen3-0.6B-GGUF/tree/60b85c0e3d8fe0f6474f406922a26d12aca4550d
Original model: https://huggingface.co/Qwen/Qwen3-0.6B
The original license is included as Qwen3-LICENSE.
NOTE
