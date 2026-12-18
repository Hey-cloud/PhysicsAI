"""Check native OpenCV payloads in our APKs and bundle. Uses only the standard library."""

import struct
import sys
from zipfile import ZipFile


def verify(package):
    libraries = set()
    with ZipFile(package) as archive:
        for name in archive.namelist():
            if not name.endswith(".so"):
                continue
            abi, lib = name.split("/")[-2:]
            libraries.add((abi, lib))
            with archive.open(name) as stream:
                header = stream.read(64)
                if header[:4] != b"\x7fELF" or header[4:6] not in (b"\1\1", b"\2\1"):
                    raise ValueError(f"Unexpected ELF header in {name}")
                wide = header[4] == 2
                word = "<Q" if wide else "<I"
                offset, = struct.unpack_from(word, header, 32 if wide else 28)
                size, count = struct.unpack_from("<HH", header, 54 if wide else 42)
                stream.seek(offset)
                loads = []
                for _ in range(count):
                    ph = stream.read(size)
                    if struct.unpack_from("<I", ph)[0] == 1:
                        alignment, = struct.unpack_from(word, ph, 48 if wide else 28)
                        loads.append(alignment)
                if not loads or (wide and min(loads) < 16384):
                    raise ValueError(f"Invalid or under-aligned load segments in {name} {loads}")
    for abi in ("arm64-v8a", "armeabi-v7a", "x86", "x86_64"):
        for lib in ("libopencv_java4.so", "libc++_shared.so"):
            if (abi, lib) not in libraries:
                raise ValueError(f"Missing {abi}/{lib}")
    print(f"{package} has {len(libraries)} native libraries, 64-bit load segments aligned for 16 KiB.")


if __name__ == "__main__":
    if len(sys.argv) < 2:
        sys.exit("Pass at least one APK or AAB file")
    for path in sys.argv[1:]:
        verify(path)
