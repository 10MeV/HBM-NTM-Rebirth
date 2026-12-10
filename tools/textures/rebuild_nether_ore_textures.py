"""Rebase source-backed nether ore artwork on Minecraft 1.20.1 netherrack.

Requires Pillow. Reads reviewed mineral-core masks for each frame. Preserve
the source core verbatim and separate source edge/glow lighting from the old
substrate before applying it to the modern host. Do not clip the entire rim
merely because it is shared by multiple ore colors. Exact old rock is replaced.
"""

import argparse
import hashlib
import io
import json
from pathlib import Path
from zipfile import ZipFile

from PIL import Image, ImageDraw


OLD_MEMBER = "assets/minecraft/textures/blocks/netherrack.png"
NEW_MEMBER = "assets/minecraft/textures/block/netherrack.png"
OLD_HOST_SHA256 = "aa436e0d46eb6ea0e722f41c67f92fdcae382a2cf35b2ce84d2db99c8a09a728"
NEW_HOST_SHA256 = "049ad49afec08357297f4248609d83e9bdfa973ec34a8c1fc25b7d8ed54698a8"


def sha256(data):
    return hashlib.sha256(data).hexdigest()


def image(data):
    return Image.open(io.BytesIO(data)).convert("RGBA")


def transfer_edge(source, old_host, new_host):
    """Transfer source edge lighting without copying the old rock underneath.

    A darkened channel is a multiply layer; a lightened channel is a screen
    layer. This reconstructs the exact source channel over its old substrate,
    is identity on identical rock, and preserves the mineral-edge/glow effect
    over the new substrate. Mineral-core pixels remain copied verbatim.
    """
    channels = []
    for source_channel, old_channel, new_channel in zip(source[:3], old_host[:3], new_host[:3]):
        if source_channel == old_channel:
            value = new_channel
        elif source_channel < old_channel:
            value = round(new_channel * source_channel / old_channel)
        else:
            value = round(new_channel + (255 - new_channel) * (source_channel - old_channel) / (255 - old_channel))
        channels.append(max(0, min(255, value)))
    return (*channels, 255)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--legacy-root", type=Path, required=True)
    parser.add_argument("--legacy-client-jar", type=Path, required=True)
    parser.add_argument("--client-jar", type=Path, required=True)
    parser.add_argument("--preview-dir", type=Path, default=Path("build-codex-texture-preview"))
    parser.add_argument("--check", action="store_true", help="Validate current textures without writing files")
    args = parser.parse_args()
    root = Path(__file__).resolve().parents[2]
    legacy = args.legacy_root / "src/main/resources/assets/hbm/textures/blocks"
    output = root / "src/main/resources/assets/hbm_ntm_rebirth/textures/block"
    review = json.loads((Path(__file__).parent / "nether-mask-review.json").read_text(encoding="utf-8"))
    reviews = {(record["texture"], record["frame"]): record for record in review["records"]}
    with ZipFile(args.legacy_client_jar) as jar:
        old_bytes = jar.read(OLD_MEMBER)
    with ZipFile(args.client_jar) as jar:
        new_bytes = jar.read(NEW_MEMBER)
    if sha256(old_bytes) != OLD_HOST_SHA256 or sha256(new_bytes) != NEW_HOST_SHA256:
        raise ValueError("Host assets do not match the audited Minecraft 1.7.10 / 1.20.1 textures")
    old_host, new_host = image(old_bytes), image(new_bytes)
    if old_host.size != (16, 16) or new_host.size != (16, 16):
        raise ValueError("Expected exact 16x16 vanilla host textures")
    aliases = json.loads((root / "src/main/resource-aliases.json").read_text(encoding="utf-8"))
    groups = aliases.get("groups", []) if isinstance(aliases, dict) else aliases
    # Resource alias metadata is already published through the canonical source;
    # do not materialize an alias as a second, conflicting physical resource.
    if isinstance(aliases, dict) and not groups:
        groups = next(value for value in aliases.values() if isinstance(value, list))

    def effective_resource(relative):
        direct = root / "src/main/resources" / relative
        if direct.exists():
            return direct.read_bytes(), relative
        for group in groups:
            if relative in group.get("aliases", []):
                return (root / "src/main/resources" / group["source"]).read_bytes(), group["source"]
        raise FileNotFoundError(relative)

    records, previews = [], []
    sources = sorted(legacy.glob("ore_nether_*.png"))
    if len(sources) != 10:
        raise ValueError(f"Expected ten legacy nether ores, found {len(sources)}")
    for source in sources:
        original_bytes = source.read_bytes()
        original = image(original_bytes)
        if original.width != 16 or original.height % 16:
            raise ValueError(f"Unexpected source frame layout: {source.name}")
        result = Image.new("RGBA", original.size)
        frames = []
        for index in range(original.height // 16):
            before = original.crop((0, index * 16, 16, index * 16 + 16))
            reviewed = reviews[(source.name, index)]
            mask_path = Path(__file__).parent / reviewed["mask"]
            mask_bytes = mask_path.read_bytes()
            if sha256(mask_bytes) != reviewed["mask_sha256"] or sha256(original_bytes) != reviewed["source_sha256"]:
                raise AssertionError(f"Mask or source changed since review: {source.name}:{index}")
            mask = Image.open(io.BytesIO(mask_bytes)).convert("L")
            if mask.size != (16, 16) or set(mask.tobytes()) - {0, 255}:
                raise AssertionError(f"Mask must be binary 16x16: {mask_path}")
            reviewed_coordinates = {tuple(xy) for xy in reviewed["coordinates_xy"]}
            actual_coordinates = {(x, y) for y in range(16) for x in range(16) if mask.getpixel((x, y)) == 255}
            if actual_coordinates != reviewed_coordinates:
                raise AssertionError(f"Mask differs from independently reviewed coordinates: {mask_path}")
            after = new_host.copy()
            foreground = Image.new("RGBA", (16, 16))
            support_mask = mask.copy()
            host_count = foreground_count = edge_count = 0
            for y in range(16):
                for x in range(16):
                    pixel = before.getpixel((x, y))
                    old_pixel = old_host.getpixel((x, y))
                    if mask.getpixel((x, y)):
                        after.putpixel((x, y), pixel)
                        foreground.putpixel((x, y), pixel)
                        foreground_count += 1
                    elif pixel == old_pixel or (source.stem == "ore_nether_cobalt"
                            and max(abs(a - b) for a, b in zip(pixel[:3], old_pixel[:3])) <= 1):
                        host_count += 1
                    else:
                        # Preserve the previously over-clipped mineral rim and
                        # smolder glow, while replacing their baked old host.
                        transferred = transfer_edge(pixel, old_pixel, new_host.getpixel((x, y)))
                        after.putpixel((x, y), transferred)
                        foreground.putpixel((x, y), transferred)
                        support_mask.putpixel((x, y), 255)
                        edge_count += 1
            for y in range(16):
                for x in range(16):
                    pixel = before.getpixel((x, y))
                    old_pixel, new_pixel = old_host.getpixel((x, y)), new_host.getpixel((x, y))
                    if mask.getpixel((x, y)):
                        expected = pixel
                    elif support_mask.getpixel((x, y)):
                        expected = transfer_edge(pixel, old_pixel, new_pixel)
                        if transfer_edge(pixel, old_pixel, old_pixel) != pixel:
                            raise AssertionError("Edge separation does not reconstruct original artwork")
                    else:
                        expected = new_pixel
                    if after.getpixel((x, y)) != expected:
                        raise AssertionError(f"Pixel contract mismatch {source.name}:{index}:{x},{y}")
            support_path = Path(__file__).parent / "masks" / ("nether_support_" + source.stem.removeprefix("ore_nether_") + f"_{index}.png")
            foreground_path = Path(__file__).parent / "layers" / (source.stem + f"_{index}.png")
            if args.check:
                if Image.open(support_path).convert("L").tobytes() != support_mask.tobytes():
                    raise AssertionError("Support mask drift")
                if image(foreground_path.read_bytes()).tobytes() != foreground.tobytes():
                    raise AssertionError("Transferred layer drift")
            else:
                support_mask.save(support_path)
                foreground_path.parent.mkdir(parents=True, exist_ok=True)
                foreground.save(foreground_path)
            result.paste(after, (0, index * 16))
            frames.append({"frame": index, "host_pixels_replaced": host_count,
                           "foreground_pixels_preserved": foreground_count,
                           "edge_pixels_restored_without_old_host": edge_count,
                           "core_mask": reviewed["mask"], "core_mask_sha256": reviewed["mask_sha256"],
                           "reviewed_mask": str(support_path.relative_to(Path(__file__).parent)).replace("\\", "/"),
                           "foreground_layer": str(foreground_path.relative_to(Path(__file__).parent)).replace("\\", "/"),
                           "mask_sha256": sha256(support_path.read_bytes())})
            previews.append((source.stem.removeprefix("ore_nether_") + (f" [{index}]" if original.height > 16 else ""), before, support_mask.convert("RGBA"), foreground, after))
        destination = output / source.name
        if not args.check:
            result.save(destination)
        if image(destination.read_bytes()).tobytes() != result.tobytes():
            raise AssertionError(f"PNG roundtrip mismatch {source.name}")
        record = {"texture": source.name, "size": list(original.size), "frames": frames,
                  "source_sha256": sha256(original_bytes), "output_sha256": sha256(destination.read_bytes())}
        metadata = source.with_suffix(".png.mcmeta")
        if metadata.exists():
            data = metadata.read_bytes()
            effective, canonical = effective_resource("assets/hbm_ntm_rebirth/textures/block/" + metadata.name)
            if data != effective:
                raise AssertionError(f"Animation metadata differs from source: {source.name}")
            record["animation_metadata"] = json.loads(data)
            record["animation_metadata_sha256"] = sha256(data)
            record["animation_metadata_canonical"] = canonical
        records.append(record)
    manifest = {"method": "source mineral cores retained verbatim; source-minus-legacy-host edge/glow restored as multiply/screen effects over new host; exact old rock replaced",
                "legacy_host": {"minecraft": "1.7.10", "member": OLD_MEMBER, "sha256": sha256(old_bytes)},
                "modern_host": {"minecraft": "1.20.1", "member": NEW_MEMBER, "sha256": sha256(new_bytes)},
                "textures": records}
    if not args.check:
        (Path(__file__).parent / "nether-ore-texture-manifest.json").write_text(
            json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
    if args.check:
        print("PASS: 10 textures / 12 frames; mineral cores, restored edge reconstruction, new hosts and metadata valid")
        return
    args.preview_dir.mkdir(parents=True, exist_ok=True)
    sheet = Image.new("RGB", (1060, 42 + len(previews) * 144), "#252525")
    draw = ImageDraw.Draw(sheet)
    draw.text((16, 14), "Name / source / old host / reviewed mask / foreground / new host / result", fill="white")
    for row, (name, before, mask, foreground, after) in enumerate(previews):
        y = 42 + row * 144
        draw.text((16, y + 4), name, fill="white")
        for column, tile in enumerate((before, old_host, mask, foreground, new_host, after)):
            tile = tile.resize((128, 128), Image.Resampling.NEAREST)
            sheet.paste(tile, (180 + column * 144, y), tile if column == 3 else None)
    preview = args.preview_dir / "nether-before-after.png"
    sheet.save(preview)
    print(json.dumps({"textures": len(records), "frames": len(previews),
                      "foreground_pixels_preserved": sum(frame["foreground_pixels_preserved"] for record in records for frame in record["frames"]),
                      "edge_pixels_restored_without_old_host": sum(frame["edge_pixels_restored_without_old_host"] for record in records for frame in record["frames"]),
                      "host_pixels_replaced": sum(frame["host_pixels_replaced"] for record in records for frame in record["frames"]),
                      "preview": str(preview)}, indent=2))


if __name__ == "__main__":
    main()
