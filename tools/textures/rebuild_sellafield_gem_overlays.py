"""Extract clean modern gem pixels for every existing Sellafield gem variant.

The user explicitly requests modern Minecraft diamond/emerald artwork with no
stone or gray-tinted rim. The source palettes are classified explicitly: retain
gem colors/highlights, remove neutral stone and low-chroma gray-green/gray-cyan
edge colors. Retained pixels keep exact source RGBA and positions.
"""

import argparse
import hashlib
import io
import json
from pathlib import Path
from zipfile import ZipFile

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
RESOURCES = ROOT / "src/main/resources"
ASSETS = "assets/hbm_ntm_rebirth/"
TOOLS = Path(__file__).parent
GEM_PALETTES = {
    "diamond": {(213, 255, 246), (119, 231, 209), (35, 150, 152), (30, 208, 214)},
    "emerald": {(217, 255, 235), (65, 243, 132), (28, 152, 41), (23, 197, 68),
                (23, 221, 98), (0, 123, 24)},
}
REMOVED_TINTED_RIM_PALETTES = {
    "diamond": {(141, 173, 177)},
    "emerald": {(82, 107, 80), (55, 91, 62)},
}


def sha(data):
    return hashlib.sha256(data).hexdigest()


def png(image):
    output = io.BytesIO()
    image.save(output, format="PNG")
    return output.getvalue()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--client-jar", type=Path, required=True)
    parser.add_argument("--check", action="store_true")
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    work = ROOT / "build-codex-sellafield-gems"
    review = work / "review"
    if not args.check:
        (work / "before").mkdir(parents=True, exist_ok=True)
        review.mkdir(parents=True, exist_ok=True)
    manifest_path = ROOT / "src/main/resource-aliases.json"
    aliases = json.loads(manifest_path.read_text(encoding="utf-8"))
    paths = {alias: group["source"] for group in aliases["groups"] for alias in group["aliases"]}
    groups = {group["source"]: group for group in aliases["groups"]}

    def resource(path):
        return (RESOURCES / paths.get(path, path)).read_bytes()

    records = []
    overlays = {}
    befores = {}
    with ZipFile(args.client_jar) as jar:
        base_bytes = jar.read("assets/minecraft/textures/block/stone.png")
        if sha(base_bytes) != "0096954ee757a2184f96e5e300953a6c41855ee49e8e5ad90aeeb0444953fd9d":
            raise AssertionError("Expected audited Minecraft 1.20.1 client assets")
        for kind, count in (("diamond", 37), ("emerald", 46)):
            member = f"assets/minecraft/textures/block/{kind}_ore.png"
            original_bytes = jar.read(member)
            original = Image.open(io.BytesIO(original_bytes)).convert("RGBA")
            if original.size != (16, 16):
                raise AssertionError("Expected 16px vanilla ore")
            mask = Image.new("L", (16, 16))
            overlay = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
            coordinates = []
            for y in range(16):
                for x in range(16):
                    red, green, blue, alpha = original.getpixel((x, y))
                    if red == green == blue or (red, green, blue) in REMOVED_TINTED_RIM_PALETTES[kind]:
                        continue
                    if (red, green, blue) not in GEM_PALETTES[kind]:
                        raise AssertionError(f"Unexpected non-mineral chromatic pixel: {kind}:{x},{y}")
                    mask.putpixel((x, y), 255)
                    overlay.putpixel((x, y), (red, green, blue, alpha))
                    coordinates.append([x, y])
            if len(coordinates) != count:
                raise AssertionError(f"Modern gem pixel support changed: {kind}")
            relative = ASSETS + f"textures/block/ore_overlay_{kind}.png"
            destination = RESOURCES / relative
            before_path = work / "before" / destination.name
            befores[kind] = Image.open(io.BytesIO(before_path.read_bytes() if before_path.exists() else destination.read_bytes())).convert("RGBA")
            payload = png(overlay)
            if args.check:
                if destination.read_bytes() != payload:
                    raise AssertionError(f"Published overlay does not match clean modern extraction: {kind}")
                if groups[relative]["sha256"] != sha(payload):
                    raise AssertionError("Resource aliases have stale gem overlay hashes")
            else:
                if not before_path.exists():
                    before_path.write_bytes(destination.read_bytes())
                destination.write_bytes(payload)
                groups[relative]["sha256"] = sha(payload)
                (TOOLS / "masks" / f"sellafield_modern_{kind}.png").write_bytes(png(mask))
            decoded = Image.open(io.BytesIO(destination.read_bytes())).convert("RGBA")
            for y in range(16):
                for x in range(16):
                    pixel = decoded.getpixel((x, y))
                    if mask.getpixel((x, y)):
                        if pixel != original.getpixel((x, y)):
                            raise AssertionError("Mineral colors or positions changed")
                    elif pixel != (0, 0, 0, 0):
                        raise AssertionError("Residual host/hidden color outside modern mineral mask")
            overlay_models = []
            for variant in range(4):
                suffix = f"_{variant}" if variant else ""
                name = f"ore_sellafield_{kind}{suffix}"
                model_resource = ASSETS + f"models/block/{name}.json"
                model = json.loads(resource(model_resource))
                if model["textures"]["overlay"] != f"hbm_ntm_rebirth:block/ore_overlay_{kind}":
                    raise AssertionError(f"Variant missed modern overlay: {name}")
                if model["textures"]["base"] != f"hbm_ntm_rebirth:block/sellafield_slaked{suffix}":
                    raise AssertionError(f"Independent molten background changed: {name}")
                overlay_models.append(name)
            blockstate_resource = ASSETS + f"blockstates/ore_sellafield_{kind}.json"
            states = json.loads(resource(blockstate_resource))["variants"]
            if len(states) != 16:
                raise AssertionError("Lost radiation levels")
            for level in range(16):
                if {entry["model"].split("/")[-1] for entry in states[f"level={level}"]} != set(overlay_models):
                    raise AssertionError("Some radiation/background variant is not wired")
            parent = json.loads(resource(ASSETS + "models/block/ore_sellafield_diamond.json"))
            for element in parent["elements"]:
                for face in element["faces"].values():
                    if face["texture"] == "#overlay" and "tintindex" in face:
                        raise AssertionError("Gem overlay must not receive background radiation tint")
                    if face["texture"] == "#base" and face.get("tintindex") != 0:
                        raise AssertionError("Molten substrate must keep its existing radiation tint")
            runtime_paths = [relative, *groups[relative]["aliases"], blockstate_resource,
                             *[ASSETS + f"models/block/{name}.json" for name in overlay_models]]
            if args.output:
                for path in runtime_paths:
                    if (args.output / path).read_bytes() != resource(path):
                        raise AssertionError(f"Processed gem resource differs: {path}")
            records.append({"mineral": kind, "minecraft_source": member, "source_sha256": sha(original_bytes),
                            "overlay": relative, "overlay_sha256": sha(payload), "foreground_pixels": count,
                            "transparent_pixels": 256 - count, "foreground_coordinates_xy": coordinates,
                            "retained_source_palette": [list(color) for color in sorted(GEM_PALETTES[kind])],
                            "removed_gray_tinted_rim_palette": [list(color) for color in sorted(REMOVED_TINTED_RIM_PALETTES[kind])],
                            "models": overlay_models, "radiation_levels": 16, "background_variants": 4,
                            "alias_paths": groups[relative]["aliases"]})
            overlays[kind] = overlay
    audit = {"minecraft": "1.20.1", "extraction": "explicit source gem/highlight palette; neutral and gray-tinted edge pixels transparent",
             "models_checked": 8, "states_checked": 32, "background_level_combinations": 128,
             "minerals": records}
    audit_path = TOOLS / "sellafield-modern-gem-manifest.json"
    if args.check:
        if json.loads(audit_path.read_text(encoding="utf-8")) != audit:
            raise AssertionError("Published gem extraction manifest drift")
    else:
        manifest_path.write_text(json.dumps(aliases, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
        audit_path.write_text(json.dumps(audit, indent=2) + "\n", encoding="utf-8")
        font = ImageFont.truetype("C:/Windows/Fonts/msyh.ttc", 20)
        small = ImageFont.truetype("C:/Windows/Fonts/msyh.ttc", 15)
        sheet = Image.new("RGB", (940, 8 * 190 + 80), "#22262c")
        draw = ImageDraw.Draw(sheet)
        draw.text((18, 12), "熔融钻石／绿宝石：旧覆盖层 — 现代矿物层 — 替换后（4种背景全列）", font=font, fill="white")
        for index, (kind, variant) in enumerate((k, v) for k in overlays for v in range(4)):
            suffix = f"_{variant}" if variant else ""
            background = Image.open(io.BytesIO(resource(ASSETS + f"textures/block/sellafield_slaked{suffix}.png"))).convert("RGBA")
            old = Image.alpha_composite(background, befores[kind])
            after = Image.alpha_composite(background, overlays[kind])
            y = index * 190 + 80
            draw.text((18, y + 15), ("钻石" if kind == "diamond" else "绿宝石") + f" 背景{variant}", font=font, fill="white")
            for x, tile in ((210, old), (460, overlays[kind]), (710, after)):
                for by in range(22):
                    for bx in range(22):
                        shade = 65 if (bx + by) % 2 else 42
                        draw.rectangle((x + bx * 8, y + by * 8, x + bx * 8 + 7, y + by * 8 + 7), fill=(shade,) * 3)
                big = tile.resize((176, 176), Image.Resampling.NEAREST)
                sheet.paste(big, (x, y), big)
        sheet.save(review / "all-backgrounds-before-after.png")
        # Contact sheet covers every radiation level; tint applies to substrate only.
        for kind in overlays:
            grid = Image.new("RGB", (16 * 80 + 140, 4 * 102 + 80), "#22262c")
            draw = ImageDraw.Draw(grid)
            draw.text((12, 8), ("钻石" if kind == "diamond" else "绿宝石") + "：全部16辐射等级 × 4种背景", font=font, fill="white")
            for level in range(16):
                draw.text((140 + level * 80, 44), str(level), font=small, fill="white")
                for variant in range(4):
                    suffix = f"_{variant}" if variant else ""
                    base = Image.open(io.BytesIO(resource(ASSETS + f"textures/block/sellafield_slaked{suffix}.png"))).convert("RGBA")
                    shade = round((1 - level / 15) * 255)
                    base.putdata([tuple((channel * shade) // 255 for channel in pixel[:3]) + (255,) for pixel in base.get_flattened_data()])
                    result = Image.alpha_composite(base, overlays[kind])
                    grid.paste(result.resize((72, 72), Image.Resampling.NEAREST), (140 + level * 80, 80 + variant * 102))
                    if level == 0:
                        draw.text((12, 90 + variant * 102), f"背景{variant}", font=font, fill="white")
            grid.save(review / f"{kind}-all-levels.png")
        for kind in overlays:
            overlays[kind].save(review / f"{kind}-transparent-layer.png")
    print(json.dumps({"modern_gem_pixels": {record["mineral"]: record["foreground_pixels"] for record in records},
                      "models": 8, "blockstates": 32, "visual_combinations": 128,
                      "neutral_host_pixels_retained": 0, "processed_resources_checked": bool(args.output)}, indent=2))


if __name__ == "__main__":
    main()
