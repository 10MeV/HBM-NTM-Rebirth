"""Stage a verified Cycle or HMF2 conversion without modifying the original assets."""
import argparse
import json
from pathlib import Path
import sys

from compare_model_jars import TOOLS, compare_cycle, expanded_timeline


def prepare_cycle(codec, source, output):
    data = source.read_bytes()
    doc = expanded_timeline(data)
    for props in doc["anim"]["Cycle"].values():
        for axes in props.values():
            for keys in axes.values():
                for key in keys:
                    if len(key) == 2:
                        key.extend(["LINEAR", "AUTO"])
    packed = codec.compact_animation(doc)
    candidate = (json.dumps(packed, separators=(",", ":"), allow_nan=False) + "\n").encode("utf8")
    print(compare_cycle(data, candidate))
    if candidate == data:
        print(f"{source}: already identical, no output needed")
        return
    output.parent.mkdir(parents=True, exist_ok=True)
    with output.open("xb") as file:
        file.write(candidate)
    print(f"{output}: {len(data):,} -> {len(candidate):,} bytes")


def prepare_mesh(codec, scene, output):
    text = scene.read_bytes()
    geometry = json.loads(text)["geometry"]
    mesh = scene.with_name(scene.name.removesuffix(".scene.json") + ".meshframes")
    if not scene.name.endswith(".scene.json") or geometry["resource"].split("/")[-1] != mesh.name:
        raise ValueError("Expected <name>.scene.json referencing its sibling <name>.meshframes")
    data = mesh.read_bytes()
    if geometry["format"] == codec.FORMAT and data.startswith(b"HMF3"):
        print(f"{mesh}: already HMF3, no output needed")
        return
    token = json.dumps(codec.DEFLATE_FORMAT).encode("ascii")
    if geometry["format"] != codec.DEFLATE_FORMAT or text.count(token) != 1:
        raise ValueError("Expected a single HMF2 format declaration")
    candidate = text.replace(token, json.dumps(codec.FORMAT).encode("ascii"))
    packed = codec.repack_v2(data)
    old = codec.decode(geometry, data)
    new = codec.decode(json.loads(candidate)["geometry"], packed)
    for i in range(geometry["state_count"]):
        if old(i) != new(i):
            raise ValueError(f"Mesh state {i} changed")
    output.mkdir(parents=True, exist_ok=False)
    for name, content in ((mesh.name, packed), (scene.name, candidate)):
        with (output / name).open("xb") as file:
            file.write(content)
    print(f"{output}: {geometry['state_count']:,} states OK, {len(data):,} -> {len(packed):,} bytes")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("mode", choices=["cycle", "hmf2"])
    parser.add_argument("source", type=Path, help="Cycle JSON or HMF2 scene JSON")
    parser.add_argument("output", type=Path, help="New file for cycle, new directory for hmf2")
    args = parser.parse_args()
    sys.path.insert(0, str(TOOLS / "blender"))
    try:
        import hbm_meshframes as codec
    except ImportError as error:
        parser.error(f"{error}. Use Blender's Python with NumPy and tools/blender/hbm_meshframes.py.")
    try:
        if args.output.exists():
            raise FileExistsError(f"Choose a new output path: {args.output}")
        operation = prepare_cycle if args.mode == "cycle" else prepare_mesh
        operation(codec, args.source, args.output)
    except (OSError, ValueError, TypeError, KeyError, IndexError, OverflowError) as error:
        parser.exit(1, f"FAILED: {args.source}: {error}\n")


if __name__ == "__main__":
    main()
