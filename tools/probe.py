"""Scratch: the boards from above, and how the frame is painted in the opponent's half."""
import base64, io, json, re, sys
import numpy as np
import seats
from PIL import Image
from card_frames import times
from game_files import Game
from game_frames import *
from game_parts import Parts
from unity_file import Reader
from UnityPy.helpers.MeshHelper import MeshHandler as MeshHelper
game = Game(); reader = Reader(game); parts = Parts(game, reader)
tables = reader.one("dbf.unity3d")
sets = {of: a["board"] for of, a in json.loads(SETS_FILE.read_text()).items() if "board" in a}
rows = next(rows for table in tables.scripts({"BOARD"}) for rows in table.values() if isinstance(rows, list))
boards = boards_of(parts, rows, sets); M = Materials(parts)
U = 60; L, R, B, T = -6.7, 6.7, 2.5, 9.9
W, H = round((R - L) * U), round((T - B) * U)
cache = {}
def image(t):
    if t not in cache: cache[t] = np.asarray(parts.file(t[0]).read(t[1]).image.convert("RGB")).astype(float)
    return cache[t]
def paint(pic, deep, at, h, piece, tex):
    v = np.array(h.m_Vertices)[:, :3]; uv = np.array(h.m_UV0)[:, :2]; img = image(tex[0]); ih, iw = img.shape[:2]
    at = np.array(at).reshape(3, 4); p = v @ at[:, :3].T + at[:, 3]
    x, y, d = (p[:, 0] - L) * U, (T - p[:, 2]) * U, p[:, 1]
    for a, b, c in h.get_triangles()[piece]:
        x0, x1 = int(max(0, np.floor(min(x[a], x[b], x[c])))), int(min(W, np.ceil(max(x[a], x[b], x[c])) + 1))
        y0, y1 = int(max(0, np.floor(min(y[a], y[b], y[c])))), int(min(H, np.ceil(max(y[a], y[b], y[c])) + 1))
        area = (x[b] - x[a]) * (y[c] - y[a]) - (x[c] - x[a]) * (y[b] - y[a])
        if x0 >= x1 or y0 >= y1 or abs(area) < 1e-9: continue
        X, Y = np.meshgrid(np.arange(x0, x1) + .5, np.arange(y0, y1) + .5)
        wb = ((X - x[a]) * (y[c] - y[a]) - (x[c] - x[a]) * (Y - y[a])) / area
        wc = ((x[b] - x[a]) * (Y - y[a]) - (X - x[a]) * (y[b] - y[a])) / area
        wa = 1 - wb - wc; z = wa * d[a] + wb * d[b] + wc * d[c]
        ok = (wa >= -1e-6) & (wb >= -1e-6) & (wc >= -1e-6) & (z > deep[y0:y1, x0:x1])
        if not ok.any(): continue
        s = wa[..., None] * uv[a] + wb[..., None] * uv[b] + wc[..., None] * uv[c]
        s = s * tex[1] + tex[2]
        col = img[((1 - s[..., 1] % 1) * ih).astype(int) % ih, ((s[..., 0] % 1) * iw).astype(int) % iw]
        pic[y0:y1, x0:x1][ok] = col[ok]; deep[y0:y1, x0:x1][ok] = z[ok]
def shot(name, pic):
    out = io.BytesIO(); Image.fromarray(pic.astype(np.uint8)).save(out, "JPEG", quality=72); s = base64.b64encode(out.getvalue()).decode()
    for i in range(0, len(s), 4000): print("SHOT", name, i // 4000, s[i:i + 4000])
for name in ("STW", "NAX", "TTN", "CATA"):
    if name not in boards: continue
    for upper in (False, True):
        pic, deep = np.zeros((H, W, 3)), np.full((H, W), -1e9)
        for n, at, file, shape, renderer in seats.things_on(parts, boards[name]):
            mesh = parts.follow(file, shape["m_Mesh"])
            if not mesh: continue
            at = times(seats.AROUND, at); box = seats.box_of(parts.tree(mesh)["m_LocalAABB"], at)
            if box[0] > R or box[1] < L or box[2] > T or box[3] < B: continue
            h = None
            for piece, r in enumerate(renderer["m_Materials"]):
                try:
                    key = parts.follow(file, r); m = key and M[key]
                    if not m: continue
                    tx = m["textures"]
                    if "Frame" in n and not upper: print(name, n, {k: (parts.tree(t[0])["m_Name"], t[1], t[2]) for k, t in tx.items()}, m["queue"], m["floats"] if "floats" in m else "")
                    order = (("_TopTex",) if upper else ()) + seats.SLOTS
                    slot = next((s for s in order if s in tx), None)
                    if not slot or m["queue"] > seats.SEE_THROUGH: continue
                    if h is None: h = MeshHelper(parts.file(mesh[0]).read(mesh[1])); h.process()
                    paint(pic, deep, at, h, piece, tx[slot])
                except Exception as e: print("bad", name, n, type(e), e)
        shot(f"{name}-{'top' if upper else 'now'}", pic)
