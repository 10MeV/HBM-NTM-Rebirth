"""Read-only comparison of selected independent HBM model resources in two release JARs.

Positional assets require identical decoded bytes. Pass --cycle PATH for an
ObjAnimatedScene timeline whose representation was intentionally changed.
"""
import argparse
from collections import Counter
import json
import math
from pathlib import Path
import struct
import sys
from zipfile import BadZipFile, ZipFile

TOOLS = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(TOOLS))
from resource_aliases import PACKED_ROOT, unpack_model

MANIFEST = "META-INF/hbm-resource-aliases.json"


def read_assets(jar, names):
    with ZipFile(jar) as archive:
        counts = Counter(archive.namelist())
        if counts[MANIFEST] > 1:
            raise ValueError(f"{jar}: duplicate {MANIFEST}")
        packed = Counter(json.loads(archive.read(MANIFEST)).get("packed", []) if counts[MANIFEST] else [])
        for name in names:
            payload = PACKED_ROOT + name + ".xz"
            if counts[name] + counts[payload] != 1 or counts[payload] != packed[name]:
                raise ValueError(f"{jar}: missing, duplicate or incorrectly registered resource: {name}")
            entry = archive.getinfo(payload if packed[name] else name)
            # These are trusted local builds. The source tree can be a third revision.
            data = unpack_model(archive, payload, sys.maxsize - 1) if packed[name] else archive.read(name)
            yield entry.compress_size, data


def expanded_timeline(data):
    """Decode the shared tracks using the same codec as the exporters."""
    sys.path.insert(0, str(TOOLS / "blender"))
    try:
        from hbm_meshframes import animation_cycle
    except ImportError as error:
        raise ValueError("--cycle needs tools/blender/hbm_meshframes.py and NumPy. "
                         "Use Blender's Python.") from error
    finally:
        sys.path.pop(0)
    # Gson reads a literal -0 as a negative double, whereas int("-0") loses the sign.
    root = json.loads(data, parse_int=lambda s: -0.0 if s == "-0" else int(s))
    if "tracks" in root:
        for i, track in enumerate(root["tracks"]):
            if isinstance(track, dict):
                value = 0
                for delta in track["delta_1e8"]:
                    if type(delta) is not int or abs(value + delta) > 2**53:
                        raise ValueError(f"Invalid integer delta in track {i}")
                    value += delta
        for props in root["anim"]["Cycle"].values():
            for axes in props.values():
                for i in axes.values():
                    if type(i) is not int or not 0 <= i < len(root["tracks"]):
                        raise ValueError(f"Invalid track index {i}")
    root["anim"]["Cycle"] = animation_cycle(root)
    root.pop("tracks", None)
    return root


def key_signature(key):
    # LegacyBusAnimationLoader.loadKeyframe supplies these two defaults.
    value, ms, *tail = key
    if type(value) not in (int, float) or not math.isfinite(value):
        raise ValueError(f"Invalid key value {value}")
    if type(ms) is not int or not 0 <= ms <= 2**31 - 1:
        raise ValueError(f"Invalid key duration {ms}")
    if len(tail) < 2:
        tail.extend(["LINEAR", "AUTO"][len(tail):])
    return struct.pack(">d", value), ms, json.dumps(tail, allow_nan=False)


def compare_cycle(before, after):
    meta_a, meta_b = expanded_timeline(before), expanded_timeline(after)
    a, b = meta_a["anim"].pop("Cycle"), meta_b["anim"].pop("Cycle")
    if json.dumps(meta_a, allow_nan=False) != json.dumps(meta_b, allow_nan=False) or list(a) != list(b):
        raise ValueError("Animation metadata or bus order changed")
    axes = keys = zeros = 0
    for bus, props in a.items():
        if list(props) != list(b[bus]):
            raise ValueError(f"{bus}: channel layout changed")
        for prop, channels in props.items():
            other = b[bus][prop]
            if list(channels) != list(other):
                raise ValueError(f"{bus}/{prop}: axis layout changed")
            for axis, original in channels.items():
                label = f"{bus}/{prop}/{axis}"
                if len(original) != len(other[axis]):
                    raise ValueError(f"{label}: key count changed")
                axes += 1
                for i, key in enumerate(original):
                    if key_signature(key) != key_signature(other[axis][i]):
                        raise ValueError(f"{label}: changed key {i}")
                    keys += 1
                    zeros += key[1] == 0
    return f"Cycle OK ({len(a)} buses, {axes} axes, {keys} keys, {zeros} zero-duration)"


def sizes(label, old, new):
    saving = f"{(old - new) / old:.2%}" if old else "n/a"
    print(f"{label}: {old:,} -> {new:,} B, saved {old - new:,} B ({saving})")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("before", type=Path)
    parser.add_argument("after", type=Path)
    parser.add_argument("assets", nargs="*", metavar="ASSET")
    parser.add_argument("--cycle", action="append", default=[], metavar="PATH",
                        help="Compare expanded Cycle keys using the local Blender codec (repeatable)")
    args = parser.parse_args()
    paths = args.assets + args.cycle
    if not paths or len(set(paths)) != len(paths) or any(not p.startswith("assets/") for p in paths):
        parser.error("Supply one or more distinct assets/... paths, each only once")
    old_bytes = new_bytes = 0
    old = read_assets(args.before, paths)
    new = read_assets(args.after, paths)
    try:
        for name in paths:
            n, a = next(old)
            m, b = next(new)
            if name in args.cycle:
                result = compare_cycle(a, b)
            elif a == b:
                result = "byte-identical"
            else:
                raise ValueError("decoded bytes changed")
            sizes(f"{name} [{result}]", n, m)
            old_bytes += n
            new_bytes += m
    except (KeyError, IndexError, TypeError, ValueError, OverflowError, OSError, BadZipFile, struct.error) as error:
        parser.exit(1, f"FAILED: {name}: {error}\n")
    finally:
        old.close()
        new.close()
    sizes("Selected ZIP entries", old_bytes, new_bytes)
    sizes("Entire JAR", args.before.stat().st_size, args.after.stat().st_size)


if __name__ == "__main__":
    main()
