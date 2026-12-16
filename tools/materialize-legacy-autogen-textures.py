"""Materialize the legacy ItemAutogen and ItemBedrockOreNew RGB remaps.

Requires Pillow. Reads only source palettes and existing shared texture models;
explicit legacy texture overrides are preserved. Run from the clean port root.
"""
import argparse
import io
import json
import re
from pathlib import Path

from PIL import Image
from resource_aliases import ResourceSources


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--legacy-root", type=Path, required=True)
    args = parser.parse_args()
    legacy = args.legacy_root
    resources = ResourceSources()
    modern_mats = Path("src/main/java/com/hbm/inventory/material/Mats.java").read_text(encoding="utf-8")
    legacy_mats = (legacy / "src/main/java/com/hbm/inventory/material/Mats.java").read_text(encoding="utf-8")
    palettes = {}
    for line in legacy_mats.splitlines():
        material = re.search(r"NTMMaterial\s+(MAT_\w+)\s*=", line)
        colors = re.findall(r"0x([0-9A-Fa-f]{6})\b", line)
        if material and len(colors) == 1 and "makeSmeltable(" in line:
            # Mats.makeSmeltable(id, dict, color) sets light, dark and molten to the same color.
            # Keep the exact override: missing IDs inherit the preceding model's threshold.
            colors *= 3
        if material and len(colors) >= 3:
            palettes[material[1]] = tuple(int(c, 16) for c in colors[-3:])
    # Every material listed by FoundryScrapsItem.addCreativeStacks needs a
    # matching model threshold. Catch unrecognized source palettes before writing.
    creative_scraps = set(re.findall(
        r"^\s*public static final NTMMaterial\s+(MAT_\w+)\s*=\s*make(?:Smeltable|Additive)\(",
        modern_mats, re.MULTILINE))
    missing = creative_scraps - palettes.keys()
    if missing:
        raise ValueError(f"Missing creative scrap palettes: {', '.join(sorted(missing))}")
    aliases = {}
    for material, names in re.findall(r"registerModernMaterial\((MAT_\w+),\s*([^;]+)\);", modern_mats):
        for name in re.findall(r'"([^"]+)"', names):
            if material in palettes:
                aliases[name] = palettes[material]

    textures = {
        "ingot_raw", "wire_fine", "wire_dense", "bolt", "shell", "pipe",
        "plate_cast", "plate_welded", "part_barrel_light", "part_barrel_heavy",
        "part_receiver_light", "part_receiver_heavy", "part_mechanism", "part_stock", "part_grip",
    }
    root = Path("src/main/resources/assets/hbm_ntm_rebirth")
    output = root / "textures/item/autogen"
    output.mkdir(parents=True, exist_ok=True)
    count = 0
    for model in resources.paths("assets/hbm_ntm_rebirth/models/item", "*.json"):
        data = json.loads(resources.read_bytes(model).decode("utf-8-sig"))
        layer = data.get("textures", {}).get("layer0", "")
        texture = layer.removeprefix("hbm_ntm_rebirth:item/")
        if texture.startswith("autogen/"):
            # Subsequent runs still derive the input from the preserved legacy shape.
            texture = json.loads(Path(__file__).with_name("legacy-autogen-texture-sources.json").read_text(encoding="utf-8")).get(model.stem)
        if texture not in textures:
            continue
        material = next((name for name in sorted(aliases, key=len, reverse=True)
                         if model.stem.endswith("_" + name)), None)
        if material is None:
            raise ValueError(f"No source material for shared texture model: {model}")
        light, dark, molten = aliases[material]
        remap(legacy, texture, output / f"{model.stem}.png", light, dark, molten, resources)
        sources[model.stem] = texture
        data["textures"]["layer0"] = f"hbm_ntm_rebirth:item/autogen/{model.stem}"
        resources.write_text(model, json.dumps(data, ensure_ascii=False, indent=2) + "\n")
        count += 1
    Path(__file__).with_name("legacy-autogen-texture-sources.json").write_text(json.dumps(sources, sort_keys=True, indent=2) + "\n", encoding="utf-8")
    # NBT-backed ItemAutogen families need the same source remap, not a flat tint.
    records = []
    for line in modern_mats.splitlines():
        match = re.search(r"NTMMaterial\s+(MAT_\w+)\s*=\s*make\w*\(([^,]+),", line)
        if not match or match[1] not in palettes:
            continue
        expression = match[2].replace("_VS", "0").replace("_AS", "30").replace("_ES", "20000")
        material_id = sum(int(part.strip().replace("_", "")) for part in expression.split("+"))
        remap(legacy, "scraps", output / f"scraps_{material_id}.png", *palettes[match[1]], resources)
        records.append(material_id)
    scraps = root / "models/item/scraps.json"
    data = json.loads(resources.read_bytes(scraps).decode("utf-8-sig"))
    old_overrides = [entry for entry in data.get("overrides", [])
                     if "hbm_ntm_rebirth:material" not in entry["predicate"]]
    data["overrides"] = []
    for material_id in sorted(records):
        name = f"autogen/scraps_{material_id}"
        write_model(root, name, name, resources)
        data["overrides"].append({"predicate": {"hbm_ntm_rebirth:material": material_id + 1},
                                  "model": "hbm_ntm_rebirth:item/" + name})
    data["overrides"].extend(old_overrides)
    resources.write_text(scraps, json.dumps(data, indent=2) + "\n")
    fragment_index = 1
    for line in modern_mats.splitlines():
        match = re.search(r"NTMMaterial\s+(MAT_\w+)\s*=\s*make\w*\(([^,]+),", line)
        if not match or not re.search(r"setAutogen\([^)]*\bFRAGMENT\b", line):
            continue
        expression = match[2].replace("_VS", "0").replace("_AS", "30").replace("_ES", "20000")
        material_id = sum(int(part.strip().replace("_", "")) for part in expression.split("+"))
        if match[1] == "MAT_BISMUTH":
            texture = "bedrock_ore_fragment_bismuth"
        else:
            texture = f"autogen/fragment_{material_id}"
            remap(legacy, "bedrock_ore_fragment", output / f"fragment_{material_id}.png", *palettes[match[1]], resources)
        write_model(root, f"bedrock_ore_fragment_variant_{fragment_index}", texture, resources)
        fragment_index += 1
    ore_count = materialize_bedrock_ore(legacy, root, resources)
    print(f"Materialized {count} split items, {len(records)} solid scraps, "
          f"{fragment_index - 1} fragments and {ore_count} bedrock ore textures")


