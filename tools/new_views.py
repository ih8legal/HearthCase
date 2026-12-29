"""Scratch: published entrances the way the app shows them now."""
import json, pathlib, traceback, numpy as np
from PIL import Image
import entr_like, survey_seen, token_like
from dia import shot
from zoom_probe import at, arrives
def soft(x): x = np.clip(x, 0, 1); return x ** 3 * (x * (x * 6 - 15) + 10)
def camera(d, hero, tall=1.15):
    rest = 3.03 * (.908 / .8 if hero else .92 / 1.1); half = rest / 2 * tall
    if hero:
        there = lambda t: not d["card"].get("when") or any(a <= t < b for a, b in d["card"]["when"])
        above = any(not there(k / 30) or at(d["card"]["at"], k / 30)[7] > 1 for k in range(int(d["lands"] * 30)))
        up = max(0, min(3.6 - half, half - .4)) if above else 0
        return lambda t: (rest, 0, up * soft(t / .7) * (1 - soft((t - d["lands"] + .55) / .95)))
    from zoom_probe import camera as old
    c = old(d, rest); return lambda t: (c(t)[0], 0, 0)
def main(game, reader, P, cards, frames=20, size=(170, 196), after=2.0):
    index = survey_seen.get("index-8.json.gz"); by = {c["id"]: c for c in index["cards"]}; out = pathlib.Path("/tmp/views"); out.mkdir(exist_ok=True); jobs = []; ds = {}
    for c in cards:
        d = ds[c] = survey_seen.get(f"entrances-8/{by[c]['scene']}.json.gz"); (out / f"{c}.json").write_text(json.dumps(d)); end = min(d["length"], d["lands"] + after)
        jobs.append((out / f"{c}.json", out / f"{c}-played", ",".join(f"{end * (k + .5) / frames:.3f}" for k in range(frames))))
    entr_like.play(jobs); isHero = {c: by[c]["type"] == "HERO" for c in cards}; pics = {}; first = {c: (by[c].get("classes") or [None])[0] for c in cards}
    old = {c: next((x["id"] for x in index["cards"] if x["id"].startswith("HERO_") and len(x["id"]) == 7 and x["classes"] == [first[c]]), "HERO_01") for c in cards if isHero[c]}
    if not all(isHero.values()):
        T = token_like.Tokens(token_like.make(game, reader, P), 520)
        for c in cards:
            if not isHero[c]: pics[c] = np.array(T.picture(c, by[c].get("attack") or 0, by[c].get("health") or 0, elite=by[c].get("rarity") == "LEGENDARY"), copy=True)
    if any(isHero.values()):
        H = token_like.Tokens(token_like.make(game, reader, P, "/tmp/cache/hero-frames.json", "ed2af57fa6b571741ab047c2c3e0e663", "SKIN"), 520)
        for c in {*old, *old.values()}: pics[c] = np.array(H.picture(c, 0, 0, kind="SKIN"), copy=True)
    print("PICTURES", list(pics)); s = entr_like.Shower(size=size, wide=8.0)
    for path, played, _ in jobs:
        c = path.stem
        try:
            hero = isHero[c]; s.old = (pics[old[c]], arrives(ds[c])) if hero else None; s.oldpic = None; s.scene = (.908, .019 / .908, -.245 / .908) if hero else (.92, 0, 0); s.cam = camera(ds[c], hero)
            shot(c, entr_like.sheet(s.frames(path, str(played), token=pics[c]), frames // 2, f"{c}"), 80); print("VIEW", c, "lands", ds[c]["lands"])
        except Exception: traceback.print_exc()
