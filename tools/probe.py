"""Scratch: the seats of all boards, painted from the list alone."""
import json, pathlib, sys, traceback
import numpy as np
from PIL import Image, ImageDraw
import game_frames as G
from dia import shot
from game_files import Game
from game_parts import Parts, Lists
from unity_file import Reader
def main():
    sys.stdout.reconfigure(line_buffering=True)
    game = Game(); reader = Reader(game); parts = Parts(game, reader); lists = Lists(parts, reader.unity)
    sets = {of: about["board"] for of, about in json.loads(G.SETS_FILE.read_text()).items() if "board" in about}
    tables = reader.one("dbf.unity3d"); rows = next(rows for table in tables.scripts({"BOARD"}) for rows in table.values() if isinstance(rows, list))
    boards = G.boards_of(parts, rows, sets); print(len(sets), "sets", len(boards), "boards"); seats = G.seats_of(parts, lists, boards)
    import seats as S
    for n in ("MOTLK", "SCH", "MSG", "KAR", "STW"):
        for name, at, f, shape, r in S.things_on(parts, boards[n]):
            if "rame" in name.lower() or "border" in name.lower() or "edge" in name.lower(): print("FRAME?", n, name, [round(x, 2) for x in at[3::4]], len(r["m_Materials"]))
        print("NAMES", n, sorted({x[0] for x in S.things_on(parts, boards[n])})[:70])
    for n, s in seats.items(): print("SEAT", n, len(s), 0)
    d = {"servers": game.servers, "frames": {}, "textures": lists.textures, "meshes": lists.meshes, "fonts": lists.fonts, "pieces": lists.pieces, "files": lists.files, "seats": seats}
    print("SIZE", len(json.dumps(seats)), len(json.dumps(lists.textures)), len(json.dumps(lists.meshes)), len(lists.meshes), len(lists.textures))
    pathlib.Path("/tmp/cache/seats.json").write_text(json.dumps(d))
    import app_like
    from app_like import Painter
    unit = 91.; w, h = 411 / unit, 472 / unit; up = 178 / unit; box = (-w / 2, w / 2, up - h, up); size = (300, 345)
    for n, s in seats.items(): d["frames"][n] = {"normal": {"parts": [{"mesh": q["mesh"], "piece": q["piece"], "at": q["at"], "paint": "plain", "textures": [q["texture"]], "colors": []} for q in s], "texts": {}}}
    pathlib.Path("/tmp/cache/seats.json").write_text(json.dumps(d))
    p = Painter("/tmp/cache/seats.json", size, box); ims = []
    for n in seats:
        try: c = {"kind": n, "has": set(), "classes": ["NEUTRAL"], "art": None, "texts": {}, "rarity": "COMMON"}; p.frame(c); im = Image.fromarray(np.asarray(p.shot()).astype(np.uint8)).convert("RGB"); ImageDraw.Draw(im).text((4, 4), n, (255, 255, 255)); ims.append(im)
        except Exception: traceback.print_exc(file=sys.stdout); break
    sheet = Image.new("RGB", (8 * 302, (len(ims) + 7) // 8 * 347))
    for i, im in enumerate(ims): sheet.paste(im, (i % 8 * 302, i // 8 * 347))
    shot("seats", sheet, 80)
if __name__ == "__main__":
    try: main()
    except Exception: traceback.print_exc(file=sys.stdout)
