"""Scratch: everything about a few materials, and what changes them."""
import traceback
from entrance_show import Show
from entrances import Entrances, summons_in
from game_files import Game
from game_parts import Parts
from unity_file import Reader
WANT = {"CS3_036": ("mesh_WipeMask", "shatter_mesh", "PlaySurface"), "CORE_ICC_314": ("PlaySurface", "FrostGround", "ParticleInitial"), "OG_042": (), "CFM_637": ()}
def main():
    game = Game(); reader = Reader(game); P = Parts(game, reader); makes = Entrances(P, reader.unity); by = {n: c for c, n in P.cards.items() if c in ("CS3_036", "CORE_ICC_314")}
    for _, found in reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items():
            if n not in by: continue
            show = Show(P, P.numbered(x, "GameObject"))
            for i, node in enumerate(show.nodes):
                if not any(w in node.path for w in WANT[by[n]]): continue
                for key in P.tree and node.materials:
                    if not key: continue
                    q = key if key[0] != "hidden picture" else None
                    print("NODE", by[n], node.path[-60:], "active", node.active, key if not q else "")
                    if q:
                        m = makes.materials[q]; print("   MAT", m["tree"]["m_Name"], m["shader"], sorted(m["keywords"]), {k: round(v, 3) for k, v in m["floats"].items()}, m["colors"], {k: (P.tree(v[0])["m_Name"], v[1:]) for k, v in m["textures"].items()}, "DEFAULTS", m["defaults"])
                        last = None
                        for t in [k / 10 for k in range(0, 80)]:
                            now = show.material(i, 0, m, t)
                            if now != last: print("   NOW", t, {k: (round(v, 3) if isinstance(v, float) else v) for k, v in now.items()}); last = now
if __name__ == "__main__": main()
