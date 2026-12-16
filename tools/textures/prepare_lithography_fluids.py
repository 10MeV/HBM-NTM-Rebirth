"""Derive user-requested fluid colors from HBM source pixels, offline only."""
from pathlib import Path
import argparse
import hashlib
import json
from PIL import Image, ImageOps

PORT = Path(__file__).resolve().parents[2]

def recolor(source: Path, dark: str, light: str) -> Image.Image:
    rgba = Image.open(source).convert('RGBA')
    # Preserve the static tank texture's pixel positions and alpha.
    gray = ImageOps.autocontrast(ImageOps.grayscale(rgba))
    result = ImageOps.colorize(gray, dark, light).convert('RGBA')
    result.putalpha(rgba.getchannel('A'))
    return result

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--legacy-root', type=Path,
                        default=Path('E:/hbmqy/raw/Hbm-s-Nuclear-Tech-GIT-master'))
    args = parser.parse_args()
    source = args.legacy_root / 'src/main/resources/assets/hbm/textures'
    target = PORT / 'src/main/resources/assets/hbm_ntm_rebirth/textures'
    for directory in ['gui/fluids', 'block/fluid']:
        (target / directory).mkdir(parents=True, exist_ok=True)
    # Photoresist keeps its first palette and uses the original HBM water tile.
    for name, dark, light in [('photoresist', '#6B4108', '#FFE477'),
                              ('ultrapure_water', '#65B7E8', '#C6EEFF'),
                              ('brine', '#BDDAEB', '#F7FCFF')]:
        water = recolor(source / 'gui/fluids/water_base.png', dark, light)
        water.save(target / 'gui/fluids' / (name + '.png'))
        water.save(target / 'block/fluid' / (name + '.png'))
    water_path = source / 'gui/fluids/water_base.png'
    sources = {'gui/fluids/water_base.png': hashlib.sha256(water_path.read_bytes()).hexdigest()}
    print(json.dumps({'source_sha256': sources, 'output': str(target)}, indent=2))

if __name__ == '__main__':
    main()
