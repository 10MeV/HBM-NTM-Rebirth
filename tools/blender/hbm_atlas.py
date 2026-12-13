"""Pack Blender's baked materials into a single nearest-sampled sheet per machine."""
from collections import defaultdict
from pathlib import Path
import argparse
import json
import math
import shutil
import struct
import zlib

import numpy as np
import hbm_meshframes
from hbm_uv_tiles import UvTiles


def read_png(path):
    # Only the exporter's own non-interlaced, unfiltered RGBA8 output.
    blob = path.read_bytes()
    width, height = struct.unpack_from('>II', blob, 16)
    if blob[24:29] != bytes([8, 6, 0, 0, 0]) or blob[37:41] != b'IDAT':
        raise ValueError(f'Expected original Blender export: {path}')
    raw = zlib.decompress(blob[41:41 + struct.unpack_from('>I', blob, 33)[0]])
    rows = np.frombuffer(raw, 'u1').reshape(height, width * 4 + 1)
    if np.any(rows[:, 0]):
        raise ValueError(f'Unexpected PNG filters in {path}')
    return rows[:, 1:].reshape(height, width, 4)


def write_png(path, pixels):
    def chunk(kind, data):
        return struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data))
    h, w, _ = pixels.shape
    header = struct.pack('>2I5B', w, h, 8, 6, 0, 0, 0)
    stream = zlib.compressobj(9)
    data = b''.join(stream.compress(b'\0' + row.tobytes()) for row in pixels) + stream.flush()
    path.write_bytes(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', header) + chunk(b'IDAT', data) + chunk(b'IEND', b''))


def states(rail):
    for _, state in rail['frames']:
        yield state
    if 'interrupted' in rail:
        yield rail['interrupted']


def uv_bounds(scene, source, name, lines):
    # Match Java's float parsing and V flip. Accumulate rectangles for each
    # triangle, including every evaluated topology, before removing unused pixels.
    groups = {p['name']: p['material'] for p in scene['parts']}
    coords = defaultdict(list)
    positions = defaultdict(list)
    count = 0
    for i, line in enumerate(lines):
        if line.startswith('g '):
            key = groups[line[2:]]
        if line.startswith('vt '):
            coords[key].append(line.split()[1:])
            positions[key].append(i)
            count += 1
        if line.startswith('f '):
            refs = [int(v.split('/')[1]) for v in line.split()[1:]]
            if refs != list(range(count - 2, count + 1)):
                raise ValueError('Expected one unique UV per triangle corner')
    masks = {}
    sizes = {}
    for key, rail in scene['materials'].items():
        img = read_png(source / 'textures' / Path(rail['frames'][0][1]['texture']).name)
        h, w = img.shape[:2]
        sizes[key] = np.array([w, h])
        masks[key] = np.zeros((h + 5, w + 5), dtype=np.int64)

    def include(key, uv):
        if not len(uv):
            return
        if not np.isfinite(uv).all() or uv.min() < -1e-6 or uv.max() > 1.000001:
            raise ValueError(f'Unbounded repeat on {key}')
        xy = uv.reshape(-1, 3, 2).copy()
        xy[:, :, 1] = 1 - xy[:, :, 1]
        xy = xy.astype(float) * sizes[key]
        # One texel on both sides, including GL_REPEAT across 0 and 1.
        x0, y0 = (np.floor(xy.min(axis=1)).astype(int) + 1).T
        x1, y1 = (np.ceil(xy.max(axis=1)).astype(int) + 3).T
        diff = masks[key]
        for y, x, sign in ((y0, x0, 1), (y1, x1, 1), (y1, x0, -1), (y0, x1, -1)):
            np.add.at(diff, (y, x), sign)

    for key, values in coords.items():
        include(key, np.asarray(values, dtype='<f4'))
    dynamic = set()
    if scene.get('geometry'):
        frame = hbm_meshframes.decode(scene['geometry'], (source / (name + '.meshframes')).read_bytes())
        seen = set()
        for part in scene['parts']:
            key = part['material']
            for _, index in part.get('geometry_frames', []):
                if (key, index) in seen:
                    continue
                dynamic.add(key)
                seen.add((key, index))
                include(key, np.frombuffer(frame(index), '<f4', offset=4).reshape(-1, 8)[:, 6:])
    return positions, sizes, {k: a.cumsum(0).cumsum(1) > 0 for k, a in masks.items()}, dynamic


def layout(tiles):
    # Stable shelf packing keeps consecutive material frames together.
    order = sorted(range(len(tiles)), key=lambda i: (-tiles[i].shape[0], -tiles[i].shape[1]))
    def pack(width):
        places = {}
        shelves = []
        bottom = 0
        for i in order:
            h, w = tiles[i].shape[:2]
            for shelf in shelves:
                if shelf[0] + w <= width:
                    break
            else:
                shelf = [0, bottom]
                shelves.append(shelf)
                bottom += h
            places[i] = tuple(shelf)
            shelf[0] += w
        return max(x for x, _ in shelves), bottom, places
    limit = max(max(t.shape[:2]) for t in tiles)
    target = max(limit, math.ceil(math.sqrt(sum(t.shape[0] * t.shape[1] for t in tiles))))
    candidates = [pack(w) for w in range(limit, min(target * 2, 8192) + 1, max(1, target // 128))]
    viable = [v for v in candidates if max(v[:2]) <= 8192]
    if not viable:
        raise ValueError('Atlas exceeds 8192 pixels')
    return min(viable, key=lambda v: v[0] * v[1] + .02 * max(v[:2]) ** 2)


def pack(source, output, name):
    scene_path = name + '.scene.json'
    scene = json.loads((source / scene_path).read_bytes())
    obj = name + '.obj'
    lines = (source / obj).read_text(encoding='utf8').splitlines()
    positions, sizes, masks, dynamic = uv_bounds(scene, source, name, lines)
    # Several named material slots use the same source sheet. Keep just the
    # union of their referenced pixels, with a single shared atlas placement.
    shared = {}
    for key, rail in scene['materials'].items():
        paths = {v['texture'] for v in states(rail)}
        if len(paths) == 1:
            blob = (source / 'textures' / Path(paths.pop()).name).read_bytes()
            union = shared.setdefault(blob, masks[key])
            union |= masks[key]
            masks[key] = union
    tiles = []
    lookup = {}
    mappings = {}
    tiled = {}
    def register(tile):
        identity = (tile.shape, tile.tobytes())
        index = lookup.setdefault(identity, len(tiles))
        if index == len(tiles):
            tiles.append(tile)
        return index

    for key, rail in scene['materials'].items():
        if name == 'euv_lithography' and key == 'm_wafer_gray_blue_gold_radial':
            part, = (p for p in scene['parts'] if p['material'] == key)
            if key in dynamic or 'interrupted' in rail or any(s['translucent'] for s in states(rail)):
                raise ValueError('Unsupported tiled wafer material')
            images = [read_png(source / 'textures' / Path(s['texture']).name) for s in states(rail)]
            if len({a.shape for a in images}) != 1:
                raise ValueError('Inconsistent tiled wafer dimensions')
            tiled[key] = UvTiles(lines, part['name'], images, register)
            continue
        mask = masks[key]
        y, x = np.where(mask)
        if not x.size:
            raise ValueError('No referenced faces for ' + key)
        l, r = x.min(), x.max() + 1
        t, b = y.min(), y.max() + 1
        valid = mask[t:b, l:r]
        w, h = sizes[key]
        for state in states(rail):
            path = state['texture']
            if (key, path) in mappings:
                continue
            img = read_png(source / 'textures' / Path(path).name)
            if img.shape[:2] != (h, w):
                raise ValueError('Inconsistent material size on ' + key)
            tile = img[np.ix_(np.arange(t - 2, b - 2) % h, np.arange(l - 2, r - 2) % w)]
            tile[~valid] = 0
            mappings[key, path] = (register(tile), int(l) - 2, int(t) - 2)
    width, height, places = layout(tiles)
    atlas = np.zeros((height, width, 4), dtype='u1')
    for i, tile in enumerate(tiles):
        x, y = places[i]
        h, w = tile.shape[:2]
        atlas[y:y + h, x:x + w] = tile
    namespace = scene['model'].split(':')[0]
    output.mkdir(exist_ok=True, parents=True)
    textures = output / 'textures'
    textures.mkdir(exist_ok=True)
    write_png(textures / 'atlas.png', atlas)
    sheet = read_png(textures / 'atlas.png')
    if not np.array_equal(sheet, atlas):
        raise ValueError('Atlas PNG round trip failed')
    # Check each original image independently against the final decoded sheet.
    # This also catches placement collisions and wrong shared material mappings.
    for (key, path), (index, left, top) in mappings.items():
        x, y = places[index]
        h, w = tiles[index].shape[:2]
        source_img = read_png(source / 'textures' / Path(path).name)
        original = source_img[np.ix_(np.arange(top, top + h) % source_img.shape[0],
                                    np.arange(left, left + w) % source_img.shape[1])]
        valid = masks[key][top + 2:top + 2 + h, left + 2:left + 2 + w]
        if not np.array_equal(original[valid], sheet[y:y + h, x:x + w][valid]):
            raise ValueError('Atlas changed sampled pixels for ' + path)
    for key, rail in scene['materials'].items():
        if key in tiled:
            file = name + '.uvframes'
            tiled[key].write(output / file, sheet, tiles, places)
            rail['uv_frames'] = f'{namespace}:models/machines/{file}'
            for state in states(rail):
                state['texture'] = f'{namespace}:textures/models/machines/{name}/atlas.png'
            continue
        w, h = sizes[key]
        variants = {v['texture'] for v in states(rail)}
        if key in dynamic and len(variants) > 1:
            raise ValueError('Animated texture on dynamic mesh ' + key)
        for state in states(rail):
            index, left, top = mappings[key, state['texture']]
            x, y = places[index]
            dx, dy = x - left, y - top
            transform = [int(w) / width, int(h) / height, dx / width, dy / height]
            state['texture'] = f'{namespace}:textures/models/machines/{name}/atlas.png'
            if len(variants) > 1 or key in dynamic:
                if state['translucent']:
                    raise ValueError('Animated alpha atlas requires ordered UV support')
                state['atlas_uv'] = transform
        if len(variants) == 1 and key not in dynamic:
            # Bake static offsets once, including the translucent window and effects.
            for i in positions[key]:
                u, v = np.asarray(lines[i].split()[1:], dtype='<f4')
                a = (float(u) * w + dx) / width
                b = 1 - (float(np.float32(1) - v) * h + dy) / height
                lines[i] = f'vt {a:.9g} {b:.9g}'
    (output / obj).write_text('\n'.join(lines) + '\n', encoding='utf8')
    (output / scene_path).write_text(json.dumps(scene, ensure_ascii=False, indent=2), encoding='utf8')
    for ext in ('.meshframes', '.animation.json'):
        if (source / (name + ext)).exists():
            shutil.copyfile(source / (name + ext), output / (name + ext))
    print(name, len(mappings), 'images,', len(tiles), 'unique crops,', width, height,
          'png', (textures / 'atlas.png').stat().st_size, flush=True)


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('source', type=Path)
    parser.add_argument('output', type=Path)
    parser.add_argument('--name', required=True)
    args = parser.parse_args()
    if args.output.resolve() == args.source.resolve():
        parser.error('Use a separate output directory')
    pack(args.source, args.output, args.name)
