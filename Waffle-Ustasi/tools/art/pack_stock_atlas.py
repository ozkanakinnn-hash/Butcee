"""Pack generated transparent sprite sheets into uniform 6-column stock atlas.
Usage: python tools/art/pack_stock_atlas.py fruit.png extras.png sauces.png output.webp
Each input is exactly 3 rows of six isolated trays from full to empty.
"""
from PIL import Image
from scipy import ndimage
import numpy as np
import sys

CELL = (240, 180)
atlas = Image.new("RGBA", (CELL[0] * 6, CELL[1] * 9))
for sheet, path in enumerate(sys.argv[1:4]):
    image = Image.open(path).convert("RGBA")
    pixels = np.array(image)
    labels, count = ndimage.label(pixels[:, :, 3] > 170)
    sizes = np.bincount(labels.ravel())
    sizes[0] = 0
    objects = ndimage.find_objects(labels)
    largest = np.argsort(sizes)[-18:]
    assert all(sizes[n] > 30000 for n in largest), "Expected 18 distinct tray silhouettes"
    largest = sorted(largest, key=lambda n: objects[n-1][0].start)
    for row in range(3):
        ids = sorted(largest[row*6:(row+1)*6], key=lambda n: objects[n-1][1].start)
        for col, n in enumerate(ids):
            y, x = objects[n-1]
            # Retain the connected pan silhouette and antialiased edge only.
            # Remove generator's colored low-alpha shadow haze between sprites.
            box = (slice(max(y.start-2, 0), min(y.stop+2, pixels.shape[0])),
                   slice(max(x.start-2, 0), min(x.stop+2, pixels.shape[1])))
            tile = pixels[box].copy()
            mask = ndimage.binary_dilation(labels[box] == n, iterations=2)
            tile[:, :, 3] = np.where(mask, tile[:, :, 3], 0)
            sprite = Image.fromarray(tile).resize((236, 176), Image.Resampling.LANCZOS)
            atlas.alpha_composite(sprite, (col*CELL[0]+2, (sheet*3+row)*CELL[1]+2))
atlas.save(sys.argv[4], "WEBP", quality=91, method=6)
