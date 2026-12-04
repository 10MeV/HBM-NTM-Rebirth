"""One stored OBJ geometry, exact source-backed views for the existing renderers.

View commands select existing source lines/corners and apply an exact decimal
translation. They cannot contain literal vertices, normals, UVs, or faces.
"""
from __future__ import annotations

import argparse
import bisect
from collections import defaultdict
from decimal import Decimal
import hashlib
import json
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
RESOURCES = ROOT / "src/main/resources"
MANIFEST = ROOT / "src/main/obj-model-views.json"
PREFIX = "assets/hbm_ntm_rebirth/"


def sha(data):
    return hashlib.sha256(data).hexdigest()


def checked_path(name):
    parts = name.split("/")
    if (not name.startswith(PREFIX + "models/") or not name.endswith(".obj")
            or any(p in ("", ".", "..") for p in parts) or "\\" in name):
        raise ValueError(f"Invalid OBJ path: {name}")
    path = RESOURCES.joinpath(*parts).resolve()
    if not path.is_relative_to(RESOURCES.resolve()):
        raise ValueError(f"OBJ escapes resources: {name}")
    return path


def lines(data):
    return data.decode("utf-8").splitlines()


def model_arrays(data):
    return tuple(s for s in lines(data) if s.startswith(("v ", "vt ", "vn ")))


def literal_allowed(line):
    value = line.lstrip("\ufeff").strip()
    return (not value or value.startswith("#")
            or value.split()[0] in ("mtllib", "usemtl", "o", "g", "s"))


def format_vertex(line, offset, mode):
    values = [Decimal(s) + Decimal(d) for s, d in zip(line.split()[1:], offset)]
    if mode == "fixed6":
        values = [format(v, ".6f") for v in values]
    elif mode == "plain":
        values = [format(v.normalize(), "f") if v else "0" for v in values]
    else:
        raise ValueError(f"Unknown vertex format: {mode}")
    return "v " + " ".join(values)


def make_view(source_name, source, target_name, target):
    # Git may check the same text asset out with LF or CRLF. Source offsets and
    # guards use one portable LF representation; each output keeps its own exact endings.
    source = source.replace(b"\r\n", b"\n")
    original, wanted = lines(source), lines(target)
    index = defaultdict(list)
    corner_index = defaultdict(list)
    source_vertices = []
    target_vertices = [s for s in wanted if s.startswith("v ")]
    for i, value in enumerate(original):
        index[value].append(i)
        if value.startswith("v "):
            source_vertices.append(i)
        elif value.startswith("f "):
            for j, token in enumerate(value.split()[1:]):
                corner_index[token].append((i, j))
    if len(source_vertices) != len(target_vertices):
        raise ValueError(f"Different vertex table: {target_name}")
    offset = ["0", "0", "0"]
    mode = None
    if target_vertices != [original[i] for i in source_vertices]:
        a, b = target_vertices[0].split()[1:], original[source_vertices[0]].split()[1:]
        offset = [str(Decimal(x) - Decimal(y)) for x, y in zip(a, b)]
        for candidate in ("plain", "fixed6"):
            if all(format_vertex(original[i], offset, candidate) == value
                   for i, value in zip(source_vertices, target_vertices)):
                mode = candidate
                break
        if mode is None:
            raise ValueError(f"No exact vertex translation: {target_name}")
    steps, cursor, vertex = [], 0, 0
    for value in wanted:
        positions = index.get(value)
        if positions:
            j = bisect.bisect_left(positions, cursor)
            selected = positions[j] if j < len(positions) else positions[0]
            if steps and steps[-1][0] == "copy" and steps[-1][1] + steps[-1][2] == selected:
                steps[-1][2] += 1
            else:
                steps.append(["copy", selected, 1])
            cursor = selected + 1
        elif value.startswith("v ") and mode:
            steps.append(["vertex", source_vertices[vertex]])
        elif value.startswith("f "):
            tokens = value.split()[1:]
            if any(token not in corner_index for token in tokens):
                raise ValueError(f"Target corner absent from source: {target_name}: {value}")
            common = None
            for i, _ in corner_index[tokens[0]]:
                corners = original[i].split()[1:]
                if all(token in corners for token in tokens):
                    common = ["face", i, [corners.index(token) for token in tokens]]
                    break
            steps.append(common or ["corners", [list(corner_index[token][0]) for token in tokens]])
        elif literal_allowed(value):
            steps.append(["line", value])
        else:
            raise ValueError(f"Cannot express view without duplicated geometry: {target_name}: {value}")
        if value.startswith("v "):
            vertex += 1
    ending = "\r\n" if b"\r\n" in target else "\n"
    view = {"resource": target_name, "source": source_name, "source_sha256": sha(source),
            "sha256": sha(target), "bytes": len(target), "line_ending": ending,
            "trailing_newline": target.endswith(b"\n"), "steps": steps}
    if mode:
        view.update(vertex_offset=offset, vertex_format=mode)
    exceptions = [[i, "\r\n" if raw.endswith("\r\n") else "\n"]
                  for i, raw in enumerate(target.decode("utf-8").splitlines(keepends=True))
                  if raw.endswith("\n") and ("\r\n" if raw.endswith("\r\n") else "\n") != ending]
    if exceptions:
        view["line_ending_overrides"] = exceptions
    if project(view, source) != target:
        raise ValueError(f"View is not byte identical: {target_name}")
    return byte_ranges(view, source)


