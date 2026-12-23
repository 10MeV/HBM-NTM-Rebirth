"""Blender -b --factory-startup --disable-autoexec assets-source/blender/m2_200.blend --python-exit-code 1 -P tools/export_m2.py"""
from collections import defaultdict
import json
import math
from pathlib import Path
import sys

import bpy
from mathutils import Matrix

sys.path.insert(0, str(Path(__file__).resolve().parent / "blender"))
from hbm_meshframes import animation_cycle, compact_animation


ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/hbm_ntm_rebirth"
MODELS = ASSETS / "models/weapons"
TEXTURES = ASSETS / "textures/models/weapons"
C = Matrix(((1, 0, 0, 0), (0, 0, 1, 0), (0, -1, 0, 0), (0, 0, 0, 1)))
INV_C = C.inverted()
EQUIP, MAIN = bpy.data.scenes[:2]


def activate(scene):
    bpy.context.window.scene = scene
    assert scene.render.fps == 60 and scene.render.fps_base == 1
    scene.frame_set(1)
    return [o for o in scene.objects if o.type == 'ARMATURE']


def bones(rigs):
    return {b.name: o.matrix_world @ b.matrix for o in rigs for b in o.pose.bones}


def parents(rigs):
    return {b.name: b.parent.name if b.parent else o.parent_bone
            for o in rigs for b in o.pose.bones if b.parent or o.parent_bone}


def number(x):
    return f"{x:.7f}".rstrip("0").rstrip(".") if abs(x) >= 0.00000005 else "0"


def geometry():
    tables = {tag: {} for tag in ('v', 'vt', 'vn')}
    groups = defaultdict(list)
    graph = bpy.context.evaluated_depsgraph_get()

    def index(tag, vector):
        table = tables[tag]
        return table.setdefault(" ".join(map(number, vector)), len(table) + 1)

    for obj in sorted(MAIN.objects, key=lambda o: o.name):
        if obj.type != 'MESH':
            continue
        assert obj.parent_type == 'BONE' and not obj.modifiers
        bone = obj.parent_bone
        brass = 'Brass cartridge' in obj.active_material.name
        assert brass == bone.startswith("Round_")
        target = groups["brass" if brass else "steel", bone]
        ev = obj.evaluated_get(graph)
        mesh = ev.data
        transform = C @ ev.matrix_world
        assert transform.determinant() > 0
        normal = transform.to_3x3().inverted().transposed()
        mesh.calc_loop_triangles()
        vertices = [index("v", transform @ v.co) for v in mesh.vertices]
        corners = []
        for loop, tex, n in zip(mesh.loops, mesh.uv_layers.active.data, mesh.corner_normals, strict=True):
            uv = index("vt", tex.uv)
            vn = index("vn", (normal @ n.vector).normalized())
            corners.append(f"{vertices[loop.vertex_index]}/{uv}/{vn}")
        target.extend("f " + " ".join(corners[i] for i in tri.loops) for tri in mesh.loop_triangles)

    assert len(groups) == 40 and sum(map(len, groups.values())) == 29996
    parts = []
    with (MODELS / "m2_200.obj").open("w", encoding="ascii", newline="\n") as out:
        for kind, table in tables.items():
            for value in table:
                print(kind, value, file=out)
        for (material, bone), faces in sorted(groups.items(), reverse=True):
            print("g", bone, file=out)
            print(*faces, sep="\n", file=out)
            parts.append(dict(name=bone, bus=bone, material=material, visible=[[0, True]]))
    materials = {}
    for kind, name, label in (("steel", "m2_200", "steel"), ("brass", "m2_cartridge", "brass cartridge")):
        path = TEXTURES / (name + ".png")
        data = bpy.data.images["M2 | Pixel " + label].packed_file.data
        assert data.startswith(b"\x89PNG")
        path.write_bytes(data)
        state = dict(texture="hbm_ntm_rebirth:" + path.relative_to(ASSETS).as_posix(),
                     emissive=False, translucent=False)
        materials[kind] = dict(frames=[[0, state]])
    return materials, parts


def smooth(x):
    x = max(0, min(1, x))
    return x * x * (3 - 2 * x)


def camera(scene, f, rest):
    # Keep the service closeups, blend away the presentation camera between clips.
    # Both reloads share the same Load action. Only the first ends at the hip.
    world, lens = scene.camera.matrix_world.copy(), scene.camera.data.lens
    if scene == MAIN and f >= 780:
        scene.frame_set(int(f - 479))
        world, lens = scene.camera.matrix_world.copy(), scene.camera.data.lens
        f -= 479
    blend, hip = 1, 0
    if scene == EQUIP:
        hip = smooth((f - 50) / 23)
    elif 215 <= f <= 478 or 495 <= f <= 651 or 667 <= f <= 779:
        first, last = (215, 478) if f <= 478 else (495, 651) if f <= 651 else (667, 957)
        blend = smooth((f - first) / 18) * smooth((last - f) / 15)
        hip = 1 - smooth((f - first) / 20) * smooth((last - f) / 25)
    elif 98 <= f <= 132:
        blend = smooth((132 - f) / 10)
        hip = smooth((f - 98) / 34)
    elif f <= 46:
        hip = 1 - smooth((f - 4) / 38)
    else:
        blend = 0
        hip = 1
    view = rest.lerp(world, blend).inverted() @ INV_C
    return view, (36 + (lens - 36) * blend, hip, 0, 0, 0, 0)


