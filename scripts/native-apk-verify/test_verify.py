"""Synthetic ELF fixtures, not Android binaries. Run unittest discover in this directory."""
import contextlib
import io
from pathlib import Path
import struct
import tempfile
import unittest
import warnings
import zipfile

import verify as v


def elf(*, kind=3, machine=183, elfclass=2, align=16384, vaddr=0,
        flags=5, tag=1, filesz=144, memsz=144, phoff=64, extended=False):
    ident = b"\x7fELF" + bytes((elfclass, 1, 1)) + bytes(9)
    h = v.HEADER.pack(ident, kind, machine, 1, 0, phoff, 0, 0, 64, 56,
                      2 if extended else 1, 0, 0, 0)
    p = v.PHDR.pack(tag, flags, 0, vaddr, 0, filesz, memsz, align)
    h += bytes(max(0, phoff - len(h))) + p
    if extended:
        h += v.PHDR.pack(1, 4, 0, 0, 0, 128, 128, 4096)
    return h.ljust(max(144, len(h)), b"\0")


def jni(*, needed=b"libc.so", invalid=None):
    ident = b"\x7fELF" + bytes((2, 1, 1)) + bytes(9)
    h = v.HEADER.pack(ident, 3, 183, 1, 0, 64, 0, 0, 64, 56, 2, 0, 0, 0)
    base_addr, dyn_offset, str_offset = 0x4000, 0x100, 0x200
    names = b"\0" + needed + (b"" if invalid == "unterminated name" else b"\0")
    size = str_offset + len(names)
    load = v.PHDR.pack(1, 5, 0, base_addr, 0, size, size, 16384)
    dynamic = b"".join(v.DYN.pack(tag, value) for tag, value in (
        (1, len(names) if invalid == "needed offset" else 1),
        (5, base_addr + (size if invalid == "string table range" else str_offset)),
        (10, len(names)),
        (7 if invalid == "missing null" else 0, 0),
    ))
    phdr = v.PHDR.pack(2, 4, dyn_offset, base_addr + dyn_offset, 0,
                       len(dynamic), len(dynamic), 8)
    return (h + load + phdr).ljust(dyn_offset, b"\0") + dynamic.ljust(str_offset - dyn_offset, b"\0") + names


class NativeApkTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.path = Path(self.tmp.name) / "fixture.apk"

    def make(self, changes=None, extra=(), speech=False):
        entries = {v.ABI + lib: elf() for lib in v.CORE}
        if speech:
            entries[v.ABI + v.SPEECH_JNI] = jni()
        entries.update(changes or {})
        with warnings.catch_warnings(), zipfile.ZipFile(self.path, "w", zipfile.ZIP_DEFLATED) as z:
            warnings.simplefilter("ignore", UserWarning)
            for name, data in (*entries.items(), *extra):
                if data is not None:
                    z.writestr(name, data)

    def test_good_core(self):
        self.make()
        p, e = v.inspect(self.path)
        self.assertEqual((len(p), e), (5, []))

    def test_missing_or_misplaced(self):
        lib = v.CORE[2]
        self.make({v.ABI + lib: None}, [("lib/x86_64/" + lib, elf(machine=62))])
        self.assertIn("missing", v.inspect(self.path)[1][0])

    def test_required_speech(self):
        self.make()
        self.assertEqual(v.inspect(self.path, True)[1], [v.ABI + v.SPEECH_JNI + ": missing"])
        self.make(speech=True)
        p, e = v.inspect(self.path, True)
        self.assertEqual((len(p), e), (6, []))

    def test_partial_speech(self):
        self.make({v.ABI + v.ONNX_RUNTIME: elf()})
        self.assertEqual(v.inspect(self.path)[1], [v.ABI + v.SPEECH_JNI + ": missing"])

    def test_dynamic_runtime(self):
        changes = {v.ABI + v.SPEECH_JNI: jni(needed=v.ONNX_RUNTIME.encode("ascii"))}
        self.make(changes, [("lib/x86_64/" + v.ONNX_RUNTIME, elf(machine=62))])
        self.assertEqual(v.inspect(self.path, True)[1], [v.ABI + v.ONNX_RUNTIME + ": missing"])
        self.make({**changes, v.ABI + v.ONNX_RUNTIME: elf()})
        p, e = v.inspect(self.path, True)
        self.assertEqual((len(p), e), (7, []))

    def test_optional_runtime_validated_when_packaged(self):
        self.make({v.ABI + v.ONNX_RUNTIME: elf(machine=62)}, speech=True)
        self.assertIn("AARCH64", v.inspect(self.path)[1][0])

    def test_invalid_speech_dynamic_metadata(self):
        for reason in ("needed offset", "string table range", "missing null", "unterminated name"):
            with self.subTest(reason=reason):
                self.make({v.ABI + v.SPEECH_JNI: jni(invalid=reason)})
                self.assertEqual(len(v.inspect(self.path, True)[1]), 1)
        self.make({v.ABI + v.SPEECH_JNI: elf()})
        self.assertIn("PT_DYNAMIC", v.inspect(self.path, True)[1][0])

    def test_wrong_abi_and_malformed(self):
        cases = {
            "empty": b"", "text": b"text" * 64, "truncated": elf()[:56], "32bit": elf(elfclass=1),
            "x86": elf(machine=62), "ET_REL": elf(kind=1), "4 KiB": elf(align=4096),
            "bad_align": elf(align=24576), "vaddr": elf(vaddr=8), "oversize": elf(filesz=160, memsz=160),
            "memsz": elf(memsz=0), "no_exec": elf(flags=4), "no_LOAD": elf(tag=2),
            "second_LOAD": elf(extended=True), "bad_table": elf()[:70],
            "bad_phnum": elf()[:56] + struct.pack("<H", 0xffff) + elf()[58:],
        }
        for name, data in cases.items():
            with self.subTest(name=name):
                self.make({v.ABI + v.CORE[0]: data})
                self.assertEqual(len(v.inspect(self.path)[1]), 1)

    def test_padding_before_phdr(self):
        data = elf(phoff=128 * 1024 + 80)
        self.make({v.ABI + v.CORE[0]: data})
        self.assertEqual(v.inspect(self.path)[1], [])

    def test_dup(self):
        self.make(extra=[(v.ABI + v.CORE[0], elf())])
        self.assertIn("duplicate", v.inspect(self.path)[1][0])

    def test_bad_zip(self):
        self.path.write_bytes(b"not an APK")
        self.assertIn("APK:", v.inspect(self.path)[1][0])

    def test_crc(self):
        with zipfile.ZipFile(self.path, "w", zipfile.ZIP_STORED) as apk:
            for lib in v.CORE:
                apk.writestr(v.ABI + lib, elf())
        data = bytearray(self.path.read_bytes())
        data[data.index(b"\x7fELF") + 143] ^= 0x01
        self.path.write_bytes(data)
        self.assertIn("CRC", v.inspect(self.path)[1][0])

    def test_cli(self):
        self.make()
        with contextlib.redirect_stdout(io.StringIO()), contextlib.redirect_stderr(io.StringIO()):
            self.assertEqual(v.main([str(self.path)]), 0)
            self.assertEqual(v.main([str(self.path), "--require-speech"]), 1)
