"""Scratch: heroes with their portraits, from closer, and where the art is on each frame."""
import json, traceback, numpy as np
from pathlib import Path
import token_like
from app_like import Painter
def art_of(path, kind):
    p = Painter(path, (64, 64), (-1, 1, -1, 1)); f = p.d["frames"][kind]["normal"]
    for part in f["parts"]:
        if "art" not in part.get("use", ()): continue
        m = p.d["meshes"][part["mesh"]]
        piece, start, count, each = m["points"]; raw = np.frombuffer(p.piece(piece), np.uint8)[start:start + count * each].reshape(count, each); at_, sz = m["uv"]
        got = {"at": raw[:, :12].copy().view("<f4"), "uv": raw[:, at_:at_ + 2 * sz].copy().view("<f4" if sz == 4 else "<f2").astype("f4")}
        at = np.array(part["at"]).reshape(3, 4); pos = got["at"] @ at[:, :3].T + at[:, 3]; t = part["textures"][0]; uv = got["uv"] * np.array(t[1:3]) + np.array(t[3:5]) if t else got["uv"]
        bp, bs, bz = m["corners"]; first, n = m["pieces"][min(part["piece"], len(m["pieces"]) - 1)]; idx = np.unique(np.frombuffer(p.piece(bp), "<u4" if bz == 4 else "<u2", first + n, bs)[first:first + n]); uv, pos = uv[idx], pos[idx]
        keep = np.ones(len(uv), bool)
        for _ in range(25):
            X, *_ = np.linalg.lstsq(np.c_[uv, np.ones(len(uv))][keep], pos[:, [0, 2]][keep], rcond=None); off = np.abs(np.c_[uv, np.ones(len(uv))] @ X - pos[:, [0, 2]]).max(1); keep = off <= max(np.quantile(off, .7), .01)
        err = np.quantile(off, .7); print("UV", kind, np.round([uv.min(0), uv.max(0)], 3).tolist(), len(uv), "t", t, sorted(m))
        print("ART", kind, part.get("only"), "box", [round(float(v), 3) for v in (*pos[:, 0][[pos[:, 0].argmin(), pos[:, 0].argmax()]], pos[:, 2].min(), pos[:, 2].max())], "u", np.round(X[0], 3).tolist(), "v", np.round(X[1], 3).tolist(), "0", np.round(X[2], 3).tolist(), "err", round(float(err), 3))
