"""Scratch: materials with programs that nobody knows, and those without a texture, in some entrances."""
import traceback
from entrance_show import Show
from entrances import Entrances, summons_in
from game_files import Game
from game_parts import Parts
from unity_file import Reader
from model_paints import is_known, paint
CARDS = "CORE_EX1_298 CORE_OG_229 GVG_042 LOOT_541 CORE_ICC_314 CS3_036 KAR_044 OG_300 SCH_159 BOT_243 BOT_411 BOT_700 CORE_ULD_178 OG_042 CFM_637".split()
def main():
    game = Game(); reader = Reader(game); P = Parts(game, reader); makes = Entrances(P, reader.unity); seen = set(); by = {n: c for c, n in P.cards.items() if c in CARDS}
    for _, found in reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items():
            if n not in by: continue
            show = Show(P, P.numbered(x, "GameObject"))
            for i, node in enumerate(show.nodes):
                for key in node.materials:
                    if not key or key[0] == "hidden picture" or key in seen: continue
                    seen.add(key)
                    try:
                        m = makes.materials[key]
                        try: made = paint(m, {})
                        except Exception as e: made = repr(e)
                        if is_known(m["shader"]) and made: continue
                        names = {k: P.tree(v[0])["m_Name"] for k, v in m["textures"].items()}
                        print("MAT", by[n], node.path[-60:], m["tree"]["m_Name"], "|", m["shader"], "queue", m["queue"], "blend", m["blend"], "cull", m["cull"], "writes", m["writes"], "\n   F", {k: round(v, 3) for k, v in m["floats"].items()}, "\n   C", {k: [round(a, 3) for a in v] for k, v in m["colors"].items()}, "\n   T", {k: (names[k], v[1:]) for k, v in m["textures"].items()}, "\n   PROPS", list(m["empty"]), sorted(m["keywords"]))
                    except Exception: traceback.print_exc()
if __name__ == "__main__": main()
