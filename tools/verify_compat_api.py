"""Check public JVM linkage against pre-refactor class files, including inherited members.

Usage: python tools/verify_compat_api.py BEFORE_CLASSES AFTER_CLASSES
The baseline is external evidence, never reconstructed from the implementation under test.
"""
import argparse
from pathlib import Path


def read_class(path):
    data = memoryview(path.read_bytes())
    offset = 0

    def take(count):
        nonlocal offset
        result = data[offset:offset + count]
        offset += count
        return result

    def number(count):
        return int.from_bytes(take(count), "big")

    if number(4) != 0xCAFEBABE:
        raise ValueError(f"Invalid class file: {path}")
    take(4)
    cp = [None] * number(2)
    index = 1
    while index < len(cp):
        tag = number(1)
        if tag == 1:
            cp[index] = bytes(take(number(2))).decode("utf-8", errors="replace")
        elif tag in (7, 8, 16, 19, 20):
            cp[index] = number(2)
        elif tag in (3, 4, 9, 10, 11, 12, 17, 18):
            take(4)
        elif tag in (5, 6):
            take(8)
            index += 1
        elif tag == 15:
            take(3)
        else:
            raise ValueError(f"Unknown constant pool tag {tag}: {path}")
        index += 1
    flags = number(2)
    name = cp[cp[number(2)]]
    parent = number(2)
    parent = cp[cp[parent]] if parent else None
    interfaces = [cp[cp[number(2)]] for _ in range(number(2))]

    def members():
        result = {}
        for _ in range(number(2)):
            access, member_name, descriptor = number(2), cp[number(2)], cp[number(2)]
            for _ in range(number(2)):
                take(2)
                take(number(4))
            result[(member_name, descriptor)] = access
        return result

    return {"name": name, "flags": flags, "parent": parent, "interfaces": interfaces,
            "fields": members(), "methods": members()}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("before", type=Path)
    parser.add_argument("after", type=Path)
    args = parser.parse_args()
    cache = {}

    def after(name):
        if name not in cache:
            path = args.after / (name + ".class")
            cache[name] = read_class(path) if path.is_file() else None
        return cache[name]

    def resolve(name, kind, key):
        cls = after(name)
        if not cls:
            return None
        if key in cls[kind]:
            return cls[kind][key]
        if key[0] == "<init>":
            return None
        for base in [cls["parent"], *cls["interfaces"]]:
            found = resolve(base, kind, key) if base else None
            if found is not None:
                return found
        return None

    names = ["InventoryUtil", "ItemStackUtil", "ChunkShapeHelper", "LootGenerator", "ChatBuilder",
             "NoteBuilder", "SubChunkKey", "SubChunkSnapshot", "ContaminationUtil", "MobUtil", "CompatEnergyControl"]
    targets = [f"{prefix}/{name}" for prefix in ["com/hbm/util", "com/hbm/ntm/util"] for name in names]
    targets += [p.relative_to(args.before).as_posix()[:-6]
                for p in (args.before / "com/hbm/ntm/client/screen").glob("*RecipeSelectorScreen.class")]
    failures, checked = [], 0
    for name in targets:
        old = read_class(args.before / (name + ".class"))
        new = after(name)
        if new is None:
            failures.append(f"Missing class: {name}")
            continue
        for kind in ["fields", "methods"]:
            for key, access in old[kind].items():
                if not access & 1:  # public API; private implementation relocation is intentional
                    continue
                checked += 1
                current = resolve(name, kind, key)
                if current is None or not current & 1 or bool(current & 8) != bool(access & 8):
                    failures.append(f"Public linkage changed: {name} {kind} {key}")
        # Public nested enum identities and constructors must also remain loadable.
        for nested in (args.before / name).parent.glob(Path(name).name + "$*.class"):
            cls = read_class(nested)
            if cls["flags"] & 1 and not (args.after / (cls["name"] + ".class")).exists():
                failures.append(f"Missing public nested type: {cls['name']}")
    if failures:
        raise AssertionError("\n".join(failures))
    print(f"Verified {checked:,} original public JVM members across {len(targets)} compatibility/selector classes.")


if __name__ == "__main__":
    main()
