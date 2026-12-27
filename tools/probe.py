"""Scratch: materials that look like squares."""
import json, pathlib, numpy as np
from PIL import Image, ImageDraw
import entr_like
from dia import shot
from entr_probe2 import Named
from entrances import summons_in
from entrance_show import Show
from game_files import Game
from game_parts import Parts
from unity_file import Reader
WANT = {"CORE_EX1_543": ("Shadow",), "OG_340": ("Shadow",), "DRG_600": ("RuneRing",), "AV_206": ("Border", "Backer_Blue", "Glows"), "AV_316": ("Border", "Cover", "Portrait")}
def main():
    game = Game(); reader = Reader(game); P = Parts(game, reader); by = {n: c for c, n in P.cards.items() if c in WANT}; done = set(); s = entr_like.Shower(size=(100, 100)); makes = Named(P, reader.unity)
    for _, found in reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items():
            if n not in by: continue
            c = by[n]; thing = P.numbered(x, "GameObject"); thing = makes.of_a_hero(thing) or thing; show = Show(P, thing)
            for i, node in enumerate(show.nodes):
                for key in node.materials or []:
                    if not key: continue
                    tree = P.tree(key); prog = P.follow(key[0], tree["m_Shader"])
                    if not prog: continue
                    name = P.tree(prog)["m_ParsedForm"]["m_Name"]
                    if not any(w in tree["m_Name"] or w in name for w in WANT[c]): continue
                    if prog not in done and "Contact" in name:
                        done.add(prog); form = P.tree(prog)["m_ParsedForm"]
                        for p in form["m_PropInfo"]["m_Props"]: print("  PROP", name, p["m_Name"], "|", p["m_Description"], p["m_Attributes"], p["m_Type"], [round(p[f"m_DefValue[{i}]"], 3) for i in range(4)], p["m_DefTexture"]["m_DefaultName"])
                    if (c, key) in done: continue
                    done.add((c, key)); sp = tree["m_SavedProperties"]; f = {k: round(v, 3) for k, v in sp["m_Floats"] if v}; cc = {k: [round(x, 3) for x in v.values()] for k, v in sp["m_Colors"]}; tx = {k: (P.tree(P.follow(key[0], v["m_Texture"]))["m_Name"], list(v["m_Scale"].values()) + list(v["m_Offset"].values())) for k, v in sp["m_TexEnvs"] if v["m_Texture"]["m_PathID"]}
                    print("MAT", c, node.path[-40:], node.mesh, tree["m_Name"], name, "KW", tree.get("m_ValidKeywords"), "F", json.dumps(f), "C", json.dumps(cc), "T", json.dumps(tx))
            made, *_ = makes.entrance(thing); path = pathlib.Path(f"/tmp/{c}.json"); path.write_text(json.dumps({"servers": game.servers} | made)); s.load(path); tiles = []
            for t in made["things"]:
                if any(w in str(t.get("about")) for w in WANT[c]): print("PAINT", c, t["about"], t.get("blend"), t.get("when"), json.dumps(t["paint"])[:1500])
            for k in range(len(made["textures"])):
                try:
                    g = s.texture(k); im = np.frombuffer(g.read(), np.uint8).reshape(g.height, g.width, 4); a = Image.fromarray(im[..., :3].copy()).resize((170, 170)); b = Image.fromarray(im[..., 3].copy()).convert("RGB").resize((170, 170)); t = Image.new("RGB", (344, 172)); t.paste(a, (0, 0)); t.paste(b, (172, 0)); ImageDraw.Draw(t).text((3, 3), f"{k} {g.width}x{g.height}", fill="red"); tiles.append(t)
                except Exception as e: print("TEX", c, k, repr(e)[:100])
            sheet = Image.new("RGB", (344 * 4, 172 * ((len(tiles) + 3) // 4)))
            for k, t in enumerate(tiles): sheet.paste(t, (k % 4 * 344, k // 4 * 172))
            shot(f"tex-{c}", sheet, 82)
if __name__ == "__main__": main()
