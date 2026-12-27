"""Scratch: entrances with hidden pictures: what they look like now, and the pictures themselves."""
import json, pathlib, traceback, numpy as np
from PIL import Image, ImageDraw
import entr_like, token_like
from dia import shot
from entr_probe2 import Named
from entrances import summons_in
from game_files import Game
from game_parts import Parts
from unity_file import Reader
CARDS = "CORE_EX1_298 CORE_OG_229 GVG_042 LOOT_541 CORE_ICC_314 CS3_036 KAR_044 OG_300 SCH_159 BOT_243 BOT_411 BOT_700 CORE_ULD_178".split()
def main(cards=CARDS, frames=16, size=(300, 345), moments=None, films=6, wide=8.0, raw=True):
    game = Game(); reader = Reader(game); P = Parts(game, reader); out = pathlib.Path("/tmp/taken"); out.mkdir(exist_ok=True); jobs = []; names = {}
    by = {n: c for c, n in P.cards.items() if c in cards}; wanted = {}
    for _, found in reader.many("Card definitions", set(by), P.where, summons_in): wanted |= {by[n]: x for n, x in found.items() if n in by}
    makes = Named(P, reader.unity)
    for c in cards:
        try: made, *_ = makes.entrance(P.numbered(wanted[c], "GameObject"))
        except Exception: print("BAD", c); traceback.print_exc(); continue
        (out / f"{c}.json").write_text(json.dumps({"servers": game.servers} | made)); m = (moments or {}).get(c) or [made["length"] * (k + .5) / frames for k in range(frames)]
        jobs.append((out / f"{c}.json", out / f"{c}-played", ",".join(f"{t:.3f}" for t in m))); print("MADE", c, "lands", made["lands"], "length", made["length"], "films", json.dumps(made.get("films")))
        for i, t in enumerate(made["things"]): print("  T", i, t.get("film"), t.get("about"), t.get("q"), "blend", t.get("blend"), "when", t.get("when"), "plays", t.get("plays"), str({a: b for a, b in t["paint"].items()})[:330])
    print("ODD", makes.odd.most_common(40)); entr_like.play(jobs); s = entr_like.Shower(size=size, wide=wide); tokens = token_like.Tokens(token_like.make(game, reader, P), 260)
    for path, played, _ in jobs:
        c = path.stem
        try:
            token = tokens.picture(c, 8, 8); shown = s.frames(path, str(played), token=token); pic = entr_like.sheet(shown, 8, c); taken = s.taken; n = len(taken[0]) if taken else 0
            if raw and n:
                w, h = size[0] * 8 // films, 0; rows = []
                for k in range(n):
                    row = []
                    for j in range(films):
                        q, im = taken[int((j + .5) * len(taken) / films)][k]; a = Image.fromarray(im[..., :3]).resize((w // 2 - 2, (w // 2 - 2) * im.shape[0] // im.shape[1])); row.append(a); row.append(Image.fromarray(im[..., 3]).convert("RGB").resize(a.size) if im.shape[2] == 4 else a)
                    rows.append(row)
                high = sum(r[0].height + 4 for r in rows); s2 = Image.new("RGB", (pic.width, high), (60, 0, 60)); y = 0
                for r in rows:
                    for j, a in enumerate(r): s2.paste(a, (j * (w // 2), y))
                    y += r[0].height + 4
                both = Image.new("RGB", (pic.width, pic.height + s2.height)); both.paste(pic, (0, 0)); both.paste(s2, (0, pic.height)); pic = both
            shot(c, pic, 78)
            s.load(path)
            for t in s.d["things"]:
                if "strip" in t["paint"]:
                    x = t["paint"]["strip"]["texture"]; g = s.texture(x); im = np.frombuffer(g.read(), np.uint8).reshape(g.height, g.width, 4)[::-1]; print("STRIP", c, im.shape, [tuple(int(v) for v in im[im.shape[0] // 2, i]) for i in np.linspace(0, im.shape[1] - 1, 17).astype(int)])
        except Exception: print("BROKEN", c); traceback.print_exc()
