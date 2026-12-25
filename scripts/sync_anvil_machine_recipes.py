"""Publish anvil machine construction recipes using the existing assembly format.

Run with --write to synchronize shipped JSON, or --check to verify it.
The explicit output allowlist excludes pipes, cables, parts and recycling.
"""

import argparse
from copy import deepcopy
import json
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
RECIPES = ROOT / "src/main/resources/data/hbm_ntm_rebirth/recipes"
ANVIL = RECIPES / "anvil_construction"
ASSEMBLY = RECIPES / "assembly_machine"
TARGET = ASSEMBLY / "anvil"
REPORT = ROOT / "reports/anvil-machine-assembly-sync.json"
# ModItems.arcElectrode uses stacksTo(1) for unburnt electrodes, matching
# legacy ItemArcElectrode#setMaxStackSize(1). Other current inputs stack to 64.
ITEM_STACK_LIMITS = {
    f"hbm_ntm_rebirth:arc_electrode_{material}": 1
    for material in ("graphite", "lanthanium", "desh", "saturnite")
}
MACHINES = frozenset("""
    chimney_brick chimney_industrial furnace_combination furnace_steel
    heater_electric heater_firebox heater_heatex heater_oilburner heater_oven
    machine_annihilator machine_arc_welder machine_ashpit machine_assembly_machine
    machine_autosaw machine_blast_furnace machine_boiler machine_crucible
    machine_deuterium_extractor machine_deuterium_tower machine_industrial_boiler
    machine_rotary_furnace machine_sawmill machine_soldering_station
    machine_steam_engine machine_stirling machine_stirling_steel machine_thresher
    machine_tower_large machine_tower_small pump_electric pump_steam substation
""".split())


def read_json(path):
    return json.loads(path.read_text(encoding="utf-8-sig"))


def encoded(value):
    return json.dumps(value, indent=2, ensure_ascii=False) + "\n"


def signature(inputs, outputs):
    """Normalize spelling/defaults only; retain NBT and legacy match constraints."""
    inputs, outputs = deepcopy(inputs), deepcopy(outputs)
    for entry in inputs:
        entry.setdefault("count", 1)
        if "legacy_item" in entry:
            entry.setdefault("legacy_id", entry.pop("legacy_item"))
    for entry in outputs:
        entry.setdefault("count", 1)
        if entry.get("chance") == 1:
            del entry["chance"]
    return json.dumps([inputs, outputs], sort_keys=True)


def split_inputs(inputs):
    result = []
    for entry in inputs:
        ingredient = entry["ingredient"]
        limit = ITEM_STACK_LIMITS.get(ingredient.get("item"), 64) if isinstance(ingredient, dict) else 64
        remaining = entry.get("count", 1)
        if remaining <= 0:
            raise ValueError("Nonpositive ingredient count")
        while remaining:
            part = deepcopy(entry)
            part["count"] = min(limit, remaining)
            result.append(part)
            remaining -= part["count"]
    if not 1 <= len(result) <= 12:
        raise ValueError(f"Assembly recipe needs {len(result)} input slots")
    return result


def generate():
    existing = {}
    for path in sorted(ASSEMBLY.rglob("*.json")):
        if TARGET in path.parents:
            continue
        recipe = read_json(path)
        if recipe.get("input_fluids") or recipe.get("output_fluids") or recipe.get("pools"):
            continue
        key = signature(recipe.get("input_items", []), recipe.get("output_items", []))
        existing.setdefault(key, path.relative_to(RECIPES).as_posix())

    generated, coverage, excluded, seen, found = {}, [], [], {}, set()
    # Prefer the categorized copy of the duplicated arc welder recipe.
    sources = sorted(ANVIL.rglob("*.json"), key=lambda p: (
        p.parent != ANVIL / "machines", p.relative_to(ANVIL).as_posix()))
    for path in sources:
        source = path.relative_to(ANVIL).as_posix()
        recipe = read_json(path)
        outputs = recipe.get("outputs", [recipe["output"]] if "output" in recipe else [])
        item = outputs[0].get("item", "") if len(outputs) == 1 else ""
        machine = item.removeprefix("hbm_ntm_rebirth:")
        if recipe.get("overlay") == "recycling" or machine not in MACHINES:
            excluded.append(source)
            continue
        if outputs[0].get("chance", 1) != 1 or "one_of" in outputs[0]:
            raise ValueError(f"Nondeterministic machine output: {source}")
        inputs = recipe.get("inputs", [recipe["input"]] if "input" in recipe else [])
        inputs = split_inputs(inputs)
        key = signature(inputs, outputs)
        found.add(machine)
        if key in seen:
            coverage.append({"source": source, "duplicate_of": seen[key]})
            continue
        seen[key] = source
        if key in existing:
            coverage.append({"source": source, "assembly": existing[key], "existing": True})
            continue
        target = TARGET / f"{path.stem}.json"
        if target in generated:
            raise ValueError(f"Conflicting target: {target}")
        generated[target] = {
            "type": "hbm_ntm_rebirth:assembly_machine",
            "internal_name": f"ass.anvil.{path.stem}",
            "duration": 200,
            "power": 100,
            "input_items": inputs,
            "input_fluids": [],
            "output_items": deepcopy(outputs),
            "output_fluids": [],
            "pools": [],
        }
        coverage.append({"source": source, "assembly": target.relative_to(RECIPES).as_posix()})
    if found != MACHINES:
        raise ValueError(f"Machine source missing: {sorted(MACHINES - found)}")
    report = {
        "machine_count": len(found),
        "generated_recipe_count": len(generated),
        "covered_source_count": len(coverage),
        "excluded_source_count": len(excluded),
        "coverage": coverage,
        "excluded_sources": sorted(excluded),
    }
    return generated, report


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--write", action="store_true")
    mode.add_argument("--check", action="store_true")
    args = parser.parse_args()
    generated, report = generate()
    stale = set(TARGET.glob("*.json")) - generated.keys()
    if stale:
        raise SystemExit(f"Unexpected files in managed recipe directory: {sorted(stale)}")
    files = dict(generated)
    # Reports are local audit output; a clean checkout can check shipped recipes.
    if args.write or REPORT.exists():
        files[REPORT] = report
    if args.write:
        for path, value in files.items():
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(encoded(value), encoding="utf-8", newline="\n")
    else:
        mismatched = [str(p.relative_to(ROOT)) for p, value in files.items()
                      if not p.exists() or read_json(p) != value]
        if mismatched:
            raise SystemExit("Run --write to synchronize: " + ", ".join(mismatched))
    print(f"{len(generated)} assembly recipes; {report['covered_source_count']} anvil sources; "
          f"{report['machine_count']} machines; {report['excluded_source_count']} excluded sources")


if __name__ == "__main__":
    main()
