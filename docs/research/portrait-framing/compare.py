"""Which portraits changed between two galleries, drawn side by side (the first gallery on top).

    uv run --with pillow python docs/research/portrait-framing/compare.py OLD NEW OUT.png [ID ...]

OLD and NEW are gallery folders (::foegallery or ./gradlew galleryOffline). With no ID, every changed monster is
drawn, most changed first. With IDs, only those, changed or not.
"""
import csv
import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw

# The sheet layout written by PortraitGallery: 10 cells a row, inside an 8 px margin.
CELL_W, CELL_H, PICTURE_H, PAD, SHEET_COLS = 140, 183, 134, 8, 10
STRIP_COLS, STRIP_GAP = 12, 14
VISIBLE_STEP, CHANGED_PIXELS = 24, 900


class Gallery:
    def __init__(self, folder):
        self.folder = Path(folder)
        self.sheets = {}
        self.rows = {}
        self.shapes = []
        with open(self.folder / "index.tsv", encoding="utf-8") as f:
            for row in csv.DictReader(f, delimiter="\t", quoting=csv.QUOTE_NONE):
                self.shapes.append(row["id"])
                for npc in [row["id"], *filter(None, row["shared ids"].split(","))]:
                    self.rows.setdefault(npc, row)

    def cell(self, npc):
        row = self.rows[npc]
        if row["sheet"] not in self.sheets:
            self.sheets[row["sheet"]] = Image.open(self.folder / f"{row['sheet']}.png").convert("RGB")
        down, across = divmod(int(row["cell"]) - 1, SHEET_COLS)
        x, y = PAD + across * CELL_W, PAD + down * CELL_H
        return self.sheets[row["sheet"]].crop((x, y, x + CELL_W, y + CELL_H))


def changed_pixels(old, new, npc):
    a, b = (g.cell(npc).crop((0, 0, CELL_W, PICTURE_H)).convert("L") for g in (old, new))
    return sum(ImageChops.difference(a, b).histogram()[VISIBLE_STEP + 1:])


def strips(galleries, npcs):
    band = len(galleries) * CELL_H + STRIP_GAP
    out = Image.new("RGB", (STRIP_COLS * CELL_W, -(-len(npcs) // STRIP_COLS) * band), (90, 20, 90))
    for k, npc in enumerate(npcs):
        x, y = k % STRIP_COLS * CELL_W, k // STRIP_COLS * band
        for j, gallery in enumerate(galleries):
            if npc in gallery.rows:
                out.paste(gallery.cell(npc), (x, y + j * CELL_H))
            else:
                ImageDraw.Draw(out).text((x + 4, y + j * CELL_H + 60), f"{npc} not drawn", fill="white")
    return out


def main(old_dir, new_dir, out, *npcs):
    old, new = Gallery(old_dir), Gallery(new_dir)
    if not npcs:
        both = [i for i in new.shapes if i in old.rows]
        counts = {i: changed_pixels(old, new, i) for i in both}
        npcs = sorted((i for i in both if counts[i] > CHANGED_PIXELS), key=counts.get, reverse=True)
        print(f"compared {len(both)}, changed {len(npcs)}")
        print("only in old:", *(i for i in old.shapes if i not in new.rows))
        print("only in new:", *(i for i in new.shapes if i not in old.rows))
    for i in npcs:
        row = new.rows.get(i) or old.rows.get(i)
        print(i, f"{row['name']} {row['view']}" if row else "in neither gallery")
    if npcs:
        strips([old, new], npcs).save(out)
        print("wrote", out)


if __name__ == "__main__":
    if len(sys.argv) < 4:
        sys.exit(__doc__)
    main(*sys.argv[1:])
