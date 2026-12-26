"""Scratch: how high the parts of a minion on the board are."""
from entrance_show import Show
from game_files import Game
from game_parts import Parts
from unity_file import Reader
def main():
    game = Game(); reader = Reader(game); P = Parts(game, reader); thing = P.numbered("23b7de16184fa8042bf6b734e7ca4d60", "GameObject"); f = P.file(thing[0])
    def walk(place, path, y, size):
        t = f.tree(place); kinds = {f.kind(k["component"]["m_PathID"]): k["component"]["m_PathID"] for k in t["m_Component"]}; tr = f.tree(kinds.get("Transform") or kinds.get("RectTransform")); y2 = y + tr["m_LocalPosition"]["y"] * size; s2 = size * tr["m_LocalScale"]["y"]
        if "MeshFilter" in kinds:
            m = P.follow(thing[0], f.tree(kinds["MeshFilter"])["m_Mesh"]); r = f.tree(kinds["MeshRenderer"]) if "MeshRenderer" in kinds else {}
            if m: b = P.tree(m); a = b["m_LocalAABB"]; print("PART", path[-70:], "on", t["m_IsActive"], "drawn", r.get("m_Enabled"), b["m_Name"], "from", round(y2 + (a["m_Center"]["y"] - a["m_Extent"]["y"]) * s2, 3), "to", round(y2 + (a["m_Center"]["y"] + a["m_Extent"]["y"]) * s2, 3), "wide", round(a["m_Extent"]["x"] * 2, 2), "turn", [round(tr["m_LocalRotation"][k], 2) for k in "xyzw"])
        for c in tr["m_Children"]: walk(f.tree(c["m_PathID"])["m_GameObject"]["m_PathID"], path + "/" + t["m_Name"], y2, s2)
    walk(thing[1], "", 0, 1)
