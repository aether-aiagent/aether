# Offline ARM64 APK packaging verification

From the project root, with Python 3.8+ and no external dependencies:

    python3 scripts/native-apk-verify/verify.py dist/Aether-v3.3.apk --require-speech
    python3 -m unittest discover -s scripts/native-apk-verify -v

Omit `--require-speech` for builds intentionally omitting offline voice. The pinned
static Sherpa build needs only `libsherpa-onnx-jni.so`; the verifier checks that
library's ELF dynamic table and requires a separate `libonnxruntime.so` if named by
`DT_NEEDED`. Any standalone runtime packaged under ARM64 is also validated.
Nonzero exit means the APK could not be read or a required ARM64 library failed
validation. Looks specifically in `lib/arm64-v8a/`; matching filenames under other
ABIs are not evidence of ARM64 support.

Checks unique ZIP entry per required library, ZIP CRC and decompression length, ELF64 little-endian
AArch64 shared-object headers, program-header bounds, nonempty executable load segment and
16 KiB-compatible alignment of every PT_LOAD segment. This is not Android ZIP page alignment,
general linker/dependency resolution, APK signature verification, a runtime or device test, or proof
that a library implements the advertised feature. The unit tests use generated fixtures only.
