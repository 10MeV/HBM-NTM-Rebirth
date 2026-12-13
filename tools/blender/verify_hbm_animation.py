"""Compare exported HBM rails with Blender's evaluated geometry over the entire source cycle."""
import argparse
import bisect
import importlib.util
import json
from pathlib import Path
import sys
import bpy
from mathutils import Euler, Matrix, Vector
import math
import struct
import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import hbm_meshframes


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('source')
    parser.add_argument('directory', type=Path)
    parser.add_argument('--name', default='euv_lithography')
    parser.add_argument('--sample-frames', help='Comma-separated explicit independent source geometry samples')
    parser.add_argument('--start-frame', type=int)
    parser.add_argument('--end-frame', type=int)
    parser.add_argument('--transforms-only', action='store_true', help='Check full source TRS without rerunning Boolean geometry; binary integrity remains checked')
    args = parser.parse_args(sys.argv[sys.argv.index('--') + 1:])
    source, directory = args.source, args.directory
    spec = importlib.util.spec_from_file_location('hbm_export', Path(__file__).with_name('export_hbm_animation.py'))
    exporter = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(exporter)
    bpy.ops.wm.open_mainfile(filepath=source, load_ui=False)
    directory = Path(directory)
    manifest = json.loads((directory / (args.name + '.scene.json')).read_text(encoding='utf-8'))
    animation = hbm_meshframes.animation_cycle(json.loads((directory / (args.name + '.animation.json')).read_text()))
    rails = {}
    for bus, props in animation.items():
        rails[bus] = []
        for prop in ['location', 'rotation_euler', 'scale']:
            for axis in 'xyz':
                total, times, values = 0, [], []
                for value, duration, *_ in props[prop][axis]:
                    total += duration
                    times.append(total)
                    values.append(value)
                assert total == manifest['duration_ms']
                rails[bus].append((times, values))
    sources = {name: part['bus'] for part in manifest['parts'] if part['bus']
               for name in part['sources']}
    geometry = manifest.get('geometry')
    geometry_parts = [part for part in manifest['parts'] if part.get('geometry_frames')]
    modified_names = {name for part in geometry_parts for name in part['sources']}
    geometry_bytes = (directory / (args.name + '.meshframes')).read_bytes() if geometry else b''
    geometry_frame = hbm_meshframes.decode(geometry, geometry_bytes) if geometry else None
    validated_payload_vertices = 0
    if args.transforms_only and geometry:
        for state_index in range(geometry.get('state_count', len(geometry.get('states', [])))):
            raw = geometry_frame(state_index)
            count = struct.unpack_from('<I', raw)[0]
            if count % 3 or len(raw) != 4 + count * 32:
                raise AssertionError('Invalid indexed source geometry payload')
            values = np.frombuffer(raw, dtype='<f4', offset=4).reshape(count, 8)
            if not np.all(np.isfinite(values)):
                raise AssertionError('Nonfinite evaluated source geometry')
            validated_payload_vertices += count
        for obj in bpy.context.scene.objects:
            for modifier in obj.modifiers: modifier.show_viewport = False
    geometry_comparisons = 0
    maximum = 0
    worst = None
    comparisons = 0
    scene = bpy.context.scene
    start_frame = args.start_frame or scene.frame_start
    end_frame = args.end_frame or scene.frame_end
    frames = [int(x) for x in args.sample_frames.split(',')] if args.sample_frames else range(start_frame, end_frame + 1)
    for frame in frames:
        scene.frame_set(frame)
        depsgraph = bpy.context.evaluated_depsgraph_get()
        # HBM's public sampler is integer milliseconds; compare against that exact timeline.
        time = round((frame - scene.frame_start) * 1000 / (scene.render.fps / scene.render.fps_base))
        for part in ([] if args.transforms_only else geometry_parts):
            obj = bpy.data.objects[part['sources'][0]]
            if obj.hide_render: continue
            track = part['geometry_frames']
            frame_index = max(0, bisect.bisect_right([pair[0] for pair in track], time) - 1)
            state = track[frame_index][1]
            raw = geometry_frame(state)
            count = struct.unpack_from('<I', raw)[0]
            actual = np.frombuffer(raw, dtype='<f4', offset=4).reshape(count, 8)
            evaluated = obj.evaluated_get(depsgraph)
            mesh = evaluated.to_mesh()
            try:
                material = part['material']
                slot = next(i for i, m in enumerate(obj.data.materials) if exporter.slug(m.name) == material or exporter.slug(m.name + '_' + obj.name) == material)
                expected = np.asarray(exporter.mesh_samples(mesh, slot), dtype='<f4').reshape(-1, 8)
                if actual.shape != expected.shape or not np.array_equal(actual, expected):
                    raise AssertionError('Evaluated mesh differs at frame ' + str(frame) + ': ' + obj.name)
                geometry_comparisons += count
            finally: evaluated.to_mesh_clear()
        for name, bus in sources.items():
            values = []
            for times, sequence in rails[bus]:
                index = min(len(times) - 1, bisect.bisect_right(times, time))
                if index == 0 or times[index] == times[index - 1]: value = sequence[index]
                else:
                    t = (time - times[index - 1]) / (times[index] - times[index - 1])
                    value = sequence[index - 1] + (sequence[index] - sequence[index - 1]) * t
                values.append(value)
            rotation = Euler([math.radians(x) for x in values[3:6]], 'ZYX')
            matrix = Matrix.Translation(Vector(values[:3])) @ rotation.to_matrix().to_4x4() @ Matrix.Diagonal((*values[6:9], 1))
            obj = bpy.data.objects[name]
            # Blender intentionally does not evaluate hidden viewport objects; they emit no game geometry either.
            if obj.hide_render or obj.hide_viewport:
                continue
            evaluated = obj.evaluated_get(depsgraph)
            mesh = evaluated.to_mesh()
            try:
                basis = mesh.vertices if name in modified_names else (obj.data.shape_keys.key_blocks[0].data if obj.data.shape_keys else obj.data.vertices)
                if not mesh.vertices: continue
                for index in {0, len(mesh.vertices) // 2, len(mesh.vertices) - 1}:
                    expected = exporter.AXES @ (evaluated.matrix_world @ mesh.vertices[index].co)
                    actual = matrix @ (exporter.AXES @ basis[index].co)
                    error = (expected - actual).length
                    if error > maximum:
                        maximum = error
                        worst = {'object': name, 'frame': frame, 'vertex': index,
                                 'expected': list(expected), 'actual': list(actual)}
                    comparisons += 1
            finally: evaluated.to_mesh_clear()
        if (frame - scene.frame_start) % 480 == 0: print('Verified frame', frame, flush=True)
    report = {'frames': len(frames), 'start_frame': min(frames), 'end_frame': max(frames), 'sample_frames': list(frames) if args.sample_frames else None, 'vertex_comparisons': comparisons,
              'evaluated_mesh_vertex_comparisons': geometry_comparisons,
              'binary_payload_vertices_validated': validated_payload_vertices,
              'transforms_only': args.transforms_only,
              'worst': worst,
              'maximum_position_error_blocks': maximum, 'integer_millisecond_tolerance_blocks': .004}
    print(json.dumps(report), flush=True)
    (directory / ('animation-verification' + ('-samples' if args.sample_frames else (f'-{start_frame}-{end_frame}' if args.start_frame or args.end_frame else '')) + '.json')).write_text(json.dumps(report, indent=2))
    if maximum > .004: raise AssertionError('Converted animation differs from evaluated Blender geometry')


if __name__ == '__main__': main()
