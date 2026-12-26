"""Scratch: what the edges of some textures are, and what a few entrances do with the things that stay."""
import numpy as np, traceback
from entrances import Entrances, summons_in, AFTER
from entrance_show import Show, LONGEST
from card_links import read_tables
from dia import Dia
LOOK = {"JAIL_118": ("SmallRibbon",), "TLC_810": ("SmallRibbon",), "CORE_DMF_733": ("Kiri_Ribbon",), "DMF_708": ("Lightning_Ribbon",), "TSC_934": ("WaterShimer_01",), "EDR_471": ("Radial_Ring",), "CAP_806": ("Bell_Body_Front_Fresnel",), "JAIL_860": ("Cauldron_Fresnel",), "CATA_150": ("TopSkull_Fresnel",), "YOP_018": ("BroomMesh",)}
def main():
    D = Dia(); P = D.parts; U = D.reader.unity; by = {n: c for c, n in P.cards.items() if c in LOOK}; wanted = {}
    for _, found in D.reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items(): wanted[by[n]] = x
    for card, words in LOOK.items():
        try:
            makes = Entrances(P, U); s = Show(P, P.numbered(wanted[card], "GameObject")); length = min(LONGEST, s.lands + AFTER); print("CARD", card, "lands", s.lands, "length", round(length, 2), "over", getattr(s.stage, "over", None), "finished", s.stage.finished)
            for i, node in enumerate(s.nodes):
                if not any(node.path.split("/")[-1].startswith(w) for w in words) or not node.materials: continue
                m = makes.materials[node.materials[0]]; print(" NODE", node.path[-90:], "shows", [int(s.shows(i, t)) for t in np.linspace(0, length, 12)], "on", node.active)
                for slot, (which, size, offset) in m["textures"].items():
                    if slot not in ("_MainTex", "_SecondTex"): continue
                    t = D.tex(which); im = t["image"].astype(float) / 255; h, w = im.shape[:2]; r = lambda a: f"r {a[..., 0].mean():.2f}/{a[..., 0].max():.2f} a {a[..., 3].mean():.2f}"
                    print("  TEX", slot, t["name"], t["size"], "format", t["format"], "wrap", t["wrap"], "LEFT", r(im[:, 0]), "RIGHT", r(im[:, -1]), "BOTTOM", r(im[-1]), "TOP", r(im[0]), "all", r(im), "PLACE", size, offset)
                for t in np.linspace(0, length - .01, 9): print("  AT", round(float(t), 2), {k: [round(float(x), 2) for x in (v.values() if isinstance(v, dict) else v if isinstance(v, (list, tuple)) else [v])] for k, v in s.material(i, 0, m, t).items() if k in ("_MainTex_ST", "_SecondTex_ST", "_AlphaMul", "_Color", "_DissolveFactor", "_VertexMaskUVScaleOffset", "_FresnelIntensity", "_FresnelColor", "_FresnelWidth")}, "size", [round(float(np.linalg.norm([s.matrix(i, t)[j + 4 * k] for k in range(3)])), 2) for j in range(3)])
                ups = [(s.nodes[j].path[-40:], sorted({round(float(x), 2) for a in [a for _, a in s.started.get(j, ())] for x in (a.begins, a.ends)}), [(round(float(b), 2), round(float(e), 2)) for b, e in s.controlled.get(j, ())][:3]) for j in s._up(i)]; print("  UP", ups)
                break
        except Exception: print("BAD", card, traceback.format_exc()[-500:])
        P.forget(12); D._tex.clear()
