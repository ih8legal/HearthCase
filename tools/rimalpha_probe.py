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
WATCH = "CandleLight Candle_Light Mimiron_Lightning 2x4_Lightning ImpacBurn ImpactFlash GenFX_Glow3 CarielRoame_Ribbon_Primary FrostRi LightningArcs".split()
def work(job):
    n, card = job; rows = []
    try:
        thing = P.numbered(n, "GameObject")
        if not thing: return card, rows
        makes = Entrances(P, U); s = Show(P, thing); seen = set()
        for i, node in enumerate(s.nodes):
            if not node.materials or not (node.mesh or node.system) or not (node.drawn or i in s.visible): continue
            for piece, key in enumerate(node.materials):
                if not key or key in seen: continue
                try: m = makes.materials[key]
                except ValueError: continue
                seen.add(key); g = lambda k: m["floats"].get(k, m["defaults"].get(k, 0)); c = lambda k: [round(x, 2) for x in m["colors"].get(k, m["defaults"].get(k, []))]; name = m["tree"]["m_Name"]
                if m["shader"].startswith("FX/CommonFX") and "_FRESNEL_ON" in m["keywords"]:
                    f, b = c("_FresnelFrontColor"), c("_FresnelBorderColor"); fm, bm = g("_FresnelFrontColorMultiplier"), g("_FresnelBorderColorMultiplier"); mix = m.get("_SrcBlend"); rows.append(("KIND", g("_FresnelBlend"), round(f[3], 1), round(b[3], 1), "system" + str(node.face["m_RenderMode"]) if node.system else "mesh", name)); rows.append(("FULL", g("_FresnelBlend"), [round(x * fm, 2) for x in f[:3]] + [round(f[3], 2)], [round(x * bm, 2) for x in b[:3]] + [round(b[3], 2)], round(g("_FresnelPower"), 2), "BLEND", g("_SrcBlend"), g("_DstBlend"), "ZW", g("_ZWrite"), "PRE", g("_PremultipliedRGBTexture"), "RAMP", int("_COLORING_RAMP" in m["keywords"]), next((w[13:] for w in m["keywords"] if w.startswith("_TEXTURETYPE_")), ""), "A", round(g("_AlphaMul"), 2), round(c("_Color")[3], 2), "system" + str(node.face["m_RenderMode"]) if node.system else "mesh", name, card))
                    if any(w in name for w in WATCH): rows.append(("WATCH", name, node.name, "system" + str(node.face["m_RenderMode"]) if node.system else "mesh", {k: round(v, 2) for k, v in m["floats"].items() if v != m["defaults"].get(k) and not k.startswith(("_Src", "_Dst", "_ZWrite", "_Cull"))}, {k: c(k) for k in ("_Color", "_FresnelFrontColor", "_FresnelBorderColor")}, {k: D.tex(v[0])["name"] for k, v in m["textures"].items()}, m.get("state") or m.get("blend"), sorted(w for w in m["keywords"] if not w.endswith("NONE"))))
    except Exception: rows.append(("BAD", traceback.format_exc()[-300:]))
    P.forget(12); D._tex.clear()
    return card, rows
def main():
    global P, U, D
    t0 = time.time(); D = Dia(); P = D.parts; U = D.reader.unity; collectible = read_tables(D.reader.one("dbf.unity3d")).collectible; by = {n: c for c, n in P.cards.items() if c in collectible}; wanted = {}
    for _, found in D.reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items(): wanted.setdefault(x, []).append(by[n])
    jobs = sorted(((x, sorted(c)[0]) for x, c in wanted.items()), key=lambda j: P.where.get(j[0]) or "")
    with multiprocessing.get_context("fork").Pool(3) as pool: found = pool.map(work, jobs, chunksize=4)
    tally = collections.Counter(); names = collections.defaultdict(set); shown = set()
    for c, rows in found:
        for r in rows:
            if r[0] == "KIND": tally[r[1:4]] += 1; names[r[1:4]].add((r[5], r[4]))
            elif r[0] == "WATCH":
                if r[1] not in shown: shown.add(r[1]); print("WATCH", c, *r[1:])
            elif r[0] == "FULL":
                if r[-2] not in shown: shown.add(r[-2]); print(*r)
            else: print(r[0], c, *r[1:])
    for k, n in tally.most_common(): print("KIND", n, k, sorted(names[k])[:14])
