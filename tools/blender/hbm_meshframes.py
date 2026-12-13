"""Lossless Blender triangle-loop storage. No bpy dependency."""
from collections import defaultdict
import json
import lzma
import struct
import zlib

import numpy as np


FORMAT = 'hbm-meshframes-v3'
DEFLATE_FORMAT = 'hbm-meshframes-v2'
LEGACY = 'zlib-le-float32-triangle-loops-pos3-normal3-uv2'


def _deltas(values):
    # Wrap in uint32, then ZigZag and unsigned LEB128. No floating-point arithmetic.
    diff = np.diff(values, axis=-1, prepend=np.uint32(0))
    zig = (diff << 1) ^ (diff.view('<i4') >> 31).astype('<u4')
    groups = zig.ravel()[:, None] >> np.arange(0, 32, 7, dtype='<u4')
    keep = groups != 0
    keep[:, 0] = True
    return ((groups & 127) | ((groups > 127) << 7))[keep].astype('u1').tobytes()


def encode(frames):
    """Input is one independently zlib-compressed legacy payload per unique state."""
    by_size = defaultdict(list)
    for state, packed in enumerate(frames):
        raw = zlib.decompress(packed)
        count, = struct.unpack_from('<I', raw)
        if count % 3 or len(raw) != 4 + count * 32:
            raise ValueError(f'Invalid mesh state {state}')
        by_size[count].append(state)

    data = bytearray(struct.pack('<I', len(frames)))
    for count, states in by_size.items():
        # Bound export working memory. Grouping never changes the timeline's state IDs.
        if count * 32 > (16 << 20):
            raise ValueError('Mesh state exceeds HMF2 block limit')
        width = min(96, (16 << 20) // max(1, count * 32))
        for start in range(0, len(states), width):
            ids = states[start:start + width]
            rows = b''.join(zlib.decompress(frames[i])[4:] for i in ids)
            columns = np.frombuffer(rows, '<u4').reshape(len(ids), -1).T.copy()
            tracks = {}
            indices = np.fromiter((tracks.setdefault(row.tobytes(), len(tracks)) for row in columns), '<u4')
            values = np.frombuffer(b''.join(tracks), '<u4').reshape(len(tracks), len(ids))
            order = np.argsort(values.byteswap().view(f'V{len(ids) * 4}').ravel(), kind='stable')
            indices = np.argsort(order)[indices].astype('<u4').reshape(count, 8).T
            palette, ranks = np.unique(values[order], return_inverse=True)
            ranks = ranks.astype('<u4').reshape(len(tracks), len(ids))
            data.extend(struct.pack('<4I', len(ids), count, len(tracks), len(palette)))
            data.extend(np.asarray(ids, dtype='<u4').tobytes())
            data.extend(_deltas(indices))
            data.extend(_deltas(palette))
            data.extend(_deltas(ranks[:, 0]))
            data.extend(_deltas(ranks[:, 1:] - ranks[:, :1]))
    return _pack_stream(data)


def _pack_stream(data):
    return b'HMF3' + lzma.compress(data, preset=6 | lzma.PRESET_EXTREME,
                                  check=lzma.CHECK_CRC32)


def repack_v2(blob):
    """Change the stream codec while keeping the existing geometry layout byte for byte."""
    if not blob.startswith(b'HMF2'):
        raise ValueError('Expected HMF2 mesh frames')
    return _pack_stream(zlib.decompress(blob[4:]))


def _read_deltas(data, offset, rows, width):
    size = rows * width
    if not size:
        return np.empty((rows, width), '<u4'), offset
    # Each uint32 needs at most five bytes.
    src = np.frombuffer(data, 'u1', count=min(size * 5, len(data) - offset), offset=offset)
    ends = np.flatnonzero(src < 128)[:size]
    if len(ends) != size:
        raise ValueError('Truncated mesh data')
    starts = np.r_[0, ends[:-1] + 1]
    if np.any(ends - starts > 4):
        raise ValueError('Invalid mesh varint')
    zig = (src[starts] & 127).astype('<u4')
    for step in range(1, 5):
        mask = starts + step <= ends
        zig[mask] |= (src[starts[mask] + step] & 127).astype('<u4') << (7 * step)
    diff = (zig >> 1) ^ (np.uint32(0) - (zig & 1))
    return diff.reshape(rows, width).cumsum(axis=1, dtype='<u4'), offset + int(ends[-1]) + 1


def decode(geometry, blob):
    """Return a random-access function producing the original little-endian payload."""
    fmt = geometry.get('format', LEGACY)
    if fmt == LEGACY:
        def legacy(index):
            start, size = geometry['states'][index]
            return zlib.decompress(blob[start:start + size])
        return legacy
    if fmt == FORMAT and blob.startswith(b'HMF3'):
        data = lzma.decompress(blob[4:], format=lzma.FORMAT_XZ, memlimit=10 << 20)
    elif fmt == DEFLATE_FORMAT and blob.startswith(b'HMF2'):
        data = zlib.decompress(blob[4:])
    else:
        raise ValueError('Unsupported mesh format ' + fmt)
    total, = struct.unpack_from('<I', data)
    if total != geometry['state_count']:
        raise ValueError('Mesh state count mismatch')
    states = [None] * total
    offset = 4
    while offset < len(data):
        n, count, tracks, colors = struct.unpack_from('<4I', data, offset)
        offset += 16
        ids = struct.unpack_from(f'<{n}I', data, offset)
        offset += 4 * n
        indices, offset = _read_deltas(data, offset, 8, count)
        palette, offset = _read_deltas(data, offset, 1, colors)
        first, offset = _read_deltas(data, offset, 1, tracks)
        rest, offset = _read_deltas(data, offset, tracks, n - 1)
        ranks = np.column_stack((first[0], rest + first.T))
        values = palette[0][ranks].T.copy()
        for i, state in enumerate(ids):
            if states[state] is not None:
                raise ValueError('Duplicate mesh state')
            states[state] = indices.T, values[i]
    if any(state is None for state in states):
        raise ValueError('Missing mesh state')

    def frame(index):
        indices, values = states[index]
        return struct.pack('<I', len(indices)) + values[indices].tobytes()
    return frame


def compact_animation(animation):
    """Share identical channels. Store only exactly reversible linear key deltas."""
    if not animation['anim']['Cycle']:
        return animation
    tracks, lookup, buses = [], {}, {}
    for name, props in animation['anim']['Cycle'].items():
        buses[name] = {}
        for prop, axes in props.items():
            buses[name][prop] = {}
            for axis, keys in axes.items():
                identity = json.dumps(keys, separators=(',', ':'))  # distinguish signed zero
                if identity not in lookup:
                    lookup[identity] = len(tracks)
                    tracks.append(_compact_keys(keys))
                buses[name][prop][axis] = lookup[identity]
    return {**animation, 'tracks': tracks, 'anim': {**animation['anim'], 'Cycle': buses}}


def _compact_keys(keys):
    if len(keys) < 3 or any(k[2:] != ['LINEAR', 'AUTO'] for k in keys):
        return keys
    previous = 0
    deltas = []
    for value, *_ in keys:
        current = round(value * 100_000_000)
        if abs(current) > 2**53 or struct.pack('d', current / 100_000_000) != struct.pack('d', value):
            return keys
        deltas.append(current - previous)
        previous = current
    return {'ms': [k[1] for k in keys], 'delta_1e8': deltas}


def animation_cycle(animation):
    buses = animation['anim']['Cycle']
    if 'tracks' not in animation:
        return buses
    tracks = []
    for track in animation['tracks']:
        if isinstance(track, dict):
            value, keys = 0, []
            for duration, delta in zip(track['ms'], track['delta_1e8'], strict=True):
                value += delta
                keys.append([value / 100_000_000, duration, 'LINEAR', 'AUTO'])
            track = keys
        tracks.append(track)
    return {name: {prop: {axis: tracks[i] for axis, i in axes.items()}
                   for prop, axes in props.items()} for name, props in buses.items()}