def sample_frames():
    yield 1
    yield from range(4, 47)
    yield from fire_frames(55, 1)
    yield from range(98, 133)
    yield from fire_frames(145, 9)
    yield from range(215, 479)
    yield from range(495, 652)
    yield from range(667, 958)


def fire_frames(first, shots):
    # Retain the last feed position until the instantaneous reset at exactly 100 ms.
    phases = sorted({i / 4 for i in range(24)} | {0.8, 1.7, 4.4, 5.2})
    for shot in range(shots):
        for phase in phases:
            yield first + shot * 6 + phase
    yield first + shots * 6 - .001
    yield first + shots * 6


def curve(samples, axis, precision):
    # Remove constant spans and linear points within tolerance. Two keys at the same
    # millisecond encode Blender's discontinuous feed resets without a reverse tween.
    keys = []
    for t, values in samples:
        value = round(values[axis], precision)
        if abs(value) <= 2 * 10 ** -precision:
            value = 0
        if len(keys) >= 2:
            (a, x), (b, y) = keys[-2:]
            if a < b < t and abs(x + (value - x) * (b - a) / (t - a) - y) < 10 ** -precision:
                keys.pop()
        if not keys or keys[-1] != (t, value):
            keys.append((t, value))
    if all(x == 0 for _, x in keys):
        return []
    result, previous = [], 0
    for t, value in keys:
        # Spell out the BusAnimation defaults so the shared lossless packer
        # can distinguish linear tracks from tracks with custom interpolation.
        result.append([value, t - previous, "LINEAR", "AUTO"])
        previous = t
    return result


def export():
    rigs = activate(MAIN)
    base = bones(rigs)
    hierarchy = parents(rigs)
    assert len(base) == 42
    rest = MAIN.camera.matrix_world.copy()
    materials, parts = geometry()
    samples = defaultdict(list)
    prev = {}
    for scene, frames, offset in ((MAIN, sample_frames(), 0), (EQUIP, range(1, 74), 1000)):
        rigs = activate(scene)
        assert parents(rigs) == hierarchy
        for frame in frames:
            scene.frame_set(int(frame), subframe=frame % 1)
            time = round((frame + offset - 1) * 1000 / 60)
            world = bones(rigs)
            matrices = {}
            for name, matrix in world.items():
                # Vertices are in a common bind pose. Composing these deltas from
                # root to leaf lets the sight and belt run on independent clocks.
                if name in hierarchy:
                    parent = hierarchy[name]
                    matrix = base[parent] @ world[parent].inverted() @ matrix
                matrices[name] = C @ matrix @ base[name].inverted() @ INV_C
            matrices["View"], lens = camera(scene, frame, rest)
            samples["Lens"].append((time, lens))
            for name, delta in matrices.items():
                assert max(abs(v - 1) for v in delta.to_scale()) < .0001, (name, frame)
                rotation = delta.to_euler("ZYX", prev[name]) if name in prev else delta.to_euler("ZYX")
                prev[name] = rotation
                values = (*delta.translation, *map(math.degrees, rotation))
                samples[name].append((time, values))
    cycle = {}
    for name, data in samples.items():
        bus = {}
        for i, axis in enumerate("xyzxyz"):
            values = curve(data, i, 5 if i < 3 else 4)
            if values:
                bus.setdefault("location" if i < 3 else "rotation_euler", {})[axis] = values
        cycle[name] = bus
    animation = MODELS / "animations/m2_200.json"
    animation.parent.mkdir(exist_ok=True)
    timeline = compact_animation(dict(anim=dict(Cycle=cycle)))
    if animation_cycle(timeline) != cycle:
        raise ValueError("M2 animation failed lossless track round-trip")
    animation.write_text(json.dumps(timeline, separators=(",", ":")) + "\n", encoding="ascii", newline="\n")
    manifest = dict(model="hbm_ntm_rebirth:models/weapons/m2_200.obj",
                    animation="hbm_ntm_rebirth:models/weapons/animations/m2_200.json",
                    duration_ms=time, rigid_item=True, parents=hierarchy, materials=materials, parts=parts)
    (MODELS / "m2_200.scene.json").write_text(json.dumps(manifest, indent=2) + "\n", encoding="ascii")
    print(f"Exported {len(parts)} OBJ groups and {len(cycle)} buses at {len(samples['Pose'])} sample times.")


if __name__ == "__main__":
    export()