def byte_ranges(view, source):
    """Resolve source line/corner references once, at build-authoring time.

    Production only copies immutable byte ranges; it never reparses the OBJ or
    searches for vertices to reconstruct a view.
    """
    raw_lines = source.splitlines(keepends=True)
    starts, cursor = [], 0
    for line in raw_lines:
        starts.append(cursor)
        cursor += len(line)
    content = [line.rstrip(b"\r\n") for line in raw_lines]
    values = [s.decode() for s in content]
    tokens = {}
    def token(line, corner):
        if line not in tokens:
            import re
            tokens[line] = [(starts[line] + m.start(), len(m.group()))
                            for m in re.finditer(rb"[^ ]+", content[line])][1:]
        return tokens[line][corner]
    steps, emitted = [], 0
    overrides = dict(view.get("line_ending_overrides", []))
    output_lines = sum(step[2] if step[0] == "copy" else 1 for step in view["steps"])
    def emit_span(start, count):
        if steps and steps[-1][0] == "bytes" and steps[-1][1] + steps[-1][2] == start:
            steps[-1][2] += count
        else:
            steps.append(["bytes", start, count])
    for step in view["steps"]:
        kind = step[0]
        selected = range(step[1], step[1] + step[2]) if kind == "copy" else [None]
        for selected_line in selected:
            ending = "\n"
            if emitted == output_lines - 1 and not view["trailing_newline"]:
                ending = ""
            if kind == "copy":
                wanted = content[selected_line] + ending.encode()
                raw = raw_lines[selected_line]
                if wanted == raw:
                    emit_span(starts[selected_line], len(raw))
                else:
                    emit_span(starts[selected_line], len(content[selected_line]))
                    if ending:
                        steps.append(["text", ending])
            elif kind == "line":
                steps.append(["text", step[1] + ending])
            elif kind == "vertex":
                steps.append(["vertex_bytes", starts[step[1]], len(content[step[1]]), ending])
            elif kind == "face":
                steps.append(["face_bytes", [list(token(step[1], c)) for c in step[2]], ending])
            elif kind == "corners":
                steps.append(["face_bytes", [list(token(i, c)) for i, c in step[1]], ending])
            emitted += 1
    result = {k: v for k, v in view.items() if k != "steps"}
    result["steps"] = steps
    result["normalized_bytes"] = len(project(view, source).replace(b"\r\n", b"\n"))
    if project(result, source) != project(view, source):
        raise ValueError(f"Source byte ranges changed model: {view['resource']}")
    return result


