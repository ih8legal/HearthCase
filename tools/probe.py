"""Scratch: things that only an animation switches on: when, by what, and how they are painted then."""
import json, traceback
from entrance_show import Show, RENDERERS, crc, last
from entrances import Entrances, summons_in
from game_files import Game
from game_parts import Parts
from unity_file import Reader
CARDS = ["NX2_037", "DRG_209", "RLK_913", "EDR_819", "TOY_813", "TTN_862", "TTN_429", "ETC_113", "CATA_139"]
def main():
    game = Game(); reader = Reader(game); P = Parts(game, reader); makes = Entrances(P, reader.unity); by = {n: c for c, n in P.cards.items() if c in CARDS}
    for _, found in reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items():
            if n not in by: continue
            show = Show(P, P.numbered(x, "GameObject")); L = min(9, show.lands + 3); print("CARD", by[n], "lands", round(show.lands, 2), "length", round(L, 2))
            for i, node in enumerate(show.nodes):
                if not node.materials or not (node.mesh or node.system) or node.drawn or i in show.visible: continue
                seen = show.seen(i, L)
                if seen == []: continue
                who = []
                for j in show._up(i):
                    for at, a in show.started.get(j, ()):
                        ks = [k for k in a.moved() if k[1] in RENDERERS and k[2] == crc("m_Enabled")]
                        if ks: who.append(("animator", show.nodes[j].path[-30:], round(at, 2), "ends", round(a.ends, 2), "loops", a.repeats))
                    for clip, a in show.timeline.animations.get(j, ()):
                        ks = [k for k in a.moved() if k[1] in RENDERERS and k[2] == crc("m_Enabled")]
                        if ks: who.append(("timeline", show.nodes[j].path[-30:], {k: (round(v, 2) if isinstance(v, float) else v) for k, v in vars(clip).items()} if hasattr(clip, "__dict__") else str(clip)[:200], len(ks)))
                mats = []
                for key in node.materials:
                    if not key: continue
                    try:
                        m = makes.materials[key]; numbers = [show.material(i, 0, m, t * L / 8) for t in range(9)]
                        mats.append((m["tree"]["m_Name"], m["shader"], "CHANGES", [ {k: (round(v, 2) if isinstance(v, float) else {a: round(b, 2) for a, b in v.items()} if isinstance(v, dict) else [round(b, 2) for b in v]) for k, v in now.items()} for now in numbers[::2]] if numbers[0] != numbers[-1] or numbers[4] != numbers[0] else numbers[0]))
                    except Exception as e: mats.append(repr(e)[:80])
                print(" THING", node.path[-60:], "active", node.active, "seen", seen, "WHO", who[:3], "MATS", str(mats)[:900])
if __name__ == "__main__": main()
