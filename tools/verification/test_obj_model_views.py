"""Model-view maintenance regressions with independent source and target bytes."""
import copy
import importlib.util
import json
from pathlib import Path
import sys
import tempfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import obj_model_views as views
import resource_aliases as aliases


def rejects(action):
    try:
        action()
    except (ValueError, OSError):
        return
    raise AssertionError("Invalid view was accepted")


def main():
    source = (b"# original\nv 0.000000 0.000000 0.000000\nv 1.000000 0.000000 0.000000\n"
              b"v 0.000000 1.000000 0.000000\nv 1.000000 1.000000 0.000000\n"
              b"vt 0 0\nvn 0 0 1\no Whole\nf 1/1/1 2/1/1 3/1/1 4/1/1\n")
    target = (b"mtllib same.mtl\nusemtl default\r\n# original\r\n"
              b"v 0.5 0 0.5\r\nv 1.5 0 0.5\r\nv 0.5 1 0.5\r\nv 1.5 1 0.5\r\n"
              b"vt 0 0\r\nvn 0 0 1\r\no Part\r\nf 1/1/1 2/1/1 3/1/1\r\n"
              b"f 3/1/1 4/1/1 1/1/1")
    name = "assets/hbm_ntm_rebirth/models/source.obj"
    alias = "assets/hbm_ntm_rebirth/models/block/view.obj"
    view = views.make_view(name, source, alias, target)
    assert views.project(view, source) == target
    assert views.project(view, source.replace(b"\n", b"\r\n")) == target
    rejects(lambda: views.project(view, source + b"# stale source"))
    invalid = copy.deepcopy(view)
    invalid["steps"].append(["text", "v 4 5 6"])
    rejects(lambda: views.project(invalid, source))
    invalid = copy.deepcopy(view)
    invalid["steps"].append(["bytes", 0, 100000])
    rejects(lambda: views.project(invalid, source))
    invalid = copy.deepcopy(view)
    invalid["sha256"] = "0" * 64
    rejects(lambda: views.project(invalid, source))
    with tempfile.TemporaryDirectory(prefix="hbm-obj-view-") as temporary:
        root = Path(temporary)
        views.ROOT = aliases.ROOT = root
        views.RESOURCES = aliases.RESOURCES = root / "src/main/resources"
        views.MANIFEST = root / "src/main/obj-model-views.json"
        aliases.MANIFEST = root / "src/main/resource-aliases.json"
        path = views.checked_path(name)
        path.parent.mkdir(parents=True)
        path.write_bytes(source)
        views.MANIFEST.write_text(json.dumps({"version": 1, "views": [view]}))
        tree = aliases.ResourceSources()
        assert tree.read_bytes(views.checked_path(alias)) == target
        assert views.checked_path(alias) in tree.paths("assets/hbm_ntm_rebirth/models/block", "*.obj")
        tree.write_bytes(views.checked_path(alias), target + b"\n# independent view")
        assert path.read_bytes() == source
        assert views.checked_path(alias).read_bytes() == target + b"\n# independent view"
        assert not views.read_manifest()["views"]
        views.checked_path(alias).unlink()
        views.MANIFEST.write_text(json.dumps({"version": 1, "views": [view]}))
        tree = aliases.ResourceSources()
        tree.write_bytes(path, source + b"\n# independent source")
        assert views.checked_path(alias).read_bytes() == target
        assert path.read_bytes() == source + b"\n# independent source"
        assert not views.read_manifest()["views"]
    print("OBJ_MODEL_VIEW_MAINTENANCE PASS: exact topology/translation/endings, guards, logical reads, independent source/view edits")


if __name__ == "__main__":
    main()
