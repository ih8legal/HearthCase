"""Scratch: why a ribbon stays whose mask has slid away."""
import json, pathlib, traceback
import numpy as np
import entr_like
from entr_probe2 import Named
from entrances import summons_in
from game_files import Game
from game_parts import Parts
from unity_file import Reader
LOOK = {"EDR_517": "MeshBackGlow", "BAR_919": "", "GDB_856": "", "CATA_153": "", "LEG_RLK_224": ""}
def main():
    game = Game(); reader = Reader(game); P = Parts(game, reader); U = reader.unity; by = {n: c for c, n in P.cards.items() if c in LOOK}; wanted = {}
    for _, found in reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items(): wanted[by[n]] = x
    for card, name in LOOK.items():
        try:
            makes = Named(P, U); made, *_ = makes.entrance(P.numbered(wanted[card], "GameObject")); path = pathlib.Path(f"/tmp/{card}.json"); path.write_text(json.dumps({"servers": game.servers} | made)); entr_like.play([(path, f"/tmp/{card}-played", "n8")])
            d = json.loads(path.read_text()); p = json.loads(pathlib.Path(f"/tmp/{card}-played.json").read_text()); near = [(j, (x.get("about") or ["?"])[0][:26], x.get("q"), [round(float(q["place"][7]), 3) for q in fr["draws"] if q["thing"] == j and q.get("place")][:1], round(fr["time"], 1)) for fr in p["frames"][-3:-2] for j, x in enumerate(d["things"]) if any(q["thing"] == j and q.get("place") for q in fr["draws"])]; print("NEAR", card, near); i = next((i for i, t in enumerate(d["things"]) if (t.get("about") or [""])[0] == name), 0); t = d["things"][i]; print("THING", card, i, t.get("mesh"), {k: v for k, v in t.items() if k not in ("paint", "at", "bones")}.keys(), "PAINT", json.dumps(t["paint"])[:200])
            at = d["card"]["at"]; print("  MINION", [round(x, 3) for x in (at[-1][1:] if isinstance(at[0], list) else at)][7], "ORDER", [(j, x.get("about", ["?"])[0][:22], x.get("q")) for j, x in enumerate(d["things"])][max(i - 1, 0):i + 3])
            m = d["meshes"][t["mesh"]] if t.get("mesh", -1) >= 0 else None; print("  MESH", m)
            s = entr_like.Shower(size=(170, 196)); s.load(path)
            draws = [x for x in p["frames"][-1]["draws"] if x["thing"] == i]; print("  DRAWS", len(draws), [[round(x, 3) for x in q["place"][4:8]] for q in draws], "MINION THEN", [round(x, 3) for x in (p["frames"][-1].get("card") or [0] * 8)[4:8]])
            prog = next((v for k, v in vars(s).items() if k == "card")); points, corners, pieces = s.mesh_points(t["mesh"]) if hasattr(s, "mesh_points") else (None, None, None)
            if points is None: s.mesh(t["mesh"], s.card); points = s.points[t["mesh"]][0]
            for k, v in points.items(): print("   ", k, v.shape, "least", np.round(v.min(0), 2), "most", np.round(v.max(0), 2))
        except Exception: print("BAD", card, traceback.format_exc()[-700:])
