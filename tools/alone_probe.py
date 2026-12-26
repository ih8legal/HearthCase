"""Scratch: every thing of an entrance by itself."""
import json, pathlib, sys
import numpy as np
from PIL import Image, ImageDraw
import culprit_probe, entr_like
from dia import shot
OUT = culprit_probe.OUT
def main(cards, moments=10, only=None):
    culprit_probe.main(set(cards))
    for card in cards:
        path = OUT / f"{card}.json"
        if not path.exists(): print("NO", card); continue
        entr_like.play([(path, OUT / f"{card}-alone", f"n{moments}")]); d = json.loads(path.read_text()); p = json.loads((OUT / f"{card}-alone.json").read_text()); W, H = 136, 156; s = entr_like.Shower(size=(W * 2, H * 2), wide=8.0); (pathlib.Path("/tmp") / f"{card}.bin").write_bytes((OUT / f"{card}-alone.bin").read_bytes())
        s.load(path); s.load = lambda _: None; s.keep = True; rows = []
        for i, t in enumerate(d["things"]):
            name = (t.get("about") or [""])[0]
            if only and not any(o in name for o in only): continue
            frames = [{**f, "card": None, "draws": [x for x in f["draws"] if x["thing"] == i]} for f in p["frames"]]; pathlib.Path(f"/tmp/{card}.json").write_text(json.dumps({**p, "frames": frames})); s.frames(path, f"/tmp/{card}")
            most = max(float((im[..., 3] > .1).mean()) if f["draws"] else 0 for f, im in zip(frames, s.raw))
            if most < .02: continue
            row = Image.new("RGB", (W * moments, H), (150, 112, 60))
            for k, (f, im) in enumerate(zip(frames, s.raw)):
                if not f["draws"]: continue
                rgb, a = np.clip(im[..., :3], 0, 1), np.clip(im[..., 3:4], 0, 1); back = np.array((150, 112, 60), np.float32) / 255
                row.paste(Image.fromarray((np.clip(rgb + back * (1 - a), 0, 1) * 255).astype(np.uint8)).resize((W, H)), (k * W, 0)); ImageDraw.Draw(row).text((k * W + 2, 2), f"{f['time']:.1f}", fill="white")
            ImageDraw.Draw(row).text((2, H - 12), f"{i} {name} {t['paint'].get('main', {}).get('texture')}", fill="white"); rows.append(row)
        print("THINGS", card, len(rows))
        for n in range(0, len(rows), 11):
            some = rows[n:n + 11]; sheet = Image.new("RGB", (W * moments, H * len(some)))
            for k, r in enumerate(some): sheet.paste(r, (0, k * H))
            shot(f"{card}-{n // 11}", sheet, 80)
