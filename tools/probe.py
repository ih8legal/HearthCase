"""Scratch: all that the script on heroes' animations says, and the machines of what it starts."""
import collections, json, traceback, pickle
from pathlib import Path
import machine_probe
from entrances import summons_in
from entrance_show import Show, Reading
from game_files import Game
from game_parts import Parts
from unity_file import Reader
def short(v):
    if isinstance(v, dict): return {k: short(x) for k, x in v.items()} if set(v) != {"m_FileID", "m_PathID"} else (v["m_FileID"], v["m_PathID"]) if v["m_PathID"] else None
    if isinstance(v, (list, tuple)): return [short(x) for x in v][:8]
    return round(v, 2) if isinstance(v, float) else v
def tell(P, thing, name, seen, depth=0):
    if not thing or thing in seen or depth > 2: return
    seen.add(thing); f = P.file(thing[0]); 
    try: eff = Reading(f).effect(thing[1]); m = eff["machine"]
    except Exception as e: print("NOEFFECT", repr(e)[:200]); m = None
    print("THING", name, P.tree(thing)["m_Name"], "machine", bool(m), (m or {}).get("ways"), (m or {}).get("start"))
    for n, st in (m or {"states": {}})["states"].items():
        print("  STATE", n, "->", st["ways"], "|", "; ".join(f"{a} {json.dumps(short(g), default=str)[:200]}" for a, g in st["does"] if "Audio" not in a and "SetMaterial" not in a and "Ease" not in a)[:3500])
def main():
    game = Game(); reader = Reader(game); P = Parts(game, reader); reader.unity
    heroes = json.loads(Path("tools/heroes.json").read_text()); by = {n: c for c, n in P.cards.items() if c in heroes}; seen = set(); counts = collections.Counter()
    for _, x in reader.many("Card definitions", set(by), P.where, summons_in):
        for n, s in x.items():
            thing = P.numbered(s, "GameObject"); f = P.file(thing[0]); t = f.tree(thing[1])
            print("HERO", by[n], t["m_Name"])
            for c in t["m_Component"]:
                c = c["component"]["m_PathID"]
                if f.kind(c) == "MonoBehaviour":
                    tree = f.tree(c)
                    print("  SCRIPT", json.dumps({k: short(v) for k, v in tree.items() if v not in (0, "", None, [], False) and k not in ("m_GameObject", "m_Script")}, default=str)[:3500])
                    for k, v in tree.items():
                        if isinstance(v, str) and ".prefab:" in v: counts[v] += 1; tell(P, P.numbered(v.split(":")[-1], "GameObject"), k, seen)
                        if isinstance(v, dict) and set(v) == {"m_FileID", "m_PathID"} and v["m_PathID"] and k not in ("m_GameObject", "m_Script"):
                            try:
                                r = P.follow(thing[0], v); g = P.tree(r); 
                                if "m_GameObject" in g: r = P.follow(r[0], g["m_GameObject"])
                                if P.kind(r) == "GameObject" and r != thing: counts[P.tree(r)["m_Name"]] += 1; tell(P, r, k, seen)
                            except Exception as e: print("  ?", k, repr(e)[:120])
    print("COUNTS", counts.most_common(60))
if __name__ == "__main__": main()
