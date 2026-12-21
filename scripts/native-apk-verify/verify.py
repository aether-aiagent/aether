#!/usr/bin/env python3
"""Validate required ARM64 native ELF entries in an APK, without extracting or executing them."""
from __future__ import annotations

import argparse
from collections import Counter
from pathlib import Path
import struct
import sys
import zipfile
import zlib

ABI = "lib/arm64-v8a/"
CORE = ("libaether_local.so", "libaether_device.so", "libaether_pty.so",
        "libaether_adb.so", "libggml-cpu.so")
SPEECH_JNI = "libsherpa-onnx-jni.so"
ONNX_RUNTIME = "libonnxruntime.so"
PAGE = 16 * 1024
HEADER = struct.Struct("<16sHHIQQQIHHHHHH")
PHDR = struct.Struct("<IIQQQQQQ")
DYN = struct.Struct("<qQ")
CHUNK = 128 * 1024
MAX_ENTRY = 512 * 1024 * 1024
MAX_DYNAMIC = 64 * 1024
MAX_DYNSTR = 8 * 1024 * 1024


def need(ok, message):
    if not ok:
        raise ValueError(message)


def needed_libraries(stream, load_ranges, dynamic):
    def file_offset(addr, length):
        offsets = {
            off + addr - virtual
            for off, virtual, size in load_ranges
            if addr >= virtual and addr - virtual <= size - length
        }
        need(len(offsets) == 1, "dynamic data is not uniquely file-backed")
        return offsets.pop()

    def read_at(offset, size):
        stream.seek(offset)
        value = stream.read(size)
        need(len(value) == size, "truncated dynamic data")
        return value

    need(dynamic is not None, "speech JNI requires PT_DYNAMIC")
    offset, addr, filesz = dynamic
    need(DYN.size <= filesz <= MAX_DYNAMIC and filesz % DYN.size == 0,
         "invalid PT_DYNAMIC size")
    need(file_offset(addr, filesz) == offset, "PT_DYNAMIC file and virtual addresses disagree")
    tags = {}
    dependencies = []
    for tag, value in DYN.iter_unpack(read_at(offset, filesz)):
        if tag == 0:  # DT_NULL terminates the loader's table.
            break
        if tag == 1:  # DT_NEEDED: offset into the string table
            dependencies.append(value)
        elif tag in (5, 10):  # DT_STRTAB and DT_STRSZ
            need(tag not in tags, "duplicate dynamic string table metadata")
            tags[tag] = value
    else:
        raise ValueError("missing DT_NULL in PT_DYNAMIC")
    need(5 in tags and 0 < tags.get(10, 0) <= MAX_DYNSTR, "invalid dynamic string table")
    strings = read_at(file_offset(tags[5], tags[10]), tags[10])
    names = set()
    for pos in set(dependencies):
        need(pos < len(strings), "DT_NEEDED outside dynamic string table")
        end = strings.find(b"\0", pos, pos + 4096)
        need(end > pos, "invalid DT_NEEDED name")
        names.add(strings[pos:end])
    return names


def check_elf(stream, size, inspect_needed=False):
    need(HEADER.size <= size <= MAX_ENTRY, "empty, truncated or oversized ELF")
    header = stream.read(HEADER.size)
    need(len(header) == HEADER.size, "truncated ELF header")
    ident, kind, machine, version, _, phoff, _, _, ehsize, entsize, count, *_ = HEADER.unpack(header)
    need(ident[:4] == b"\x7fELF", "not an ELF binary")
    need(ident[4:7] == bytes((2, 1, 1)), "expected ELF64, little endian, ELF v1")
    need(kind == 3, "expected ET_DYN")
    need(machine == 183, "expected EM_AARCH64")
    need(version == 1 and ehsize == HEADER.size, "invalid ELF header layout")
    need(0 < count < 65535 and entsize == PHDR.size, "invalid program-header count/size")
    need(HEADER.size <= phoff <= size - entsize * count, "program headers outside ELF")
    # Read sequentially so ZipExtFile checks the decompressed bytes/CRC. Never mmap or execute.
    for _ in range(0, phoff - HEADER.size, CHUNK):
        n = min(CHUNK, phoff - stream.tell())
        need(len(stream.read(n)) == n, "truncated before program headers")
    loads = []
    dynamic = None
    executable = False
    for _ in range(count):
        block = stream.read(PHDR.size)
        need(len(block) == PHDR.size, "truncated program header")
        tag, flags, offset, vaddr, _, filesz, memsz, align = PHDR.unpack(block)
        if inspect_needed and tag == 2:  # PT_DYNAMIC
            need(dynamic is None, "duplicate PT_DYNAMIC")
            need(filesz <= memsz and offset <= size and filesz <= size - offset,
                 "PT_DYNAMIC size/offset outside ELF")
            dynamic = offset, vaddr, filesz
        if tag != 1:
            continue
        loads.append((offset, vaddr, filesz))
        need(filesz <= memsz and offset <= size and filesz <= size - offset,
             "PT_LOAD size/offset outside ELF")
        need(align >= PAGE and align & (align - 1) == 0, "PT_LOAD alignment below 16 KiB or not power of two")
        need(vaddr % align == offset % align, "PT_LOAD file/virtual addresses not congruent")
        executable |= bool(flags & 1 and filesz)
    need(loads and executable, "missing nonempty executable PT_LOAD")
    while stream.read(CHUNK):
        pass
    need(stream.tell() == size, "entry length mismatch")
    return len(loads), needed_libraries(stream, loads, dynamic) if inspect_needed else set()


def inspect(path, require_speech=False):
    passed, errors = [], []
    try:
        with zipfile.ZipFile(path) as apk:
            counts = Counter(apk.namelist())
            required = list(CORE)
            if require_speech or counts[ABI + SPEECH_JNI] or counts[ABI + ONNX_RUNTIME]:
                required.append(SPEECH_JNI)
            runtime_required = bool(counts[ABI + ONNX_RUNTIME])
            for lib in (*required, ONNX_RUNTIME):
                if lib == ONNX_RUNTIME and not runtime_required:
                    continue
                name = ABI + lib
                if not counts[name]:
                    errors.append(name + ": missing")
                    continue
                if counts[name] != 1:
                    errors.append(name + ": duplicate ZIP entry")
                    continue
                info = apk.getinfo(name)
                try:
                    with apk.open(info) as stream:
                        loads, needed = check_elf(stream, info.file_size, lib == SPEECH_JNI)
                    if lib == SPEECH_JNI and ONNX_RUNTIME.encode("ascii") in needed:
                        runtime_required = True
                    passed.append(f"{name}: ELF64 AArch64, {loads} aligned PT_LOAD, {info.file_size} bytes")
                except (ValueError, OSError, EOFError, zipfile.BadZipFile, RuntimeError, zlib.error) as e:
                    errors.append(f"{name}: {e}")
    except (ValueError, OSError, EOFError, zipfile.BadZipFile) as e:
        errors.append(f"APK: {e}")
    return passed, errors


def main(args=None):
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("apk", type=Path)
    p.add_argument("--require-speech", action="store_true",
                   help="require Sherpa JNI; require standalone ONNX Runtime if its DT_NEEDED names it")
    opts = p.parse_args(args)
    passed, errors = inspect(opts.apk, opts.require_speech)
    for item in passed:
        print("PASS", item)
    for item in errors:
        print("FAIL", item, file=sys.stderr)
    print("Static ELF packaging check only; not a linker, runtime, ZIP alignment or signature test.")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
