"""Manage source resource deduplication without changing any runtime path or byte.

deduplicate: fold identical stored assets into the versioned alias manifest.
verify: validate sources and, optionally, processed resources or a release jar.
detach PATH: restore one alias as an independently editable source file.
"""
import argparse
import copy
import hashlib
import json
import lzma
import os
import tempfile
from collections import defaultdict
from pathlib import Path, PurePosixPath
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
RESOURCES = ROOT / "src/main/resources"
MANIFEST = ROOT / "src/main/resource-aliases.json"
PACKED_ROOT = "META-INF/hbm-models/"


def digest(content):
    return hashlib.sha256(content).hexdigest()


def resource_path(name):
    path = PurePosixPath(name)
    if (not name.startswith("assets/") or path.is_absolute() or "\\" in name
            or any(part in ("", ".", "..") for part in name.split("/"))):
        raise ValueError(f"Invalid asset path: {name}")
    result = RESOURCES.joinpath(*path.parts).resolve()
    if not result.is_relative_to(RESOURCES.resolve()):
        raise ValueError(f"Asset path escapes resources: {name}")
    return result


def read_manifest(allow_materialized=False):
    manifest = json.loads(MANIFEST.read_text(encoding="utf-8")) if MANIFEST.exists() else {"version": 1, "groups": []}
    if manifest["version"] != 1:
        raise ValueError("Unsupported resource-alias version")
    names, sources = set(), set()
    for group in manifest["groups"]:
        source = group["source"]
        if source in sources or not group["aliases"]:
            raise ValueError(f"Invalid alias group: {source}")
        sources.add(source)
        data = resource_path(source).read_bytes()
        if digest(data) != group["sha256"]:
            raise ValueError(f"Canonical asset hash changed: {source}")
        for alias in group["aliases"]:
            if alias in names or alias == source or (resource_path(alias).exists() and not allow_materialized):
                raise ValueError(f"Repeated or materialized alias: {alias}")
            names.add(alias)
    if sources & names:
        raise ValueError("Alias chains are not supported")
    packed = manifest.get("packed", [])
    if not isinstance(packed, list) or not all(isinstance(name, str) for name in packed) or len(set(packed)) != len(packed):
        raise ValueError("Invalid packed model list")
    for name in packed:
        if name in names or name in sources or not resource_path(name).is_file():
            raise ValueError(f"Packed models must be independent physical resources: {name}")
    return manifest


def write_bytes_atomic(path, data):
    """Leave the previous file intact if writing or replacing its successor fails."""
    path.parent.mkdir(parents=True, exist_ok=True)
    descriptor, temporary_name = tempfile.mkstemp(prefix=".hbm-resource-", dir=path.parent)
    temporary = Path(temporary_name)
    try:
        with os.fdopen(descriptor, "wb") as output:
            output.write(data)
        os.replace(temporary, path)
    finally:
        temporary.unlink(missing_ok=True)


def write_manifest(manifest):
    manifest["groups"].sort(key=lambda g: g["source"])
    content = (json.dumps(manifest, indent=2, ensure_ascii=False) + "\n").encode("utf-8")
    write_bytes_atomic(MANIFEST, content)
    return content


