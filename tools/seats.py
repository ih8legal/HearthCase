"""Finds the places for heroes on the game's boards: the ground, the player's tray with the hole for the hero, and the
frame around it all.

A seat is a list of things to paint:

- mesh, piece: like in game_frames.py.
- at: 12 numbers like in card_frames.py, around the middle of the player's hero. A weapon lies to the left of that.
- texture: [texture, width, height, right, up], also like there.

All boards have their player's hero in the same place, because the game puts the same heroes on each of them.
"""

from card_frames import NOWHERE, matrix, rounded, times
from game_parts import UV

HERO = (-7.77, 0, -8.31)  # Where the middle of the player's hero is in the game's world. X goes right, and Z up.
AROUND = [1, 0, 0, -HERO[0], 0, 1, 0, 0, 0, 0, 1, -HERO[2]]
# These are flat and don't move. What stands in the corners looks odd without the game's light, and nobody would see it.
NAMES = ("PlaySurface", "HeroTray", "HeroBackPlate_player", "Ground_B")
FRAME = "_Frame"
SLOTS = ("_MainTex", "_BotTex")  # The frame has one for our half and one for the opponent's.
NEEDS = ("PlaySurface", "HeroTray", "HeroBackPlate_player")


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


def seat_on(parts, lists, board):
    """What to paint for the seat on a board."""
    found, seen = [], set()
    for name, at, file, shape, renderer in things_on(parts, board):
        kind = next((n for n in NAMES if name.startswith(n)), None) or (FRAME if name.endswith(FRAME) else None)
        mesh = kind and parts.follow(file, shape["m_Mesh"])
        if not mesh:
            continue
        for piece, reference in enumerate(renderer["m_Materials"]):
            material = parts.follow(file, reference)
            slots = dict(parts.tree(material)["m_SavedProperties"]["m_TexEnvs"]) if material else {}
            slot = next((slots[s] for s in SLOTS if slots.get(s, {}).get("m_Texture", {}).get("m_PathID")), None)
            texture = slot and parts.follow(material[0], slot["m_Texture"])
            if not texture:
                continue
            part = rounded((*slot["m_Scale"].values(), *slot["m_Offset"].values()))
            found.append(
                {
                    "mesh": lists.mesh(mesh, UV),
                    "piece": piece,
                    "at": rounded(times(AROUND, at)),
                    "texture": [lists.texture(texture), *part],
                }
            )
            seen.add(kind)
    missing = [kind for kind in NEEDS if kind not in seen]
    if missing:
        raise ValueError(f"no {' and no '.join(missing)}")
    return found
