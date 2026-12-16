#!/usr/bin/env bash
# Resolve a prior local debug signing key by certificate, without writing or copying it.
set -euo pipefail
die() { printf '%s\n' "$*" >&2; exit 1; }
(( $# <= 1 )) || die 'Usage: bash scripts/select-phone-key.sh [previously-installed.apk]'
for tool in apksigner keytool sha256sum realpath stat awk; do
    command -v "$tool" >/dev/null || die "Missing Termux tool: $tool"
done
home=$(cd "$HOME" && pwd -P)
ref=''
# Prefer the live package, even if a saved file was supplied. Only base.apk or
# the sole nonsplit path is usable. Never read other applications' APKs.
installed_path() {
    local result
    result=$("$@" 2>/dev/null) || return 1
    printf '%s\n' "$result" | awk '
        /^package:\/[^[:cntrl:]]+\.apk$/ {
            path=substr($0,9); n++; only=path
            if (path ~ /\/base\.apk$/) { b++; base=path }
        }
        END { if (b==1) print base; else if (b==0 && n==1) print only; else exit 1 }'
}
apk_digest() {
    local out
    out=$(apksigner verify --min-sdk-version 23 --verbose --print-certs "$1" 2>/dev/null) || return 1
    printf '%s\n' "$out" | awk '
        /^(Signer #[0-9]+|V[0-9]+([.][0-9]+)? Signer:) certificate SHA-256 digest: / {
            n++; d=tolower($NF); if (length(d)!=64 || d !~ /^[0-9a-f]+$/) bad=1
        }
        END { if (n==1 && !bad) print d; else exit 1 }'
}
live=$(installed_path pm path com.aether.app || installed_path cmd package path com.aether.app || true)
if [[ -n $live && -f $live && -r $live ]]; then
    ref=$live
    expected=$(apk_digest "$ref") || die 'Could not verify installed Aether APK; no key selected.'
elif (( $# == 1 )); then
    [[ -f $1 && -r $1 ]] || die 'Reference APK is not readable.'
    ref=$(realpath -e -- "$1") || die 'Reference APK is not readable.'
    # This option rests on the caller knowing this exact APK was installed.
    command -v aapt2 >/dev/null || die 'Install the Termux-native aapt2 to check the reference APK.'
    badging=$(aapt2 dump badging "$ref" 2>/dev/null) || die 'Could not read reference APK identity.'
    package_name=$(printf '%s\n' "$badging" | awk -F"'" '/^package: name=/ { print $2; exit }')
    [[ $package_name == com.aether.app ]] || die 'Reference APK is not com.aether.app.'
    expected=$(apk_digest "$ref") || die 'Could not verify the reference APK; no key selected.'
else
    die 'Installed APK is inaccessible. Pass the exact APK you installed, or specify your verified key manually at build time. No key was generated.'
fi
key_digest() {
    local candidate=$1 canonical result
    [[ $candidate == /* && -f $candidate && ! -L $candidate && -r $candidate && -O $candidate ]] || return 1
    canonical=$(realpath -e -- "$candidate") || return 1
    [[ $canonical == "$home/"* && $canonical != *$'\n'* && $canonical != *$'\r'* ]] || return 1
    case "$(stat -c '%a' -- "$canonical")" in 400|600) ;; *) return 1;; esac
    result=$(keytool -exportcert -alias androiddebugkey -keystore "$canonical" -storepass android 2>/dev/null | sha256sum) || return 1
    [[ ${result%% *} == "$expected" ]] || return 1
    printf '%s\n' "$canonical"
}
if [[ ${AETHER_KEYSTORE+x} ]]; then
    key_digest "$AETHER_KEYSTORE" || die 'AETHER_KEYSTORE is not private, readable, or signed by the reference certificate.'
    exit 0
fi
shopt -s nullglob
# Only a known build layout: do not recurse through unrelated home files.
for candidate in "$home"/aether-build.*/signing-keys/debug.keystore \
                 "$home"/aether-build.*/Aether-Studio-*/signing-keys/debug.keystore; do
    if key_digest "$candidate"; then exit 0; fi
done
die 'No retained private debug key matches this certificate. Do not uninstall to work around a signature conflict.'
