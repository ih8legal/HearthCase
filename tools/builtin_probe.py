"""Scratch: which of Unity's own meshes entrances use."""
import collections, multiprocessing, time, traceback
from entrances import Entrances, summons_in
from entrance_show import Show
from card_links import read_tables
from dia import Dia
P = U = D = None
def work(job):
    n, card = job; rows = []
    try:
        thing = P.numbered(n, "GameObject")
        if not thing: return card, rows
        s = Show(P, thing); f = P.file(s.file)
        for i, node in enumerate(s.nodes):
            if node.system and node.face and node.face["m_RenderMode"] == 4:
                refs = [node.face.get(k) for k in ("m_Mesh", "m_Mesh1", "m_Mesh2", "m_Mesh3")]; refs = [r for r in refs if r and r["m_PathID"]]
                rows.append(("PARTICLES", len(refs), *[r["m_PathID"] if s.mesh(r) is None or isinstance(s.mesh(r), int) else "own" for r in refs[:1]], node.path[-40:]))
        for place in [x for x in f._things if f.kind(x) == "MeshFilter"]:
            r = f.tree(place)["m_Mesh"]
            if r["m_PathID"] and s.mesh(r) is None: rows.append(("MESH", 1, r["m_PathID"], ""))
    except Exception: rows.append(("BAD", 0, traceback.format_exc()[-200:], ""))
    P.forget(12)
    return card, rows
def main():
    global P, U, D
    t0 = time.time(); D = Dia(); P = D.parts; U = D.reader.unity; collectible = read_tables(D.reader.one("dbf.unity3d")).collectible; by = {n: c for c, n in P.cards.items() if c in collectible}; wanted = {}
    for _, found in D.reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items(): wanted.setdefault(x, []).append(by[n])
    jobs = sorted(((x, sorted(c)[0]) for x, c in wanted.items()), key=lambda j: P.where.get(j[0]) or "")
    with multiprocessing.get_context("fork").Pool(4) as pool: found = pool.map(work, jobs, chunksize=4)
    count = collections.Counter(); told = collections.defaultdict(set)
    for c, rows in found:
        for kind, many, which, path in rows: count[kind, many, which] += 1; told[kind, many, which].add(c)
    for k, v in sorted(count.items(), key=lambda x: -x[1])[:40]: print("SHAPE", v, len(told[k]), "cards", *k, sorted(told[k])[:12])
    print("ALL", round(time.time() - t0), "s")
