"""Scratch: Siamat's cloud material, Deathwing's dissolve texture, and The Lurker Below."""
import json, pathlib, traceback, numpy as np
from PIL import Image, ImageDraw
import entr_like
from dia import shot
from entrance_show import Show
from entrances import Entrances, summons_in
from game_files import Game
from game_parts import Parts, Lists
from unity_file import Reader
CARDS = {"CORE_ULD_178": ("GenFX_Siamat_CloudParticles",), "CS3_036": ("FX_Fullboard_Shatter_Deathwing_Dissolve",), "OG_042": None, "CFM_637": None, "TSC_649": None}
def main():
    game = Game(); reader = Reader(game); P = Parts(game, reader); makes = Entrances(P, reader.unity); seen = {}; done = set(); makes.lists = Lists(P, reader.unity)
    from card_links import read_tables
    by = {n: c for c, n in P.cards.items()}; dis = {}
    for _, found in reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items(): dis.setdefault(x, []).append(by[n])
    for x, cards in dis.items():
        if not P.numbered(x, "GameObject"): continue
        name = P.tree(P.numbered(x, "GameObject"))["m_Name"]
        want = next((CARDS[c] for c in cards if c in CARDS and CARDS[c]), None)
        lurk = "Lurker" in name
        if not want and not lurk: continue
        show = Show(P, P.numbered(x, "GameObject")); print("CARD", cards[:4], name, "lands", show.lands)
        for i, node in enumerate(show.nodes):
            if lurk or "Siamat" in name: print("NODE", i, node.path[-70:], "on" if node.active else "off", "drawn" if node.drawn else "hidden", "mesh", (P.tree(node.mesh)["m_Name"] if isinstance(node.mesh, tuple) else node.mesh), "at .5", [round(v, 3) for v in show.at(i, .5)], "sys" if node.system else "", "seen", show.seen(i, 5) if node.materials else "", "mats", [P.tree(k)["m_Name"] if k and k[0] != "hidden picture" else k for k in node.materials])
            for key in node.materials:
                if not key or key[0] == "hidden picture": continue
                try: m = makes.materials[key]; mn = m["tree"]["m_Name"]
                except ValueError as e: print("NOMAT", node.path[-50:], e); continue
                if want and mn not in want: continue
                if want and mn == "GenFX_Siamat_CloudParticles": m = m | {"textures": m["textures"]}
                if key not in done:
                    done.add(key); print("   MAT", mn, m["shader"], "queue", m["queue"], "blend", [b["val"] for b in m["blend"]], sorted(m["keywords"]), {k: round(v, 3) for k, v in m["floats"].items()}, {k: [round(a, 3) for a in v] for k, v in m["colors"].items()}, {k: (P.tree(v[0])["m_Name"], v[1:]) for k, v in m["textures"].items()}, "PROPS", list(m["empty"]))
                    for k, v in m["textures"].items():
                        t = P.tree(v[0])["m_Name"]
                        if t not in seen:
                            try: seen[t] = makes.lists.texture(v[0])
                            except Exception as e: print("NOTEX", t, repr(e)[:100])
                last = None
                for t in ([k / 10 for k in range(0, 50)] if lurk and not node.system else []):
                    now = show.material(i, 0, m, t)
                    if now != last: print("      NOW", t, {k: (round(v, 3) if isinstance(v, float) else v) for k, v in now.items()}); last = now
    d = {"servers": game.servers, "textures": makes.lists.textures, "files": [dict(zip(("key", "start"), f)) for f in makes.lists.files], "pieces": [], "meshes": []}
    pathlib.Path("/tmp/t.json").write_text(json.dumps(d)); s = entr_like.Shower(size=(64, 64)); s.load("/tmp/t.json"); out = Image.new("RGB", (5 * 164, 164 * len(seen))); dr = ImageDraw.Draw(out)
    for r, (name, n) in enumerate(seen.items()):
        t = s.texture(n); im = np.frombuffer(t.read(), np.uint8).reshape(t.height, t.width, 4)[::-1]
        for c, part in enumerate([im[..., :3], *(im[..., k] for k in range(4))]): out.paste(Image.fromarray(part).convert("RGB").resize((160, 160)), (c * 164, r * 164))
        dr.text((3, r * 164 + 2), f"{name} {t.width}x{t.height}", (0, 255, 0))
    shot("textures", out, 85)
if __name__ == "__main__": main()
