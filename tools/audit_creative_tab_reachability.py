"""Find registered constants missing from the static creative-tab dependency graph.

This is a source audit, not a Java evaluator. Factory/enum registrations and
getSubItems/addCreativeStacks visibility need separate source review.
"""
import argparse
import hashlib
import json
import re
from pathlib import Path


TOKEN = re.compile(r'"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|//[^\n]*|/\*[\s\S]*?\*/')


def clean(source):
    return TOKEN.sub(lambda m: " " * len(m[0]) if m[0].startswith(("//", "/*")) else m[0], source)


def fields(source):
    result = {}
    for match in re.finditer(r'\bstatic\s+final\s+([^;={}]+?)\s+(\w+)\s*=\s*', source):
        start = match.end()
        level = 0
        in_string = False
        escaped = False
        for end in range(start, len(source)):
            ch = source[end]
            if in_string:
                if escaped:
                    escaped = False
                elif ch == "\\":
                    escaped = True
                elif ch == '"':
                    in_string = False
            elif ch == '"':
                in_string = True
            elif ch in "({[":
                level += 1
            elif ch in ")}]":
                level -= 1
            elif ch == ";" and level == 0:
                result[match[2]] = {"type": match[1], "expression": source[start:end],
                                    "line": source.count("\n", 0, match.start()) + 1}
                break
    return result


def audit(root, legacy):
    registries = {}
    for owner in ("ModItems", "ModBlocks"):
        path = root / f"src/main/java/com/hbm/ntm/registry/{owner}.java"
        registries[owner] = fields(clean(path.read_text(encoding="utf-8")))
    tabs = clean((root / "src/main/java/com/hbm/ntm/registry/ModCreativeTabs.java").read_text(encoding="utf-8"))
    reached = set()

    def visit(owner, name):
        key = (owner, name)
        if key in reached or name not in registries[owner]:
            return
        reached.add(key)
        declaration = registries[owner][name]
        expression = declaration["expression"]
        # A displayed stack does not display its constructor arguments. For
        # example, each slab refers to its full blocks via suppliers. Follow
        # direct aliases but stop at actual registrations.
        if declaration["type"].startswith("RegistryObject<"):
            alias = re.fullmatch(r'(?:(ModItems|ModBlocks)\.)?([A-Z][A-Z_0-9]*)', expression.strip())
            if alias:
                visit(alias[1] or owner, alias[2])
            return
        # Discard string literals before following Java field identifiers.
        code = re.sub(r'"(?:\\.|[^"\\])*"', '""', expression)
        for dep in re.findall(r'\b[A-Z][A-Z_0-9]*\b', code):
            visit(owner, dep)
        for dep_owner, dep in re.findall(r'\b(ModItems|ModBlocks)\.(\w+)', code):
            visit(dep_owner, dep)

    # Neither tab icons nor negative filters (e.g. the internal PILE_BLOCK)
    # contribute items. Only inspect the tab population code.
    population = re.sub(r'\.icon\([^\n]+|(?:==|!=)\s*Mod(?:Items|Blocks)\.\w+', '', tabs)
    for owner, name in re.findall(r'\b(ModItems|ModBlocks)\.(\w+)', population):
        visit(owner, name)

    resource_root = root / "src/main/resources"
    manifest = json.loads((root / "src/main/resource-aliases.json").read_text(encoding="utf-8"))
    aliases = {}
    for group in manifest["groups"]:
        content = (resource_root / group["source"]).read_bytes()
        if hashlib.sha256(content).hexdigest() != group["sha256"]:
            raise ValueError(f"Resource alias source hash mismatch: {group['source']}")
        for alias in group["aliases"]:
            if (resource_root / alias).exists():
                raise ValueError(f"Resource alias also has a physical file: {alias}")
            aliases[alias] = group["source"]

    report = {"scope": "Static RegistryObject constants and tab list dependencies; candidates require source review",
              "resource_aliases_verified": len(aliases), "registries": {}}
    upgrades = [name for name, value in registries["ModItems"].items()
                if value["expression"].startswith("machineUpgrade(")]
    report["machine_upgrades"] = {"constants": len(upgrades),
                                   "unreached": [name for name in upgrades if ("ModItems", name) not in reached]}
    for owner, declarations in registries.items():
        legacy_path = legacy / ("src/main/java/com/hbm/items/ModItems.java" if owner == "ModItems"
                                else "src/main/java/com/hbm/blocks/ModBlocks.java")
        old = clean(legacy_path.read_text(encoding="utf-8"))
        old_tabs = {}
        for match in re.finditer(r'\b(\w+)\s*=\s*new\s+([^;]+);', old):
            tab = re.search(r'\.setCreativeTab\(([^)]+)\)', match[2])
            if tab:
                old_tabs[match[1]] = tab[1]
        missing = []
        model_candidates = []
        visible_models = 0
        total = 0
        for name, value in declarations.items():
            if not value["type"].startswith("RegistryObject<"):
                continue
            total += 1
            identifier = re.search(r'\(\s*"([a-z0-9_]+)"', value["expression"])
            identifier = identifier[1] if identifier else None
            if (owner, name) in reached:
                if identifier:
                    # Block/item ID collisions and blocks with no BlockItem
                    # require review; e.g. fallout_layer and mud_block.
                    model_path = f"assets/hbm_ntm_rebirth/models/item/{identifier}.json"
                    source = resource_root / aliases.get(model_path, model_path)
                    if source.is_file():
                        json.loads(source.read_text(encoding="utf-8-sig"))
                        visible_models += 1
                    else:
                        model_candidates.append({"field": name, "id": identifier})
                continue
            missing.append({"field": name, "id": identifier, "line": value["line"],
                            "legacy_tab": old_tabs.get(identifier),
                            "expression": value["expression"]})
        report["registries"][owner] = {"constants": total, "unreached": missing,
                                       "resolved_constant_models": visible_models,
                                       "model_candidates": model_candidates}
    return report


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--legacy", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--summary", action="store_true", help="Only print registry counts")
    args = parser.parse_args()
    result = audit(Path(__file__).resolve().parents[1], args.legacy)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    for owner, registry in result["registries"].items():
        print(f"{owner}: {registry['constants']} constants, {len(registry['unreached'])} candidates")
        if not args.summary:
            for candidate in registry["unreached"]:
                print(f"  {candidate['field']}: {candidate['id']} legacy={candidate['legacy_tab']}")
