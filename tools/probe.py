"""Scratch: some textures by channel, and what the meshes have."""
import json, pathlib, traceback, numpy as np
from PIL import Image, ImageDraw
import entr_like
from dia import shot
from entrance_show import Show
from entrances import Entrances, summons_in
from game_files import Game
from game_parts import Parts, Lists
from unity_file import Reader
CARDS = "CORE_EX1_298 GVG_042 CORE_ICC_314 OG_300".split()
WANT = {"RagSmokeSpiral", "RagSmokeMask", "CFMFX_SinkHoleMask3", "CFMFX_SinkHoleMask4", "CFMFX_WaterJet1", "CleanSlashesSmall_Single", "GenFX_AlphaSweep", "GenFX_clouds02", "GenFX_clouds2b_Alpha", "GenFX_Plasma2"}
def main():
    game = Game(); reader = Reader(game); P = Parts(game, reader); makes = Entrances(P, reader.unity); seen = {}; meshes = set(); by = {n: c for c, n in P.cards.items() if c in CARDS}; makes.lists = Lists(P, reader.unity)
    for _, found in reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items():
            if n not in by: continue
            show = Show(P, P.numbered(x, "GameObject"))
            for i, node in enumerate(show.nodes):
                for key in node.materials:
                    if not key or key[0] == "hidden picture": continue
                    m = makes.materials[key]
                    if m["shader"] in ("Hero/Unlit/Unlit_Transparent2uvScrollMaskScroll", "Custom/TentacleFX", "Hero/Diffuse/DiffuseColor") and node.mesh not in meshes:
                        meshes.add(node.mesh)
                        if isinstance(node.mesh, tuple): print("MESH", by[n], node.path[-40:], P.tree(node.mesh)["m_Name"], m["shader"], {k: str(v) for k, v in Lists.layout(P.tree(node.mesh)).items()})
                        else: print("MESH", by[n], node.path[-40:], node.mesh, m["shader"])
                    if m["shader"].startswith(("Hero/Unlit/Unlit_Transparent2uv", "Custom")): print("EMPTY", m["tree"]["m_Name"], {k: v for k, v in m["empty"].items() if v})
                    for k, v in m["textures"].items():
                        name = P.tree(v[0])["m_Name"]
                        if name in WANT and name not in seen: seen[name] = makes.lists.texture(v[0])
    d = {"servers": game.servers, "textures": makes.lists.textures, "files": [dict(zip(("key", "start"), f)) for f in makes.lists.files], "pieces": [], "meshes": []}
    pathlib.Path("/tmp/t.json").write_text(json.dumps(d)); s = entr_like.Shower(size=(64, 64)); s.load("/tmp/t.json"); out = Image.new("RGB", (5 * 164, 164 * len(seen))); dr = ImageDraw.Draw(out)
    for r, (name, n) in enumerate(seen.items()):
        t = s.texture(n); im = np.frombuffer(t.read(), np.uint8).reshape(t.height, t.width, 4)[::-1]
        for c, part in enumerate([im[..., :3], *(im[..., k] for k in range(4))]): out.paste(Image.fromarray(part).convert("RGB").resize((160, 160)), (c * 164, r * 164))
        dr.text((3, r * 164 + 2), f"{name} {t.width}x{t.height}", (0, 255, 0))
    shot("textures", out, 85)
if __name__ == "__main__": main()
