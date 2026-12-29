"""Scratch: weapons on the board, and the entrances that look wrong."""
import json, traceback, numpy as np
import survey_probe as S
import zoom_probe
from game_files import Game
from game_parts import Parts
from unity_file import Reader
def short(x, n=700): return json.dumps(x, default=str)[:n]
def main():
    game = Game(); reader = Reader(game); P = S.P = Parts(game, reader)
    for label, guid in (("PLAY", "71f767d4f10681a45ac853936d1db800"), ("UNSHEATHE", "8fa4c811ddb5542f086dc7a64902bb83"), ("SHEATHE", "5d62059174796457aac31e2196e084e6"), ("TABLE", "9eb63fe4f82064b50b443e1b15a4825d")):
        name, root = P.numbered(guid, "GameObject"); f = P.file(name); nodes = []; S.walk(f, root, nodes); print("WEAPON", label, len(nodes))
        for path, place, t in nodes:
            kinds = []
            for c in t["m_Component"]:
                i = c["component"]["m_PathID"]; k = f.kind(i)
                if k == "MonoBehaviour":
                    tr = f.tree(i); s = P.follow(name, tr["m_Script"]); n = P.tree(s)["m_Name"] if s else "?"; kinds.append(n)
                    if label in ("TABLE",) and len(path) < 200: print("  SCRIPT", n, short({k2: v for k2, v in tr.items() if not k2.startswith("m_GameObject")}, 6000))
                    elif label != "PLAY" or n in ("Actor", "Spell", "SpellTable"): print("  SCRIPT", path, n, short({k2: v for k2, v in tr.items() if v and k2 not in ("m_GameObject", "m_Script", "m_Enabled")}, 500))
                elif k == "AudioSource":
                    a = f.tree(i); c2 = P.follow(name, a["m_audioClip"]); print("  AUDIO", path, P.tree(c2)["m_Name"] if c2 else None, "vol", a["m_Volume"], "awake", a["m_PlayOnAwake"]); kinds.append(k)
                elif k == "Animator" or k == "Animation":
                    a = f.tree(i); kinds.append(k); print("  ANIM", path, k, short({q: v for q, v in a.items() if q in ("m_Controller", "m_Animation", "m_Animations", "m_PlayAutomatically")}, 300))
                elif k not in ("Transform", "MeshFilter"): kinds.append(k)
            print("  NODE", path, t["m_IsActive"], kinds)
    zoom_probe.main(["EX1_543"], views=((8.0, False), (2.7, True)), frames=24, size=(150, 172))
    zoom_probe.main(["NEW1_030", "DRG_026"], views=((8.0, False), (2.7, True)), frames=20, size=(170, 196))
    zoom_probe.main(["ICC_833", "SC_754"], views=((4.0, False), (3.3, True)), frames=20, size=(190, 218), hero=True)
if __name__ == "__main__":
    try: main()
    except Exception: traceback.print_exc()
