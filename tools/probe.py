"""Scratch: entrances as they are now, and where a weapon's art is."""
import json, traceback, importlib, numpy as np
import game_frames as G, token_like, new_views, survey_probe as S
from old_art import art_of
from card_frames import NOWHERE
from dia import shot
from game_files import Game
from game_parts import Parts, Lists
from unity_file import Reader
from PIL import Image
def main():
    game = Game(); reader = Reader(game); P = S.P = Parts(game, reader)
    try:
        token_like.make(game, reader, P, "/tmp/cache/weapon-frame.json", "71f767d4f10681a45ac853936d1db800", "BLADE"); art_of("/tmp/cache/weapon-frame.json", "BLADE")
        import glob, os; print("FRAMES", [(f, os.path.getsize(f)) for f in glob.glob("/tmp/cache/*.json")]); art_of("/tmp/cache/game-frames.json", "WEAPON")
    except Exception: traceback.print_exc()
    try:
        g = G.Gatherer(P); tree = g.tree(P.numbered("71f767d4f10681a45ac853936d1db800", "GameObject"), NOWHERE); L = Lists(P, reader.unity)
        from card_frames import walk, purposes
        for node, at, only, drawn in walk(tree, purposes(tree)[0]):
            if "Door" in node["name"]:
                m = node["materials"][0]; print("DOOR", node["name"], at, json.dumps({k: str(v) for k, v in g.materials[m].items()})[:1500]); t = P.tree(node["mesh"]); print("DOORMESH", t["m_Name"], t["m_LocalAABB"], len(t["m_SubMeshes"]))
                pts = L.mesh(node["mesh"]); print("POINTS", L.meshes[pts])
                for k, v in g.materials[m]["textures"].items():
                    if v[0]: n = L.texture(v[0]); print("DOORTEX", k, v, L.textures[n])
                import moderngl
                d = {"servers": game.servers, "textures": L.textures, "meshes": L.meshes, "pieces": L.pieces, "files": L.files}
                import entr_like; s = entr_like.Shower(size=(80, 92)); json.dump(d, open("/tmp/x.json", "w")); s.load("/tmp/x.json")
                for k, v in g.materials[m]["textures"].items():
                    if v[0]:
                        t = s.texture(L.texture(v[0])); a = np.frombuffer(t.read(), "u1").reshape(t.height, t.width, 4)[::-1]; shot(f"door{node['name'][-6]}{k}", Image.fromarray(np.hstack([a[:, :, :3], np.repeat(a[:, :, 3:], 3, 2)])), 85)
                q = L.meshes[pts]; piece, start, size, count = q["points"]; print("Q", q)
    except Exception: traceback.print_exc()
    new_views.main(game, reader, P, ["EX1_543", "NEW1_030", "ICC_833", "SC_754", "CORE_EX1_323", "BT_850", "EX1_190", "AV_206", "WW_0700", "TIME_435"])
if __name__ == "__main__":
    try: main()
    except Exception: traceback.print_exc()
