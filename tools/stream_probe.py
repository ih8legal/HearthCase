"""Scratch: when does something dissolve? Compares where the factor ends with what the textures have."""
import collections, multiprocessing, time, traceback
import numpy as np
from entrances import Entrances, summons_in, AFTER
from entrance_show import Show, LONGEST
from card_links import read_tables
from dia import Dia
P = U = D = None
def channel(im, word):
    a = im.astype(np.float32) / 255; return a[..., 0] if word.endswith("RGBR") else a[..., 3] if word.endswith(("AAAA", "RGBA")) else a[..., :3] @ np.array((.299, .587, .114), np.float32)
def linear(x): return np.where(x < .04045, x / 12.92, ((x + .055) / 1.055) ** 2.4)
def work(job):
    n, card = job; rows = []
    try:
        thing = P.numbered(n, "GameObject")
        if not thing: return card, rows
        makes = Entrances(P, U); s = Show(P, thing)
        for i, node in enumerate(s.nodes):
            if not node.system or not node.materials or not (node.drawn or i in s.visible): continue
            f = node.face; streams = f.get("m_VertexStreams"); rows.append(("SYSTEM", f["m_RenderMode"], f.get("m_UseCustomVertexStreams"), [*streams] if streams is not None else None, f.get("m_NormalDirection")))
            for piece, key in enumerate(node.materials):
                if not key: continue
                try: m = makes.materials[key]
                except ValueError: continue
                g = lambda k: m["floats"].get(k, m["defaults"].get(k, 0)); c = lambda k: [round(x, 2) for x in m["colors"].get(k, [])]
                if "_FRESNEL_ON" in m["keywords"] or ("Fresnel" in m["shader"]): rows.append(("RIM", "PIECE", piece, "TRAIL", int(bool((node.system.get("TrailModule") or {}).get("enabled"))), "LIT", (node.system.get("TrailModule") or {}).get("generateLightingData"), "MODE", f["m_RenderMode"], "CUSTOM", f.get("m_UseCustomVertexStreams"), "STREAMS", [*streams] if streams is not None else None, "NORMAL", f.get("m_NormalDirection"), node.name[:26].replace(" ", "_"), m["tree"]["m_Name"][:36], m["shader"], "FRONT", c("_FresnelFrontColor"), round(g("_FresnelFrontColorMultiplier"), 2), "BORDER", c("_FresnelBorderColor"), round(g("_FresnelBorderColorMultiplier"), 2), "POWER", round(g("_FresnelPower"), 2), "BLEND", g("_FresnelBlend"), "SHOWN", [int(bool(s.shows(i, t))) for t in (.5, 1, 1.5, 2, 3)]))
    except Exception: rows.append(("BAD", traceback.format_exc()[-300:]))
    P.forget(12)
    return card, rows
def main():
    global P, U, D
    t0 = time.time(); D = Dia(); P = D.parts; U = D.reader.unity; collectible = read_tables(D.reader.one("dbf.unity3d")).collectible; by = {n: c for c, n in P.cards.items() if c in collectible}; wanted = {}
    for _, found in D.reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items(): wanted.setdefault(x, []).append(by[n])
    jobs = sorted(((x, sorted(c)[0]) for x, c in wanted.items()), key=lambda j: P.where.get(j[0]) or "")
    with multiprocessing.get_context("fork").Pool(3) as pool: found = pool.map(work, jobs, chunksize=4)
    tally = collections.Counter()
    for c, rows in found:
        for r in rows:
            if r[0] == "SYSTEM": tally[str(r[1:])] += 1
            else: print(r[0], c, *r[1:])
    for k, n in tally.most_common(40): print("STREAMS", n, k)
