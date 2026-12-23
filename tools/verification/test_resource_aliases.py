"""Exercise alias maintenance against disposable fixtures, never the real resource tree."""
import hashlib
import importlib.util
import json
import lzma
import sys
import tempfile
from pathlib import Path
from unittest.mock import patch
from zipfile import ZipFile

sys.dont_write_bytecode = True
spec = importlib.util.spec_from_file_location("resource_aliases", Path(__file__).parents[1] / "resource_aliases.py")
aliases = importlib.util.module_from_spec(spec)
spec.loader.exec_module(aliases)


def rejected(action, message):
    try:
        action()
    except ValueError:
        return
    raise AssertionError(message)


def packed_model_round_trip():
    with tempfile.TemporaryDirectory(prefix="hbm-packed-model-") as temp:
        aliases.ROOT = root = Path(temp)
        aliases.RESOURCES = root / "src/main/resources"
        aliases.MANIFEST = root / "src/main/resource-aliases.json"
        name = "assets/example/models/example.obj"
        other = "assets/example/models/sibling.obj"
        data = b"v 0.001 0 0\r\n"
        for path in (name, other):
            target = aliases.resource_path(path)
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(data)
        manifest = {"version": 1, "groups": [], "packed": [name]}
        aliases.write_manifest(manifest)
        aliases.deduplicate()
        assert aliases.read_manifest() == manifest
        archive = root / "models.jar"

        def verify(content, duplicate=False):
            with ZipFile(archive, "w") as jar:
                jar.writestr("META-INF/hbm-resource-aliases.json", json.dumps(manifest))
                jar.writestr(other, data)
                if content is not None:
                    jar.writestr(aliases.PACKED_ROOT + name + ".xz", content)
                if duplicate:
                    jar.writestr(name, data)
            aliases.verify(None, archive, None)

        def encode(raw):
            return lzma.compress(raw, filters=[{"id": lzma.FILTER_LZMA2, "dict_size": 512 * 1024}])

        payload = encode(data)
        verify(payload)
        for invalid in (None, payload[:-1], payload + b"extra", encode(data.upper()), encode(data * 2)):
            rejected(lambda: verify(invalid), "Missing, truncated or changed compressed model was accepted")
        rejected(lambda: verify(payload, duplicate=True), "Original path must be virtual in a packed jar")