def project(view, source):
    source = source.replace(b"\r\n", b"\n")
    if sha(source) != view["source_sha256"]:
        raise ValueError(f"Source changed; detach/rebuild its views deliberately: {view['source']}")
    if any(step[0] in ("bytes", "text", "face_bytes", "vertex_bytes") for step in view["steps"]):
        output = bytearray()
        def span(start, count):
            if start < 0 or count < 0 or start + count > len(source):
                raise ValueError("Invalid source byte range")
            return source[start:start + count]
        for step in view["steps"]:
            if step[0] == "bytes":
                output.extend(span(step[1], step[2]))
            elif step[0] == "text":
                if any(not literal_allowed(s) for s in step[1].splitlines()):
                    raise ValueError("Literal geometry is forbidden")
                output.extend(step[1].encode())
            elif step[0] == "face_bytes":
                output.extend(b"f " + b" ".join(span(i, n) for i, n in step[1]) + step[2].encode())
            elif step[0] == "vertex_bytes":
                line = span(step[1], step[2]).decode()
                if not line.startswith("v "):
                    raise ValueError("Expected source vertex")
                output.extend((format_vertex(line, view["vertex_offset"], view["vertex_format"]) + step[3]).encode())
            else:
                raise ValueError("Invalid byte view command")
        data = bytes(output)
        if "normalized_bytes" in view:
            if len(data) != view["normalized_bytes"]:
                raise ValueError("Normalized model byte count differs")
            overrides = dict(view.get("line_ending_overrides", []))
            ending = view["line_ending"]
            data = b"".join(line[:-1] + overrides.get(i, ending).encode() if line.endswith(b"\n") else line
                            for i, line in enumerate(data.splitlines(keepends=True)))
        if sha(data) != view["sha256"] or len(data) != view["bytes"]:
            raise ValueError(f"Model view bytes differ: {view['resource']}")
        return data
    original, output = lines(source), []
    for step in view["steps"]:
        op = step[0]
        if op == "copy":
            if step[1] < 0 or step[2] <= 0 or step[1] + step[2] > len(original):
                raise ValueError("Invalid source line range")
            output.extend(original[step[1]:step[1] + step[2]])
        elif op == "line" and literal_allowed(step[1]):
            output.append(step[1])
        elif op == "vertex":
            line = original[step[1]]
            if not line.startswith("v "):
                raise ValueError("Vertex view must select a source vertex")
            output.append(format_vertex(line, view["vertex_offset"], view["vertex_format"]))
        elif op == "face":
            line = original[step[1]]
            if not line.startswith("f "):
                raise ValueError("Face view must select a source face")
            corners = line.split()[1:]
            output.append("f " + " ".join(corners[i] for i in step[2]))
        elif op == "corners":
            corners = []
            for i, j in step[1]:
                line = original[i]
                if not line.startswith("f "):
                    raise ValueError("Corner view must select a source face")
                corners.append(line.split()[j + 1])
            output.append("f " + " ".join(corners))
        else:
            raise ValueError(f"Invalid model view command: {step}")
    ending = view["line_ending"]
    overrides = dict(view.get("line_ending_overrides", []))
    data = "".join(value + (overrides.get(i, ending)
                           if i < len(output) - 1 or view["trailing_newline"] else "")
                   for i, value in enumerate(output)).encode("utf-8")
    if sha(data) != view["sha256"] or len(data) != view["bytes"]:
        raise ValueError(f"Projected model differs from recorded view: {view['resource']}")
    return data


def read_manifest():
    manifest = json.loads(MANIFEST.read_text(encoding="utf-8"))
    if manifest["version"] != 1:
        raise ValueError("Unsupported OBJ model views version")
    names = [v["resource"] for v in manifest["views"]]
    if len(names) != len(set(names)):
        raise ValueError("Duplicate OBJ model view")
    if any(v["source"] in names for v in manifest["views"]):
        raise ValueError("Model view chains are not permitted")
    for v in manifest["views"]:
        checked_path(v["resource"])
        checked_path(v["source"])
    return manifest


def materialize(destination):
    if not destination.resolve().is_relative_to(ROOT.resolve()):
        raise ValueError("Output must remain inside the project")
    for view in read_manifest()["views"]:
        data = project(view, checked_path(view["source"]).read_bytes())
        target = destination / view["resource"]
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(data)


def detach(name):
    """Restore an independently editable view, or detach all views of a source."""
    import resource_aliases
    manifest = read_manifest()
    selected = [v for v in manifest["views"] if v["resource"] == name or v["source"] == name]
    if not selected:
        raise ValueError(f"Not a model view or shared source: {name}")
    restorations = [(checked_path(v["resource"]), project(v, checked_path(v["source"]).read_bytes()))
                    for v in selected]
    before = MANIFEST.read_bytes()
    for path, data in restorations:
        if path.exists() and path.read_bytes() != data:
            raise ValueError(f"Divergent model override during detach: {path}")
    created = []
    try:
        for path, data in restorations:
            if not path.exists():
                resource_aliases.write_bytes_atomic(path, data)
                created.append((path, data))
        if MANIFEST.read_bytes() != before:
            raise ValueError("Model views changed during detach")
        manifest["views"] = [v for v in manifest["views"] if v not in selected]
        resource_aliases.write_bytes_atomic(MANIFEST, (json.dumps(manifest, separators=(",", ":")) + "\n").encode())
    except (OSError, ValueError):
        for path, data in created:
            if path.exists() and path.read_bytes() == data:
                path.unlink()
        raise


