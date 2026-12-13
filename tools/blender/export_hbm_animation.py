"""Blender 5.3: --background --disable-autoexec --python this.py -- input.blend --output DIR.

Exports OBJ + ordinary HBM BusAnimation JSON + a companion material/visibility manifest.
No source file is saved or modified. Unsupported deformation/material nodes fail explicitly.
"""
import argparse
import hashlib
import json
import math
from pathlib import Path
import re
import struct
import sys
import zlib

import bpy
import numpy as np
from mathutils import Matrix, Vector

sys.path.insert(0, str(Path(__file__).resolve().parent))
import hbm_meshframes
import hbm_windows


AXES = Matrix(((1, 0, 0, 0), (0, 0, 1, 0), (0, -1, 0, 0), (0, 0, 0, 1)))


def slug(name):
    result = re.sub('[^a-z0-9_]+', '_', name.lower()).strip('_')
    return result or 'asset_' + hashlib.sha256(name.encode()).hexdigest()[:12]


def serial(value):
    if isinstance(value, (str, float, int, bool)):
        return value
    return [serial(x) for x in value]


def png(path, rgba):
    """Write source-derived RGBA pixels, without an external Pillow dependency."""
    height, width, _ = rgba.shape
    def chunk(kind, data):
        return struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data))
    rows = b''.join(b'\0' + row.tobytes() for row in rgba[::-1])
    path.write_bytes(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>2I5B', width, height, 8, 6, 0, 0, 0))
                     + chunk(b'IDAT', zlib.compress(rows, 9)) + chunk(b'IEND', b''))


