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
def camera(made, rest, most=1.15, early=1.5, half=1.05, high=1.4, far=2.3, tall=1.15):
    """After how many seconds: how many units fit next to each other, and what is in the middle."""
    card = made["card"]; T = np.arange(0, made["length"] + 1 / 30, 1 / 30); seen = [not card.get("when") or any(a <= t < b for a, b in card["when"]) for t in T]; first = next((i for i, s in enumerate(seen) if s), 0); rows = []
    for i, t in enumerate(T):
        if not seen[i]: rows.append((early if i < first else 1, 0, 0)); continue
        m = at(card["at"], t); near = 32 / max(32 - m[7], 3); a = max((m[k] ** 2 + m[k + 4] ** 2 + m[k + 8] ** 2) ** .5 for k in (0, 2)) * near; x, z = m[3] * near, m[11] * near
        pull = min(far, max(1, a / most, (abs(x) + half * a) / (rest / 2), (abs(z) + high * a) / (rest / 2 * tall)))
        rows.append((pull, *(np.sign(p) * max(0, abs(p) + e * a - rest / 2 * pull * r) for p, e, r in ((x, half, 1), (z, high, tall)))))
    rows = np.array(rows); wide = np.array([[r[:, 0].max(), *(c[np.abs(c).argmax()] for c in (r[:, 1], r[:, 2]))] for r in (rows[max(0, i - 4):i + 5] for i in range(len(rows)))]); k = np.exp(-(np.arange(-9, 10) / 4.5) ** 2 / 2); k /= k.sum(); smooth = [np.convolve(np.pad(c, 9, mode="edge"), k, "valid") for c in wide.T]
    return lambda t: (rest * float(np.interp(t, T, smooth[0])), float(np.interp(t, T, smooth[1])), float(np.interp(t, T, smooth[2])))
def arrives(made):
    """When the new hero is where the old one was, and stays there."""
    card = made["card"]; T = np.arange(0, made["length"] + 1 / 30, 1 / 30); there = 0.0
    for t in T:
        m = at(card["at"], t); s = not card.get("when") or any(a <= t < b for a, b in card["when"])
        if not s or (m[3] ** 2 + m[11] ** 2) ** .5 > .7: there = float(t)
    return there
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
    global OLD
    if hero: OLD = np.array(tokens.picture("HERO_08", 8, 8, kind="SKIN"), copy=True)
    s = entr_like.Shower(size=size, wide=8.0)
    for path, played, _ in jobs:
        c = path.stem; rows = []; s.old = (OLD, arrives(mades[c])) if hero else None; s.oldpic = None
        print("ARRIVES", c, s.old and s.old[1], "lands", mades[c]["lands"], "length", mades[c]["length"], "over", mades[c].get("isOver"))
        for wide, moves in views:
            s.cam = camera(mades[c], wide) if moves else (lambda t, w=wide: (w, 0, 0))
            try: rows.append(entr_like.sheet(s.frames(path, str(played), token=looks.get(c)), frames, f"{c} {wide}"))
            except Exception: traceback.print_exc()
        if rows:
            o = Image.new("RGB", (rows[0].width, sum(r.height for r in rows))); y = 0
            for r in rows: o.paste(r, (0, y)); y += r.height
            shot(c, o, 78)
