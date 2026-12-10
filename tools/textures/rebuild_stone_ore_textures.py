"""Recompose shipped stone/deepslate ores using independently reviewed masks.

Requires Pillow and the original HBM source plus official 1.7.10/1.20.1 clients.
No color thresholding or automatic difference-as-foreground shortcut. The masks
are checked against independent vanilla ore templates and explicit HBM overlays;
standalone stone.png is not the substrate of every legacy ore texture.
"""

import argparse
import hashlib
import io
import json
from pathlib import Path
from zipfile import ZipFile

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
ASSET = ROOT / "src/main/resources/assets/hbm_ntm_rebirth"
OLD_STONE = "assets/minecraft/textures/blocks/stone.png"
MODERN_PREFIX = "assets/minecraft/textures/block/"
HOST_HASHES = (
    "489928bc2549424b7f8d979b7983e4398789dbff80b8c61f68368a02235d6927",
    "0096954ee757a2184f96e5e300953a6c41855ee49e8e5ad90aeeb0444953fd9d",
    "fcba18a824b979157ccce4075b5bc26fd5c4dda6bc0003fc691ae7012856ba22",
)
STONE_MINERALS = (
    "aluminium", "asbestos", "australium", "beryllium", "cinnebar", "cobalt", "coltan",
    "fluorite", "lead", "lignite", "niter", "oil", "oil_empty", "rare", "schrabidium",
    "sulfur", "thorium", "titanium", "tungsten", "uranium", "uranium_scorched",
)
CLUSTERS = ("iron", "titanium", "aluminium", "copper")
DEEP_MINERALS = (
    "alexandrite", "aluminium", "asbestos", "beryllium", "cinnebar", "cobalt", "coltan",
    "fluorite", "lead", "lignite", "niter", "rare", "sulfur", "thorium", "titanium", "tungsten", "uranium",
)
# Existing alternative resource paths are kept consistent, without adding blocks.
COMPATIBILITY = {
    "aluminum_ore": "ore_aluminium", "asbestos_ore": "ore_asbestos",
    "beryllium_ore": "ore_beryllium", "cinnabar_ore": "ore_cinnebar", "cobalt_ore": "ore_cobalt",
    "fluorite_ore": "ore_fluorite", "lead_ore": "ore_lead", "lignite_ore": "ore_lignite",
    "rareground_ore": "ore_rare", "sulfur_ore": "ore_sulfur", "thorium_ore": "ore_thorium",
    "titanium_ore": "ore_titanium", "tungsten_ore": "ore_tungsten", "uranium_ore_h": "ore_uranium",
    "uranium_ore_deepslate": "deepslate_ore_uranium",
    "rareground_ore_deepslate": "deepslate_ore_rare", "ore_salpeter": "ore_niter",
}


def sha(data):
    return hashlib.sha256(data).hexdigest()


def read_image(data):
    return Image.open(io.BytesIO(data)).convert("RGBA")


