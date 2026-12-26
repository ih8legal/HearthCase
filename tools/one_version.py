"""Scratch: the models of some cards, with the tools in one folder. one_version.py <folder> <out> <cards...>"""
import json, sys, types
folder, out, *cards = sys.argv[1:]
sys.path[0] = folder
import diamond_models as dm
from game_files import Game
dm.read_tables = lambda _: types.SimpleNamespace(collectible=set(cards))
plain = dm.Models._thing
def named(self, scene, i, piece, material, *more):
    made = plain(self, scene, i, piece, material, *more)
    if made:
        tree = material.get("tree") or {}
        made["about"] = [scene.nodes[i].name, tree.get("m_Name"), material["shader"], sorted(material["keywords"]), {k: v for k, v in material["floats"].items()}, material["colors"], {k: v[1:] for k, v in material["textures"].items()}]
    return made
dm.Models._thing = named
found = dm.read_models(Game()); json.dump(found, open(out, "w"))
