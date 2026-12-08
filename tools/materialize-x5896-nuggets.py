"""Materialize only the user-authorized x5896 nugget slice; run from the port root."""
import argparse
import importlib.util
import json
import re
from collections import Counter
from pathlib import Path

from resource_aliases import ResourceSources

MATERIALS = {
    "titanium": ("MAT_TITANIUM", "titanium"),
    "copper": ("MAT_COPPER", "copper"),
    "tungsten": ("MAT_TUNGSTEN", "tungsten"),
    "aluminium": ("MAT_ALUMINIUM", "aluminum"),
    "boron": ("MAT_BORON", "boron"),
    "sodium": ("MAT_SODIUM", "sodium"),
    "strontium": ("MAT_STRONTIUM", "strontium"),
    "lithium": ("MAT_LITHIUM", "lithium"),
}
MOD = "hbm_ntm_rebirth:"
NORMALIZE = None
CATALOG = None


def write_json(path, data):
    if "type" in data and NORMALIZE is not None:
        data = NORMALIZE(data, CATALOG["items"], Counter(), CATALOG.get("tag_aliases", {}))
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def language(path):
    return dict(line.split("=", 1) for line in path.read_text(encoding="utf-8-sig").splitlines()
                if "=" in line and not line.startswith("#"))


def shaped(output, count, tag, pattern):
    return {"type": "minecraft:crafting_shaped", "category": "misc",
            "key": {"#": {"tag": "forge:" + tag}}, "pattern": pattern,
            "result": {"item": output, **({"count": count} if count != 1 else {})},
            "show_notification": True}


def shapeless(output, count, tag, inputs=1):
    return {"type": "minecraft:crafting_shapeless", "category": "misc",
            "ingredients": [{"tag": "forge:" + tag} for _ in range(inputs)],
            "result": {"item": output, **({"count": count} if count != 1 else {})}}


def main():
    global NORMALIZE, CATALOG
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--x5896-root", type=Path, required=True)
    args = parser.parse_args()
    port = Path(__file__).resolve().parents[1]
    tag_normalizer = port / "scripts/normalize_common_recipe_tags.py"
    normalize_spec = importlib.util.spec_from_file_location("common_recipe_tags", tag_normalizer)
    normalize_module = importlib.util.module_from_spec(normalize_spec)
    normalize_spec.loader.exec_module(normalize_module)
    NORMALIZE = normalize_module.normalize
    CATALOG = json.loads((port / "scripts/data/common_recipe_material_tags.json").read_text(encoding="utf-8-sig"))
    source = args.x5896_root / "src/main"
    root = Path("src/main/resources")
    assets = root / "assets/hbm_ntm_rebirth"
    recipes = root / "data/hbm_ntm_rebirth/recipes/parts"
    remap_path = Path(__file__).with_name("materialize-legacy-autogen-textures.py")
    spec = importlib.util.spec_from_file_location("legacy_autogen", remap_path)
    remapper = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(remapper)
    resources = ResourceSources()
    mats = (source / "java/com/hbm/inventory/material/Mats.java").read_text(encoding="utf-8")
    palettes = {}
    for line in mats.splitlines():
        match = re.search(r"NTMMaterial\s+(MAT_\w+)\s*=", line)
        colors = re.findall(r"0x([0-9A-Fa-f]{6})\b", line)
        if match and len(colors) >= 3:
            palettes[match[1]] = [int(color, 16) for color in colors[-3:]]
    for material, (constant, _) in MATERIALS.items():
        name = "nugget_" + material
        output = assets / "textures/item/autogen" / (name + ".png")
        output.parent.mkdir(parents=True, exist_ok=True)
        remapper.remap(args.x5896_root, "nugget_raw", output, *palettes[constant], resources)
        write_json(assets / "models/item" / (name + ".json"), {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": MOD + "item/autogen/" + name}})
    for locale, old_locale in (("en_us", "en_US"), ("zh_cn", "zh_CN")):
        legacy_lang = language(source / "resources/assets/hbm/lang" / (old_locale + ".lang"))
        path = assets / "lang" / (locale + ".json")
        modern_lang = json.loads(path.read_text(encoding="utf-8-sig"))
        for material, (_, lang_key) in MATERIALS.items():
            modern_lang["item.hbm_ntm_rebirth.nugget_" + material] = legacy_lang["matshape.nugget"] % legacy_lang["hbmmat." + lang_key]
        write_json(path, modern_lang)
    # Every new material and missing existing nugget family receives its full reversible cycle.
    for material in [*MATERIALS, "desh", "cobalt", "pu_mix"]:
        tag_material = "plutonium_rg" if material == "pu_mix" else material
        ingot = "minecraft:copper_ingot" if material == "copper" else MOD + ("lithium" if material == "lithium" else "ingot_" + material)
        compact = "ingot_pu_mix_compact" if material == "pu_mix" else "ingot_" + material + "_from_nuggets"
        write_json(recipes / (compact + ".json"), shaped(ingot, 1, "nuggets/" + tag_material, ["###"] * 3))
        write_json(recipes / ("nugget_" + material + "_from_ingot.json"), shapeless(MOD + "nugget_" + material, 9, "ingots/" + tag_material))
    for material in ("americium_fuel", "australium_lesser", "australium_greater"):
        compact = "billet_americium_fuel_from_fuel_nuggets" if material == "americium_fuel" else "billet_" + material + "_from_nuggets"
        write_json(recipes / (compact + ".json"), shaped(MOD + "billet_" + material, 1, "nuggets/" + material, ["###"] * 2))
        write_json(recipes / ("nugget_" + material + "_from_billet.json"), shapeless(MOD + "nugget_" + material, 6, "billets/" + material))
    write_json(recipes / "billet_americium_fuel_from_ingots.json", shaped(MOD + "billet_americium_fuel", 3, "ingots/americium_fuel", ["##"]))
    write_json(recipes / "ingot_americium_fuel_from_billets.json", shapeless(MOD + "ingot_americium_fuel", 2, "billets/americium_fuel", 3))
    print("Materialized 8 source-remapped nugget assets and names, 30 missing nugget/billet recipes")


if __name__ == "__main__":
    main()
