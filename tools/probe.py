"""Scratch: the textures and materials of the Lurker's water and of the sneaky smoke."""
import json, pathlib, traceback, numpy as np
from PIL import Image, ImageDraw
import entr_like
from dia import shot
from entr_probe2 import Named
from entrances import summons_in
from game_files import Game
from game_parts import Parts
from unity_file import Reader
from entrance_show import Show
CARDS = {"BT_230": ("FX/DissolveFX",), "LOOT_542": ("Custom/FX/FX_SneakySmoke",), "VAN_EX1_614": ("Custom/FX/FX_SneakySmoke",), "LOOT_165": ("Custom/FX/FX_SneakySmoke",)}
def main():
    game = Game(); reader = Reader(game); P = Parts(game, reader); by = {n: c for c, n in P.cards.items() if c in CARDS}; done = set(); s = entr_like.Shower(size=(100, 100), wide=8.0); makes = Named(P, reader.unity)
    for _, found in reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items():
            if n not in by: continue
            c = by[n]; thing = P.numbered(x, "GameObject"); show = Show(P, thing)
            for i, node in enumerate(show.nodes):
                for key in node.materials or []:
                    if not key or key[0] == "hidden picture": continue
                    tree = P.tree(key); prog = P.follow(key[0], tree["m_Shader"])
                    if not prog: continue
                    form = P.tree(prog)["m_ParsedForm"]
                    if form["m_Name"] not in CARDS[c]: continue
                    if prog not in done:
                        done.add(prog); print("SHADER", form["m_Name"], "KEYWORDS", form.get("m_KeywordNames"))
                        for p in form["m_PropInfo"]["m_Props"]: print("  PROP", p["m_Name"], "|", p["m_Description"], "|", p["m_Attributes"], "|", p["m_Type"], [round(p[f"m_DefValue[{i}]"], 3) for i in range(4)], p["m_DefTexture"]["m_DefaultName"])
                    if (c, key) in done: continue
                    done.add((c, key)); sp = tree["m_SavedProperties"]; f = {k: round(v, 3) for k, v in sp["m_Floats"]}; cc = {k: [round(x, 3) for x in v.values()] for k, v in sp["m_Colors"]}; tx = {k: (P.tree(P.follow(key[0], v["m_Texture"]))["m_Name"] if v["m_Texture"]["m_PathID"] else None, list(v["m_Scale"].values()) + list(v["m_Offset"].values())) for k, v in sp["m_TexEnvs"] if v["m_Texture"]["m_PathID"]}
                    print("MAT", c, node.path[-40:], tree["m_Name"], "KW", tree.get("m_ValidKeywords"), "F", json.dumps(f), "C", json.dumps(cc), "T", json.dumps(tx))
            made, *_ = makes.entrance(thing); path = pathlib.Path(f"/tmp/{c}.json"); path.write_text(json.dumps({"servers": game.servers} | made)); s.load(path); tiles = []
            for k in range(len(made["textures"])):
                try:
                    g = s.texture(k); im = np.frombuffer(g.read(), np.uint8).reshape(g.height, g.width, 4); a = Image.fromarray(im[..., :3].copy()).resize((170, 170)); b = Image.fromarray(im[..., 3].copy()).convert("RGB").resize((170, 170)); r = [Image.fromarray(im[..., j].copy()).convert("RGB").resize((85, 85)) for j in range(3)]
                    t = Image.new("RGB", (430, 172)); t.paste(a, (0, 0)); t.paste(b, (172, 0)); [t.paste(x, (344, 0 + 57 * j)) for j, x in enumerate(z.resize((57, 57)) for z in r)]; ImageDraw.Draw(t).text((3, 3), f"{k} {g.width}x{g.height}", fill="red"); tiles.append(t)
                except Exception as e: print("TEX", c, k, repr(e)[:100])
            sheet = Image.new("RGB", (430 * 3, 172 * ((len(tiles) + 2) // 3)))
            for k, t in enumerate(tiles): sheet.paste(t, (k % 3 * 430, k // 3 * 172))
            shot(f"tex-{c}", sheet, 85)
if __name__ == "__main__": main()
