"""Bake a nearest-filtered animated material as shared atlas tiles and UV frames."""
import struct
import zlib

import numpy as np

TILE = 32
PADDING = 1


def clip(poly, axis, limit, side):
    clipped = []
    distances = (poly[:, axis] - limit) * side
    for i, a in enumerate(poly):
        j = (i + 1) % len(poly)
        d0, d1 = distances[i], distances[j]
        if d0 >= 0:
            clipped.append(a)
        if d0 * d1 < 0:
            intersection = a + (poly[j] - a) * (d0 / (d0 - d1))
            intersection[axis] = limit
            clipped.append(intersection)
    return np.array(clipped).reshape(-1, 8)


def split_triangles(triangles, width, height):
    groups = {}
    for triangle in triangles:
        triangle = triangle.copy()
        triangle[:, 6:] *= (width, height)
        lo = np.floor(triangle[:, 6:].min(axis=0) / TILE).astype(int)
        hi = np.maximum(lo + 1, np.ceil(triangle[:, 6:].max(axis=0) / TILE).astype(int))
        area = np.cross(triangle[1, :3] - triangle[0, :3], triangle[2, :3] - triangle[0, :3])
        if not np.array_equal(triangle[:, 3:6], np.broadcast_to(triangle[0, 3:6], (3, 3))):
            raise ValueError('Tiled materials require flat source normals')
        if np.linalg.norm(area) == 0:
            raise ValueError('Unexpected degenerate source triangle')
        clipped_area = np.zeros(3)
        for y in range(lo[1], hi[1]):
            for x in range(lo[0], hi[0]):
                bounds = (x * TILE, y * TILE)
                poly = triangle
                for axis, lower in enumerate(bounds, 6):
                    poly = clip(clip(poly, axis, lower, 1), axis, lower + TILE, -1)
                for i in range(1, len(poly) - 1):
                    part = poly[[0, i, i + 1]]
                    normal = np.cross(part[1, :3] - part[0, :3], part[2, :3] - part[0, :3])
                    if np.linalg.norm(normal) < 1e-12:
                        continue
                    if normal @ area <= 0:
                        raise ValueError('Unexpected tile triangle winding')
                    clipped_area += normal
                    part[:, 6:] -= bounds
                    groups.setdefault(bounds, []).append(part)
        if not np.allclose(clipped_area, area, rtol=1e-9, atol=1e-10):
            raise ValueError('Clipped tiles do not cover the source triangle')
    return groups


def source_triangles(lines, name):
    vertices, normals, uv, corners = [], [], [], []
    group = None
    for line in lines:
        if line.startswith('g '):
            group = line[2:]
        elif line.startswith('v '):
            vertices.append(line.split()[1:])
        elif line.startswith('vn '):
            normals.append(line.split()[1:])
        elif line.startswith('vt '):
            uv.append(line.split()[1:])
        elif line.startswith('f ') and group == name:
            references = [tuple(int(n) - 1 for n in ref.split('/')) for ref in line.split()[1:]]
            if len(references) != 3 or min(min(t) for t in references) < 0:
                raise ValueError('Tiled materials require indexed OBJ triangles')
            for p, t, n in references:
                corners.append([*vertices[p], *normals[n], *uv[t]])
    result = np.asarray(corners, np.float32).reshape(-1, 3, 8)
    result[:, :, 7] = 1 - result[:, :, 7]  # Same float32 flip as LegacyWavefrontModel.
    return result.astype(float)


class UvTiles:
    def __init__(self, lines, part, states, register):
        self.states = states
        self.width, self.height = states[0].shape[1::-1]
        self.meshes = split_triangles(source_triangles(lines, part), self.width, self.height)
        if not self.meshes or min(self.width, self.height) <= 0:
            raise ValueError('Missing tiled material source')
        self.tiles = {}
        for x, y in self.meshes:
            u = np.arange(x - PADDING, x + TILE + PADDING) % self.width
            v = np.arange(y - PADDING, y + TILE + PADDING) % self.height
            frames = []
            for source in states:
                tile = source[np.ix_(v, u)]
                identical = np.all(tile == tile[0, 0])
                # A solid 1x1 texel is sampled at its center. The full bordered tile
                # must match before using it, including repeat at 0 and 1.
                frames.append(register(tile[:1, :1] if identical else tile))
            self.tiles[x, y] = frames

    def write(self, path, atlas, tiles, places):
        height, width = atlas.shape[:2]
        payload = bytearray(b'HUV1')
        payload.extend(struct.pack('>4i', len(self.states), len(self.meshes), width, height))
        for (x, y), triangles in self.meshes.items():
            vertices = np.array(triangles, dtype='>f4').reshape(-1, 8)
            payload.extend(struct.pack('>i', len(vertices)))
            payload.extend(vertices.tobytes())
            u = np.arange(x - PADDING, x + TILE + PADDING) % self.width
            v = np.arange(y - PADDING, y + TILE + PADDING) % self.height
            # Store local variant numbers separately so repeated frames share their
            # prepared position/normal/UV objects too.
            frames = self.tiles[x, y]
            variants = list(dict.fromkeys(frames))
            payload.extend(struct.pack('>i', len(variants)))
            variant_ids = {index: i for i, index in enumerate(variants)}
            payload.extend(struct.pack(f'>{len(frames)}H', *(variant_ids[i] for i in frames)))
            for index in variants:
                left, top = places[index]
                h, w = tiles[index].shape[:2]
                payload.extend(struct.pack('>HH?', left, top, w == 1 and h == 1))
            for image, index in zip(self.states, frames, strict=True):
                left, top = places[index]
                h, w = tiles[index].shape[:2]
                sampled = atlas[top:top + h, left:left + w]
                if not np.all(image[np.ix_(v, u)] == sampled):
                    raise ValueError('Tiled material changed a source sample')
        # The runtime reads this once on the background resource-loading executor.
        path.write_bytes(zlib.compress(payload, 9))
        count = 3 * sum(map(len, self.meshes.values()))
        print(f'{len(self.states)} UV frames, {len(self.meshes)} tiles, {count} vertices per frame', flush=True)
