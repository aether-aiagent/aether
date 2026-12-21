#!/usr/bin/env bash
# Debug build for testing. Never install over the distributed app.
set -euo pipefail
cd -- "$(dirname -- "$0")/.."
: "${ANDROID_HOME:?Set ANDROID_HOME to the official Android SDK directory}"
[ -s "$ANDROID_HOME/ndk/27.2.12479018/source.properties" ] || { echo 'Missing Android NDK 27.2.12479018' >&2; exit 2; }
command -v glslc >/dev/null || { echo 'Missing host glslc (Vulkan shader compiler)' >&2; exit 2; }
command -v python3 >/dev/null || { echo 'Missing python3 (APK verification)' >&2; exit 2; }
command -v javac >/dev/null || { echo 'Missing javac (JDK 21 required)' >&2; exit 2; }
for test_path in signing-keys/debug.keystore; do
  [ ! -e "$test_path" ] && [ ! -L "$test_path" ] || { echo 'Run this debug check in a clean source copy without production signing keys.' >&2; exit 2; }
done
speech="$(bash scripts/fetch-offline-speech.sh)"
bash gradlew :app:assembleDebug -Pdistribution=github -PrequireAetherNative -PaetherArm64Only=true "-PaetherOfflineSpeechAar=$speech" \
  -Pkotlin.compiler.execution.strategy=in-process --no-configuration-cache \
  --no-daemon --max-workers="${AETHER_NATIVE_WORKERS:-2}" --build-cache --stacktrace
apk=app/build/outputs/apk/debug/app-debug.apk
test -s "$apk"
python3 scripts/native-apk-verify/verify.py "$apk" --require-speech
printf 'Verified native packaging (not runtime): %s\n' "$apk"
