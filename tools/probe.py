"""Scratch: King Krush's dust."""
import collections, json, traceback, numpy as np
import survey_probe as S
import zoom_probe
from diamond_models import Materials
from game_files import Game
from game_parts import Parts
from unity_file import Reader
from entrances import summons_in
from dia import shot
from PIL import Image
def main():
    game = Game(); reader = Reader(game); P = S.P = Parts(game, reader); by = {n: c for c, n in P.cards.items() if c == "CORE_EX1_543"}
    for _, found in reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items():
            if n not in by: continue
            name, root = P.numbered(x, "GameObject"); file = P.file(name); nodes = []; S.walk(file, root, nodes); mats = Materials(P)
            for path, place, t in nodes:
                for c in (c["component"]["m_PathID"] for c in t["m_Component"]):
                    k = file.kind(c)
                    if k in ("MeshRenderer", "SkinnedMeshRenderer", "ParticleSystemRenderer"):
                        f = file.tree(c); print("DUST", path, k, "on", f["m_Enabled"], t["m_IsActive"])
                        for m in f["m_Materials"]:
                            m = P.follow(name, m)
                            if not m: continue
                            q = mats[m]; print("DUST   ", q["tree"]["m_Name"], q["shader"], q["queue"], q["blend"], {a: b for a, b in q["floats"].items() if a in q["defaults"]}, q["colors"], q["keywords"] if "keywords" in q else None, {a: (P.tree(v[0])["m_Name"], v[1:]) for a, v in q["textures"].items() if v[0]})
                    elif k == "Animator" or k == "Animation": print("DUST ANIM", path, k)
    zoom_probe.main(["CORE_EX1_543", "OG_340"], views=((8.0, False), (2.7, True)), frames=16, size=(180, 207))
    p = json.load(open("/tmp/zoom/CORE_EX1_543.json"))
    for i, t in enumerate(p["things"]): print("KRUSH", i, t.get("mesh"), json.dumps(t)[:1500])
if __name__ == "__main__": main()
