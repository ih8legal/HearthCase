"""Finds what is on the game's boards: the ground, the trays with the holes for the heroes, the frame around it all, what
stands in the corners, and the table below.

A seat is a list of things to paint:

- mesh, piece: like in game_frames.py.
- at: 12 numbers like in card_frames.py, around the middle of the player's hero. A weapon lies to the left of that.
- texture: [texture, width, height, right, up], also like there.
- box: from where to where it reaches, to the right and up. The app only paints what is in its picture.

All boards have their player's hero in the same place, because the game puts the same heroes on each of them.
"""

import itertools

from card_frames import NOWHERE, matrix, rounded, times
from game_parts import UV

HERO = (-7.77, 0, -8.31)  # Where the middle of the player's hero is in the game's world. X goes right, and Z up.
FLAT = 0.12  # The app looks straight down, and only paints what isn't far above or below the board.
AROUND = [1, 0, 0, -HERO[0], 0, FLAT, 0, 0, 0, 0, 1, -HERO[2]]
SLOTS = ("_MainTex", "_BaseMap", "_BotTex")  # The frame has one for our half and one for the opponent's.
NEEDS = ("PlaySurface", "HeroTray", "HeroBackPlate_player")
SEEN = (-8.6, 8.6, -6.2, 9.8)  # What the app can show at most, to the left and right, below and above
SEE_THROUGH = (
    2500  # The game paints everything with a higher number after the solid things. That is only smoke and light.
)


def things_on(parts, thing, at=NOWHERE):
    """(name, place, file, the fields of its mesh, the fields of its renderer) for all that can be seen below a thing."""
    name, place = thing
    file = parts.file(name)
    fields = file.tree(place)
    if not fields["m_IsActive"]:
        return
    own = {}
    for c in (c["component"]["m_PathID"] for c in fields["m_Component"]):
        kind = file.kind(c)
        if kind in ("Transform", "MeshFilter", "MeshRenderer"):
            own[kind] = file.tree(c)
    if "Transform" not in own:
        return
    moved = [[*own["Transform"][f"m_Local{field}"].values()] for field in ("Position", "Rotation", "Scale")]
    at = times(at, matrix(*moved))
    if "MeshFilter" in own and own.get("MeshRenderer", {}).get("m_Enabled"):
        yield fields["m_Name"], at, name, own["MeshFilter"], own["MeshRenderer"]
    for child in own["Transform"]["m_Children"]:
        below = file.owner(child["m_PathID"])
        if below:
            yield from things_on(parts, (name, below), at)


def box_of(bounds, at):
    """From where to where something reaches: [left, right, low, high]."""
    middle, half = ([bounds[f"m_{what}"][axis] for axis in "xyz"] for what in ("Center", "Extent"))
    corners = [
        [m + sign * h for m, h, sign in zip(middle, half, signs)] for signs in itertools.product((-1, 1), repeat=3)
    ]
    across, up = (
        [sum(a * b for a, b in zip(at[row : row + 3], corner)) + at[row + 3] for corner in corners] for row in (0, 8)
    )
    return [min(across), max(across), min(up), max(up)]


def seat_on(parts, lists, materials, board):
    """What to paint for the seat on a board."""
    found, seen = [], set()
    for name, at, file, shape, renderer in things_on(parts, board):
        mesh = parts.follow(file, shape["m_Mesh"])
        if not mesh:
            continue
        at = times(AROUND, at)
        left, right, low, high = box = box_of(parts.tree(mesh)["m_LocalAABB"], at)
        if left > SEEN[1] or right < SEEN[0] or low > SEEN[3] or high < SEEN[2]:
            continue
        for piece, reference in enumerate(renderer["m_Materials"]):
            key = parts.follow(file, reference)
            try:
                material = key and materials[key]
            except (KeyError, ValueError):
                continue  # Nobody knows what paints it.
            slot = material and next((s for s in SLOTS if s in material["textures"]), None)
            if not slot or material["queue"] > SEE_THROUGH:
                continue
            texture, scale, offset = material["textures"][slot]
            try:
                part = {
                    "mesh": lists.mesh(mesh, UV),
                    "piece": piece,
                    "at": rounded(at),
                    "texture": [lists.texture(texture), *rounded((*scale, *offset))],
                    "box": rounded(box, 2),
                }
            except (KeyError, ValueError):
                continue  # It is stored in a way that the app can't read.
            found.append(part)
            seen |= {kind for kind in NEEDS if name.startswith(kind)}
    missing = [kind for kind in NEEDS if kind not in seen]
    if missing:
        raise ValueError(f"no {' and no '.join(missing)}")
    return found