def png_bytes(image):
    output = io.BytesIO()
    image.save(output, format="PNG")
    return output.getvalue()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--legacy-root", type=Path, required=True)
    parser.add_argument("--legacy-client-jar", type=Path, required=True)
    parser.add_argument("--client-jar", type=Path, required=True)
    parser.add_argument("--check", action="store_true", help="Verify all pixels and outputs without changing source assets")
    parser.add_argument("--preview-dir", type=Path, default=ROOT / "build-codex-all-ore-textures")
    args = parser.parse_args()
    legacy = args.legacy_root / "src/main/resources/assets/hbm/textures/blocks"
    with ZipFile(args.legacy_client_jar) as jar:
        old_bytes = jar.read(OLD_STONE)
    with ZipFile(args.client_jar) as jar:
        stone_bytes = jar.read(MODERN_PREFIX + "stone.png")
        deep_bytes = jar.read(MODERN_PREFIX + "deepslate.png")
    old_stone, stone, deep = map(read_image, (old_bytes, stone_bytes, deep_bytes))
    if tuple(map(sha, (old_bytes, stone_bytes, deep_bytes))) != HOST_HASHES:
        raise ValueError("Host assets do not match the audited Minecraft 1.7.10 / 1.20.1 substrates")
    if any(image.size != (16, 16) for image in (old_stone, stone, deep)):
        raise ValueError("Expected original 16x16 vanilla substrates")
    if read_image((legacy / "stone.png").read_bytes()).tobytes() != old_stone.tobytes():
        raise AssertionError("HBM source stone is not the audited 1.7.10 substrate")
    mask_dir = Path(__file__).parent / "masks"
    audit = json.loads((mask_dir / "stone-mask-audit.json").read_text(encoding="utf-8"))
    reviewed = {record["source"]: record for record in audit["textures"]}
    titanium = json.loads((mask_dir / "ore_titanium.sources.json").read_text(encoding="utf-8"))
    reviewed["ore_titanium.png"] = {
        "source_sha256": titanium["source"]["sha256"], "mask": "ore_titanium.png",
        "mask_sha256": titanium["mask"]["sha256"], "foreground_pixels": titanium["mask"]["foreground_pixels"],
        "reference": "independently matching Minecraft 1.16.5 iron/gold ore substrates; 147 rock pixels removed",
    }
    definitions = []
    for mineral in STONE_MINERALS:
        definitions.append(("ore_" + mineral, "ore_" + mineral, "stone"))
    for mineral in DEEP_MINERALS:
        definitions.append(("deepslate_ore_" + mineral, "ore_" + mineral, "deepslate"))
    for metal in CLUSTERS:
        definitions.extend((("cluster_" + metal, "cluster_" + metal, "stone"),
                            ("deepslate_cluster_" + metal, "cluster_" + metal, "deepslate")))
    records, results, previews = [], {}, {"stone": [], "deepslate": []}
    baseline_dir = args.preview_dir / "before"
    if not args.check:
        baseline_dir.mkdir(parents=True, exist_ok=True)
    for model_id, source_name, host_name in definitions:
        source_bytes = (legacy / (source_name + ".png")).read_bytes()
        original = read_image(source_bytes)
        if original.size != (16, 16):
            raise ValueError(f"Unexpected source dimensions: {source_name}")
        review = reviewed[source_name + ".png"]
        if sha(source_bytes) != review["source_sha256"]:
            raise AssertionError(f"Source artwork differs from reviewed mask: {source_name}")
        mask_bytes = (mask_dir / review["mask"]).read_bytes()
        if sha(mask_bytes) != review["mask_sha256"]:
            raise AssertionError(f"Reviewed extraction mask drift: {source_name}")
        mask = Image.open(io.BytesIO(mask_bytes)).convert("L")
        if mask.size != (16, 16) or not set(mask.get_flattened_data()).issubset({0, 255}):
            raise AssertionError(f"Expected reviewed binary 16x16 mask: {source_name}")
        if sum(bool(value) for value in mask.get_flattened_data()) != review["foreground_pixels"]:
            raise AssertionError(f"Reviewed foreground count drift: {source_name}")
        source_host = review["reference"]
        if model_id in {"deepslate_ore_cinnebar", "deepslate_ore_alexandrite"}:
            # User-reviewed appearance: these two modern hosts must not inherit
            # the pale gray carrier/outline baked into the original source art.
            mask = mask.copy()
            for y in range(16):
                for x in range(16):
                    red, green, blue, _ = original.getpixel((x, y))
                    if red == green == blue:
                        mask.putpixel((x, y), 0)
            custom_mask = mask_dir / (model_id + ".png")
            if args.check:
                if Image.open(custom_mask).convert("L").tobytes() != mask.tobytes():
                    raise AssertionError(f"User-reviewed host-specific mask drift: {model_id}")
            else:
                custom_mask.write_bytes(png_bytes(mask))
            review = dict(review, mask=custom_mask.name,
                          reference=source_host + "; user requested no neutral gray border on this deepslate host")
            mask_bytes = custom_mask.read_bytes()
            source_host = review["reference"]
        foreground = original.copy()
        foreground.putalpha(mask)
        host = stone if host_name == "stone" else deep
        result = host.copy()
        result.paste(original, (0, 0), mask)
        for y in range(16):
            for x in range(16):
                expected = original.getpixel((x, y)) if mask.getpixel((x, y)) else host.getpixel((x, y))
                if result.getpixel((x, y)) != expected:
                    raise AssertionError(f"Lost source foreground or wrong substrate: {model_id}:{x},{y}")
        model_path = ASSET / "models/block" / (model_id + ".json")
        model = json.loads(model_path.read_text(encoding="utf-8-sig"))
        resource = model["textures"]["all"]
        if not resource.startswith("hbm_ntm_rebirth:block/"):
            raise ValueError(f"Unexpected texture owner: {model_id}")
        texture_name = resource.split("/")[-1]
        destination = ASSET / "textures/block" / (texture_name + ".png")
        baseline = baseline_dir / destination.name
        before = read_image(baseline.read_bytes() if baseline.exists() else destination.read_bytes())
        if not args.check and not baseline.exists():
            baseline.write_bytes(destination.read_bytes())
        payload = png_bytes(result)
        if args.check:
            if destination.read_bytes() != payload:
                raise AssertionError(f"Rebuilt texture differs: {destination}")
        else:
            destination.write_bytes(payload)
        if read_image(payload).tobytes() != result.tobytes():
            raise AssertionError("PNG roundtrip changed pixel values")
        foreground_count = sum(bool(value) for value in mask.get_flattened_data())
        records.append({"model": model_id, "texture": texture_name + ".png", "source": source_name + ".png",
                        "source_sha256": sha(source_bytes), "source_host": source_host, "modern_host": host_name,
                        "source_foreground_pixels": foreground_count, "modern_host_pixels": 256 - foreground_count,
                        "mask_sha256": sha(mask.tobytes()), "reviewed_mask": "masks/" + review["mask"],
                        "reviewed_mask_file_sha256": sha(mask_bytes), "output_sha256": sha(payload)})
        results[model_id] = payload
        previews[host_name].append((model_id, before, foreground, result))
    # All shipped alternate reference paths use the same new source-backed art.
    compatibility = []
    for alternate, model_id in COMPATIBILITY.items():
        path = ASSET / "textures/block" / (alternate + ".png")
        if not path.exists():
            raise FileNotFoundError(path)
        payload = results[model_id]
        if args.check:
            if path.read_bytes() != payload:
                raise AssertionError(f"Stale alternate ore texture: {alternate}")
        else:
            path.write_bytes(payload)
        compatibility.append({"texture": alternate + ".png", "same_art_as_model": model_id, "output_sha256": sha(payload)})
    manifest = {"method": "independently reviewed per-source masks, vanilla ore-substrate comparisons and original HBM overlays; no AI artwork",
                "hosts": {"old_stone_sha256": sha(old_bytes), "stone_sha256": sha(stone_bytes), "deepslate_sha256": sha(deep_bytes)},
                "models": records, "compatibility_textures": compatibility}
    manifest_path = Path(__file__).parent / "stone-ore-texture-manifest.json"
    payload = (json.dumps(manifest, indent=2) + "\n").encode("utf-8")
    if args.check:
        if manifest_path.read_bytes() != payload:
            raise AssertionError("Rebuild manifest drift")
    else:
        manifest_path.write_bytes(payload)
        args.preview_dir.mkdir(parents=True, exist_ok=True)
        for host, rows in previews.items():
            sheet = Image.new("RGB", (730, 38 + len(rows) * 150), "#252525")
            draw = ImageDraw.Draw(sheet)
            draw.text((12, 12), "Model / prior shipped texture / exact source foreground / modern host result", fill="white")
            for index, (name, before, foreground, after) in enumerate(rows):
                y = 38 + index * 150
                draw.text((12, y + 4), name, fill="white")
                for column, image in enumerate((before, foreground, after)):
                    x = 235 + column * 160
                    if column == 1:
                        for by in range(16):
                            for bx in range(16):
                                shade = 60 if (bx + by) % 2 else 42
                                draw.rectangle((x + bx * 8, y + by * 8, x + bx * 8 + 7, y + by * 8 + 7), fill=(shade,) * 3)
                    big = image.resize((128, 128), Image.Resampling.NEAREST)
                    sheet.paste(big, (x, y), big)
            sheet.save(args.preview_dir / (host + "-before-foreground-after.png"))
    print(json.dumps({"models": len(records), "compatibility_textures": len(compatibility), "check": args.check,
                      "foreground_pixels": sum(r["source_foreground_pixels"] for r in records),
                      "host_pixels": sum(r["modern_host_pixels"] for r in records)}, indent=2))


if __name__ == "__main__":
    main()
