"""Publish BlockDynamicSlag's original two-endpoint material texture remap."""
import argparse
from pathlib import Path
import re
import runpy
import sys

TOOLS = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(TOOLS))
from resource_aliases import ResourceSources


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--legacy-root", type=Path, required=True)
    args = parser.parse_args()
    root = TOOLS.parent
    resources = ResourceSources()
    remap = runpy.run_path(str(TOOLS / "materialize-legacy-autogen-textures.py"))["remap"]
    source = args.legacy_root / "src/main/java/com/hbm/inventory/material/Mats.java"
    palettes = {}
    for line in source.read_text(encoding="utf-8").splitlines():
        match = re.match(r"\s*public static final NTMMaterial\s+(MAT_\w+)\s*=", line)
        colors = re.findall(r"0x([0-9a-fA-F]{6})\b", line)
        if match:
            palettes[match[1]] = (tuple(int(c, 16) for c in colors[-3:]) if len(colors) >= 3
                                  else (int(colors[0], 16),) * 3 if colors
                                  else (0xFF4A00, 0x802000, 0xFF4A00))
    count = 0
    modern = root / "src/main/java/com/hbm/inventory/material/Mats.java"
    for line in modern.read_text(encoding="utf-8").splitlines():
        match = re.match(r"\s*public static final NTMMaterial\s+(MAT_\w+)\s*=\s*make\w*\(([^,]+),", line)
        if not match:
            continue
        colors = re.findall(r"0x([0-9a-fA-F]{6})\b", line)
        palette = (tuple(int(c, 16) for c in colors[-3:]) if len(colors) >= 3
                   else (int(colors[0], 16),) * 3 if colors
                   else (0xFF4A00, 0x802000, 0xFF4A00))
        if palette != palettes[match[1]]:
            raise ValueError(f"Material palette differs from legacy: {match[1]}")
        if palette[0] == palette[1]:
            continue
        expression = match[2].replace("_VS", "0").replace("_AS", "30").replace("_ES", "20000")
        material_id = sum(int(part.strip().replace("_", "")) for part in expression.split("+"))
        output = root / f"src/main/resources/assets/hbm_ntm_rebirth/textures/block/slag/{material_id}.png"
        remap(args.legacy_root, "slag", output, *palette, resources, folder="blocks")
        count += 1
    print(f"Materialized {count} source-remapped slag textures")


if __name__ == "__main__":
    main()
