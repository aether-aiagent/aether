#!/usr/bin/env python3
"""Stage an explicitly selected, checksummed ARM64 native pack as Gradle input."""
import argparse
import hashlib
import re
import shutil
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent / 'native-apk-verify'))
from verify import CORE, check_elf

def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('pack', type=Path)
    p.add_argument('manifest_sha256')
    p.add_argument('destination', type=Path)
    a = p.parse_args()
    manifest = a.pack / 'SHA256SUMS'
    source = a.pack / 'jniLibs' / 'arm64-v8a'
    if any(x.is_symlink() for x in (manifest, source, source.parent)) or not manifest.is_file() or not source.is_dir():
        p.error('expected regular SHA256SUMS and jniLibs/arm64-v8a in the extracted pack')
    if manifest.stat().st_size > 8192:
        p.error('oversized SHA256SUMS')
    data = manifest.read_bytes()
    if hashlib.sha256(data).hexdigest() != a.manifest_sha256.lower():
        p.error('SHA256SUMS does not match the checksum supplied with this pack')
    expected = {}
    for line in data.decode('ascii').splitlines():
        m = re.fullmatch(r'([0-9a-f]{64}) [ *]jniLibs/arm64-v8a/(lib[A-Za-z0-9_.+-]+\.so)', line)
        if not m or m[2] in expected:
            p.error('malformed or duplicate library in manifest')
        expected[m[2]] = m[1]
    if not set(CORE) <= set(expected) or set(expected) != {child.name for child in source.iterdir()}:
        p.error('pack has missing or unlisted libraries')
    if set(expected) & {'libggml-vulkan.so', 'libsherpa-onnx-jni.so', 'libonnxruntime.so'}:
        p.error('GPU and separately packaged speech libraries do not belong in this CPU pack')
    out = a.destination / 'arm64-v8a'
    out.mkdir(parents=True, exist_ok=False)
    for name, digest in sorted(expected.items()):
        item = source / name
        if item.is_symlink() or not item.is_file() or not 0 < item.stat().st_size <= 128 * 1024 * 1024:
            p.error('unsafe or oversized file: ' + name)
        staged = out / name
        shutil.copyfile(item, staged)
        with staged.open('rb') as f:
            actual = hashlib.sha256()
            for block in iter(lambda: f.read(1024 * 1024), b''):
                actual.update(block)
            if actual.hexdigest() != digest:
                p.error('checksum mismatch: ' + name)
            f.seek(0)
            check_elf(f, staged.stat().st_size)
    print(f'ARM64 input verified: {len(expected)} native shared libraries')

if __name__ == '__main__':
    main()
