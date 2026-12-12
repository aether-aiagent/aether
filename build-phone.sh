#!/usr/bin/env bash
# Build locally in Termux or on a Linux machine with an Android SDK.
set -euo pipefail
cd "$(dirname "$0")"
umask 077
export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/android-sdk}}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
for tool in java keytool; do
  command -v "$tool" >/dev/null || { echo "Missing $tool (install JDK 21)" >&2; exit 1; }
done
if [ ! -f "$ANDROID_HOME/platforms/android-37/android.jar" ]; then
  echo "Android SDK platform 37 not found at $ANDROID_HOME. Install the full platform first." >&2
  exit 1
fi
if [ ! -f gradle/wrapper/gradle-wrapper.jar ]; then
  echo "Gradle wrapper jar missing; extract the complete source archive." >&2
  exit 1
fi
# Retain a single local signing key across builds. Never publish this file.
mkdir -p signing-keys
if [ ! -f signing-keys/debug.keystore ]; then
  keytool -genkeypair -keystore signing-keys/debug.keystore -storetype JKS -storepass android \
    -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US"
fi
chmod 600 signing-keys/debug.keystore
args=(:app:assembleRelease -PfastApk -Pandroid.injected.testOnly=false --build-cache --stacktrace)
if [ -n "${TERMUX_VERSION:-}" ] || [[ "${PREFIX:-}" == */com.termux/* ]]; then
  aapt=$(command -v aapt2) || { echo "Install the Termux-native aapt2 package first." >&2; exit 1; }
  "$aapt" version
  # Google's Linux NDK binaries are not Android/Termux executables.
  # Native local inference is omitted for this phone-only build.
  args+=("-Pandroid.aapt2FromMavenOverride=$aapt" -PphoneNoNative
    --max-workers=1 -Dorg.gradle.native=false -Dorg.gradle.vfs.watch=false
    "-Dorg.gradle.jvmargs=-Xmx${AETHER_HEAP:-3g} -XX:MaxMetaspaceSize=768m -Dfile.encoding=UTF-8"
    -Pkotlin.compiler.execution.strategy=in-process --no-configuration-cache)
else
  args+=(--parallel)
fi
bash gradlew "${args[@]}" 2>&1 | tee build-phone.log
apk=app/build/outputs/apk/release/app-release.apk
test -s "$apk"
mkdir -p dist
cp "$apk" dist/Aether-v3.1.apk
# Termux-native apksigner can be used, or a runnable SDK build-tools version.
signer=$(command -v apksigner || true)
if [ -z "$signer" ]; then
  signer=$(find "$ANDROID_HOME/build-tools" -type f -name apksigner 2>/dev/null | sort -V | tail -1 || true)
fi
if [ -n "$signer" ]; then
  "$signer" verify --min-sdk-version 23 --verbose --print-certs dist/Aether-v3.1.apk
else
  echo "WARNING: apksigner unavailable; signature has not been independently checked." >&2
fi
if command -v sha256sum >/dev/null; then
  (cd dist && sha256sum Aether-v3.1.apk > SHA256SUMS.txt)
fi
echo "APK: $PWD/dist/Aether-v3.1.apk"