def plan(baseline):
    manifest = json.loads((ROOT / "src/main/resource-aliases.json").read_text())
    alias_names = {a for g in manifest["groups"] for a in g["aliases"]}
    with ZipFile(baseline) as jar:
        data = {n: jar.read(n) for n in jar.namelist() if n.endswith(".obj")}
    originals = {n: b for n, b in data.items() if "/models/block/" not in n and n not in alias_names}
    arrays = defaultdict(list)
    for name, content in originals.items():
        arrays[model_arrays(content)].append(name)
    exceptions = {"press.obj": "press_body.obj", "press_head.obj": "press_head.obj",
                  "lights/cage_lamp_block.obj": "lights/cage_lamp.obj",
                  "lights/flood_lamp_block.obj": "lights/flood_lamp.obj",
                  "lights/fluorescent_lamp_block.obj": "lights/fluorescent_lamp.obj",
                  "lights/fluorescent_lamp_single_block.obj": "lights/fluorescent_lamp.obj",
                  "machines/demon_lamp_block.obj": "blocks/demon_lamp.obj",
                  "machines/floodlight_block.obj": "blocks/floodlight.obj",
                  "nuke/bomb_multi.obj": "bomb_generic.obj", "nuke/fstbmb.obj": "bombs/fstbmb.obj",
                  "trinkets/lantern_block.obj": "trinkets/lantern.obj",
                  "trinkets/lantern_block_bake.obj": "trinkets/lantern.obj"}
    views = []
    for name, content in sorted(data.items()):
        if "/models/block/" not in name or name in alias_names:
            continue
        candidates = arrays[model_arrays(content)]
        source = min(candidates, key=lambda n: (len(n), n)) if candidates else (
            PREFIX + "models/" + exceptions[name.split("/models/block/", 1)[1]])
        if checked_path(source).read_bytes() != data[source]:
            raise ValueError(f"Current source no longer equals baseline: {source}")
        views.append(make_view(source, data[source], name, content))
    output = {"version": 1, "views": views}
    return output


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)
    create = sub.add_parser("plan")
    create.add_argument("--baseline", type=Path, required=True)
    create.add_argument("--output", type=Path, required=True)
    material = sub.add_parser("materialize")
    material.add_argument("output", type=Path)
    verify = sub.add_parser("verify")
    verify.add_argument("--baseline", type=Path)
    verify.add_argument("--jar", type=Path)
    sub.add_parser("detach").add_argument("path")
    args = parser.parse_args()
    if args.command == "plan":
        result = plan(args.baseline)
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
        print(f"Planned {len(result['views'])} byte-identical views without duplicated geometry.")
    elif args.command == "materialize":
        materialize(args.output)
    elif args.command == "detach":
        detach(args.path)
    else:
        baseline = ZipFile(args.baseline) if args.baseline else None
        packed = ZipFile(args.jar) if args.jar else None
        try:
            manifest = read_manifest()
            for view in manifest["views"]:
                source = checked_path(view["source"]).read_bytes()
                projected = project(view, source)
                if baseline and projected != baseline.read(view["resource"]):
                    raise ValueError(f"Baseline mismatch: {view['resource']}")
                if packed:
                    if view["resource"] in packed.namelist():
                        raise ValueError(f"Duplicated OBJ body in release: {view['resource']}")
                    if packed.read(view["source"]) != source:
                        raise ValueError(f"Canonical model changed in jar: {view['source']}")
            if packed and json.loads(packed.read("META-INF/hbm-obj-model-views.json")) != manifest:
                raise ValueError("Published model view configuration differs from source")
            print(f"Verified {len(manifest['views'])} exact model views and all canonical source bytes.")
        finally:
            if baseline:
                baseline.close()
            if packed:
                packed.close()


if __name__ == "__main__":
    main()
