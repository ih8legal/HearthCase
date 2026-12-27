"""Scratch: paints entrances as they were and as they are now, in a process of its own."""
import json, pathlib, sys, traceback
import numpy as np
from PIL import Image, ImageDraw
import entr_like
OUT = pathlib.Path("/tmp/chg"); OLD = pathlib.Path("/tmp/old"); s = entr_like.Shower(size=(180, 207), wide=8.0, samples=4)
for c in sys.argv[1:]:
    print("PAINT", c, flush=True)
    try:
        look = OUT / f"{c}-token.npy"; look = np.load(look) if look.exists() else None; both = []
        for folder in (OLD, OUT):
            if (folder / f"{c}-played.json").exists(): both.append([im for _, im in s.frames(folder / f"{c}.json", str(folder / f"{c}-played"), token=look)])
            else: both.append(None)
        new = both[1]; old = both[0] or [Image.new("RGB", new[0].size)] * len(new); w, h = new[0].size; out = Image.new("RGB", (w * len(new), 2 * h)); d = ImageDraw.Draw(out); much = 0
        for i, (a, b) in enumerate(zip(old, new)): out.paste(a, (i * w, 0)); out.paste(b, (i * w, h)); much = max(much, float(np.abs(np.asarray(a, "f4") - np.asarray(b, "f4")).mean()))
        d.text((3, 3), f"{c} old {much:.1f}", (255, 255, 255)); d.text((3, h + 3), "new", (255, 255, 255)); out.save(OUT / f"{c}-two.png"); print("DIFF", c, much)
    except Exception: traceback.print_exc()
