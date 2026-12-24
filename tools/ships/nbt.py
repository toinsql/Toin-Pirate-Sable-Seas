"""Escritor mínimo de NBT, o bastante para um modelo de estrutura do Minecraft."""
import gzip
import struct


class Byte(int):
    pass


class Long(int):
    pass


class Float(float):
    pass


class Bytes(list):
    pass


class Longs(list):
    pass


def _kind(v):
    if isinstance(v, (bool, Byte)):
        return 1
    if isinstance(v, Long):
        return 4
    if isinstance(v, Float):
        return 5
    if isinstance(v, int):
        return 3
    if isinstance(v, float):
        return 6
    if isinstance(v, str):
        return 8
    if isinstance(v, Bytes):
        return 7
    if isinstance(v, Longs):
        return 12
    if isinstance(v, (list, tuple)):
        return 9
    if isinstance(v, dict):
        return 10
    raise TypeError(type(v))


def _text(s):
    b = s.encode('utf-8')
    return struct.pack('>H', len(b)) + b


def _body(v):
    k = _kind(v)
    if k == 1:
        return struct.pack('>b', int(v))
    if k == 3:
        return struct.pack('>i', v)
    if k == 4:
        v = v & (1 << 64) - 1
        return struct.pack('>q', v - (1 << 64) if v >> 63 else v)
    if k == 5:
        return struct.pack('>f', v)
    if k == 6:
        return struct.pack('>d', v)
    if k == 7:
        return struct.pack('>i', len(v)) + bytes(x & 255 for x in v)
    if k == 8:
        return _text(v)
    if k == 9:
        inner = _kind(v[0]) if v else 0
        return struct.pack('>bi', inner, len(v)) + b''.join(_body(x) for x in v)
    if k == 10:
        return b''.join(struct.pack('>b', _kind(x)) + _text(n) + _body(x) for n, x in v.items()) + b'\0'
    if k == 12:
        return struct.pack('>i', len(v)) + b''.join(_body(Long(x)) for x in v)


def write(path, root):
    data = b'\x0a' + _text('') + _body(root)
    # mtime fixo: o mesmo navio gera sempre o mesmo arquivo.
    with open(path, 'wb') as out, gzip.GzipFile(fileobj=out, mode='wb', mtime=0) as z:
        z.write(data)