def materialize_bedrock_ore(legacy, root, resources):
    # ItemBedrockOreNew.registerIcons remaps each base sprite once. The grade
    # tint is applied in-game, and the processing overlays keep their own RGB.
    source = (legacy / "src/main/java/com/hbm/items/special/ItemBedrockOreNew.java").read_text(encoding="utf-8")
    palettes = re.findall(
        r'^\s*[A-Z_]+\(\s*0x([0-9a-fA-F]{6}),\s*0x([0-9a-fA-F]{6}),\s*"([a-z]+)"',
        source.split("enum BedrockOreType {", 1)[1].split(";", 1)[0], re.MULTILINE)
    grades = source.split("enum BedrockOreGrade {", 1)[1].split(";", 1)[0]
    prefixes = sorted(set(re.findall(r'^\s*[A-Z_]+\(\w+,\s*"([a-z]+)"', grades, re.MULTILINE)))
    if len(palettes) != 6 or len({suffix for _, _, suffix in palettes}) != 6 or len(prefixes) != 6:
        raise ValueError("Expected six bedrock ore palettes and six texture prefixes")
    for light, dark, suffix in palettes:
        for prefix in prefixes:
            texture = f"bedrock_ore_{prefix}_{suffix}"
            remap(legacy, texture, root / f"textures/item/{texture}.png",
                  int(light, 16), int(dark, 16), 0xFFFFFF, resources)
    return len(palettes) * len(prefixes)


def write_model(root, name, texture, resources):
    path = root / f"models/item/{name}.json"
    path.parent.mkdir(parents=True, exist_ok=True)
    resources.write_text(path, json.dumps({"parent": "minecraft:item/generated", "textures": {
        "layer0": "hbm_ntm_rebirth:item/" + texture}}, indent=2) + "\n")


def remap(legacy, texture, output, light, dark, molten, resources, folder="items"):
    image = Image.open(legacy / f"src/main/resources/assets/hbm/textures/{folder}/{texture}.png").convert("RGBA")
    pixels = []
    for r, g, b, a in image.getdata():
        if light != dark:
            rgb = [int(((light >> shift) & 255) + (value - 255) / (80 - 255)
                       * (((dark >> shift) & 255) - ((light >> shift) & 255))) & 255
                   for shift, value in zip((16, 8, 0), (r, g, b))]
        else:
            rgb = [value * ((molten >> shift) & 255) // 255
                   for shift, value in zip((16, 8, 0), (r, g, b))]
        pixels.append((*rgb, a))
    image.putdata(pixels)
    encoded = io.BytesIO()
    image.save(encoded, format="PNG")
    resources.write_bytes(output, encoded.getvalue())


sources = {}
if __name__ == "__main__":
    main()
