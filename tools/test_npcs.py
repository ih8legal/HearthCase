import json
import re
import unittest

import build_index as b
import npcs
from test_build_index import game, one

PLACES = json.loads(npcs.PLACES_FILE.read_text())


def card(id, name=None, type="HERO", set="NAXX", **more):
    return {"id": id, "name": name or id, "type": type, "set": set} | more


class Pick(unittest.TestCase):
    def places(self, *cards):
        return {found["id"]: found["place"] for found in npcs.pick(cards, PLACES)}

    def test_each_npc_has_the_place_where_players_met_it(self):
        found = self.places(
            card("NAX1_01"),
            card("KAR_A01_01", set="KARA"),
            card("KAR_010a", type="MINION", set="KARA"),
            card("Story_11_Caye_012hp", set="THE_SUNKEN_CITY"),
            card("Story_01_Jaina", set="DARKMOON_FAIRE"),
            card("PVPDR_Hero_Vanndar", set="TB"),
            card("TBA01_4", set="TB"),
            card("TU4a_001", set="MISSIONS"),
        )
        expected = ["NAXX", "KARA", "TOKENS", "FAELIN", "BOOK_OF_HEROES", "DUELS", "TB", "TUTORIAL"]
        self.assertEqual([*found.values()], expected)

    def test_other_games_and_what_players_know_already_are_left_out(self):
        ragnaros = card("EX1_298", "Ragnaros the Firelord", "MINION", "EXPERT1", collectible=True)
        boss = card("BRM_027h", "Ragnaros the Firelord", set="BRM")
        others = [
            card("BRMA_1", "Ragnaros the Firelord", "MINION", "BRM"),
            card("BG_1", set="BATTLEGROUNDS"),
            card("NAX_1", type="ENCHANTMENT"),
            card("NAX_2", "Totem {0}", "MINION"),
            card("NAX_3", "(DNT) Boss", "MINION"),
        ]
        self.assertEqual([*self.places(ragnaros, boss, *others)], ["BRM_027h"])

    def test_the_places_can_be_used(self):
        self.assertEqual(len({place["id"] for place in PLACES}), len(PLACES))
        self.assertEqual(sum(place.get("rest", False) for place in PLACES), 1)
        for place in PLACES:
            re.compile(place.get("ids", ""))


class Index(unittest.TestCase):
    def index(self, cards, links, *fights, regular=None):
        found = game(links, *fights)
        numbers = {sound[0]: number for number, sound in found["sounds"].items()}
        found |= {"fights": [numbers[name] for name in fights], "pictures": [one["id"] for one in cards]}
        return b.build_npcs(
            [one | {"place": "AN_OLD_ONE"} for one in cards], {}, PLACES, "2026-12-31", found, regular=regular
        )

    def test_a_boss_has_what_he_says_in_his_fight(self):
        fights = [
            "VO_NAX1_01_HP_03",
            "VO_NAX1_01_START_01",
            "VO_NAX1_01_CARD_02",
            "VO_NAX1_01_EMOTE_04",
            "VO_NAX2_01_HP_1",
        ]
        index = self.index([card("NAX1_01", "Anub'Rekhan")], {"NAX1_01": [one("attack", "Bite")]}, *fights)
        rows = [row.split("\t") for row in index["cards"][0]["sounds"].splitlines()]
        expected = ["Start of the fight", "Reacts", "Hero power", "Answers an emote", "Attack"]
        self.assertEqual([label for _, label, _ in rows], expected)
        self.assertEqual([index["groups"][int(group)] for group, *_ in rows], ["During the fight"] * 4 + ["Sounds"])
        self.assertEqual(index["cards"][0]["place"], "NAXX")
        self.assertEqual(
            index["places"],
            [{"id": "NAXX", "name": "Curse of Naxxramas", "short": "Naxxramas", "year": 2014, "face": "NAX1_01"}],
        )
        self.assertEqual(index["sets"], [])

    def test_what_he_says_at_the_start_comes_first(self):
        index = self.index(
            [card("NAX9_01", "Baron Rivendare")], {"NAX9_01": [one("emote 8", "Welcome")]}, "VO_NAX9_01_HP_1"
        )
        labels = [row.split("\t")[1] for row in index["cards"][0]["sounds"].splitlines()]
        self.assertEqual(labels, ["Start of the game", "Hero power"])

    def test_a_weapon_says_whose_it_is(self):
        cards = [
            card("NAX9_01", "Baron Rivendare"),
            card("NAX9_05", "Runeblade", "WEAPON"),
            card("NAX8_05", "Axe", "WEAPON"),
        ]
        owners = {found["id"]: found.get("owner") for found in self.index(cards, {})["cards"]}
        self.assertEqual(owners, {"NAX9_01": None, "NAX9_05": "NAX9_01", "NAX8_05": None})

    def test_heroes_who_are_among_the_regular_ones(self):
        cards = [card(f"NAX{n}_01", name) for n, name in enumerate(["Anduin", "Kel'Thuzad", "Medivh", "Patchwerk"], 1)]
        cards.append(card("NAX9_01", "Baron Rivendare"))
        cards.append(card("NAX9_05", "Runeblade", "WEAPON"))
        links = {"NAX1_01": [one("emote 1", "Hi"), one("announcer", "Anduin!")], "NAX2_01": [one("emote 1", "Boo")]}
        names = ["Anduin", "Kel'Thuzad", "Medivh", "Baron Rivendare"]
        regular = {"cards": [card(name, name) | {"sounds": "2\tGreetings\tHi"} for name in names]}
        found = self.index(cards, links, regular=regular)
        # He greets in his own way, nobody else has that name, and the last one has a weapon.
        expected = ["NAX2_01", "NAX4_01", "NAX9_01", "NAX9_05"]
        self.assertEqual(sorted(found["id"] for found in found["cards"]), expected)

    def test_a_boss_who_talks_is_the_face_of_his_place(self):
        index = self.index([card("NAX1_01"), card("NAX1_99")], {}, "VO_NAX1_01_HP_03")
        self.assertEqual(index["places"][0]["face"], "NAX1_01")

    def test_the_version_with_the_most_to_hear_stays(self):
        bosses = [
            card("NAX1_01H", "Anub'Rekhan"),
            card("NAX1_01", "Anub'Rekhan"),
            card("NAX1_03", "Anub'Rekhan", "MINION"),
        ]
        index = self.index(bosses, {}, "VO_NAX1_01_HP_03")
        self.assertEqual({found["id"] for found in index["cards"]}, {"NAX1_01", "NAX1_03"})

    def test_a_thin_list_is_refused(self):
        found = b.check_npcs(self.index([card("NAX1_01")], {}))
        self.assertEqual(len(found), 5)

    def test_a_boss_counts_even_if_his_card_has_sounds_too(self):
        index = self.index([card("NAX1_01")], {"NAX1_01": [one("attack", "Bite")]}, "VO_NAX1_01_HP_03")
        self.assertIn("only 1 bosses who say something in their fight", b.check_npcs(index))


if __name__ == "__main__":
    unittest.main()
