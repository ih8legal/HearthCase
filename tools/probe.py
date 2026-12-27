"""Scratch: heroes with their portraits, from closer, and where the art is on each frame."""
import json, traceback, numpy as np
from pathlib import Path
import zoom_probe, token_like
from app_like import Painter
def art_of(path, kind):
    p = Painter(path, (64, 64), (-1, 1, -1, 1)); f = p.d["frames"][kind]["normal"]
    for part in f["parts"]:
        if "art" not in part.get("use", ()): continue
        m = p.d["meshes"][part["mesh"]]
        piece, start, count, each = m["points"]; raw = np.frombuffer(p.piece(piece), np.uint8)[start:start + count * each].reshape(count, each); at_, sz = m["uv"]
        got = {"at": raw[:, :12].copy().view("<f4"), "uv": raw[:, at_:at_ + 2 * sz].copy().view("<f4" if sz == 4 else "<f2").astype("f4")}
        at = np.array(part["at"]).reshape(3, 4); pos = got["at"] @ at[:, :3].T + at[:, 3]; t = part["textures"][0]; uv = got["uv"] * np.array(t[1:3]) + np.array(t[3:5]) if t else got["uv"]
        A = np.c_[uv, np.ones(len(uv))]; X, *_ = np.linalg.lstsq(A, pos[:, [0, 2]], rcond=None); err = np.abs(A @ X - pos[:, [0, 2]]).max()
        print("ART", kind, part.get("only"), "box", [round(float(v), 3) for v in (*pos[:, 0][[pos[:, 0].argmin(), pos[:, 0].argmax()]], pos[:, 2].min(), pos[:, 2].max())], "u", np.round(X[0], 3).tolist(), "v", np.round(X[1], 3).tolist(), "0", np.round(X[2], 3).tolist(), "err", round(float(err), 3))
def location():
    from game_files import Game
    from game_parts import Parts
    from unity_file import Reader
    import time, zoom_probe as z
    from entrances import summons_in
    t0 = time.time(); game = Game(); reader = Reader(game); P = Parts(game, reader)
    names = [n for n in reader.names if "prefab" in n and ("base_global" in n or "initial" in n)]; print("LOC", len(names), names[:60])
    for n in names:
        if time.time() - t0 > 150: print("LOC late", n); break
        try: f = P.file(n)
        except Exception as e: print("LOC BAD", n, repr(e)[:80]); continue
        for g, places in f.together.items():
            for p in places:
                if f.kind(p) == "GameObject":
                    name = f.tree(p)["m_Name"]
                    if name.startswith("Card_") and "ocation" in name or "Play_Loc" in name: print("LOC PREFAB", n, g, name)
        P.forget(2)
    by = {n: c for c, n in P.cards.items() if c in ("ICC_833", "DRG_600", "CORE_EX1_323")}
    for _, found in reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items():
            if n in by:
                thing = P.numbered(x, "GameObject"); f = P.file(thing[0])
                for c in P.tree(thing)["m_Component"]:
                    r = c.get("component", c); t = P.follow(thing[0], r)
                    if P.kind(t) == "MonoBehaviour": print("HEROFX", by[n], json.dumps(P.tree(t), default=str)[:1500])
def krush():
    p = json.loads(Path("/tmp/zoom/CORE_EX1_543.json").read_text())
    for i, t in enumerate(p["things"]): print("KRUSH", i, t.get("mesh"), json.dumps(t["paint"])[:260])
if __name__ == "__main__":
    for path, kind in (("/tmp/cache/game-frames.json", "MINION"), ("/tmp/cache/game-frames.json", "HERO"), ("/tmp/cache/game-frames.json", "LOCATION")):
        try: art_of(path, kind)
        except Exception: print("NOART", kind); traceback.print_exc()
    try: location()
    except Exception: traceback.print_exc()
    zoom_probe.main("ICC_833 DRG_600 CORE_EX1_323 AV_200 TOY_829 WW_0700 AV_206".split(), views=((2.7, True),), frames=16, size=(180, 207), hero=True)
    zoom_probe.main("CORE_EX1_543 CORE_LOE_077 AV_145".split(), views=((8.0, False), (2.7, True)), frames=16, size=(180, 207)); krush()
    for path, kind in (("/tmp/cache/hero-frames.json", "SKIN"), ("/tmp/cache/token-frames.json", "TOKEN")):
        try: art_of(path, kind)
        except Exception: print("NOART", kind); traceback.print_exc()
