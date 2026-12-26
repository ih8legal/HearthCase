"""Scratch: what the alphas of rims are, where rare programs are used, and what makes a white square."""
import collections, multiprocessing, time, traceback
import numpy as np
from entrances import Entrances, summons_in, AFTER
from entrance_show import Show, LONGEST
from card_links import read_tables
from dia import Dia
P = U = D = None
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
                name = m["tree"]["m_Name"]
                if name in seen: continue
                if "resnel" in m["shader"]:
                    seen.add(name); at = [s.material(i, piece, m, t).get("_FresnelColor") for t in np.linspace(0, length - .01, 12)] if s.changes(i) else []; own = [round(float(x[3]), 2) for x in at if x and (isinstance(x, list) or 3 in x)]
                    rows.append(("RIM", m["shader"].split("/")[-1], "color", round((m["colors"].get("_Color") or [1] * 4)[3], 2), "rim", round((m["colors"].get("_FresnelColor") or [1] * 4)[3], 2), "moves" if own else "still", own[-1] if own else "", name[:40]))
                if m["shader"] == "FX/DissolveFX": seen.add(name); rows.append(("DISSOLVEFX", name, sorted(m["keywords"]), {k: round(v, 2) for k, v in m["floats"].items() if v and k in m["names"]}))
                if card == "TRL_318" and any(w in node.path.lower() for w in ("core", "glow", "flare", "flash", "star")): t = P.tree(m["textures"]["_MainTex"][0]) if "_MainTex" in m["textures"] else {}; rows.append(("WHITE", node.path[-50:], name, m["shader"], {k: round(v, 2) for k, v in m["floats"].items() if v}, {k: [round(x, 2) for x in v] for k, v in m["colors"].items()}, t.get("m_Name"), t.get("m_TextureFormat"), "cloud" if node.system else "mesh"))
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
    count = collections.Counter(); told = collections.defaultdict(list)
    for c, rows in found:
        for r in rows:
            if r[0] == "RIM": count[r[1:8]] += 1; told[r[1:8]].append(f"{c} {r[8]}")
            else: print(r[0], c, *r[1:])
    for k, v in sorted(count.items(), key=lambda x: -x[1]): print("RIM", v, *k, told[k][:3])
    print("ALL", round(time.time() - t0), "s")
