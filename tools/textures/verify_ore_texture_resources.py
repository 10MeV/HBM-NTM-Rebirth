"""Check complete ore-model coverage, canonical aliases and animation resources.

--sync-alias-hashes only updates the audited ore image groups; it never detaches
aliases or accepts unrelated changed resource hashes. --output checks processed
runtime resources as well as main resources. Run pixel rebuild --check separately.
"""

import argparse
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RESOURCES = ROOT / "src/main/resources"
ASSET_ROOT = "assets/hbm_ntm_rebirth/"
SPECIAL_PREFIXES = ("ore_basalt_", "ore_bedrock", "ore_depth_", "ore_gneiss_", "ore_meteor_",
                    "ore_sellafield_", "ore_tektite_", "cluster_depth_")
SPECIAL_MODELS = {"ore_alexandrite", "ore_oil_sand", "ore_tikite", "ore_volcano"}


def sha(data):
    return hashlib.sha256(data).hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--sync-alias-hashes", action="store_true")
    parser.add_argument("--output", type=Path)
    parser.add_argument("--report", type=Path, default=ROOT / "build-codex-all-ore-textures/resource-verification.json")
    args = parser.parse_args()
    stone = json.loads((Path(__file__).parent / "stone-ore-texture-manifest.json").read_text(encoding="utf-8"))
    nether = json.loads((Path(__file__).parent / "nether-ore-texture-manifest.json").read_text(encoding="utf-8"))
    records = list(stone["models"]) + [dict(record, model=Path(record["texture"]).stem) for record in nether["textures"]]
    expected = {record["model"]: record for record in records}
    models_dir = RESOURCES / ASSET_ROOT / "models/block"
    all_ore_models = {path.stem for path in models_dir.glob("*.json")
                      if path.stem.startswith(("ore_", "cluster_", "deepslate_ore_", "deepslate_cluster_"))}
    excluded = {name for name in all_ore_models if name in SPECIAL_MODELS or name.startswith(SPECIAL_PREFIXES)}
    actual_scope = all_ore_models - excluded
    if actual_scope != set(expected):
        raise AssertionError(f"Model coverage drift: missing={actual_scope - set(expected)}, extra={set(expected) - actual_scope}")
    if len(actual_scope) != 56:
        raise AssertionError(f"Unexpected audited ore scope: {len(actual_scope)}")
    images = records + stone["compatibility_textures"]
    audited = {ASSET_ROOT + "textures/block/" + record["texture"]: record["output_sha256"] for record in images}
    aliases_path = ROOT / "src/main/resource-aliases.json"
    aliases_bytes = aliases_path.read_bytes()
    aliases = json.loads(aliases_bytes)
    groups = aliases["groups"]
    alias_to_source = {alias: group["source"] for group in groups for alias in group["aliases"]}
    source_groups = {group["source"]: group for group in groups}
    updates = 0
    for resource, expected_hash in audited.items():
        if resource in alias_to_source:
            raise AssertionError(f"Rebuilder materialized an alias: {resource}")
        content = (RESOURCES / resource).read_bytes()
        if sha(content) != expected_hash:
            raise AssertionError(f"Texture hash mismatch: {resource}")
        if resource in source_groups:
            group = source_groups[resource]
            if group["sha256"] != expected_hash:
                if not args.sync_alias_hashes:
                    raise AssertionError(f"Stale ore resource alias hash: {resource}")
                group["sha256"] = expected_hash
                updates += 1
    if args.sync_alias_hashes and updates:
        # Match the repository's manifest serialization, preserving group membership.
        aliases_path.write_text(json.dumps(aliases, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

    def effective(resource):
        return (RESOURCES / alias_to_source.get(resource, resource)).read_bytes()

    for name, record in expected.items():
        model = json.loads((models_dir / (name + ".json")).read_text(encoding="utf-8-sig"))
        reference = model["textures"]["all"]
        resource = "assets/" + reference.replace(":", "/textures/") + ".png"
        if resource != ASSET_ROOT + "textures/block/" + record["texture"]:
            raise AssertionError(f"Model is not bound to audited texture: {name}")
        if sha(effective(resource)) != record["output_sha256"]:
            raise AssertionError(f"Resolved model texture differs: {name}")
        if args.output:
            for relative in (ASSET_ROOT + "models/block/" + name + ".json", resource):
                if (args.output / relative).read_bytes() != effective(relative):
                    raise AssertionError(f"Processed resource differs: {relative}")
    alias_count = 0
    for resource in audited:
        group = source_groups.get(resource)
        if group:
            for alias in group["aliases"]:
                if (RESOURCES / alias).exists():
                    raise AssertionError(f"Alias unexpectedly materialized: {alias}")
                if args.output and (args.output / alias).read_bytes() != effective(resource):
                    raise AssertionError(f"Processed alias has stale ore image: {alias}")
                alias_count += 1
    coal = next(record for record in nether["textures"] if record["texture"] == "ore_nether_coal.png")
    metadata_path = ASSET_ROOT + "textures/block/ore_nether_coal.png.mcmeta"
    metadata = effective(metadata_path)
    if sha(metadata) != coal["animation_metadata_sha256"]:
        raise AssertionError("Nether coal animation metadata changed")
    if len(coal["frames"]) != 3 or coal["size"] != [16, 48] or json.loads(metadata)["animation"] != {"frametime": 4}:
        raise AssertionError("Nether coal source animation contract drift")
    if args.output and (args.output / metadata_path).read_bytes() != metadata:
        raise AssertionError("Processed nether coal metadata differs")
    # Record the untouched independent-host images and require identical output bytes.
    protected = {}
    for name in sorted(excluded):
        model = json.loads((models_dir / (name + ".json")).read_text(encoding="utf-8-sig"))
        for reference in model.get("textures", {}).values():
            if reference.startswith("#") or ":" not in reference:
                continue
            resource = "assets/" + reference.replace(":", "/textures/") + ".png"
            if resource in audited:
                raise AssertionError(f"Independent host shares a replaced texture: {name}:{resource}")
            try:
                content = effective(resource)
            except FileNotFoundError:
                # Native Minecraft textures are not copied into mod resources.
                if resource.startswith("assets/minecraft/"):
                    continue
                raise
            protected[resource] = sha(content)
            if args.output and (args.output / resource).read_bytes() != content:
                raise AssertionError(f"Independent host differs in processed resources: {resource}")
    report = {"models_checked": len(expected), "independent_host_models_excluded": sorted(excluded),
              "canonical_images_checked": len(audited), "alias_images_checked": alias_count,
              "alias_hashes_updated": updates, "nether_coal_frames": 3, "nether_coal_frametime": 4,
              "protected_resources": protected, "processed_resources_checked": bool(args.output)}
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print(json.dumps({key: value for key, value in report.items() if key not in {"protected_resources", "independent_host_models_excluded"}}, indent=2))


if __name__ == "__main__":
    main()
