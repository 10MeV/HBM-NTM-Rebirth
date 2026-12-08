"""Materialize standard-tag default inputs and audit against the dirty-tree baseline.

Only the explicitly enumerated serializer input surfaces are traversed. The report
stores reversible root-field patches, so validation can reconstruct every original
recipe without consulting Git HEAD or altering unrelated work.
"""
from __future__ import annotations

import argparse
import copy
import hashlib
import json
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CATALOG = ROOT / "scripts/data/common_recipe_material_tags.json"
REPORT = ROOT / "工程记录/维护优化/reports/2026-12-08-common-recipe-tags.json"
INPUT_FIELDS = frozenset((
    "key", "ingredients", "ingredient", "input", "inputs", "input_items", "input_item",
    "input1", "input2", "solid_input", "left", "right", "source", "toppings", "pcb", "solder", "particle",
))
EXACT_FIELDS = frozenset(("exact_stack", "partial_nbt", "fluid_container", "nbt", "damage", "data"))


def digest(value):
    return hashlib.sha256(json.dumps(value, ensure_ascii=False, sort_keys=True,
                                     separators=(",", ":")).encode("utf-8")).hexdigest()


def normalize_input(value, items, counts, aliases=None, ingredient_alternatives=False):
    aliases = aliases or {}
    if isinstance(value, list):
        normalized = []
        for child in value:
            converted = normalize_input(child, items, counts, aliases,
                                        ingredient_alternatives or isinstance(child, list))
            if ingredient_alternatives and isinstance(child, dict) and ("item" in child or "tag" in child) and isinstance(converted, list):
                normalized.extend(converted)
            else:
                normalized.append(converted)
        if ingredient_alternatives and normalized and all(isinstance(child, dict) and set(child) in ({"item"}, {"tag"})
                              for child in normalized):
            unique = []
            for child in normalized:
                if child not in unique:
                    unique.append(child)
            return unique
        return normalized
    if not isinstance(value, dict):
        return value
    if "type" in value or EXACT_FIELDS.intersection(value):
        return copy.deepcopy(value)
    if set(value) in ({"item"}, {"tag"}):
        key = "item" if "item" in value else "tag"
        if not isinstance(value[key], str):
            if key == "item" and isinstance(value[key], dict):
                return {key: normalize_input(value[key], items, counts, aliases)}
            return copy.deepcopy(value)
        alternatives = (items if key == "item" else aliases).get(value[key])
        if alternatives:
            tags = [{"tag": tag} for tag in alternatives]
            replacement = tags[0] if len(tags) == 1 else tags
            if replacement != value:
                counts[("" if key == "item" else "#") + value[key]] += 1
            return replacement
        return copy.deepcopy(value)
    result = copy.deepcopy(value)
    if "ingredient" in value:
        result["ingredient"] = normalize_input(value["ingredient"], items, counts, aliases, True)
        if result["ingredient"] != value["ingredient"]:
            for key in ("legacy_id", "legacy_meta", "legacy_wildcard"):
                result.pop(key, None)
        return result
    return {key: normalize_input(child, items, counts, aliases) for key, child in value.items()}


def normalize(recipe, items, counts, aliases=None):
    result = copy.deepcopy(recipe)
    for key in INPUT_FIELDS.intersection(recipe):
        if key == "key" and isinstance(recipe[key], dict):
            result[key] = {symbol: normalize_input(value, items, counts, aliases, True)
                           for symbol, value in recipe[key].items()}
        else:
            result[key] = normalize_input(recipe[key], items, counts, aliases, key == "ingredient")
    return result


def protected_payload(recipe):
    return {key: value for key, value in recipe.items() if key not in INPUT_FIELDS}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--write", action="store_true", help="write recipe JSON and reversible baseline report")
    args = parser.parse_args()
    catalog = json.loads(CATALOG.read_text(encoding="utf-8-sig"))
    items = catalog["items"]
    aliases = catalog.get("tag_aliases", {})
    for item, tags in items.items():
        assert isinstance(tags, list) and tags and len(set(tags)) == len(tags), item
    report = json.loads(REPORT.read_text(encoding="utf-8")) if REPORT.exists() else {
        "schema_version": 1,
        "baseline": "Current worktree immediately before each recipe's first normalization; never Git HEAD",
        "files": {},
    }
    previous_fields = frozenset(report.get("input_fields", INPUT_FIELDS - {"particle"}))
    source_repairs = {}
    for repair in report.get("source_contract_repairs", []):
        if repair.get("superseded_by_source_variants") or repair.get("superseded"):
            continue
        repaired = repair.get("source_before_after", {}).get("after")
        if repaired is not None:
            source_repairs[repair["path"]] = repaired
    counts = Counter()
    pending_writes = []
    scanned = changed = verified = 0
    type_counts = Counter()
    all_recipes = sorted((ROOT / "src/main/resources/data").glob("*/recipes/**/*.json"))
    for path in all_recipes:
        scanned += 1
        rel = path.relative_to(ROOT).as_posix()
        before = json.loads(path.read_text(encoding="utf-8-sig"))
        entry = report["files"].get(rel)
        if entry:
            restored = copy.deepcopy(before)
            for patch in reversed(entry["patches"]):
                for key, value in patch["before_fields"].items():
                    restored[key] = value
            assert digest(restored) == entry["original_sha256"], f"Baseline mismatch: {rel}"
            previous_payload = {key: value for key, value in before.items() if key not in previous_fields}
            assert digest(previous_payload) == entry["protected_payload_sha256"], rel
            entry["protected_payload_sha256"] = digest(protected_payload(before))
            verified += 1
        # Re-evaluate from the verified original rather than repeatedly widening a
        # previously normalized recipe. This also preserves original slot arrays.
        source = restored if entry else before
        after = normalize(source, items, counts, aliases)
        if rel in source_repairs:
            expected = normalize(source_repairs[rel], items, Counter(), aliases)
            assert after == expected, f"Source repair would be reverted; rebase its audited baseline: {rel}"
        assert protected_payload(after) == protected_payload(before), rel
        assert normalize(after, items, Counter(), aliases) == after, f"Non-idempotent normalization: {rel}"
        if after == before:
            continue
        changed += 1
        type_counts[before.get("type", "?")] += 1
        changed_fields = {key: before[key] for key in INPUT_FIELDS.intersection(before)
                          if before[key] != after[key]}
        if not entry:
            entry = {"original_sha256": digest(before),
                     "protected_payload_sha256": digest(protected_payload(before)), "patches": []}
            report["files"][rel] = entry
        entry["patches"].append({"before_sha256": digest(before), "after_sha256": digest(after),
                                 "before_fields": changed_fields,
                                 "after_fields": {key: after[key] for key in changed_fields}})
        if args.write:
            pending_writes.append((path, after))
    summary = {"scanned_recipes": scanned, "recipes_needing_normalization": changed,
               "converted_item_occurrences": sum(counts.values()),
               "converted_unique_items": len(counts), "previous_baselines_verified": verified,
               "total_traced_recipes": len(report["files"]), "types": dict(sorted(type_counts.items())),
               "items": dict(sorted(counts.items()))}
    if args.write:
        for path, recipe in pending_writes:
            path.write_text(json.dumps(recipe, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        report["catalog_sha256"] = digest(catalog)
        report["input_fields"] = sorted(INPUT_FIELDS)
        report["latest_pass"] = summary
        REPORT.parent.mkdir(parents=True, exist_ok=True)
        REPORT.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(summary, ensure_ascii=False, indent=2))
    if not args.write and changed:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
