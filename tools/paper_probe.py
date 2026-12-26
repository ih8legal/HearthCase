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
    from entr_probe2 import Named
    import json, pathlib
    import entr_like
    D = Dia(); P = D.parts; U = D.reader.unity; card = "JAM_030"; by = {n: c for c, n in P.cards.items() if c == card}
    for _, found in D.reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items(): thing = P.numbered(x, "GameObject")
    makes = Named(P, U); made, *_ = makes.entrance(thing); path = pathlib.Path("/tmp/x.json"); path.write_text(json.dumps({"servers": D.game.servers} | made)); d = json.loads(path.read_text())
    s = entr_like.Shower(size=(340, 392)); s.load(path)
    for i, t in enumerate(d["things"]):
        if (t.get("about") or [""])[0] != "Mesh_Paper_Curves": continue
        print("THING", i, json.dumps({k: v for k, v in t.items() if k not in ("bones",)})[:3000])
        s.mesh(t["mesh"], s.card); pts = s.points[t["mesh"]][0]
        for k, v in pts.items(): print("  POINTS", k, v.shape, np.round(v.min(0), 3), np.round(v.max(0), 3))
        tex = d["textures"][t["paint"]["main"]["texture"]]; print("  TEXTURE", tex)
        T = s.texture(t["paint"]["main"]["texture"]); raw = np.frombuffer(T.read(), np.uint8).reshape(T.size[1], T.size[0], 4); a = raw[..., 3]
        print("  ROWS first", a[0].min(), a[0].max(), a[0].mean(), "second", a[1].max(), "last", a[-1].min(), a[-1].max(), a[-1].mean(), "columns", a[:, 0].max(), a[:, -1].max(), "color of the first row", raw[0, ::64, :].tolist())