def failed_writes_preserve_resources():
    for operation, failed_destination in [("alias", "resource"), ("alias", "manifest"),
                                          ("canonical", "resource"), ("canonical", "promotion"),
                                          ("canonical", "manifest"), ("independent", "resource")]:
        with tempfile.TemporaryDirectory(prefix="hbm-alias-failed-write-") as temp:
            aliases.ROOT = Path(temp)
            aliases.RESOURCES = aliases.ROOT / "src/main/resources"
            aliases.MANIFEST = aliases.ROOT / "src/main/resource-aliases.json"
            names = ["assets/example/source.bin", "assets/example/first.bin", "assets/example/second.bin"]
            source, first, second = map(aliases.resource_path, names)
            source.parent.mkdir(parents=True)
            source.write_bytes(b"original")
            independent = aliases.resource_path("assets/example/independent.bin")
            independent.write_bytes(b"independent original")
            aliases.write_manifest({"version": 1, "groups": [
                {"source": names[0], "aliases": names[1:], "sha256": aliases.digest(b"original")}]})
            tree = aliases.ResourceSources()
            target = {"alias": second, "canonical": source, "independent": independent}[operation]
            failed = {"resource": target, "manifest": aliases.MANIFEST, "promotion": first}[failed_destination]
            before = {p.relative_to(aliases.ROOT): p.read_bytes() for p in aliases.ROOT.rglob("*") if p.is_file()}
            replace = aliases.os.replace

            def fail_replace(old, destination):
                if Path(destination) == failed:
                    raise OSError("injected replacement failure")
                return replace(old, destination)

            with patch.object(aliases.os, "replace", fail_replace):
                try:
                    tree.write_bytes(target, b"new bytes")
                except OSError:
                    pass
                else:
                    raise AssertionError(f"Fault was not exercised: {operation}/{failed_destination}")
            after = {p.relative_to(aliases.ROOT): p.read_bytes() for p in aliases.ROOT.rglob("*") if p.is_file()}
            assert before == after, f"Failed {operation}/{failed_destination} must preserve all existing bytes/paths"
            for path in (source, first, second):
                assert tree.read_bytes(path) == b"original", "The original view must remain usable after failure"
                assert aliases.ResourceSources().read_bytes(path) == b"original", "Reopening must retain every alias"
            tree.write_bytes(target, b"retry succeeded")
            assert tree.read_bytes(target) == b"retry succeeded", "The same view must support retry"
            for path in (source, first, second):
                if path != target:
                    assert tree.read_bytes(path) == b"original", "Retry must preserve sibling resources"

    # A concurrent generator's independently materialized alias is never an
    # expendable promotion target for an existing ResourceSources instance.
    with tempfile.TemporaryDirectory(prefix="hbm-alias-promotion-conflict-") as temp:
        aliases.ROOT = Path(temp)
        aliases.RESOURCES = aliases.ROOT / "src/main/resources"
        aliases.MANIFEST = aliases.ROOT / "src/main/resource-aliases.json"
        source = aliases.resource_path("assets/example/source.bin")
        sibling = aliases.resource_path("assets/example/sibling.bin")
        source.parent.mkdir(parents=True)
        source.write_bytes(b"original")
        aliases.write_manifest({"version": 1, "groups": [{"source": "assets/example/source.bin",
                               "aliases": ["assets/example/sibling.bin"], "sha256": aliases.digest(b"original")}]})
        tree = aliases.ResourceSources()
        sibling.write_bytes(b"independent edit")
        before_manifest = aliases.MANIFEST.read_bytes()
        rejected(lambda: tree.write_bytes(source, b"new"), "Promotion must not overwrite a materialized sibling")
        rejected(lambda: tree.write_bytes(sibling, b"new"), "An older view must not overwrite a materialized alias")
        assert sibling.read_bytes() == b"independent edit" and source.read_bytes() == b"original"
        assert aliases.MANIFEST.read_bytes() == before_manifest

    with tempfile.TemporaryDirectory(prefix="hbm-alias-stale-view-") as temp:
        aliases.ROOT = Path(temp)
        aliases.RESOURCES = aliases.ROOT / "src/main/resources"
        aliases.MANIFEST = aliases.ROOT / "src/main/resource-aliases.json"
        names = ["assets/example/source.bin", "assets/example/first.bin", "assets/example/second.bin"]
        source, first, second = map(aliases.resource_path, names)
        source.parent.mkdir(parents=True)
        source.write_bytes(b"original")
        aliases.write_manifest({"version": 1, "groups": [
            {"source": names[0], "aliases": names[1:], "sha256": aliases.digest(b"original")}]})
        first_view, stale_view = aliases.ResourceSources(), aliases.ResourceSources()
        first_view.write_bytes(first, b"first edit")
        before_manifest = aliases.MANIFEST.read_bytes()
        rejected(lambda: stale_view.write_bytes(second, b"second edit"), "A stale view must never restore removed aliases")
        assert aliases.MANIFEST.read_bytes() == before_manifest and not second.exists()
        assert aliases.ResourceSources().read_bytes(first) == b"first edit"
        fresh_view = aliases.ResourceSources()
        fresh_view.write_bytes(second, b"second edit")
        assert fresh_view.read_bytes(first) == b"first edit" and fresh_view.read_bytes(second) == b"second edit"


