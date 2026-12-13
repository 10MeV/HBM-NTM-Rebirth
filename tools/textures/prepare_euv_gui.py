"""Remove the original mask slot using neighboring pixels, preserving the supplied GUI scale."""
import argparse
from pathlib import Path
from PIL import Image


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('source', type=Path)
    parser.add_argument('output', type=Path)
    args = parser.parse_args()
    image = Image.open(args.source).convert('RGBA')
    original = image.copy()
    pixels = image.load()
    # Native 18x18 center mask socket: x56..73,y34..51. Reconstruct the
    # straight optical beams from source left/right and top/bottom neighbors.
    x0, y0, x1, y1 = 56, 34, 74, 52
    for _ in range(60):
        for y in range(y0, y1):
            for x in range(x0, x1):
                adjacent = [pixels[x, y-1], pixels[x, y+1], pixels[x-1, y], pixels[x+1, y]]
                pixels[x, y] = tuple(round(sum(p[channel] for p in adjacent) / 4) for channel in range(4))
    # Restore the source pixel-art palette after interpolation, avoiding blurred new colors.
    palette = set(original.getpixel((x, y)) for y in range(y0-2, y1+2) for x in range(x0-2, x1+2)
                  if not (x0 <= x < x1 and y0 <= y < y1))
    for y in range(y0, y1):
        for x in range(x0, x1):
            value = pixels[x, y]
            pixels[x, y] = min(palette, key=lambda color: sum((color[c] - value[c]) ** 2 for c in range(3)))
    # Keep an independently editable, programmatically extracted mask icon.
    args.output.parent.mkdir(parents=True, exist_ok=True)
    original.crop((x0, y0, x1, y1)).save(args.output.with_name('euv_mask_slot_source.png'))
    image.save(args.output)
    assert image.crop((0, 0, image.width, y0)).tobytes() == original.crop((0, 0, image.width, y0)).tobytes()
    assert image.crop((0, y1, image.width, image.height)).tobytes() == original.crop((0, y1, image.width, image.height)).tobytes()
    print('Removed mask slot at (56,34,18,18); all other pixels unchanged.')


if __name__ == '__main__': main()
