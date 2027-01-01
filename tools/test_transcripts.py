import unittest

import transcripts as t

NAMES = {"ragnaros": "Ragnaros", "guldan": "Gul'dan"}


class Clips(unittest.TestCase):
    def test_clips_that_share_a_name_are_found_by_the_name_that_the_lists_give_them(self):
        cards = {
            "sounds": {"n1": ["VO_A_Play", 1], "n2": ["VO_A_Play", 1], "n3": ["VO_B_Play", 1], "n4": ["VO_C_Play"]}
        }
        npcs = {"sounds": {"n1": ["VO_A_Play", 1]}}
        todo = {"VO_A_Play": "A", "VO_A_Play n1": "A", "VO_A_Play n2": "A", "VO_C_Play": "C"}
        self.assertEqual(t.clips([cards, npcs], todo), {"n1": {"VO_A_Play n1", "VO_A_Play"}, "n2": {"VO_A_Play n2"}})


class Agree(unittest.TestCase):
    def agree(self, one, other, name="Bandersmosh", sure=-0.5):
        return t.agree((one, sure), (other, -0.5), name, NAMES)

    def test_only_what_both_hear_counts(self):
        self.assertEqual(self.agree("Well-met, friend!", "Well met friend."), "Well-met, friend!")
        self.assertEqual(self.agree("Kill Hall!", "Killhall"), "")
        self.assertEqual(self.agree("Well met!", "Well met!", sure=-1.2), "")

    def test_growls_and_silence_have_no_words(self):
        for text in ("Raaaargh!", "Ha ha ha!", "Grr", "", "Thank you.", "You", "no no no no no no no"):
            self.assertEqual(self.agree(text, text), "", text)
        self.assertEqual(self.agree("Ha! Keep up!", "Ha, keep up!"), "Ha! Keep up!")

    def test_what_the_models_were_told_is_not_something_that_was_said(self):
        self.assertEqual(self.agree("Patches the Pilot.", "Patches the pilot", "Patches the Pilot"), "")
        self.assertEqual(self.agree("World of Warcraft", "World of Warcraft"), "")
        self.assertEqual(self.agree("Houndmaster, Battlecry", "Houndmaster, Battlecry"), "")

    def test_shouting_gets_usual_letters(self):
        self.assertEqual(self.agree("BOW BEFORE ME!", "Bow before me."), "Bow before me.")
        shout = "I SERVE RAGNAROS! I'M GULDAN'S."
        self.assertEqual(self.agree(shout, shout), "I serve Ragnaros! I'm guldan's.")


class Names(unittest.TestCase):
    def test_a_capital_at_the_start_of_a_sentence_is_no_name(self):
        self.assertEqual(
            t.names_in("This is for Jared! Kneel before Ragnaros's might. I said, I'm here."), ["Jared", "Ragnaros"]
        )
        self.assertEqual(t.names_in("“Hello. “You there… Nothing."), [])


class Work(unittest.TestCase):
    def test_only_voices_without_words_are_wanted(self):
        rows = "0\tPlay\tVO_A_Play\tMusic_A\n0\tAttack\tVO_A_Attack\n0\tDeath\tVO_A_Death"
        cards = {"cards": [{"id": "A", "sounds": rows}, {"id": "B"}], "words": "VO_A_Play\tHello!"}
        self.assertEqual(t.wanted([cards], {"VO_A_Death": ""}), {"VO_A_Attack": "A"})

    def test_everything_is_shared_once(self):
        sizes = {"a": 5, "b": 3, "c": 3, "d": 1}
        parts = [t.share(sizes, part, 2) for part in range(2)]
        self.assertEqual(sorted(sum(parts, [])), ["a", "b", "c", "d"])
        self.assertEqual([sum(sizes[name] for name in part) for part in parts], [6, 6])


if __name__ == "__main__":
    unittest.main()
