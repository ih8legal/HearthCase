"""Scratch: where the opponent's hero and weapon are."""
import collections, json, re, traceback
import seats
from card_frames import NOWHERE, matrix, times
from game_files import Game
from game_frames import FIRST_BOARD, SETS_FILE, boards_of
from game_parts import Parts
from game_sounds import *
from unity_file import Reader
game = Game(); reader = Reader(game); parts = Parts(game, reader)
tables = reader.one("dbf.unity3d")
sets = {of: a["board"] for of, a in json.loads(SETS_FILE.read_text()).items() if "board" in a}
rows = next(rows for table in tables.scripts({"BOARD"}) for rows in table.values() if isinstance(rows, list))
boards = boards_of(parts, rows, sets)
print(len(boards), list(boards))
for name in (FIRST_BOARD, "NAX", "TTN", "CATA", "ICC", "LOE"):
    if name not in boards: continue
    print("=====", name, boards[name][0])
    for n, at, file, shape, renderer in seats.things_on(parts, boards[name]):
        mesh = parts.follow(file, shape["m_Mesh"])
        if not mesh: continue
        box = seats.box_of(parts.tree(mesh)["m_LocalAABB"], at)
        if re.search("Hero|Tray|Plate|Ground|Frame|Play|Weapon|Oppon", n): print(n, [round(x, 2) for x in box], "y", round(at[7], 2))
files = collections.Counter(parts.where.values())
names = [f for f in files if re.search(r"board|gameplay|zone|gamecore|standard|ui_", f, re.I)]
print(len(files), names[:80])
def walk(name, place, at=NOWHERE, path=""):
    file = parts.file(name); fields = file.tree(place); own = None
    for c in (c["component"]["m_PathID"] for c in fields["m_Component"]):
        if file.kind(c) in ("Transform", "RectTransform"): own = file.tree(c)
    if not own: return
    moved = [[*own[f"m_Local{f}"].values()] for f in ("Position", "Rotation", "Scale")]
    at = times(at, matrix(*moved)); path += "/" + fields["m_Name"]
    if re.search(r"(Hero|Weapon)", fields["m_Name"]) and re.search(r"Oppon|Friend|Oppos|Player|Zone", path): print(path[-150:], [round(at[k], 2) for k in (3, 7, 11)])
    for child in own["m_Children"]:
        below = file.owner(child["m_PathID"])
        if below: walk(name, below, at, path)
seen = set()
for name in {boards[FIRST_BOARD][0], *[f for f in names if "sound" not in f.lower() and "texture" not in f.lower()][:25]}:
    try: file = parts.file(name)
    except Exception as e: print("no", name, e); continue
    hits = []
    for number, place in list(file.inside.items()):
        try:
            if file.kind(place) != "GameObject": continue
            n = file.tree(place)["m_Name"]
        except Exception: continue
        if re.search(r"board|zone|gameplay|bones?$", n, re.I): hits.append((n, place))
    print("--", name, len(file.inside), [h[0] for h in hits][:30])
    for n, place in hits[:60]:
        if re.search(r"standard|zone|bone|gameplay|BoardS|STW", n, re.I):
            try: walk(name, place)
            except Exception as e: print("bad", n, e)
