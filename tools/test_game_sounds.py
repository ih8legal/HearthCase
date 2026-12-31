import unittest

import game_sounds as g

TEXTS = """TAG\tTEXT\tCOMMENT\tAUDIOFILE
# HERO_01 is Garrosh Hellscream (Warrior)
GAMEPLAY_EMOTE_HERO_01_CONCEDE\tI choose death!\t\tVO_HERO_01_Concede_07.wav
GAMEPLAY_EMOTE_VO_HERO_02_WOW\tIncredible.
VO_HERO_03_Later\t \t\tVO_HERO_03_Later.wav
VO_HERO_04_Test\t(DNT) Not for players\t\tVO_HERO_04_Test.wav
VO_ HERO_02r_Male_Troll_Wow_01\tMon!\t\tVO_ HERO_02r_Male_Troll_Wow_01.wav
"""


class Words(unittest.TestCase):
    def said(self, sound):
        return g.read_words([TEXTS]).get(g.key_of(sound))

    def test_a_sound_is_found_by_the_name_of_its_text(self):
        self.assertEqual(self.said("VO_HERO_02_WOW"), "Incredible.")
        self.assertEqual(self.said("VO_HERO_02r_Male_Troll_Wow_01"), "Mon!")

    def test_the_name_of_the_file_counts_too(self):
        self.assertEqual(self.said("VO_HERO_01_Concede_07"), "I choose death!")
        row = "VO_Tag\tHello!\t\tVO_Other_File.wav"
        self.assertEqual(g.read_words([row]), {"votag": "Hello!", "vootherfile": "Hello!"})

    def test_lines_without_words_are_left_out(self):
        for sound in ("VO_HERO_03_Later", "VO_HERO_04_Test", "VO_HERO_05"):
            self.assertIsNone(self.said(sound))


if __name__ == "__main__":
    unittest.main()