class MaterialBaker:
    """Evaluate the supplied UV/image/mix nodes; never substitute guessed materials."""
    def __init__(self, material, directory, prefix, uv_maps=None):
        self.material = material
        self.directory = directory
        self.prefix = prefix
        self.uv_maps = uv_maps or {}
        self.images = {}
        self.states = {}
        self.state_cache = {}
        images = [n.image for n in material.node_tree.nodes if n.type == 'TEX_IMAGE' and n.image]
        self.size = max([max(im.size) for im in images] + [1])
        if any(n.type == 'MATH' for n in material.node_tree.nodes):
            self.size = max(self.size, 512)
        # Screen remapping is baked into 16x16 source-resolution tiles.
        if any(n.name == 'BUCK_FrameOffset' for n in material.node_tree.nodes):
            self.size = 16
        self.width = self.size
        self.height = self.size
        if len(images) == 1 and self.size == max(images[0].size) and not any(
                n.type in ('MATH', 'VECT_MATH') for n in material.node_tree.nodes):
            self.width, self.height = images[0].size
        y, x = np.mgrid[0:self.height, 0:self.width]
        self.uv = np.stack(((x + .5) / self.width, (y + .5) / self.height, np.zeros_like(x)), axis=-1)

    def input(self, socket):
        if socket.is_linked:
            link = socket.links[0]
            return self.output(link.from_node, link.from_socket)
        return np.asarray(socket.default_value, dtype=np.float64)

    def output(self, node, socket):
        kind = node.type
        if kind == 'TEX_COORD':
            if socket.name != 'UV':
                raise ValueError('Only UV texture coordinates supported: ' + self.material.name)
            return self.uv
        if kind == 'UVMAP':
            transform = self.uv_maps.get(node.uv_map)
            if transform is None:
                raise ValueError('Missing affine UV mapping: ' + self.material.name + '/' + node.uv_map)
            mapped = np.concatenate((self.uv[..., :2], np.ones((*self.uv.shape[:2], 1))), axis=-1) @ transform
            return np.concatenate((mapped, np.zeros((*mapped.shape[:2], 1))), axis=-1)
        if kind == 'VALUE':
            return np.asarray(socket.default_value)
        if kind == 'TEX_IMAGE':
            image = node.image
            if not image or node.interpolation != 'Closest':
                raise ValueError('Expected source nearest image: ' + node.name)
            if image.name not in self.images:
                pixels = np.empty(image.size[0] * image.size[1] * 4, dtype=np.float32)
                image.pixels.foreach_get(pixels)
                self.images[image.name] = pixels.reshape(image.size[1], image.size[0], 4)
            uv = self.input(node.inputs[0]) if node.inputs[0].is_linked else self.uv
            pixels = self.images[image.name]
            ix = np.floor(uv[..., 0] * image.size[0]).astype(int) % image.size[0]
            iy = np.floor(uv[..., 1] * image.size[1]).astype(int) % image.size[1]
            color = pixels[iy, ix]
            return color[..., 3:4] if socket.name == 'Alpha' else color
        if kind == 'VECT_MATH':
            a, b = self.input(node.inputs[0]), self.input(node.inputs[1])
            if node.operation == 'ADD': return a + b
            if node.operation == 'MULTIPLY': return a * b
            if node.operation == 'DISTANCE': return np.linalg.norm(a - b, axis=-1, keepdims=True)
        if kind == 'MATH' and node.operation == 'LESS_THAN':
            return (self.input(node.inputs[0]) < self.input(node.inputs[1])).astype(float)
        if kind == 'MIX_RGB':
            f = np.clip(self.input(node.inputs[0]), 0, 1)
            a, b = self.input(node.inputs[1]), self.input(node.inputs[2])
            if node.blend_type == 'MIX': return a * (1 - f) + b * f
            if node.blend_type == 'MULTIPLY': return a * (1 - f) + a * b * f
        raise ValueError(f'Unsupported material node {self.material.name}/{node.name}/{kind}')

    def state(self):
        nodes = self.material.node_tree.nodes
        signature = tuple(float(v) for n in nodes for socket in n.inputs
                          if not socket.is_linked and hasattr(socket, 'default_value')
                          for v in (socket.default_value if hasattr(socket.default_value, '__len__')
                                    else [socket.default_value])) + tuple(
                          float(n.outputs[0].default_value) for n in nodes if n.type == 'VALUE')
        if signature in self.state_cache:
            return self.state_cache[signature]
        shader = next((n for n in nodes if n.type in ('BSDF_PRINCIPLED', 'EMISSION')), None)
        if shader is None:
            raise ValueError('Unsupported surface ' + self.material.name)
        base = shader.inputs['Base Color' if shader.type == 'BSDF_PRINCIPLED' else 'Color']
        color = np.broadcast_to(self.input(base), (self.height, self.width, 4)).copy()
        if shader.type == 'BSDF_PRINCIPLED':
            color[..., 3] = self.input(shader.inputs['Alpha'])
            emission = float(self.input(shader.inputs['Emission Strength']))
        else:
            emission = float(self.input(shader.inputs['Strength']))
        # Byte images exposed through bpy.pixels retain their encoded RGB values;
        # uniform material constants are scene-linear and need the sRGB transfer.
        if not any(n.type == 'TEX_IMAGE' for n in nodes):
            rgb = color[..., :3]
            color[..., :3] = np.where(rgb <= .0031308, rgb * 12.92, 1.055 * np.maximum(rgb, 0) ** (1 / 2.4) - .055)
        rgba = np.rint(np.clip(color, 0, 1) * 255).astype(np.uint8)
        digest = hashlib.sha256(rgba.tobytes()).hexdigest()[:20]
        filename = f'{self.prefix}_{digest}.png'
        if digest not in self.states:
            png(self.directory / filename, rgba)
            self.states[digest] = filename
        state = {'texture': filename, 'emissive': emission > 0,
                 'translucent': bool(np.any(rgba[..., 3] < 255))}
        self.state_cache[signature] = state
        return state


def euv_interrupted_lamps(scene, bakers, material_data, prefix):
    """Use the supplied fault image with the ready lamp's lit shader settings."""
    green = 'M_StatusLamp_green'
    amber = 'M_StatusLamp_amber'
    red = 'M_StatusLamp_red'
    for name in (green, amber):
        rail = material_data[slug(name)]
        rail['interrupted'] = next(state for _, state in rail['frames'] if not state['emissive'])
    # The source cycle never enters the fault state. Its red lamp is animated
    # only with the dim multiplier, but its emission input has the full image.
    scene.frame_set(scene.frame_start)
    ready = bakers[green].material.node_tree.nodes
    fault = bakers[red].material.node_tree.nodes
    multiplier = fault['Mix (Legacy)'].inputs[2]
    strength = fault['Principled BSDF'].inputs['Emission Strength']
    old_color, old_strength = tuple(multiplier.default_value), strength.default_value
    try:
        multiplier.default_value = ready['Mix (Legacy)'].inputs[2].default_value
        strength.default_value = ready['Principled BSDF'].inputs['Emission Strength'].default_value
        state = bakers[red].state()
        if not state['emissive']:
            raise ValueError('Expected the EUV ready lamp to be lit at the start of the source cycle')
        material_data[slug(red)]['interrupted'] = dict(state, texture=prefix + state['texture'])
    finally:
        multiplier.default_value, strength.default_value = old_color, old_strength


