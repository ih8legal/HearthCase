"""Scratch: which materials of the common program use a texture without an alpha as if it had one?"""
import collections, multiprocessing, time, traceback
import numpy as np
from entrances import Entrances, summons_in
from entrance_show import Show
from model_paints import is_known
from card_links import read_tables
from dia import Dia
P = U = D = None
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
                words = m["keywords"]; name = m["tree"]["m_Name"]
                if False: seen.add(m["shader"]); rows.append(("UNKNOWN", m["shader"], str({k: round(v, 2) for k, v in m["floats"].items() if k in m["names"]})[:400], str({k: [round(x, 2) for x in v] for k, v in m["colors"].items() if k in m["names"]})[:300], str({k: (P.tree(v[0])["m_Name"], P.tree(v[0])["m_TextureFormat"], v[1:]) for k, v in m["textures"].items()})[:400], s.changes(i) and str({k: v for t in (.2, .5, 1, 2) for k, v in s.material(i, piece, m, t).items()})[:200]))
                if not m["shader"].startswith("FX/CommonFX") or name in seen or "_MainTex" not in m["textures"]: continue
                kind = next((w[13:] for w in words if w.startswith("_TEXTURETYPE_")), "?")
                if kind not in ("RGBA", "AAAA"): continue
                seen.add(name); f = lambda k: m["floats"].get(k, m["defaults"].get(k, 0)); t = P.tree(m["textures"]["_MainTex"][0]); im = D.tex(m["textures"]["_MainTex"][0])["image"][::4, ::4].astype(np.float32) / 255
                edge = np.concatenate([im[0], im[-1], im[:, 0], im[:, -1]])
                rows.append((kind, t["m_TextureFormat"], "pre" if f("_PremultipliedRGBTexture") else "own", round(float(im[..., 3].min()), 2), "darkedge" if edge[:, :3].max(1).mean() < .04 else "", "cloud" if node.system else "mesh", next((w[15:] for w in words if w.startswith("_SECONDTEXTURE_")), ""), next((w[10:] for w in words if w.startswith("_DISSOLVE_")), ""), "ramp" if "_COLORING_RAMP" in words else "", round(f("_ColorAdd"), 2), "FRESNEL" if "_FRESNEL_ON" in words else "", t["m_Name"][:36], name[:40], "BLEND", round(f("_SrcBlendOutline")), round(f("_DstBlendOutline")), "LEAST", round(f("_MinAlpha"), 2), "Z", round(f("_ZWrite")), "QUEUE", m["queue"], "MUL", round(f("_AlphaMul"), 1)))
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
            if r[0] in ("BAD", "UNKNOWN"): print(c, *r); continue
            k = (r[0], "opaque" if r[3] > .99 else "alpha", r[2], r[4], r[5]); count[k] += 1; told[k].append((c, *r[6:]))
    for k, v in sorted(count.items(), key=lambda x: -x[1]): print("KIND", v, *k)
    for k, v in told.items():
        if k[1] == "opaque":
            for x in v: print("OPAQUE", *k, "|", *x)
    print("ALL", round(time.time() - t0), "s")
