import unittest

from triggers import Triggers

NAMES = [
    "Flamestrike",
    "Mistress of Mixtures",
    "Voidlord",
    "Blood-Queen Lana'thel",
    "The Coin",
    "Gul'dan",
    "Bring It On!",
]


class Labels(unittest.TestCase):
    def check(self, **expected):
        triggers = Triggers(NAMES)
        self.assertEqual({name: triggers.of("_" + name) for name in expected}, expected)

    def test_cards(self):
        self.check(
            Male_Dragon_PlayerFlamestrike_01="Reacts to Flamestrike",
            Female_Human_PlayerMistressOfMixtures_02="Reacts to Mistress of Mixtures",
            Male_BloodElf_Mission_Fight_25_Boss_Flamestrike_01="Plays Flamestrike",
            Male_Demon_PlayerVoidLord_01="Reacts to Voidlord",
            Female_Troll_Play_Lanathel_01="Plays Lana'thel",
            Male_Orc_PlayerCoin_03="Reacts to The Coin",
            Male_Pandaren_TRIGGER_BRING_IT_ON_01="Bring It On!",
        )

    def test_kinds_of_cards(self):
        self.check(
            Male_Goblin_PlayerBigSpell_01="Reacts to a big spell",
            Male_Bogbeast_EventPlaysSmallMinion_03="Plays a small minion",
            Male_Human_RecruitSmallMinion_01="Recruit small minion",
            Male_Kobold_PlayerMinionDies_01="Reacts to a minion's death",
        )

    def test_answers(self):
        self.check(
            RESPOND_GULDAN_22="Answers Gul'dan",
            RESPOND_MALFURION_ALT_21="Answers Malfurion",
            EMOTE_HELLO_26="Answers “Greetings”",
            Male_Troll_Emote_Respond_Oops_01="Answers “Oops”",
            Male_Centaur_Story_Rexxar_Mission6EmoteResponse_01="Answers an emote",
            EMOTE_04="Answers an emote",
        )

    def test_moments(self):
        self.check(
            PHASE2_10="Second phase",
            PHASE2_ALT_11="Second phase",
            Male_HumanGhost_EventTurn2_01="Second turn",
            GLOAT3_35="Gloats",
            Male_Troll_Shrine_Killed_03="The shrine is gone",
            Male_Troll_Kill_Shrine_Mage_01="Destroys the mage's shrine",
            Female_Kobold_Misc_01="Talking",
        )

    def test_names_that_say_nothing(self):
        self.check(CUSTOM_02=None, CARD_05=None, TRIGGER1_07=None, Male_Gnome_Take20Damage_01=None)


if __name__ == "__main__":
    unittest.main()
