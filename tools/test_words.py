import unittest

import words as w


class Said(unittest.TestCase):
    HEARD = {
        "VO_Jarod": {"words": "This is for Jared!", "said": ["This is for Jared!"] * 2, "names": {"Jared": ["Jarod"]}},
        "VO_Differ": {"words": "", "said": ["Kill Hall!", "Killhall"], "names": {}},
        "VO_Growl": {"words": "", "said": [], "names": {}},
        "VO_Old": "For Ragnaros!",
        "VO_Old_Growl": "",
    }

    def said(self, sound, corrections=None, people=None):
        return w.said_in(sound, self.HEARD, corrections or {}, people or {})

    def row(self, *args):
        return w.as_row(args[0], self.said(*args))

    def test_what_computers_heard(self):
        self.assertEqual(self.row("VO_Jarod"), ["VO_Jarod", "This is for Jared!", "", "Jared>Jarod"])
        self.assertEqual(self.row("VO_Differ"), ["VO_Differ", "", "?", "", "Kill Hall!", "Killhall"])
        self.assertEqual(self.row("VO_Old"), ["VO_Old", "For Ragnaros!"])
        for sound in ("VO_Growl", "VO_Old_Growl", "VO_Nobody_Listened"):
            self.assertIsNone(self.row(sound), sound)

    def test_people_count_more_than_computers_and_the_owner_most(self):
        one = {"VO_Jarod": {"words": "This is for Jarod!", "people": 1}}
        self.assertEqual(self.said("VO_Jarod", {}, one).words, "This is for Jared!")
        two = {"VO_Jarod": {"words": "This is for Jarod!", "people": 2}}
        self.assertEqual(self.row("VO_Jarod", {}, two), ["VO_Jarod", "This is for Jarod!", "2"])
        mine = {"VO_Jarod": "For Jarod!"}
        self.assertEqual(self.row("VO_Jarod", mine, two), ["VO_Jarod", "For Jarod!", "owner"])
        # Somebody made sure that nobody speaks in it.
        self.assertEqual(self.row("VO_Differ", {"VO_Differ": ""}), ["VO_Differ", "", "owner"])

    def test_corrections_are_easy_to_write(self):
        text = "# VO_No = no\nVO_Jarod  =  This is  for Jarod!\nVO_A_Play n12=One = two\nVO_Growl =\nsomething else\n"
        self.assertEqual(
            w.read_corrections(text), {"VO_Jarod": "This is for Jarod!", "VO_A_Play n12": "One = two", "VO_Growl": ""}
        )

    def test_the_table_has_every_voice_once(self):
        rows = "0\tEntrance\tVO_Jarod\tMusic_A\n0\tPlay\tVO_Jarod\n0\tAttack\tVO_Said\n0\tDeath\tVO_Growl"
        index = {"cards": [{"id": "A", "name": "Maiev", "set": "S", "sounds": rows}], "words": 'VO_Said\tSay "hi"!'}
        table = w.table(index, "set", self.HEARD, {}, {})["S"]
        self.assertEqual(
            [(row[1], row[3]) for row in table],
            [("Attack", "From the game"), ("Death", "No words"), ("Entrance", "2 computers agree")],
        )
        self.assertEqual(table[2][5], "Jared not found, maybe Jarod")
        text = w.as_tsv(table)
        self.assertIn('\t"Say ""hi""!"\t', text)
        self.assertEqual({line.count("\t") for line in text.splitlines()}, {len(w.HEADER) - 1})


if __name__ == "__main__":
    unittest.main()
