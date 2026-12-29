import unittest

import seats
from test_game_frames import NONE, Things, link, placed, some_parts, thing


class Numbered:
    """Stands in for the lists of meshes and textures."""

    def mesh(self, found, first):
        return found[1]

    def texture(self, found):
        return found[1]


def material(slot, texture):
    about = {"m_Texture": link(texture, 1), "m_Scale": {"x": 1, "y": 2}, "m_Offset": {"x": 0, "y": 0.5}}
    return "Material", {"m_SavedProperties": {"m_TexEnvs": [("_Bump", {"m_Texture": NONE}), (slot, about)]}}


def board(names):
    """A board with these things on it. The number of a thing tells the numbers of all that is on it."""
    things = {1: thing("STW", 2), 2: placed(1, *[10 * i + 1 for i in range(1, len(names) + 1)])}
    for i, (name, slot, active) in enumerate(names, 1):
        at = 10 * i
        things |= {at: thing(name, at + 1, at + 2, at + 3, active=active), at + 1: placed(at, position=(i, 0, -8))}
        things[at + 2] = "MeshFilter", {"m_Mesh": link(at + 5, 1)}
        things[at + 3] = "MeshRenderer", {"m_Enabled": 1, "m_Materials": [link(at + 4), NONE]}
        things[at + 4] = material(slot, at + 6)
    return some_parts({"board": Things(things, ["textures"])}, inner={"textures": "textures"})


GROUND, TRAY = ("PlaySurface1", "_MainTex", 1), ("HeroTray", "_MainTex", 1)
PLATE, FRAME = ("HeroBackPlate_player", "_MainTex", 1), ("STW_Frame", "_BotTex", 1)


class Seats(unittest.TestCase):
    def seat(self, *names):
        parts = board(names)
        parts._reader = type("Reader", (), {"names": {"textures": 1}})
        return seats.seat_on(parts, Numbered(), ("board", 1))

    def test_all_that_lies_flat_around_the_hero(self):
        others = ("HeroBackPlate_opponent", "_MainTex", 1), ("Fountain", "_MainTex", 1), ("Ground_BL", "_MainTex", 0)
        found = self.seat(GROUND, TRAY, *others, PLATE, FRAME)
        self.assertEqual([part["mesh"] for part in found], [15, 25, 65, 75])
        self.assertEqual(found[0]["texture"], [16, 1, 2, 0, 0.5])
        self.assertEqual(found[0]["at"], [1, 0, 0, 8.77, 0, 1, 0, 0, 0, 0, 1, 0.31])

    def test_a_board_without_a_place_for_the_hero(self):
        with self.assertRaisesRegex(ValueError, "no HeroTray and no HeroBackPlate_player"):
            self.seat(GROUND, FRAME)


if __name__ == "__main__":
    unittest.main()
