import unittest

import seats
from test_game_frames import NONE, Things, link, placed, some_parts, thing


class Numbered:
    """Stands in for the lists of meshes and textures."""

    def mesh(self, found, first):
        return found[1]

    def texture(self, found):
        return found[1]


def board(names):
    """A board with these things on it, and their materials. The number of a thing tells the numbers of all that is on it."""
    things = {1: thing("STW", 2), 2: placed(1, *[10 * i + 1 for i in range(1, len(names) + 1)])}
    materials = {}
    for i, (name, about) in enumerate(names, 1):
        at = 10 * i
        things |= {at: thing(name, at + 1, at + 2, at + 3, active=about.get("active", 1))}
        things[at + 1] = placed(at, position=(about.get("x", 1), 0, -8))
        things[at + 2] = "MeshFilter", {"m_Mesh": link(at + 5)}
        things[at + 3] = "MeshRenderer", {"m_Enabled": 1, "m_Materials": [link(at + 4), NONE]}
        bounds = {"m_Center": {"x": 0.5, "y": 0, "z": 0}, "m_Extent": {"x": 1, "y": 3, "z": 0.25}}
        things[at + 5] = "Mesh", {"m_LocalAABB": bounds}
        things[at + 4] = "Material", {}
        textures = {about.get("slot", "_MainTex"): (("textures", at + 6), [1, 2], [0, 0.5])}
        materials["board", at + 4] = {"queue": about.get("queue", 2000), "textures": textures}
    return some_parts({"board": Things(things)}), materials


NEEDED = [("PlaySurface1", {}), ("HeroTray", {}), ("HeroBackPlate_player", {})]


class Seats(unittest.TestCase):
    def seat(self, *names):
        parts, materials = board(names)
        return seats.seat_on(parts, Numbered(), materials, ("board", 1))

    def test_all_that_is_solid(self):
        others = [
            ("Fountain", {}),
            ("Smoke", {"queue": 3000}),
            ("Off", {"active": 0}),
            ("Plain", {"slot": "_Bump"}),
            ("STW_Frame", {"slot": "_BotTex"}),
        ]
        found = self.seat(*NEEDED, *others)
        self.assertEqual([part["mesh"] for part in found], [15, 25, 35, 45, 85])
        self.assertEqual(found[0]["texture"], [16, 1, 2, 0, 0.5])
        self.assertEqual(found[0]["at"], [1, 0, 0, 8.77, 0, 0.12, 0, 0, 0, 0, 1, 0.31])

    def test_what_nobody_can_see_from_here(self):
        found = self.seat(*NEEDED, ("Lamp", {"x": -19}), ("Window", {"x": -15}))
        self.assertEqual([part["mesh"] for part in found], [15, 25, 35, 55])
        self.assertEqual(found[-1]["box"], [-7.73, -5.73, 0.06, 0.56])

    def test_a_board_without_a_place_for_the_hero(self):
        with self.assertRaisesRegex(ValueError, "no HeroTray and no HeroBackPlate_player"):
            self.seat(NEEDED[0])


if __name__ == "__main__":
    unittest.main()
