"""Scratch: heroes with their portraits, from closer, and where the art is on each frame."""
import json, traceback, numpy as np
from pathlib import Path
import zoom_probe, token_like
from app_like import Painter
def art_of(path, kind):
    p = Painter(path, (64, 64), (-1, 1, -1, 1)); f = p.d["frames"][kind]["normal"]
    for part in f["parts"]:
        if "art" not in part.get("use", ()): continue
        file, *rest = p.d["pieces"][p.d["meshes"][part["mesh"]]["points"][0]] if part["mesh"] >= 0 else (None,); m = p.d["meshes"][part["mesh"]]
        piece, start, size, count = m["points"]; raw = np.frombuffer(p.piece(piece), np.uint8)[start:start + size]; got = {}
        for name, many in (("at", 3), ("uv", 2)):
            b, s, each = m[name][:3]; idx = b + np.arange(count)[:, None] * each + np.arange(s * many)[None]; v = raw[idx].copy(); got[name] = v.view("<f4") if s == 4 else v.view("<f2").astype("f4")
        at = np.array(part["at"]).reshape(3, 4); pos = got["at"] @ at[:, :3].T + at[:, 3]; t = part["textures"][0]; uv = got["uv"] * np.array(t[1:3]) + np.array(t[3:5]) if t else got["uv"]
        A = np.c_[uv, np.ones(len(uv))]; X, *_ = np.linalg.lstsq(A, pos[:, [0, 2]], rcond=None); err = np.abs(A @ X - pos[:, [0, 2]]).max()
        print("ART", kind, part.get("only"), "box", [round(float(v), 3) for v in (*pos[:, 0][[pos[:, 0].argmin(), pos[:, 0].argmax()]], pos[:, 2].min(), pos[:, 2].max())], "u", np.round(X[0], 3).tolist(), "v", np.round(X[1], 3).tolist(), "0", np.round(X[2], 3).tolist(), "err", round(float(err), 3))
if __name__ == "__main__":
    zoom_probe.main("ICC_833 DRG_600 CORE_EX1_323 AV_200 TOY_829 WW_0700 AV_206".split(), views=((8.0, False), (2.7, True)), hero=True)
    zoom_probe.main("CORE_LOE_077 CORE_EX1_543 CS3_036 AV_145 EDR_819".split(), views=((2.7, True),))
    for path, kind in (("/tmp/cache/hero-frames.json", "SKIN"), ("/tmp/cache/token-frames.json", "TOKEN"), ("/tmp/cache/game-frames.json", "MINION"), ("/tmp/cache/game-frames.json", "HERO"), ("/tmp/cache/game-frames.json", "LOCATION")):
        try: art_of(path, kind)
        except Exception: print("NOART", kind); traceback.print_exc()
