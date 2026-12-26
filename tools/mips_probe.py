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
        makes = Entrances(P, U); s = Show(P, thing); seen = set()
        for i, node in enumerate(s.nodes):
            if not node.materials or not (node.mesh or node.system) or not (node.drawn or i in s.visible): continue
            for piece, key in enumerate(node.materials):
                if not key: continue
                try: m = makes.materials[key]
                except ValueError: continue
                for slot, (tex, *_) in m["textures"].items():
                    if tex in seen: continue
                    seen.add(tex); T = P.file(tex[0])._things[tex[1]].read(); rows.append((T.m_Name.replace(" ", "_"), T.m_Width, T.m_Height, "MIPS", T.m_MipCount, "AT", T.m_TextureSettings.m_MipBias if hasattr(T.m_TextureSettings, "m_MipBias") else None, "FILTER", T.m_TextureSettings.m_FilterMode, "ANISO", T.m_TextureSettings.m_Aniso, "WRAP", T.m_TextureSettings.m_WrapU))
    except Exception: rows.append(("BAD", traceback.format_exc()[-300:]))
    P.forget(12)
    return card, rows
def main():
    global P, U, D
    t0 = time.time(); D = Dia(); P = D.parts; U = D.reader.unity; collectible = read_tables(D.reader.one("dbf.unity3d")).collectible; by = {n: c for c, n in P.cards.items() if c in collectible}; wanted = {}
    for _, found in D.reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items(): wanted.setdefault(x, []).append(by[n])
    jobs = sorted(((x, sorted(c)[0]) for x, c in wanted.items()), key=lambda j: P.where.get(j[0]) or ""); jobs = jobs[::16]
    with multiprocessing.get_context("fork").Pool(3) as pool: found = pool.map(work, jobs, chunksize=4)
    all = {}
    for c, rows in found:
        for r in rows:
            if r[0] == "BAD": print("BAD", c, r)
            else: all[r[0], r[1], r[2]] = r
    print("TEXTURES", len(all), "MIPS", collections.Counter(r[4] > 1 for r in all.values()), "FILTER", collections.Counter(r[8] for r in all.values()), "ANISO", collections.Counter(r[10] for r in all.values()), "BIAS", collections.Counter(r[6] for r in all.values()).most_common(5))
    for r in list(all.values())[::max(1, len(all) // 40)]: print("  T", *r)
    for r in all.values():
        if "Paper_Curves" in r[0]: print("  PAPER", *r)
