"""Scratch: the entrances that take pictures of their own parts. What they look like without that, and how they do it."""
import json, os
os.environ["SCALE"] = "3"
import all_probe, entrance_show
CARDS = "KAR_044 GVG_042 OG_300 CORE_ICC_314 SCH_159 BOT_243 BOT_411 BOT_700 CORE_EX1_298 CS3_036 CORE_ULD_178 LOOT_541 CORE_OG_229".split()
def about():
    P, U = all_probe.P, all_probe.U
    from entr_probe2 import Named
    from entrances import summons_in
    from game_files import Game
    by = {n: card for card, n in P.cards.items() if card in CARDS}
    from unity_file import Reader
    reader = Reader(Game())
    makes = Named(P, U)
    for _, found in reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items():
            if by[n] not in CARDS: continue
            thing = P.numbered(x, "GameObject"); show = entrance_show.Show(P, thing); f = P.file(thing[0])
            paths = {}
            for i, node in enumerate(show.nodes): paths[node.place if hasattr(node, "place") else i] = node.path
            print("CARD", by[n], P.tree(thing)["m_Name"], "nodes", len(show.nodes))
            for i in show.films:
                node = show.nodes[i]
                for c in f.tree(place_of(show, i))["m_Component"]:
                    q = c["component"]["m_PathID"]
                    if f.kind(q) != "MonoBehaviour" or show._script(q) != "RenderToTexture": continue
                    t = f.tree(q); short = {k: (round(v, 3) if isinstance(v, float) else v) for k, v in t.items() if k.startswith("m_") and not isinstance(v, (dict, list)) and v not in (0, "", None)}
                    print(" FILM", node.path, json.dumps(short)[:1300])
                    for k in ("m_ObjectToRender", "m_AlphaObjectToRender", "m_RenderToObject"):
                        if t.get(k, {}).get("m_PathID"): print("  ", k, next((path for path, there in ((n2.path, place_of(show, j)) for j, n2 in enumerate(show.nodes)) if there == t[k]["m_PathID"]), "?"))
                    print("   COLORS", {k: v for k, v in t.items() if isinstance(v, dict) and "r" in v})
                    m = P.follow(thing[0], t["m_Material"]) if t["m_Material"]["m_PathID"] else None
                    if m:
                        d = makes.materials[m]; print("   MATERIAL", d["tree"]["m_Name"], d["shader"], sorted(d["keywords"]), d["blend"], {k: round(v, 3) for k, v in d["floats"].items() if v}, d["colors"], {k: (P.tree(v[0])["m_Name"], v[1:]) for k, v in d["textures"].items()})
def place_of(show, i):
    for place, j in show._by_place.items():
        if j == i and show.parts.file(show.file).kind(place) == "GameObject": return place
def main():
    films = entrance_show.FILMS
    entrance_show.FILMS = "nothing"
    all_probe.main(every=1, first=0, cards=set(CARDS), show=set(CARDS))
    entrance_show.FILMS = films
    try: about()
    except Exception:
        import traceback; traceback.print_exc()
