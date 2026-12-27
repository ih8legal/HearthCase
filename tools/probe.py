"""Scratch: who else is only darkened."""
import game_frames as G
from card_frames import NOWHERE, everything, ONLY_DARKER
from game_files import Game
from game_parts import Parts
from unity_file import Reader
game = Game(); P = Parts(game, Reader(game))
for kind, versions in G.PREFABS.items():
    for v, n in versions.items():
        g = G.Gatherer(P); tree = g.tree(P.numbered(n), NOWHERE); tree["below"] = [x for x in tree["below"] if x["name"] == "RootObject"]
        for node in everything(tree):
            for m in node.get("materials", ()):
                if m in g.materials and g.materials[m]["shader"] == ONLY_DARKER: print("DARK", kind, v, node["name"], node["active"], g.materials[m]["colors"], g.materials[m]["floats"], {k: P.tree(t[0])["m_Name"] for k, t in g.materials[m]["textures"].items() if t[0]})
print("DARK end")
