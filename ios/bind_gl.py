"""Bind libGDX's unsigned arm64 iOS GL imports to the bundled MetalANGLE provider."""
from hashlib import sha256
from pathlib import Path
import re
import struct
import sys
from zipfile import ZipFile

GDX = "META-INF/robovm/ios/libs/gdx.xcframework/ios-arm64/gdx.framework/gdx"
GLES = "@rpath/libGLESv2.framework/libGLESv2"
# Only this upstream 1.14.2 binary has been audited for the layout below.
EXPECTED = "9bcfe51132f7702b5d9421a580352d84efe9e10024656aa9964c312f8247981c"


def require(condition, message):
    if not condition:
        raise ValueError(message)


def commands(data):
    offset = 32
    for _ in range(struct.unpack_from("<I", data, 16)[0]):
        cmd, size = struct.unpack_from("<II", data, offset)
        yield cmd, offset
        offset += size


def symbols(data):
    symtab = next(pos for cmd, pos in commands(data) if cmd == 2)
    start, count, strings = struct.unpack_from("<III", data, symtab + 8)
    for pos in range(start, start + count * 16, 16):
        index, kind = struct.unpack_from("<IB", data, pos)
        name = strings + index
        yield bytes(data[name:data.index(b"\0", name)]), kind, pos


def bind(raw, provider):
    require(sha256(raw).hexdigest() == EXPECTED, "Unexpected gdx binary; recheck iOS linkage")
    data = bytearray(raw)
    cmds = list(commands(data))
    # Add LC_LOAD_DYLIB in the existing zero padding. No section offsets change.
    require(sum(cmd == 12 for cmd, _ in cmds) == 2, "Unexpected library count")
    count, size = struct.unpack_from("<II", data, 16)
    offset = 32 + size
    name = GLES.encode() + b"\0"
    length = (24 + len(name) + 7) & ~7
    require(not any(data[offset:offset + length]), "Insufficient header padding")
    struct.pack_into("<6I", data, offset, 12, length, 24, 0, 0, 0)
    data[offset + 24:offset + 24 + len(name)] = name
    struct.pack_into("<II", data, 16, count + 1, size + length)

    # Change only GL lazy imports from flat lookup to dylib ordinal 3.
    # The dyld instruction and the nlist entry must agree.
    info = next(pos for cmd, pos in cmds if cmd == 0x80000022)
    start, length = struct.unpack_from("<II", data, info + 32)
    lazy = set()
    for hit in re.finditer(rb"\x3e\x40(_gl\w+)\x00\x90\x00", data[start:start + length]):
        data[start + hit.start()] = 0x13
        lazy.add(hit[1])
    imports = set()
    for symbol, kind, pos in symbols(data):
        if kind == 1 and symbol.startswith(b"_gl"):
            require(data[pos + 7] == 0xfe, "Unexpected GL import ordinal")
            data[pos + 7] = 3
            imports.add(symbol)
    exports = {s for s, k, _ in symbols(provider) if k == 15}
    require(len(imports) == 217 and imports == lazy and imports <= exports,
            "GL imports, lazy bindings or MetalANGLE exports mismatch")
    print("Bound 217 GL imports to", GLES)
    return data


if __name__ == "__main__":
    source, backend, output = map(Path, sys.argv[1:])
    with ZipFile(backend) as jar:
        provider = jar.read("META-INF/robovm/ios/libs/libGLESv2.xcframework/ios-arm64/" + GLES[7:])
    with ZipFile(source) as jar:
        patched = bind(jar.read(GDX), provider)
        output.parent.mkdir(parents=True, exist_ok=True)
        with ZipFile(output, "w") as dest:
            for entry in jar.infolist():
                dest.writestr(entry, patched if entry.filename == GDX else jar.read(entry))