def action_curves(owner):
    data = owner.animation_data
    if not data or not data.action:
        return []
    return [fc for layer in data.action.layers for strip in layer.strips
            for bag in strip.channelbags for fc in bag.fcurves]


def changes(samples):
    return [[time, value] for index, (time, value) in enumerate(samples)
            if index == 0 or value != samples[index - 1][1]]


def curve(samples, tolerance=1e-6):
    """Remove only collinear samples; accumulated rounded times preserve 24 FPS duration."""
    keep = [0]
    # Timing is rounded only at serialization; test collinearity in source frame time.
    for i in range(1, len(samples) - 1):
        a, b, c = samples[keep[-1]], samples[i], samples[i + 1]
        expected = a[1] + (c[1] - a[1]) * (b[0] - a[0]) / (c[0] - a[0])
        if abs(expected - b[1]) > tolerance:
            keep.append(i)
    keep.append(len(samples) - 1)
    output, previous = [], 0
    for i in keep:
        time, value = samples[i]
        rounded = round(time)
        output.append([round(value, 8), rounded - previous, 'LINEAR', 'AUTO'])
        previous = rounded
    return output


def mesh_samples(mesh, slot):
    if mesh is None: return []
    mesh.calc_loop_triangles()
    values = []
    for tri in mesh.loop_triangles:
        if tri.material_index != slot: continue
        smooth = mesh.polygons[tri.polygon_index].use_smooth
        for loop_index in tri.loops:
            loop = mesh.loops[loop_index]
            vertex = mesh.vertices[loop.vertex_index]
            point = AXES @ vertex.co
            normal = (AXES.to_3x3() @ (mesh.corner_normals[loop_index].vector if smooth else tri.normal)).normalized()
            uv = mesh.uv_layers.active.data[loop_index].uv if mesh.uv_layers.active else Vector((.5, .5))
            values.append([*point, *normal, *uv])
    return values


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('source', type=Path)
    parser.add_argument('--output', type=Path, required=True)
    parser.add_argument('--name', default='euv_lithography')
    parser.add_argument('--namespace', default='hbm_ntm_rebirth')
    parser.add_argument('--exclude', action='append', default=[], help='Exact presentation/helper object to omit')
    args = parser.parse_args(sys.argv[sys.argv.index('--') + 1:])
    bpy.ops.wm.open_mainfile(filepath=str(args.source.resolve()), load_ui=False)
    output = args.output.resolve()
    output.mkdir(parents=True, exist_ok=True)
    textures = output / 'textures'
    textures.mkdir(exist_ok=True)
    scene = bpy.context.scene
    fps = scene.render.fps / scene.render.fps_base
    start, end = scene.frame_start, scene.frame_end
    # User confirmed the external conveyor tables are modeling tests, not machine geometry.
    meshes = [o for o in scene.objects if o.type == 'MESH' and o.name != 'Studio_Ground'
              and not o.name.startswith('Logistics_') and o.name not in args.exclude]
    # Animated children keep independent buses, static geometry can share one material batch.
    def moving(o):
        return any(fc.data_path in ('location', 'rotation_euler', 'rotation_quaternion', 'scale')
                   for fc in action_curves(o)) or (o.parent is not None and moving(o.parent)) or bool(o.data.shape_keys)
    animated = {o.name for o in meshes if moving(o)}
    # Named UV layers may map the same material differently on separate source objects.
    # Keep a source-derived material instance per such object; do not collapse those atlases.
    for o in meshes:
        for slot, material in enumerate(o.data.materials):
            if material and any(n.type == 'UVMAP' for n in material.node_tree.nodes):
                duplicate = material.copy()
                duplicate.name = material.name + '_' + o.name
                o.data.materials[slot] = duplicate
    materials = {m.name: m for o in meshes for m in o.data.materials if m}
    uv_maps = {}
    for o in meshes:
        for slot, material in enumerate(o.data.materials):
            if not material: continue
            for node in material.node_tree.nodes:
                if node.type != 'UVMAP': continue
                selected = [i for p in o.data.polygons if p.material_index == slot for i in p.loop_indices]
                source = o.data.uv_layers.active
                target = o.data.uv_layers[node.uv_map]
                a = np.array([[*source.data[i].uv, 1] for i in selected])
                b = np.array([target.data[i].uv[:] for i in selected])
                transform, _, _, _ = np.linalg.lstsq(a, b, rcond=None)
                if np.max(np.abs(a @ transform - b)) > 1e-6:
                    raise ValueError('Non-affine UV map: ' + o.name + '/' + node.uv_map)
                prior = uv_maps.setdefault(material.name, {}).get(node.uv_map)
                if prior is not None and np.max(np.abs(prior - transform)) > 1e-6:
                    raise ValueError('Object-dependent UV map requires separate material: ' + material.name)
                uv_maps[material.name][node.uv_map] = transform
    bakers = {name: MaterialBaker(m, textures, slug(name), uv_maps.get(name)) for name, m in materials.items()}
    material_tracks = {name: [] for name in materials}
    visibility = {o.name: [] for o in meshes}
    transforms = {name: [] for name in animated}
    modified = {o.name for o in meshes if o.modifiers}
    geometry_tracks = {(o.name, slot): [] for o in meshes if o.name in modified
                       for slot in range(len(o.data.materials))}
    geometry_states = []
    geometry_hashes = {}
    geometry_samples = 0
    previous_euler = {}
    shape_fits = {}
    for o in meshes:
        if not o.data.shape_keys:
            continue
        basis = np.array([v.co[:] for v in o.data.shape_keys.key_blocks[0].data])
        fits = []
        for key in list(o.data.shape_keys.key_blocks)[1:]:
            coords = np.array([v.co[:] for v in key.data])
            coeffs = []
            for axis in range(3):
                design = np.stack((basis[:, axis], np.ones(len(basis))), axis=-1)
                coeff, _, _, _ = np.linalg.lstsq(design, coords[:, axis], rcond=None)
                if np.max(np.abs(design @ coeff - coords[:, axis])) > 1e-6:
                    raise ValueError('Non-affine shape key must not be discarded: ' + o.name + '/' + key.name)
                coeffs.append(coeff)
            fits.append((key, coeffs))
        shape_fits[o.name] = fits
    print(f'Exporting {len(meshes)} meshes, {len(animated)} animated meshes, {len(materials)} materials', flush=True)
    for frame in range(start, end + 1):
        scene.frame_set(frame)
        millis = (frame - start) * 1000 / fps
        for name, baker in bakers.items():
            material_tracks[name].append([round(millis), baker.state()])
        depsgraph = bpy.context.evaluated_depsgraph_get()
        for o in meshes:
            visible = not o.hide_render
            if o.name in modified:
                evaluated = o.evaluated_get(depsgraph) if visible else None
                evaluated_mesh = evaluated.to_mesh() if evaluated else None
                try:
                    for slot in range(len(o.data.materials)):
                        values = mesh_samples(evaluated_mesh, slot) if evaluated_mesh else []
                        payload = struct.pack('<I', len(values)) + np.asarray(values, dtype='<f4').tobytes()
                        digest = hashlib.sha256(payload).digest()
                        if digest not in geometry_hashes:
                            packed = zlib.compress(payload, 9)
                            if zlib.decompress(packed) != payload:
                                raise AssertionError('Evaluated geometry serialization roundtrip failed')
                            geometry_hashes[digest] = len(geometry_states)
                            geometry_states.append(packed)
                        geometry_tracks[o.name, slot].append([round(millis), geometry_hashes[digest]])
                        geometry_samples += len(values)
                finally:
                    if evaluated: evaluated.to_mesh_clear()
            visible = not o.hide_render
            visibility[o.name].append([round(millis), visible])
            if o.name not in animated:
                continue
            world = o.matrix_world.copy()
            if o.name in shape_fits:
                shape = Matrix.Identity(4)
                for key, coefficients in shape_fits[o.name]:
                    for axis, (scale, shift) in enumerate(coefficients):
                        shape[axis][axis] += (float(scale) - 1) * key.value
                        shape[axis][3] += float(shift) * key.value
                world = world @ shape
            matrix = AXES @ world @ AXES.inverted()
            location, rotation, scale = matrix.decompose()
            # LegacyBusAnimationTransforms applies Rx*Ry*Rz; Blender ZYX Euler has that order.
            euler = rotation.to_euler('ZYX', previous_euler[o.name]) if o.name in previous_euler else rotation.to_euler('ZYX')
            previous_euler[o.name] = euler.copy()
            rebuilt = Matrix.Translation(location) @ euler.to_matrix().to_4x4() @ Matrix.Diagonal((*scale, 1))
            error = max(abs(matrix[r][c] - rebuilt[r][c]) for r in range(4) for c in range(4))
            if error > 1e-3:
                raise ValueError(f'Unsupported shear for {o.name} frame {frame}: {error}')
            values = list(location) + [math.degrees(v) for v in euler] + list(scale)
            transforms[o.name].append([millis, values])
        if (frame - start) % 240 == 0:
            print(f'Sampled frame {frame}/{end}', flush=True)
    meshes = [o for o in meshes if any(value for _, value in visibility[o.name])]
    duration = round((end - start + 1) * 1000 / fps)
    animations = {}
    for name, samples in transforms.items():
        # Hold the final source frame until the cycle boundary, then restart frame 1.
        samples.append([duration, samples[-1][1]])
        channels = {}
        for prop, offset in [('location', 0), ('rotation_euler', 3), ('scale', 6)]:
            channels[prop] = {axis: curve([(t, values[offset + i]) for t, values in samples])
                              for i, axis in enumerate('xyz')}
        animations[slug(name)] = channels
    animation = {'offset': {}, 'anim': {'Cycle': animations}}
    if geometry_states:
        animation = hbm_meshframes.compact_animation(animation)
    (output / (args.name + '.animation.json')).write_text(json.dumps(animation, separators=(',', ':')), encoding='utf-8')
    scene.frame_set(start)
    parts = []
    groups = {}
    for o in meshes:
        if o.name in modified: continue
        bus = slug(o.name) if o.name in animated else None
        vis = changes(visibility[o.name])
        for slot in range(len(o.data.materials)):
            material = o.data.materials[slot]
            if not material:
                raise ValueError('Missing material on ' + o.name)
            key = (bus, material.name, json.dumps(vis))
            groups.setdefault(key, []).append((o, slot))
    vertices = 0
    obj = ['# Blender evaluated HBM export; coordinates x,z,-y; UV V preserved for HBM parser']
    bounds = []
    for index, ((bus, material_name, visible_json), members) in enumerate(groups.items()):
        part = f'part_{index:03d}'
        obj.append('g ' + part)
        parts.append({'name': part, 'bus': bus, 'material': slug(material_name), 'visible': json.loads(visible_json),
                      'sources': [o.name for o, _ in members]})
        for o, slot in members:
            # Geometry is original basis; affine shape-key motion is in the bus.
            mesh = o.data
            if o.modifiers:
                raise ValueError('Unbaked modifier must be handled explicitly: ' + o.name)
            matrix = AXES if bus else AXES @ o.matrix_world
            normals = matrix.to_3x3().inverted().transposed()
            mesh.calc_loop_triangles()
            for tri in mesh.loop_triangles:
                if tri.material_index != slot:
                    continue
                face = []
                for loop_index in tri.loops:
                    loop = mesh.loops[loop_index]
                    vertex = mesh.vertices[loop.vertex_index]
                    source_co = mesh.shape_keys.key_blocks[0].data[loop.vertex_index].co if mesh.shape_keys else vertex.co
                    point = matrix @ source_co
                    normal = (normals @ (mesh.corner_normals[loop_index].vector if mesh.polygons[tri.polygon_index].use_smooth else tri.normal)).normalized()
                    uv = mesh.uv_layers.active.data[loop_index].uv if mesh.uv_layers.active else Vector((.5, .5))
                    obj.extend(['v %.8f %.8f %.8f' % tuple(point), 'vt %.8f %.8f' % tuple(uv),
                                'vn %.8f %.8f %.8f' % tuple(normal)])
                    vertices += 1
                    face.append(f'{vertices}/{vertices}/{vertices}')
                    bounds.append(list(AXES @ (o.matrix_world @ source_co)))
                obj.append('f ' + ' '.join(face))
    for o in meshes:
        if o.name not in modified: continue
        for slot, material in enumerate(o.data.materials):
            parts.append({'name': 'geometry_' + slug(o.name) + '_' + str(slot),
                          'bus': slug(o.name) if o.name in animated else None,
                          'material': slug(material.name), 'visible': changes(visibility[o.name]),
                          'sources': [o.name], 'geometry_frames': changes(geometry_tracks[o.name, slot])})
    if geometry_states:
        packed = hbm_meshframes.encode(geometry_states)
        frame_data = hbm_meshframes.decode({'format': hbm_meshframes.FORMAT, 'state_count': len(geometry_states)}, packed)
        for index, original in enumerate(geometry_states):
            if frame_data(index) != zlib.decompress(original):
                raise AssertionError(f'Mesh frame {index} changed during compression')
        (output / (args.name + '.meshframes')).write_bytes(packed)
    hbm_windows.fit_windows(obj, parts)
    (output / (args.name + '.obj')).write_text('\n'.join(obj) + '\n', encoding='utf-8')
    prefix = f'{args.namespace}:textures/models/machines/{args.name}/'
    def patch_state(state):
        return dict(state, texture=prefix + state['texture'])
    material_data = {slug(name): {'frames': [[t, patch_state(state)] for t, state in changes(track)]}
                     for name, track in material_tracks.items()}
    if args.name == 'euv_lithography':
        euv_interrupted_lamps(scene, bakers, material_data, prefix)
    ports = [{'name': o.name, 'center': serial(o['port_center_mc']), 'outward': serial(o['outward_mc']),
              'role': o.get('role', o.name)} for o in meshes if 'port_center_mc' in o]
    # These delivered files copy the western prototype's custom properties to all four meshes.
    # Their cardinal names and actual mesh vertices determine the real external port faces.
    for port in ports:
        if '_UniversalPort_' not in port['name']: continue
        suffix = port['name'].rsplit('_', 1)[1]
        axes = {'W': (0, -1), 'E': (0, 1), 'N': (2, -1), 'S': (2, 1)}
        if suffix not in axes: raise ValueError('Unknown cardinal port ' + port['name'])
        o = bpy.data.objects[port['name']]
        points = np.array([AXES @ (o.matrix_world @ v.co) for v in o.data.vertices])
        low, high = np.min(points, axis=0), np.max(points, axis=0)
        center = (low + high) / 2
        axis, sign = axes[suffix]
        center[axis] = low[axis] if sign < 0 else high[axis]
        outward = [0, 0, 0]; outward[axis] = sign
        port.update(center=center.tolist(), outward=outward,
                    source_note='Actual cardinal port mesh face; copied prototype properties are stale')
    manifest = {'format': 1, 'source_sha256': hashlib.sha256(args.source.read_bytes()).hexdigest(),
                'fps': fps, 'frame_start': start, 'frame_end': end, 'duration_ms': duration,
                'model': f'{args.namespace}:models/machines/{args.name}.obj',
                'animation': f'{args.namespace}:models/machines/{args.name}.animation.json',
                'materials': material_data, 'parts': parts, 'ports': ports,
                'footprint': serial(scene.get('footprint_mc', [1, 1, 1])),
                'bounds': [np.min(bounds, axis=0).tolist(), np.max(bounds, axis=0).tolist()],
                'geometry': {'resource': f'{args.namespace}:models/machines/{args.name}.meshframes',
                             'state_count': len(geometry_states), 'format': hbm_meshframes.FORMAT,
                             'sampled_vertices': geometry_samples} if geometry_states else None,
                'material_bake': {'radial_resolution': 512, 'interpolation': 'nearest',
                                  'lighting': 'Minecraft lightmap; positive source emission uses fullbright'}}
    (output / (args.name + '.scene.json')).write_text(json.dumps(manifest, ensure_ascii=False, indent=2), encoding='utf-8')
    print(f'Export complete: {len(parts)} material parts, {vertices // 3} triangles, {duration} ms, '
          f'{sum(len(b.states) for b in bakers.values())} distinct textures', flush=True)


if __name__ == '__main__':
    main()
