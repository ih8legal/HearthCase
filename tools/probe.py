"""Scratch: how the frame of a board is painted in the opponent's half."""
import json, re
import numpy as np
import seats
from game_files import Game
from game_frames import *
from game_parts import Parts
from unity_file import Reader
from UnityPy.helpers.MeshHelper import MeshHelper
game = Game(); reader = Reader(game); parts = Parts(game, reader)
tables = reader.one("dbf.unity3d")
sets = {of: a["board"] for of, a in json.loads(SETS_FILE.read_text()).items() if "board" in a}
rows = next(rows for table in tables.scripts({"BOARD"}) for rows in table.values() if isinstance(rows, list))
boards = boards_of(parts, rows, sets); M = Materials(parts)
for name in list(boards):
    for n, at, file, shape, renderer in seats.things_on(parts, boards[name]):
        if "Frame" in n or re.search("EnemyTray|BackPlate_opp", n):
            for r in renderer["m_Materials"]:
                key = parts.follow(file, r)
                try: m = M[key]
                except Exception as e: print(name, n, "bad", e); continue
                print(name, n, {k: (parts.tree(t[0])["m_Name"], t[1], t[2]) for k, t in m["textures"].items()}, m["queue"])
                if name in ("STW", "TTN") and "Frame" in n: print({k: v for k, v in m.items() if k != "textures"}, str(parts.tree(key))[:1800])
for name in ("STW",):
    for n, at, file, shape, renderer in seats.things_on(parts, boards[name]):
        if "Frame" in n:
            mesh = parts.follow(file, shape["m_Mesh"]); f = parts.file(mesh[0])
            obj = None
            for a in dir(f): pass
            try:
                from UnityPy import Environment
                o = next(x for x in f.env.objects if x.path_id == mesh[1]).read() if hasattr(f, "env") else None
                h = MeshHelper(o); h.process()
                v = np.array(h.m_Vertices); print("v", v.shape, [getattr(h, "m_UV%d" % i) is not None for i in range(4)], h.m_Colors is not None)
                for i in range(3):
                    uv = getattr(h, "m_UV%d" % i)
                    if uv is None: continue
                    uv = np.array(uv); 
                    for axis in range(3):
                        mid = np.median(v[:, axis]); print("uv", i, "axis", axis, "low", uv[v[:, axis] < mid].min(0), uv[v[:, axis] < mid].max(0), "high", uv[v[:, axis] >= mid].min(0), uv[v[:, axis] >= mid].max(0))
                if h.m_Colors is not None: print(np.unique(np.array(h.m_Colors).round(2), axis=0)[:20])
            except Exception as e: print("mesh", type(e), e, [a for a in vars(f)][:20])
