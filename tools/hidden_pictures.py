"""Some entrances take pictures of a few of their own things all the time, and show these instead of the things.

The game has a script for that. Nobody sees the things themselves. A camera above them looks straight down, and what it
sees is a texture for something else: a square where the script is, or a part of the board. That way

- smoke gets its colors from a strip, by how much of it there is,
- a hole in the board can have any shape. A second picture, of other things, says how much of the first one can be seen.

This reads what such a script does. entrances.py writes it down for the app, which takes the same pictures.
"""

import math

from card_frames import rounded

SCRIPT = "RenderToTexture"
FILM = "hidden picture"  # what stands for the program of its paint if it has no material of its own
OWN, CLEAR, LIGHT, GLOWING, SHARP, SHARP_AND_GLOWING = range(6)  # how it is shown, with the game's numbers
SHARPENED = SHARP, SHARP_AND_GLOWING
SHARPNESS = "", "Intensity", "AlphaIntensity"
SQUARE = -2  # Unity's own one that lies on the board, ten units wide
STRAIGHT = 0.01
BRIGHTER = 2


class Film:
    """What takes a picture. `thing` is the number of the thing that has the script, `of` and `mask` are the ones it takes
    pictures of, and `on` is what shows it."""

    def __init__(self, show, thing, tree):
        def thing_in(field):
            place = tree[field]["m_PathID"]
            return show.by_place(place) if place and not tree[field]["m_FileID"] else None

        self.thing, self.tree = thing, tree
        self.of, self.mask = thing_in("m_ObjectToRender"), thing_in("m_AlphaObjectToRender")
        self.on = thing_in("m_RenderToObject")
        self.has_square = self.on is None
        if self.has_square:
            self.on = show.add(thing, [[0, 0, 0], [0, 0, 0, 1], [self.wide / 10, 1, self.high / 10]], SQUARE)
        self.paint, self.has_color = None, False
        if tree["m_RenderMaterial"] == OWN:
            # Without a material here, what shows the picture keeps the one that it has.
            has_paint = tree["m_Material"]["m_PathID"]
            its = [] if self.has_square else show.nodes[self.on].materials
            self.paint = show.parts.follow(show.file, tree["m_Material"]) if has_paint else next(iter(its), None)
            self.has_color = not has_paint and self.paint is not None
        show.nodes[self.on].drawn = True  # The script switches it on.
        show.nodes[self.on].materials = [self.paint or (FILM, thing)]

    @property
    def wide(self):
        return self.tree["m_Width"]

    @property
    def high(self):
        return self.tree["m_Height"]

    def pictures(self, at):
        """What the app needs to know about each picture. `at` is the matrix of the script's thing. The second one only
        says how much of the first one there is, so that one doesn't have an alpha."""
        if any(abs(at[i]) > STRAIGHT for i in (1, 2, 4, 6, 8, 9)):
            raise ValueError("a hidden picture that is turned")
        pixels, largest = self.tree["m_Resolution"], max(self.wide, self.high)
        middle = at[3::4]
        out = {
            "size": [math.ceil(pixels * side / largest) for side in (self.wide, self.high)],
            "middle": rounded(middle, 4),
            # These are less than 0 if it is turned half around.
            "wide": rounded([self.wide * at[0], self.high * at[10]], 4),
            "heights": rounded([middle[1] - self.tree["m_NearClip"], middle[1] - self.tree["m_FarClip"]], 4),
        }
        clear = rounded([self.tree["m_ClearColor"][c] for c in "rgba"], 3)
        if self.mask is None:
            return [out | {"clear": clear}]
        return [out | {"clear": clear[:3]}, out | {"clear": [0, 0, 0]}]

    def material(self, own, number):
        """What paints the thing that shows the picture with this number. `own` is its material, if it has one."""
        placed = ([-1, -1], [1, 1]) if self.has_square else ([1, 1], [0, 0])
        made = {
            "textures": {"_MainTex": ((FILM, number), *placed)},
            "colors": {"_Color": [self.tree["m_TintColor"][c] for c in "rgba"]},
            "queue": self.tree["m_RenderQueueOffset"] + self.tree["m_RenderQueue"],
        }
        if own:
            if self.has_color:
                del made["colors"]
            if "_TintColor" in own["colors"]:
                # On videos of the game, the frost that covers the board is as bright as this.
                strong = {name: own["floats"].get(name, 1) * BRIGHTER for name in ("_Intensity", "_Alpha")}
                own = own | {"floats": own["floats"] | strong}
            return own | {name: own[name] | step if name != "queue" else step for name, step in made.items()}
        kind, numbers = self.tree["m_RenderMaterial"], {}
        if kind in SHARPENED:
            numbers = {name: self.tree[f"m_AlphaClip{name}"] for name in SHARPNESS}
        target = 1 if kind == LIGHT else 10
        return made | {
            "shader": FILM,
            "keywords": set(),
            "floats": numbers,
            "defaults": {},
            "empty": {},
            "names": {},
            "blend": [{"val": n} for n in (5, target, 5, target)],
            "cull": {"val": 0},
            "writes": {"val": 0},
        }
