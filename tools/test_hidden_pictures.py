import types
import unittest
from unittest import mock

import hidden_pictures as h
from card_frames import NOWHERE


def script(of=1, mask=0, on=0, material=0, **more):
    """What the game says about a script. The numbers are places in its file, or 0 for nothing."""
    names = {"m_ObjectToRender": of, "m_AlphaObjectToRender": mask, "m_RenderToObject": on, "m_Material": material}
    out = {name: {"m_FileID": 0, "m_PathID": place} for name, place in names.items()}
    out |= {"m_Width": 6.0, "m_Height": 3.0, "m_Resolution": 301, "m_NearClip": -0.5, "m_FarClip": 1.5}
    out |= {f"m_{name}Color": dict(zip("rgba", (0.5, 0.25, 0.125, 0.75))) for name in ("Clear", "Tint")}
    out |= {"m_RenderMaterial": h.CLEAR, "m_RenderQueue": 5, "m_RenderQueueOffset": 3000}
    out |= {"m_AlphaClip": 1.5, "m_AlphaClipIntensity": 2, "m_AlphaClipAlphaIntensity": 0.5}
    return out | more


def film(thing=0, **more):
    """A script on the first of some things. A thing's place in the file is 10 more than its number."""
    nodes = [types.SimpleNamespace(drawn=False, materials=["own"]) for _ in range(4)]

    def add(above, at, mesh):
        nodes.append(types.SimpleNamespace(above=above, at=at, mesh=mesh))
        return len(nodes) - 1

    parts = mock.Mock(follow=lambda file, reference: (file, reference["m_PathID"]))
    show = types.SimpleNamespace(nodes=nodes, add=add, parts=parts, file="one", by_place=lambda place: place - 10)
    return h.Film(show, thing, script(**more)), nodes


class Films(unittest.TestCase):
    def test_a_square_shows_it(self):
        found, nodes = film(of=11)
        self.assertEqual((found.of, found.mask, found.on), (1, None, 4))
        self.assertEqual(
            (nodes[4].above, nodes[4].at, nodes[4].mesh), (0, [[0, 0, 0], [0, 0, 0, 1], [0.6, 1, 0.3]], -2)
        )
        self.assertTrue(nodes[4].drawn)
        self.assertEqual(nodes[4].materials, [(h.FILM, 0)])

    def test_something_else_shows_it(self):
        found, nodes = film(of=11, mask=12, on=13, material=7, m_RenderMaterial=h.OWN)
        self.assertEqual((found.of, found.mask, found.on, len(nodes)), (1, 2, 3, 4))
        self.assertTrue(nodes[3].drawn)
        self.assertEqual(nodes[3].materials, [("one", 7)])
        # Without a material it uses what is there.
        found, nodes = film(on=13, m_RenderMaterial=h.OWN)
        self.assertEqual((found.paint, nodes[3].materials), ("own", ["own"]))
        self.assertIsNone(film(m_RenderMaterial=h.OWN)[0].paint)
        # It can also have a material without using it.
        self.assertIsNone(film(on=13, material=7, m_RenderMaterial=h.LIGHT)[0].paint)

    def test_where_the_camera_is_and_how_much_it_sees(self):
        there = [2, 0, 0, 1, 0, 2, 0, 0.25, 0, 0, 2, -3]
        [picture] = film()[0].pictures(there)
        self.assertEqual((picture["size"], picture["wide"], picture["middle"]), ([301, 151], [12, 6], [1, 0.25, -3]))
        self.assertEqual((picture["heights"], picture["clear"]), ([0.75, -1.25], [0.5, 0.25, 0.125, 0.75]))
        [half_around] = film()[0].pictures([-1, 0, 0, 0, 0, 1, 0, 0, 0, 0, -1, 0])
        self.assertEqual(half_around["wide"], [-6, -3])
        with self.assertRaises(ValueError):
            film()[0].pictures([0, 0, 1, 0, 0, 1, 0, 0, -1, 0, 0, 0])

    def test_a_mask_is_a_picture_too(self):
        colors, mask = film(mask=12)[0].pictures(NOWHERE)
        self.assertEqual((colors["clear"], mask["clear"]), ([0.5, 0.25, 0.125], [0, 0, 0]))
        self.assertEqual(colors["wide"], mask["wide"])


class Materials(unittest.TestCase):
    def test_its_own_material_gets_the_picture(self):
        own = {"shader": "smoke", "textures": {"_MainTex": "white", "_RampTex": "strip"}, "colors": {"_Color": 1}}
        made = film(material=7)[0].material(own, 2)
        self.assertEqual((made["shader"], made["queue"]), ("smoke", 3005))
        self.assertEqual(made["colors"], {"_Color": [0.5, 0.25, 0.125, 0.75]})
        # Unity's square has its texture the other way around.
        self.assertEqual(made["textures"], {"_MainTex": ((h.FILM, 2), [-1, -1], [1, 1]), "_RampTex": "strip"})
        self.assertEqual(film(on=13)[0].material(own, 0)["textures"]["_MainTex"], ((h.FILM, 0), [1, 1], [0, 0]))
        self.assertEqual(own["textures"]["_MainTex"], "white")
        # The material of the thing itself keeps its color too.
        self.assertEqual(film(on=13, m_RenderMaterial=h.OWN)[0].material(own, 0)["colors"], {"_Color": 1})
        frost = {"textures": {}, "colors": {"_TintColor": 1}, "floats": {"_Alpha": 0.5}}
        self.assertEqual(film()[0].material(frost, 0)["floats"], {"_Intensity": 2, "_Alpha": 1})

    def test_the_games_usual_ones(self):
        for kind, target, sharp in ((h.CLEAR, 10, False), (h.LIGHT, 1, False), (h.SHARP, 10, True)):
            made = film(m_RenderMaterial=kind)[0].material(None, 0)
            self.assertEqual([state["val"] for state in made["blend"]], [5, target] * 2)
            self.assertEqual((made["shader"], made["queue"]), (h.FILM, 3005))
            self.assertEqual(made["colors"], {"_Color": [0.5, 0.25, 0.125, 0.75]})
            self.assertEqual(made["floats"], {"": 1.5, "Intensity": 2, "AlphaIntensity": 0.5} if sharp else {})


if __name__ == "__main__":
    unittest.main()
