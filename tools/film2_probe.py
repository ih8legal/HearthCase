"""Scratch: films: layers, places, whole settings, shaders of the script; and how many entrances the nameless variable changes."""
import json, sys, traceback, collections
import entrance_show
from entrance_show import Show, ACTOR
from entrances import summons_in
from game_files import Game
from game_parts import Parts
from unity_file import Reader
from detach_probe import short
CARDS = "KAR_044 GVG_042 OG_300 CORE_ICC_314 SCH_159 BOT_243 BOT_411 BOT_700 CORE_EX1_298 CS3_036 CORE_ULD_178 LOOT_541 CORE_OG_229".split()
def main():
    game = Game(); reader = Reader(game); P = Parts(game, reader)
    by = {n: c for c, n in P.cards.items() if c in CARDS}; seen = set()
    for _, found in reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items():
            if n not in by or x in seen: continue
            seen.add(x)
            try: one(P, by[n], P.numbered(x, "GameObject"))
            except Exception: traceback.print_exc()
def one(P, card, thing):
    show = Show(P, thing); f = P.file(thing[0]); places = {i: p for p, i in show._by_place.items() if f.kind(p) == "GameObject"}
    print("CARD", card, "lands", round(show.lands, 2)); inside = set()
    for i in show.films:
        for c in f.tree(places[i])["m_Component"]:
            q = c["component"]["m_PathID"]
            if f.kind(q) != "MonoBehaviour" or show._script(q) != "RenderToTexture": continue
            t = f.tree(q)
            print(" FILM", show.nodes[i].path, "seen", [round(x / 10, 1) for x in range(0, 90, 2) if show.shows(i, x / 10)][:1], [round(x / 10, 1) for x in range(0, 90, 2) if show.shows(i, x / 10)][-1:], "moves", show.moves(i))
            print("   AT", [(s, short(show.at(i, s))) for s in (0.1, 1, 2)])
            print("   ZERO", [k for k, v in t.items() if v in (0, "", 0.0) and not isinstance(v, dict)])
            for k, v in t.items():
                if isinstance(v, dict) and "m_PathID" in v and v["m_PathID"]:
                    j = show.by_place(v["m_PathID"]) if not v["m_FileID"] else None
                    if j is not None:
                        print("   OF", k, show.nodes[j].path, short(show.at(j, 0.1)), "layer", f.tree(places[j])["m_Layer"])
                        if k != "m_RenderToObject": inside |= set(show.below(j))
                    else:
                        try:
                            kind = P.kind(P.follow(thing[0], v)) if hasattr(P, "kind") else "?"
                            tree = P.tree(P.follow(thing[0], v)); print("   REF", k, kind, tree.get("m_Name"), (tree.get("m_ParsedForm") or {}).get("m_Name"), [p["m_Name"] for p in ((tree.get("m_ParsedForm") or {}).get("m_PropInfo") or {}).get("m_Props", [])])
                        except Exception as e: print("   REF", k, v, repr(e)[:200])
                elif isinstance(v, dict): print("   VEC", k, short(v))
    for i in sorted(inside):
        node = show.nodes[i]
        if node.materials: print("  IN", node.path, "layer", f.tree(places[i])["m_Layer"], "at", short(show.at(i, 1))[3::4], "mat", [P.tree(m)["m_Name"] if m else None for m in node.materials])
    print("  LAYERS", collections.Counter(f.tree(p)["m_Layer"] for p in places.values()))
if __name__ == "__main__": main()