def deduplicate():
    manifest = read_manifest(allow_materialized=True)
    restored = []
    for group in manifest["groups"]:
        canonical = resource_path(group["source"]).read_bytes()
        for alias in group["aliases"]:
            path = resource_path(alias)
            if path.exists():
                if path.read_bytes() != canonical:
                    raise ValueError(f"Materialized alias differs; detach it before deduplication: {alias}")
                restored.append((path, canonical))
    restored_paths = {path for path, _ in restored}
    # These sources have their own lossless representation in the release jar.
    restored_paths.update(resource_path(name) for name in manifest.get("packed", []))
    by_hash = defaultdict(list)
    for path in sorted((RESOURCES / "assets").rglob("*")):
        if path.is_file():
            if path in restored_paths:
                continue
            data = path.read_bytes()
            by_hash[digest(data)].append(path.relative_to(RESOURCES).as_posix())
    existing = {g["sha256"]: g for g in manifest["groups"]}
    removals, saved = list(restored), sum(len(data) for _, data in restored)
    for sha, paths in by_hash.items():
        if sha in existing:
            group = existing[sha]
            aliases = [p for p in paths if p != group["source"]]
        elif len(paths) > 1:
            source = min(paths, key=lambda p: (len(PurePosixPath(p).parts), len(p), p))
            group = {"source": source, "sha256": sha, "aliases": []}
            manifest["groups"].append(group)
            aliases = [p for p in paths if p != source]
        else:
            continue
        source_data = resource_path(group["source"]).read_bytes()
        for alias in aliases:
            path = resource_path(alias)
            if path.read_bytes() != source_data:
                raise ValueError(f"Asset changed during scan: {alias}")
            removals.append((path, source_data))
            saved += len(source_data)
        group["aliases"] = sorted(group["aliases"] + aliases)
    # Persist the complete recovery map before removing any verified duplicate.
    # Recheck each individual path immediately before removal; no recursive deletion.
    write_manifest(manifest)
    for path, expected in removals:
        if path.read_bytes() != expected:
            raise ValueError(f"Asset changed before removal: {path}")
        path.unlink()
    print(f"Deduplicated {len(removals)} files, {saved:,} source bytes; aliases retain all original paths.")


def unpack_model(archive, path, size):
    decoder = lzma.LZMADecompressor(format=lzma.FORMAT_XZ, memlimit=1024 * 1024)
    try:
        data = decoder.decompress(archive.read(path), max_length=size + 1)
    except lzma.LZMAError as exc:
        raise ValueError(f"Invalid packed model: {path}") from exc
    if not decoder.eof or decoder.unused_data:
        raise ValueError(f"Invalid packed model size or trailing data: {path}")
    return data


def verify(output, jar, baseline):
    manifest = read_manifest()
    expected = {}
    for path in RESOURCES.rglob("*"):
        if path.is_file():
            data = path.read_bytes()
            expected[path.relative_to(RESOURCES).as_posix()] = {"sha256": digest(data), "bytes": len(data)}
    for group in manifest["groups"]:
        entry = expected[group["source"]]
        for alias in group["aliases"]:
            expected[alias] = entry
    # OBJ views share geometry but preserve their complete original resource bytes.
    # Import lazily so standalone alias fixtures retain their isolated roots.
    views_file = ROOT / "src/main/obj-model-views.json"
    model_views = None
    if views_file.exists():
        import obj_model_views as model_views
        model_views.ROOT = ROOT
        model_views.RESOURCES = RESOURCES
        model_views.MANIFEST = views_file
        for view in model_views.read_manifest()["views"]:
            data = model_views.project(view, model_views.checked_path(view["source"]).read_bytes())
            expected[view["resource"]] = {"sha256": digest(data), "bytes": len(data)}
    if baseline:
        before = json.loads(baseline.read_text(encoding="utf-8"))
        if expected != before:
            delta = [p for p in before.keys() | expected.keys() if before.get(p) != expected.get(p)]
            raise ValueError(f"Baseline resource mismatch ({len(delta)} paths): {delta[:20]}")
    if output or jar:
        archive = ZipFile(jar) if jar else None
        try:
            packed_aliases = {}
            packed_views = {}
            packed_models = {}
            if archive and "META-INF/hbm-obj-model-views.json" in archive.namelist():
                packed_views = {v["resource"]: v for v in json.loads(
                    archive.read("META-INF/hbm-obj-model-views.json"))["views"]}
                if model_views is None or list(packed_views.values()) != model_views.read_manifest()["views"]:
                    raise ValueError("Release OBJ model views differ from source")
            if archive and "META-INF/hbm-resource-aliases.json" in archive.namelist():
                packed_manifest = json.loads(archive.read("META-INF/hbm-resource-aliases.json"))
                runtime_groups = [{**group, "aliases": [alias for alias in group["aliases"]
                                                        if not alias.endswith(".mcmeta")]}
                                  for group in manifest["groups"]]
                runtime_manifest = {"version": 1, "groups": [g for g in runtime_groups if g["aliases"]]}
                if "packed" in manifest:
                    runtime_manifest["packed"] = manifest["packed"]
                if packed_manifest != runtime_manifest:
                    raise ValueError("Release resource alias manifest differs from source")
                packed_models = {name: PACKED_ROOT + name + ".xz" for name in manifest.get("packed", [])}
                payloads = [info.filename for info in archive.infolist()
                            if info.filename.startswith(PACKED_ROOT) and not info.is_dir()]
                if sorted(payloads) != sorted(packed_models.values()):
                    raise ValueError("Release packed model entries differ from source")
                packed_aliases = {alias: group["source"] for group in packed_manifest["groups"]
                                  for alias in group["aliases"]}
                overlap = (packed_aliases.keys() | packed_models.keys()) & set(archive.namelist())
                if overlap:
                    raise ValueError(f"Release still contains physical resource aliases: {sorted(overlap)[:20]}")
            for name, entry in expected.items():
                # This is the sole templated resource in the Gradle pipeline.
                if name == "META-INF/mods.toml":
                    continue
                if name in packed_models:
                    data = unpack_model(archive, packed_models[name], entry["bytes"])
                elif name in packed_views:
                    if name in archive.namelist():
                        raise ValueError(f"Release duplicates model geometry: {name}")
                    view = packed_views[name]
                    data = model_views.project(view, archive.read(view["source"]))
                else:
                    data = archive.read(packed_aliases.get(name, name)) if archive else (output / name).read_bytes()
                if len(data) != entry["bytes"] or digest(data) != entry["sha256"]:
                    raise ValueError(f"Output resource bytes differ: {name}")
            if output:
                actual = {p.relative_to(output).as_posix() for p in output.rglob("*") if p.is_file()}
                if actual != expected.keys():
                    raise ValueError(f"Output resource path set differs: {sorted(actual ^ expected.keys())[:20]}")
        finally:
            if archive:
                archive.close()
    print(f"Verified {len(expected):,} resource paths, {sum(e['bytes'] for e in expected.values()):,} bytes; "
          f"{sum(len(g['aliases']) for g in manifest['groups']):,} aliases.")