def main():
    with tempfile.TemporaryDirectory(prefix="hbm-resource-alias-test-") as temp:
        root = Path(temp)
        aliases.ROOT = root
        aliases.RESOURCES = root / "src/main/resources"
        aliases.MANIFEST = root / "src/main/resource-aliases.json"
        original = {
            "assets/example/textures/item/a.png": b"same-image-bytes",
            "assets/example/textures/block/a.png": b"same-image-bytes",
            "assets/example/textures/models/a.png": b"same-image-bytes",
            "assets/example/textures/item/a.png.mcmeta": b'{"animation":{"frametime":2}}',
            "assets/example/textures/block/a.png.mcmeta": b'{"animation":{"frametime":3}}',
            "assets/example/sounds/a.ogg": b"unique-sound",
        }
        for name, data in original.items():
            path = aliases.resource_path(name)
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(data)
        baseline = root / "baseline.json"
        baseline.write_text(json.dumps({name: {"sha256": hashlib.sha256(data).hexdigest(), "bytes": len(data)}
                                        for name, data in original.items()}), encoding="utf-8")
        aliases.deduplicate()
        aliases.verify(None, None, baseline)
        first_manifest = aliases.MANIFEST.read_bytes()
        aliases.deduplicate()
        assert aliases.MANIFEST.read_bytes() == first_manifest, "Deduplication must be idempotent"
        group = aliases.read_manifest()["groups"][0]
        assert len(group["aliases"]) == 2
        assert aliases.resource_path("assets/example/textures/item/a.png.mcmeta").read_bytes() != (
            aliases.resource_path("assets/example/textures/block/a.png.mcmeta").read_bytes())

        # A generator recreating an identical alias can be folded again.
        alias = group["aliases"][0]
        path = aliases.resource_path(alias)
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(original[alias])
        rejected(aliases.read_manifest, "Verification must reject an overlapping source and alias")
        aliases.deduplicate()
        assert not path.exists()
        aliases.verify(None, None, baseline)

        # A deliberately changed per-path override survives detach, including bytes
        # written by a resource generator before the detach command is executed.
        path.write_bytes(b"deliberate independent image")
        rejected(aliases.deduplicate, "Different bytes must never be silently discarded")
        aliases.detach(alias)
        assert path.read_bytes() == b"deliberate independent image"
        assert all(alias not in g["aliases"] for g in aliases.read_manifest()["groups"])

        group = aliases.read_manifest()["groups"][0]
        canonical = aliases.resource_path(group["source"])
        canonical.write_bytes(b"changed shared source")
        rejected(aliases.read_manifest, "A changed shared source requires an explicit hash update")
        canonical.write_bytes(original[group["source"]])
        aliases.read_manifest()

        for name in ["../outside.png", "assets/example/../../outside.png", "assets\\example\\bad.png"]:
            rejected(lambda name=name: aliases.resource_path(name), "Path traversal must be rejected")

        # The expected output is independent of the manifest generation code.
        path.write_bytes(original[alias])
        output = root / "processed"
        for name, data in original.items():
            destination = output / name
            destination.parent.mkdir(parents=True, exist_ok=True)
            destination.write_bytes(data)
        aliases.verify(output, None, baseline)
        # A production jar omits duplicate bodies but keeps the exact logical
        # bytes through its bundled runtime manifest.
        packed = root / "production.jar"
        with ZipFile(packed, "w") as archive:
            manifest = aliases.read_manifest()
            virtual = {name for group in manifest["groups"] for name in group["aliases"]}
            archive.writestr("META-INF/hbm-resource-aliases.json", json.dumps(manifest))
            for name, data in original.items():
                if name not in virtual:
                    archive.writestr(name, data)
        aliases.verify(None, packed, baseline)
        with ZipFile(packed, "a") as archive:
            archive.writestr(next(iter(virtual)), b"unexpected duplicate body")
        rejected(lambda: aliases.verify(None, packed, baseline), "Release must reject a physical alias duplicate")
        (output / "assets/example/sounds/a.ogg").write_bytes(b"corrupt")
        rejected(lambda: aliases.verify(output, None, baseline), "Corrupt output must fail validation")
        # Generator iteration sees both physical paths and aliases. Writing one
        # path independently preserves every sibling, including canonical edits.
        aliases.deduplicate()
        tree = aliases.ResourceSources()
        logical = tree.paths("assets/example/textures/item", "*.png")
        assert logical == [aliases.resource_path("assets/example/textures/item/a.png")]
        group = aliases.read_manifest()["groups"][0]
        source, sibling = group["source"], group["aliases"][0]
        tree.write_bytes(aliases.resource_path(source), b"independent canonical edit")
        assert tree.read_bytes(aliases.resource_path(sibling)) == original[sibling]
        assert tree.read_bytes(aliases.resource_path(source)) == b"independent canonical edit"
        tree.write_bytes(aliases.resource_path(sibling), b"independent alias edit")
        assert tree.read_bytes(aliases.resource_path(sibling)) == b"independent alias edit"
        aliases.read_manifest()
        print("RESOURCE_ALIAS_REGRESSION PASS: preservation, metadata, idempotence, detach, hash/conflict/path/output guards")
    failed_writes_preserve_resources()
    print("RESOURCE_ALIAS_FAILED_WRITE PASS: target/promotion/manifest failure, rollback, retry, independent-file preservation, stale-view rejection")
    packed_model_round_trip()
    print("PACKED_MODEL_REGRESSION PASS")


if __name__ == "__main__":
    main()
