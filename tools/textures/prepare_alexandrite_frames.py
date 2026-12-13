"""Publish legacy Alexandrite's light-selected frames as ordinary baked item models."""

import argparse
import json
from pathlib import Path

from PIL import Image


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path, help="1.7.10 textures/items/gem_alexandrite.png")
    args = parser.parse_args()
    assets = Path(__file__).resolve().parents[2] / "src/main/resources/assets/hbm_ntm_rebirth"
    source = Image.open(args.source).convert("RGBA")
    if source.size != (16, 256):
        raise ValueError(f"Expected the 16-frame legacy sheet, got {source.size}")
    models = assets / "models/item"
    textures = assets / "textures/item/alexandrite"
    textures.mkdir(parents=True, exist_ok=True)
    for light in range(16):
        source.crop((0, light * 16, 16, (light + 1) * 16)).save(textures / f"{light}.png")
        model = {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"hbm_ntm_rebirth:item/alexandrite/{light}"},
        }
        (models / f"gem_alexandrite_light_{light}.json").write_text(
            json.dumps(model, indent=2) + "\n", encoding="utf-8"
        )
    root = {
        "parent": "hbm_ntm_rebirth:item/gem_alexandrite_light_0",
        "overrides": [
            {
                "predicate": {"hbm_ntm_rebirth:block_light": light / 15},
                "model": f"hbm_ntm_rebirth:item/gem_alexandrite_light_{light}",
            }
            for light in range(1, 16)
        ],
    }
    (models / "gem_alexandrite.json").write_text(
        json.dumps(root, indent=2) + "\n", encoding="utf-8"
    )
    print("Published 16 source frames, 16 baked models and 15 light overrides.")


if __name__ == "__main__":
    main()