def detach(name):
    manifest = read_manifest(allow_materialized=True)
    for group in manifest["groups"]:
        if name in group["aliases"]:
            target = resource_path(name)
            target.parent.mkdir(parents=True, exist_ok=True)
            if not target.exists():
                write_bytes_atomic(target, resource_path(group["source"]).read_bytes())
            group["aliases"].remove(name)
            if not group["aliases"]:
                manifest["groups"].remove(group)
            write_manifest(manifest)
            return
        if name == group["source"]:
            # Keep the other paths bound to their original bytes when only the
            # stored source path is being edited independently.
            promoted = group["aliases"].pop(0)
            target = resource_path(promoted)
            target.parent.mkdir(parents=True, exist_ok=True)
            data = resource_path(name).read_bytes()
            if target.exists() and target.read_bytes() != data:
                raise ValueError(f"Cannot promote a divergent materialized alias: {promoted}")
            write_bytes_atomic(target, data)
            group["source"] = promoted
            if not group["aliases"]:
                manifest["groups"].remove(group)
            write_manifest(manifest)
            return
    raise ValueError(f"Not an alias: {name}")


class ResourceSources:
    """Logical source paths for resource-generation tools, with copy-on-write edits.

    An edit to one texture/model never changes another path merely because they
    happened to have identical bytes when the source tree was deduplicated.
    """

    def __init__(self):
        self._manifest_bytes = MANIFEST.read_bytes() if MANIFEST.exists() else None
        self.manifest = read_manifest()
        self._check_manifest()
        self._index()
        self.model_views = None
        model_manifest = ROOT / "src/main/obj-model-views.json"
        self._model_manifest = model_manifest
        self._model_manifest_bytes = model_manifest.read_bytes() if model_manifest.exists() else None
        self.models = {}
        if self._model_manifest_bytes is not None:
            import obj_model_views
            self.model_views = obj_model_views
            self.model_views.ROOT = ROOT
            self.model_views.RESOURCES = RESOURCES
            self.model_views.MANIFEST = model_manifest
            self.models = {v["resource"]: v for v in self.model_views.read_manifest()["views"]}

    def _check_manifest(self):
        current = MANIFEST.read_bytes() if MANIFEST.exists() else None
        if current != self._manifest_bytes:
            raise ValueError("Resource alias manifest changed during generation; reopen ResourceSources before editing")

    def _index(self):
        self.groups = {}
        for group in self.manifest["groups"]:
            for name in [group["source"], *group["aliases"]]:
                self.groups[name] = group

    @staticmethod
    def _name(path):
        return path.resolve().relative_to(RESOURCES.resolve()).as_posix()

    def paths(self, directory, pattern):
        names = {p.relative_to(RESOURCES).as_posix() for p in RESOURCES.rglob("*") if p.is_file()}
        names.update(self.groups)
        names.update(self.models)
        return [resource_path(name) for name in sorted(names)
                if PurePosixPath(name).parent.as_posix() == directory and PurePosixPath(name).match(pattern)]

    def read_bytes(self, path):
        name = self._name(path)
        if name in self.models:
            view = self.models[name]
            return self.model_views.project(view, resource_path(view["source"]).read_bytes())
        group = self.groups.get(name)
        source = resource_path(group["source"]) if group else path
        return source.read_bytes()

    def write_bytes(self, path, data):
        self._check_manifest()
        name = self._name(path)
        if name in self.models or any(v["source"] == name for v in self.models.values()):
            if self._model_manifest.read_bytes() != self._model_manifest_bytes:
                raise ValueError("Model views changed during generation; reopen ResourceSources")
            if self.read_bytes(path) == data:
                return
            self.model_views.detach(name)
            self.models = {v["resource"]: v for v in self.model_views.read_manifest()["views"]}
            self._model_manifest_bytes = self._model_manifest.read_bytes()
        group = self.groups.get(name)
        if group:
            original = resource_path(group["source"]).read_bytes()
            if digest(original) != group["sha256"]:
                raise ValueError(f"Shared resource changed during generation: {group['source']}")
            if data == original:
                return
            # Work on a new mapping until both the resource and manifest commit.
            # A failed write must leave this instance retryable as well as retain
            # the old on-disk logical tree.
            updated = copy.deepcopy(self.manifest)
            next_group = next(entry for entry in updated["groups"] if entry["source"] == group["source"])
            promoted_path = None
            if name == group["source"]:
                promoted = next_group["aliases"].pop(0)
                target = resource_path(promoted)
                if target.exists():
                    raise ValueError(f"Alias materialized during generation: {promoted}")
                promoted_path = target
                next_group["source"] = promoted
            else:
                if path.exists():
                    raise ValueError(f"Alias materialized during generation: {name}")
                next_group["aliases"].remove(name)
            if not next_group["aliases"]:
                updated["groups"].remove(next_group)
            written = False
            try:
                if promoted_path is not None:
                    write_bytes_atomic(promoted_path, original)
                write_bytes_atomic(path, data)
                written = True
                self._check_manifest()
                committed = write_manifest(updated)
            except (OSError, ValueError):
                # Restore only our own completed writes. If another writer has
                # changed a path meanwhile, preserve it for explicit recovery.
                if written and path.read_bytes() == data:
                    if name == group["source"]:
                        write_bytes_atomic(path, original)
                    else:
                        path.unlink()
                if promoted_path is not None and promoted_path.exists() and promoted_path.read_bytes() == original:
                    promoted_path.unlink()
                raise
            self.manifest = updated
            self._manifest_bytes = committed
            self._index()
        else:
            write_bytes_atomic(path, data)

    def write_text(self, path, text, encoding="utf-8"):
        # Match Path.write_text's platform-default newline translation, so an
        # existing generator produces the same bytes before and after adoption.
        self.write_bytes(path, text.replace("\n", os.linesep).encode(encoding))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)
    sub.add_parser("deduplicate")
    check = sub.add_parser("verify")
    check.add_argument("--output", type=Path)
    check.add_argument("--jar", type=Path)
    check.add_argument("--baseline", type=Path)
    sub.add_parser("detach").add_argument("path")
    args = parser.parse_args()
    if args.command == "deduplicate":
        deduplicate()
    elif args.command == "detach":
        detach(args.path)
    else:
        verify(args.output, args.jar, args.baseline)
