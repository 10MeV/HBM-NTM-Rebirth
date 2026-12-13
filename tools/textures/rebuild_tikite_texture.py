"""Extract the 1.7.10 Tikite mineral pixels and rebase them on 1.20.1 End stone."""

import argparse
import hashlib
import io
from pathlib import Path
from zipfile import ZipFile

from PIL import Image


def end_stone(client, directory, expected_hash):
    with ZipFile(client) as jar:
        data = jar.read(f"assets/minecraft/textures/{directory}/end_stone.png")
    if hashlib.sha256(data).hexdigest() != expected_hash:
        raise ValueError(f"Unexpected End stone texture in {client}")
    return Image.open(io.BytesIO(data)).convert("RGBA")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--legacy-root", type=Path, required=True)
    parser.add_argument("--legacy-client-jar", type=Path, required=True)
    parser.add_argument("--client-jar", type=Path, required=True)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    source = args.legacy_root / "src/main/resources/assets/hbm/textures/blocks/ore_tikite_alt.png"
    output = Path(__file__).resolve().parents[2] / "src/main/resources/assets/hbm_ntm_rebirth/textures/block" / source.name
    ore = Image.open(source).convert("RGBA")
    old = end_stone(args.legacy_client_jar, "blocks", "f697d8b3dae3c855da45d0a5b1c272b0f61631ee7885b82d7626b62da966a3de")
    modern = end_stone(args.client_jar, "block", "fd22923c76db371031fc5d1163f3be1f477487adb13f575bec7055da7df2713c")
    if ore.size != old.size:
        raise ValueError("Tikite does not match the legacy host dimensions")
    # Every non-mineral pixel matches the old host at the same coordinate.
    result = modern.copy()
    minerals = 0
    for y in range(ore.height):
        for x in range(ore.width):
            if ore.getpixel((x, y)) != old.getpixel((x, y)):
                result.putpixel((x, y), ore.getpixel((x, y)))
                minerals += 1
    if minerals != 37:
        raise ValueError(f"Review changed Tikite artwork: found {minerals} mineral pixels")
    if not args.check:
        result.save(output)
    if Image.open(output).convert("RGBA") != result:
        raise ValueError(f"Incorrect Tikite composite in {output}")
    print(f"{output.name}: 37 mineral pixels, 219 End stone pixels, sha256={hashlib.sha256(output.read_bytes()).hexdigest()}")


if __name__ == "__main__":
    main()
