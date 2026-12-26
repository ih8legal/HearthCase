"""Scratch: which of Unity's own meshes can really be seen in entrances."""
import collections, multiprocessing, time, traceback
import numpy as np
import entrance_show
from entrances import Entrances, summons_in, AFTER
from entrance_show import Show, LONGEST
from card_links import read_tables
from dia import Dia
P = U = D = None; NEW = {10207: -3, 10206: -4, 10202: -5, 10208: -6}; entrance_show.BUILT_IN.update(NEW); NAMES = {-3: "sphere", -4: "cylinder", -5: "cube", -6: "capsule"}
def work(job):
    n, card = job; rows = []
    try:
        thing = P.numbered(n, "GameObject")
        if not thing: return card, rows
        makes = Entrances(P, U); s = Show(P, thing); length = min(LONGEST, s.lands + AFTER)
        for i, node in enumerate(s.nodes):
            if node.mesh not in NAMES or not node.materials or not (node.drawn or i in s.visible): continue
            on = [round(float(t), 1) for t in np.linspace(0, length, 24) if s.shows(i, t)]
            if not on: continue
            m = makes.materials[node.materials[0]]; at = s.at(i, on[len(on) // 2]); size = [round(float(np.linalg.norm([at[j + 4 * k] for k in range(3)])), 2) for j in range(3)]; now = s.material(i, 0, m, on[len(on) // 2]) if s.changes(i) else {}
            rows.append((NAMES[node.mesh], node.path[-60:], m["tree"]["m_Name"], m["shader"], "size", size, "from", on[0], "to", on[-1], "blend", [round(m["floats"].get(b.get("name"), b.get("val", 0))) if isinstance(b, dict) else b for b in m["blend"][:2]], str({k: v for k, v in list(now.items())[:3]})[:120]))
    except Exception: rows.append(("BAD", traceback.format_exc()[-200:]))
    P.forget(12)
    return card, rows
def main():
    global P, U, D
    t0 = time.time(); D = Dia(); P = D.parts; U = D.reader.unity; collectible = read_tables(D.reader.one("dbf.unity3d")).collectible; by = {n: c for c, n in P.cards.items() if c in collectible}; wanted = {}
    for _, found in D.reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items(): wanted.setdefault(x, []).append(by[n])
    jobs = sorted(((x, sorted(c)[0]) for x, c in wanted.items()), key=lambda j: P.where.get(j[0]) or "")
    with multiprocessing.get_context("fork").Pool(4) as pool: found = pool.map(work, jobs, chunksize=4)
    for c, rows in found:
        for r in rows: print("SEEN", c, *r)
    print("CARDS", len([c for c, rows in found if rows]), "ALL", round(time.time() - t0), "s")
