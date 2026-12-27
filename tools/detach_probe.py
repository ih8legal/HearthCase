"""Scratch: the prefabs of the entrances with hidden pictures: things, scripts, what moves what, and the machine."""
import json, sys, traceback
import entrance_show
from entrance_show import Show, ACTOR
from entrances import Entrances, summons_in
from game_files import Game
from game_parts import Parts
from unity_file import Reader
def short(x):
    if isinstance(x, float): return round(x, 3)
    if isinstance(x, dict): return {k: short(v) for k, v in x.items()}
    if isinstance(x, (list, tuple)): return [short(v) for v in x][:12]
    return x
def main(cards, full=True):
    game = Game(); reader = Reader(game); P = Parts(game, reader)
    by = {n: c for c, n in P.cards.items() if c in cards}
    for _, found in reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items():
            if n not in by: continue
            try: one(P, by[n], P.numbered(x, "GameObject"))
            except Exception: traceback.print_exc()
def one(P, card, thing):
    show = Show(P, thing); f = P.file(thing[0]); places = {}
    for p, i in show._by_place.items():
        if f.kind(p) == "GameObject": places[i] = p
    print("CARD", card, "lands", show.lands)
    for i, node in enumerate(show.nodes):
        scripts = []
        for c in f.tree(places[i])["m_Component"]:
            q = c["component"]["m_PathID"]; k = f.kind(q)
            if k == "MonoBehaviour":
                name = show._script(q)
                if name and name not in ("PlayMakerFSM",):
                    try: t = f.tree(q); scripts.append((name, {a: short(b) for a, b in t.items() if a not in ("m_GameObject", "m_Script", "m_Name", "m_Enabled")} if name != "RenderToTexture" else ""))
                    except Exception as e: scripts.append((name, repr(e)))
                else: scripts.append(name)
            elif k not in ("Transform", "MeshRenderer", "MeshFilter", "ParticleSystemRenderer"): scripts.append(k)
        at = [short(v) for v in node.at]
        mats = [P.tree(m)["m_Name"] if m else None for m in node.materials]
        print("NODE", i, node.path or "/", "on" if node.active else "off", "drawn" if node.drawn else "hidden", "at", at, "mats", mats, "seen", show.seen(i, min(9, show.lands + 4)) if mats else "", str(scripts)[:700])
    for i, h in show.hung.items(): print("HUNG", show.nodes[i].path, [(short(t), show.nodes[a].path if isinstance(a, int) else a, s) for t, (a, s) in h])
    print("HELD", [(short(t), show.nodes[a].path if isinstance(a, int) else a) for t, a in show.actor.held])
    for i, node in enumerate(show.nodes):
        if any(w in node.path.split("/")[-1] for w in ("RenderT", "Renderer_", "Offscreen", "Alpha", "Detacher_Root")):
            print("AT", node.path, [(t, short(show.at(i, t))) for t in (0, 1, 1.8, 2.6)])
    for (key, (what, e)) in show.stage.things.items():
        m = e.get("machine")
        if not m: continue
        print("MACHINE", what, short({k: v for k, v in m.items() if k != "states"}).__str__()[:900])
        for name, s in m["states"].items(): print("STATE", name, str(short({k: v for k, v in s.items() if k != "does"}))[:200]); [print("   DO", a, str(short(g))[:420]) for a, g in s["does"]]
