"""Scratch: which diamond cards have edges whose alpha isn't 1"""
import json
import diamond_models as dm
from game_files import Game
plain = dm.Models._thing
def named(self, scene, i, piece, material, *more):
    made = plain(self, scene, i, piece, material, *more)
    if made: made["about"] = [scene.nodes[i].name, (material.get("tree") or {}).get("m_Name"), material["shader"]]
    return made
dm.Models._thing = named
def main():
    found = dm.read_models(Game()); n = 0; import collections; seen = collections.Counter()
    for card, where in found["cards"].items():
        for t in found["models"][where]["things"]:
            rim = t["paint"].get("rim"); seen["things"] += 1; seen["rim" if rim else "none"] += 1; seen[t["about"][2]] += 1
            if rim: print("ANY", card, json.dumps(rim)[:200], t.get("blend"), *t["about"])
            if not rim or "front" not in rim: continue
            n += 1; print("RIM", card, "ADDS" if rim.get("adds") else "TIMES", json.dumps(rim["front"])[:80], json.dumps(rim["color"])[:80], json.dumps(rim["power"])[:30], "ready" if t["paint"].get("ready") else "", "mixed" if t["paint"].get("mixed") else "", t.get("blend"), *t["about"])
    print("ALL", n, len(found["cards"])); print("SEEN", dict(seen))
