"""Scratch: effects that dissolve by their second texture and never change: how much of them can be seen by each reading?"""
import collections, multiprocessing, time, traceback
import numpy as np
from entrances import Entrances, summons_in, AFTER
from entrance_show import Show, LONGEST
from card_links import read_tables
from dia import Dia
from fade_probe import channel
import fade_probe
P = U = D = None
def ways(s, f, w):
    step = lambda a, b: np.clip((s - a) / max(b - a, 1e-4), 0, 1); smooth = lambda x: x * x * (3 - 2 * x)
    return [round(float(x.mean()), 3) for x in (smooth(step(f, f + w)), smooth(step(2 * f, 2 * f + w)), smooth(step(2 * f, 2 * f + 2 * w)), smooth(np.clip((s * (1 - f) - f) / max(w, 1e-4), 0, 1)))]
def work(job):
    n, card = job; rows = []
    try:
        thing = P.numbered(n, "GameObject")
        if not thing: return card, rows
        makes = Entrances(P, U); s = Show(P, thing); length = min(LONGEST, s.lands + AFTER); seen = set()
        for i, node in enumerate(s.nodes):
            if not node.materials or not (node.mesh or node.system) or not (node.drawn or i in s.visible): continue
            for piece, key in enumerate(node.materials):
                if not key: continue
                try: m = makes.materials[key]
                except ValueError: continue
                words = m["keywords"]; name = m["tree"]["m_Name"]
                if not m["shader"].startswith("FX/CommonFX") or "_DISSOLVE_SECONDALPHA" not in words or name in seen or "_SecondTex" not in m["textures"]: continue
                f = lambda k: m["floats"].get(k, m["defaults"].get(k, 0)); times = [t for t in np.linspace(0, length - .01, 30) if s.shows(i, t)]
                at = [s.material(i, piece, m, t).get("_DissolveFactor") for t in times] if s.changes(i) else [None]
                own = [x for x in at if x is not None]; first = min(own) if own else f("_DissolveFactor")
                if first < .04: continue
                seen.add(name); word = next((w for w in words if w.startswith("_SECONDTEXTURETYPE_")), "RGBA"); a = channel(D.tex(m["textures"]["_SecondTex"][0])["image"][::2, ::2], word)
                rows.append(("moves" if own else "still", "cloud" if node.system else "mesh", round(float(first), 2), round(f("_DissolveSmoothness"), 2), round(f("_MinAlpha"), 2), round(f("_AlphaMul"), 2), [round(float(np.percentile(a, q)), 2) for q in (50, 95, 99.5)], ways(a, first, f("_DissolveSmoothness")), name[:40]))
    except Exception: rows.append(("BAD", traceback.format_exc()[-300:]))
    P.forget(12); D._tex.clear()
    return card, rows
def main():
    global P, U, D
    t0 = time.time(); D = Dia(); P = D.parts; U = D.reader.unity; collectible = read_tables(D.reader.one("dbf.unity3d")).collectible; by = {n: c for c, n in P.cards.items() if c in collectible}; wanted = {}
    for _, found in D.reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items(): wanted.setdefault(x, []).append(by[n])
    jobs = sorted(((x, sorted(c)[0]) for x, c in wanted.items()), key=lambda j: P.where.get(j[0]) or "")
    with multiprocessing.get_context("fork").Pool(4) as pool: found = pool.map(work, jobs, chunksize=4)
    for c, rows in found:
        for r in rows: print("STILL", c, *r)
    print("ALL", round(time.time() - t0), "s")
