"""Scratch: entrances from closer, so that the minion is as large as a card."""
import json, pathlib, numpy as np, traceback
from PIL import Image
import entr_like, token_like
from dia import shot
from entr_probe2 import Named
from entrances import summons_in
from game_files import Game
from game_parts import Parts
from unity_file import Reader
def at(rows, t):
    if not isinstance(rows[0], list): return rows
    if t <= rows[0][0]: return rows[0][1:]
    for a, b in zip(rows, rows[1:]):
        if t <= b[0]: k = (t - a[0]) / ((b[0] - a[0]) or 1); return [x + (y - x) * k for x, y in zip(a[1:], b[1:])]
    return rows[-1][1:]
def camera(made, rest, most=1.15, early=1.5, half=1.1, high=1.45, far=2.3, tall=1.15):
    card = made["card"]; T = np.arange(0, made["length"] + 1 / 30, 1 / 30); pull = []; seen = [not card.get("when") or any(a <= t < b for a, b in card["when"]) for t in T]; first = next((i for i, s in enumerate(seen) if s), 0)
    for i, t in enumerate(T):
        m = at(card["at"], t); size = max((m[k] ** 2 + m[k + 4] ** 2 + m[k + 8] ** 2) ** .5 for k in (0, 2)); a = size * 32 / max(32 - m[7], 3)
        near = 32 / max(32 - m[7], 3); out = max((abs(m[3]) * near + half * a) / (rest / 2), (abs(m[11]) * near + high * a) / (rest / 2 * tall))
        pull.append(min(far, max(1, a / most, out)) if seen[i] else (early if i < first else 1))
    pull = np.array(pull); wide = np.array([pull[max(0, i - 4):i + 5].max() for i in range(len(pull))]); k = np.exp(-(np.arange(-9, 10) / 4.5) ** 2 / 2); k /= k.sum(); smooth = np.convolve(np.pad(wide, 9, mode="edge"), k, "valid")
    return lambda t: rest * float(np.interp(t, T, smooth))
def main(cards, views=((8.0, False), (4.0, True), (2.7, True)), frames=12, size=(200, 230), hero=False):
    game = Game(); reader = Reader(game); P = Parts(game, reader); by = {n: c for c, n in P.cards.items() if c in cards}; wanted = {}; out = pathlib.Path("/tmp/zoom"); out.mkdir(exist_ok=True); jobs = []; makes = Named(P, reader.unity); mades = {}
    for _, found in reader.many("Card definitions", set(by), P.where, summons_in): wanted |= {by[n]: x for n, x in found.items() if n in by}
    for c in cards:
        try: made, *_ = makes.entrance(P.numbered(wanted[c], "GameObject"))
        except Exception: print("BAD", c); traceback.print_exc(); continue
        mades[c] = made; (out / f"{c}.json").write_text(json.dumps({"servers": game.servers} | made)); end = min(made["length"], made["lands"] + 1.2); jobs.append((out / f"{c}.json", out / f"{c}-played", ",".join(f"{end * (k + .5) / frames:.3f}" for k in range(frames))))
    entr_like.play(jobs); tokens = token_like.Tokens(token_like.make(game, reader, P, *(("/tmp/cache/hero-frames.json", "ed2af57fa6b571741ab047c2c3e0e663", "SKIN") if hero else ())), 520); looks = {}
    for path, _, _ in jobs:
        try: looks[path.stem] = np.array(tokens.picture(path.stem, 8, 8, kind="SKIN" if hero else "TOKEN"), copy=True)
        except Exception as e: print("NO TOKEN", path.stem, repr(e)[:90])
    s = entr_like.Shower(size=size, wide=8.0)
    for path, played, _ in jobs:
        c = path.stem; rows = []
        for wide, moves in views:
            s.cam = camera(mades[c], wide) if moves else (lambda t, w=wide: w)
            try: rows.append(entr_like.sheet(s.frames(path, str(played), token=looks.get(c)), frames, f"{c} {wide}"))
            except Exception: traceback.print_exc()
        if rows:
            o = Image.new("RGB", (rows[0].width, sum(r.height for r in rows))); y = 0
            for r in rows: o.paste(r, (0, y)); y += r.height
            shot(c, o, 78)
