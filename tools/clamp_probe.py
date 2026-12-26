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
def edges(im, word):
    a = channel(im, word); return [round(float(x), 2) for x in (a[-1].mean(), a[0].mean(), a[:, 0].mean(), a[:, -1].mean(), a.mean())]
def work(job):
    n, card = job; rows = []
    try:
        thing = P.numbered(n, "GameObject")
        if not thing: return card, rows
        makes = Entrances(P, U); s = Show(P, thing); length = min(LONGEST, s.lands + AFTER)
        for i, node in enumerate(s.nodes):
            if not node.materials or not (node.mesh or node.system) or not (node.drawn or i in s.visible): continue
            for piece, key in enumerate(node.materials):
                if not key: continue
                try: m = makes.materials[key]
                except ValueError: continue
                f = lambda k: m["floats"].get(k, m["defaults"].get(k, 0))
                if not m["shader"].startswith("FX/CommonFX") or not f("_ClampUV") or "_MainTex" not in m["textures"]: continue
                word = next((w for w in m["keywords"] if w.startswith("_TEXTURETYPE_")), "_TEXTURETYPE_RGBA"); tex, size, offset = m["textures"]["_MainTex"]; T = D.tex(tex)
                def st(t):
                    now = s.material(i, piece, m, t).get("_MainTex_ST") if s.changes(i) else None; own = [*size, *offset]
                    return [round(float((now.get(k, own[k]) if isinstance(now, dict) else now[k]) if now is not None else own[k]), 2) for k in range(4)]
                at = [st(t) for t in np.linspace(0, length - .01, 9)]; moves = any(x != at[0] for x in at); shown = [int(bool(s.shows(i, t))) for t in np.linspace(0, length - .01, 9)]
                word2 = {"_TEXTURETYPE_RGBR": "RGBR", "_TEXTURETYPE_RGBA": "RGBA", "_TEXTURETYPE_AAAA": "AAAA"}.get(word, "BW")
                rows.append(("SYSTEM" if node.system else "MESH", node.name[:24] if hasattr(node, "name") else "", m["tree"]["m_Name"][:34], "TEX", T["name"][:34], T["size"], word2, "WRAP", T["wrap"], "EDGES bottom,top,left,right,all", edges(T["image"], word2), "SWAPS", f("_RotUV"), "MASK", f("_VertexMask"), "DISS", f("_DissolveFactor"), "SHOWN", shown, "ST", at if moves else at[0]))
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
    for c, rows in found:
        for r in rows: print("CLAMP", c, *r)
    print("ALL", round(time.time() - t0), "s")
