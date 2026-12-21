#!/usr/bin/env bash
# Build locally in Termux or on a Linux machine with an Android SDK.
set -euo pipefail
cd "$(dirname "$0")"
umask 077
die() { printf '%s\n' "$*" >&2; exit 1; }
check_only=0
if (( $# == 1 )) && [[ $1 == --check-only ]]; then
  check_only=1
elif (( $# )); then
  die "Usage: bash build-phone.sh [--check-only]"
fi
phone=0
if [ -n "${TERMUX_VERSION:-}" ] || [[ "${PREFIX:-}" == */com.termux/* ]]; then
  phone=1
  private_home=$(cd "$HOME" && pwd -P)
  [[ "$(pwd -P)" == "$private_home/"* ]] || die "Extract the project in Termux HOME, not shared storage."
  if [[ -z ${AETHER_ARM64_PACK:-} ]]; then
    echo "Termux: -PphoneNoNative. No bundled local LLM engine in the standard phone build."
  fi
fi
export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/android-sdk}}"
# Some SDK archives extract into an extra android-sdk directory.
if [ ! -f "$ANDROID_HOME/platforms/android-37.0/android.jar" ] && [ ! -f "$ANDROID_HOME/platforms/android-37/android.jar" ]; then
  if [ -f "$ANDROID_HOME/android-sdk/platforms/android-37.0/android.jar" ] || [ -f "$ANDROID_HOME/android-sdk/platforms/android-37/android.jar" ]; then
    export ANDROID_HOME="$ANDROID_HOME/android-sdk"
  fi
fi
export ANDROID_SDK_ROOT="$ANDROID_HOME"
for tool in java keytool; do
  command -v "$tool" >/dev/null || { echo "Missing $tool (install JDK 21)" >&2; exit 1; }
done
if [ ! -f "$ANDROID_HOME/platforms/android-37.0/android.jar" ] && [ ! -f "$ANDROID_HOME/platforms/android-37/android.jar" ]; then
  echo "Android SDK platform 37 not found at $ANDROID_HOME. Install the full platform first." >&2
  exit 1
fi
if [ ! -f gradle/wrapper/gradle-wrapper.jar ]; then
  echo "Gradle wrapper jar missing; extract the complete source archive." >&2
  exit 1
fi
# Reuse an explicitly selected private debug key in place. Never copy a key out
# of an earlier project or silently pick a random previous build directory.
use_external=0
if [[ ${AETHER_KEYSTORE+x} ]]; then
  use_external=1
  [[ $AETHER_KEYSTORE == /* && -f $AETHER_KEYSTORE && ! -L $AETHER_KEYSTORE ]] ||
    die "AETHER_KEYSTORE must be the absolute path to an existing regular file, not a symlink."
  [[ ${AETHER_NEW_KEY:-0} != 1 ]] || die "Do not request a new key and an existing key together."
  private_home=$(cd "$HOME" && pwd -P)
  key=$(realpath -e -- "$AETHER_KEYSTORE")
  [[ $key == "$private_home/"* ]] || die "Signing key must be inside private HOME."
else
  [[ ! -L signing-keys && ! -L signing-keys/debug.keystore ]] || die "Refusing a linked signing path."
  key="$(pwd -P)/signing-keys/debug.keystore"
fi
if [[ -e $key ]]; then
  [[ ${AETHER_NEW_KEY:-0} != 1 ]] || die "A project key already exists. Never overwrite or replace it."
  [[ -f $key && -r $key && -O $key ]] || die "Invalid key ownership or permissions."
  if (( phone || use_external )); then
    case "$(stat -c '%a' -- "$key")" in
      400|600) ;;
      *) die "Signing key must be private (permissions 600 or 400).";;
    esac
  fi
  echo "Existing debug signing key selected; compare its digest to your installed version."
else
  (( ! use_external )) || die "Selected key disappeared."
  if (( phone )) && [[ ${AETHER_NEW_KEY:-0} != 1 ]]; then
    die "No key selected. Set AETHER_KEYSTORE to the previous key, or AETHER_NEW_KEY=1 for a first install only."
  fi
  echo "New debug key requested: NOT compatible with previous signers."
fi
signer=$(command -v apksigner || true)
if [ -z "$signer" ]; then
  signer=$(find "$ANDROID_HOME/build-tools" -type f -name apksigner 2>/dev/null | sort -V | tail -1 || true)
fi
if (( phone )); then
  [[ -n $signer && -x $signer ]] || die "Install apksigner in Termux."
  command -v aapt2 >/dev/null || die "Install the Termux-native aapt2 package first."
  command -v aidl >/dev/null || die "Install the Termux-native aidl package first."
  compgen -G "$ANDROID_HOME/build-tools/*/" >/dev/null || die "SDK build-tools not found."
fi
command -v sha256sum >/dev/null || die "Install coreutils (sha256sum)."
command -v unzip >/dev/null || command -v jar >/dev/null || die "Install unzip or JDK jar."
if [[ ! -e $key ]] && (( ! check_only )); then
  mkdir -p signing-keys
  keytool -genkeypair -keystore "$key" -storetype JKS -storepass android \
    -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US"
  chmod 600 "$key"
fi
if [[ -f $key ]]; then
  expected_digest=$(keytool -exportcert -alias androiddebugkey -keystore "$key" -storepass android |
      sha256sum | awk '{print $1}') || die "Cannot read Android debug certificate."
  echo "Selected certificate SHA-256: $expected_digest"
fi
if (( check_only )); then
  echo "Static preflight OK. No key creation, SDK modifications, Gradle tasks or installation."
  exit 0
fi
[[ -f $key && -n ${expected_digest:-} ]] || die "Signing key unavailable."
for path in dist build-phone.log local.properties; do
  [[ ! -L $path ]] || die "Refusing a linked output or settings path: $path"
done
# Default: quick, non-debuggable release. Opt into R8 shrinking when APK size
# matters more than build latency. Never run clean or debug/test tasks here.
args=(:app:assembleRelease "-PaetherPhoneKeyStore=$key" -Pandroid.injected.testOnly=false --build-cache --daemon --stacktrace)
if [[ ${AETHER_OFFLINE_SPEECH:-1} == 1 ]]; then
  command -v curl >/dev/null || die "Install curl to fetch the precompiled offline speech library."
  offline_aar=$(bash scripts/fetch-offline-speech.sh) || die "Offline speech runtime download failed."
  args+=("-PaetherOfflineSpeechAar=$offline_aar")
fi

pack_stage=""
if [[ -n ${AETHER_ARM64_PACK:-} ]]; then
  (( phone )) || die "AETHER_ARM64_PACK is for the Termux profile; use the NDK for Linux builds."
  pack_checksum=$(cat scripts/aether-arm64-pack-manifest.sha256)
  [[ $pack_checksum =~ ^[a-f0-9]{64}$ ]] || die "Missing or invalid pinned ARM64 pack checksum."
  command -v python3 >/dev/null || die "Install python in Termux to verify the native pack."
  pack_stage=$(mktemp -d "${TMPDIR:-/tmp}/aether-arm64.XXXXXX")
  trap 'rm -rf -- "$pack_stage"' EXIT
  PYTHONDONTWRITEBYTECODE=1 python3 scripts/stage-arm64-pack.py "$AETHER_ARM64_PACK" "$pack_checksum" "$pack_stage/jniLibs"
  args+=("-PaetherVerifiedArm64Jni=$pack_stage/jniLibs")
fi
if [ "${AETHER_COMPACT:-0}" != 1 ]; then args+=(-PfastApk); fi
# GPU cannot compile JVM bytecode / Android resources. Keep the CPU pipeline
# incremental, and use the phone's available memory to cap parallel work.
if [ "${AETHER_CONFIG_CACHE:-0}" = 1 ]; then
  args+=(--configuration-cache)
else
  args+=(--no-configuration-cache)
fi
if (( phone )); then
  aapt=$(command -v aapt2) || { echo "Install the Termux-native aapt2 package first." >&2; exit 1; }
  "$aapt" version
  command -v aidl >/dev/null || { echo "Install the Termux-native aidl package first." >&2; exit 1; }
  # AGP selects SDK build-tools aidl by absolute path, not PATH.
  # Preserve original host binaries so they can be restored.
  shopt -s nullglob
  build_tools=("$ANDROID_HOME"/build-tools/*)
  if [ "${#build_tools[@]}" -eq 0 ]; then
    echo "Install Android SDK build-tools first (36.0.0 was used for the working phone build)." >&2
    exit 1
  fi
  for bt in "${build_tools[@]}"; do
    [ -d "$bt" ] || continue
    for tool in aidl aapt aapt2 zipalign apksigner dexdump; do
      native=$(command -v "$tool" || true)
      [ -n "$native" ] && [ -x "$native" ] || continue
      dest="$bt/$tool"
      if [ -L "$dest" ] && [ "$(readlink "$dest")" = "$native" ]; then continue; fi
      if [ -e "$dest" ] || [ -L "$dest" ]; then
        if [ -e "$dest.orig" ] || [ -L "$dest.orig" ]; then
          echo "Refusing to overwrite an existing backup: $dest.orig" >&2
          exit 1
        fi
        mv "$dest" "$dest.orig"
      fi
      ln -s "$native" "$dest"
    done
  done
  shopt -u nullglob
  # Google's Linux NDK binaries are not Android/Termux executables.
  # Native local inference is omitted for this phone-only build.
  available_kb=$(awk '/^MemAvailable:/ {print $2; exit}' /proc/meminfo 2>/dev/null || true)
  available_kb=${available_kb:-0}
  workers=1
  if [ "$available_kb" -ge 5242880 ]; then workers=2; fi
  workers=${AETHER_WORKERS:-$workers}
  heap=${AETHER_HEAP:-3g}
  case "$workers" in ''|*[!0-9]*) echo "AETHER_WORKERS must be a positive integer" >&2; exit 2;; esac
  if [ "$workers" -lt 1 ]; then echo "AETHER_WORKERS must be positive" >&2; exit 2; fi
  echo "Release: CPU workers=$workers, JVM heap=$heap, compact=${AETHER_COMPACT:-0}"
  args+=("-Pandroid.aapt2FromMavenOverride=$aapt" -PphoneNoNative
    "--max-workers=$workers" -Dorg.gradle.native=false -Dorg.gradle.vfs.watch=false
    "-Dorg.gradle.jvmargs=-Xmx$heap -XX:MaxMetaspaceSize=768m -Dfile.encoding=UTF-8"
    -Pkotlin.compiler.execution.strategy=in-process)
else
  args+=(--parallel)
fi
# Keep OAuth/local settings AND the file timestamp on unchanged builds.
# Gradle's configuration cache treats this file as an input.
if [ ! -f local.properties ] || ! grep -Fxq "sdk.dir=$ANDROID_HOME" local.properties; then
  if [ -f local.properties ]; then
    sed -i '/^[[:space:]]*sdk\.dir[[:space:]]*=/d' local.properties
  fi
  printf '\nsdk.dir=%s\n' "$ANDROID_HOME" >> local.properties
fi
bash gradlew "${args[@]}" 2>&1 | tee build-phone.log
apk=app/build/outputs/apk/release/app-release.apk
test -s "$apk"
mkdir -p dist
# Verify before promoting the result. Never auto-install or uninstall anything.
stage=$(mktemp -d dist/.verify.XXXXXX)
trap 'rm -f "$stage/entries" "$stage/native-libraries.txt" "$stage/signature-verification.log" "$stage/Aether-v3.3.apk" "$stage/SHA256SUMS.txt"; rmdir "$stage" || true; if [[ -n "$pack_stage" ]]; then rm -rf -- "$pack_stage"; fi' EXIT
cp "$apk" "$stage/Aether-v3.3.apk"
if command -v unzip >/dev/null; then
  unzip -Z1 "$stage/Aether-v3.3.apk" > "$stage/entries"
else
  jar tf "$stage/Aether-v3.3.apk" > "$stage/entries"
fi
grep -Fxq AndroidManifest.xml "$stage/entries" || die "APK is missing AndroidManifest.xml."
if [[ -n "$pack_stage" ]]; then
  verify_args=()
  if [[ ${AETHER_OFFLINE_SPEECH:-1} == 1 ]]; then verify_args+=(--require-speech); fi
  PYTHONDONTWRITEBYTECODE=1 python3 scripts/native-apk-verify/verify.py "$stage/Aether-v3.3.apk" "${verify_args[@]}"
fi
if [[ ${AETHER_OFFLINE_SPEECH:-1} == 1 ]]; then
  grep -Fxq 'lib/arm64-v8a/libsherpa-onnx-jni.so' "$stage/entries" ||
    die "Offline speech was requested but the signed APK lacks the ARM64 speech library."
  echo "Offline speech engine: ARM64 library packaged. Model weights are not embedded."
fi
{
  echo "Aether native libraries (ZIP entries only; not a runtime test):"
  for component in local device pty adb; do
    name="libaether_${component}.so"
    awk -F/ -v name="$name" '$1=="lib" && NF==3 && $3==name { found=1; print name ": " $2 }
          END { if (!found) print name ": absent" }' "$stage/entries"
  done
} | tee "$stage/native-libraries.txt"
if [ -n "$signer" ]; then
  if ! "$signer" verify --min-sdk-version 23 --verbose --print-certs "$stage/Aether-v3.3.apk" > "$stage/signature-verification.log" 2>&1; then
    cat "$stage/signature-verification.log" >&2
    exit 1
  fi
  grep -E '^(Verifies|Verified using v[123] scheme|Number of signers:|(Signer #[0-9]+|V[0-9]+([.][0-9]+)? Signer:) certificate SHA-256 digest:)' "$stage/signature-verification.log" || true
  actual_digest=$(awk '/^(Signer #[0-9]+|V[0-9]+([.][0-9]+)? Signer:) certificate SHA-256 digest:/ {
      n++; d=tolower($NF); if (length(d)!=64 || d !~ /^[0-9a-f]+$/) bad=1
    }
    END { if (n==1 && !bad) print d; else exit 1 }' "$stage/signature-verification.log")
  [[ $actual_digest == "$expected_digest" ]] || die "Signature verification did not confirm the selected certificate."
  echo "Full signature report: dist/signature-verification.log"
else
  echo "WARNING: apksigner unavailable; signature has not been independently checked." | tee "$stage/signature-verification.log" >&2
fi
(cd "$stage" && sha256sum Aether-v3.3.apk > SHA256SUMS.txt)
mv -f "$stage/native-libraries.txt" "$stage/signature-verification.log" "$stage/SHA256SUMS.txt" dist/
mv -f "$stage/Aether-v3.3.apk" dist/Aether-v3.3.apk
echo "APK: $PWD/dist/Aether-v3.3.apk"
