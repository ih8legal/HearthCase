"""Says what makes a boss say something, such as "Reacts to Flamestrike" or "Plays Khartut Defender".

The game's program decides that, but the names of these sounds tell what it is for: VO_DALA_BOSS_10h_Female_Dragon_
PlayerFlamestrike_01, or VO_NAX15_01_RESPOND_ANDUIN_24. Where such a name says nothing, neither does this.
"""

import re

GENDER = re.compile(r"^_*(?:h\d*_)?(?:male|female)_(?:night_)?[a-z]+_", re.I)
# What comes before the part that says something: the fight, and that something happened in it
BEFORE = re.compile(
    r"^(?:(?:good|evil)_fight_\d+|mission_fight_\d+|northrend|(?:\w*?_)?mission_?\d+(?:[a-z](?=_))?|event|trigger|prologue(?:_[a-z]+)?)_*",
    re.I,
)
# What a greeting of the player is called in these names
EMOTES = {
    "hello": "Greetings", "greetings": "Greetings", "thanks": "Thanks", "wellplayed": "Well played", "oops": "Oops",
    "sorry": "Sorry", "threaten": "Threaten", "wow": "Wow",
}  # fmt: skip
# What isn't the name of a card, by what the name of the sound is without spaces
SAYINGS = {
    "gloat": "Gloats", "hurry": "Waiting", "ropeexplode": "Your time runs out", "rope": "Your time runs out",
    "phase2": "Second phase", "phase2alt": "Second phase", "phase3": "Third phase", "phase2transition": "Second phase",
    "summonadds": "Calls for help", "turnone": "First turn", "turntwo": "Second turn", "turn2": "Second turn",
    "lethal": "Nearly beaten", "plottwisttaunt": "The plot twists", "momentumswing": "Turns the tide",
    "win": "Wins", "pregame": "Before the fight", "complete": "Done", "failure": "Failed", "stuck": "You are stuck",
    "shrinekilled": "The shrine is gone", "shrinereturns": "The shrine returns", "shrinereturn": "The shrine returns",
    "shrinecomesback": "The shrine returns", "killshrinegeneric": "Destroys your shrine",
    "triggernearingwin": "Nearly wins", "nearingwin": "Nearly wins", "enteringtheinn": "Enters the inn",
    "returnminion": "Returns a minion", "portal": "Portal",
}  # fmt: skip
TALKING = re.compile(r"^(misc|oneliner|exposition|story|ui|tut|postfight|flavor|quest|verse|bonding|banter)", re.I)
NOTHING = re.compile(r"^(custom|card|vo|event|special|line|trigger|turn|player|boss|hero|)\d*$", re.I)
WHO = re.compile(
    r"((?i:player|boss|hero|plays?|uses?|kill_shrine))(?=[A-Z_])_?(?:(?i:trigger|plays?|uses?|casts?)(?=[A-Z_])_?)?(.+)"
)
# Some need other words to make sense.
BETTER = {
    "minion dies": "a minion's death",
    "coin": "The Coin",
    "small": "a small minion",
    "big": "a big minion",
    "hits first": "the first hit",
}
# These words need an "a" before them, because there is more than one.
KINDS = set(
    "minion spell weapon beast demon murloc dragon treant pirate elemental mech portal totem secret gnome trap bird zombeast"
    " plague lackey deathrattle battlecry quest potion cannon troll undead rune curse minions hero".split()
) - {"minions", "battlecry", "deathrattle"}


def plain(text):
    """Only the letters and numbers of a text, so that "Mal'Ganis" and "MALGANIS" are the same."""
    return re.sub(r"[^a-z0-9]", "", text.lower())


def spaced(text):
    """Words with spaces between them: "PlayerBigSpell_Cast" becomes "player big spell cast"."""
    text = re.sub(r"(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])|_+", " ", text)
    return re.sub(r"(?<=[a-z]{3})(?=\d)", " ", text).strip().lower()


class Triggers:
    """`names` are those of all cards and heroes."""

    def __init__(self, names):
        self._names = {}
        for name in sorted(names, key=len, reverse=True):
            self._names[plain(name)] = name
        # "Lanathel" is enough for Blood-Queen Lana'thel.
        self._parts = {plain(word): word.strip(",:!?") for name in sorted(names) for word in name.split()}

    def _card(self, text):
        """The card that a part of such a name is about. A number or "s" can be behind it."""
        key = plain(text)
        for end in ("", r"\d+$", "s$", r"[a-z]$"):
            found = self._names.get(re.sub(end, "", key)) if len(key) > 3 else None
            if found:
                return found
        return None

    def _words(self, text, several):
        """What isn't a card, in words, if they make any sense to somebody who doesn't know how the game was made.
        `several` says that it is one of many, such as a spell that he plays."""
        words = spaced(text).split()
        if not words or len(words) > 3 or any(len(word) < 3 or word.isdigit() for word in words):
            return None
        text = " ".join(words)
        if text in BETTER or len(words) == 1 and words[-1] not in KINDS:
            return BETTER.get(text) or self._parts.get(plain(text), text)
        return (
            ("an " if words[0][0] in "aeiou" else "a ") + " ".join(words)
            if several and words[-1] in KINDS
            else " ".join(words)
        )

    def of(self, name):
        """What to call a line by what is behind the id in the name of its sound, or None if that says nothing."""
        name = re.sub(r" [0-9a-f]{32}$", "", GENDER.sub("", name).strip("_"))
        for _ in range(2):
            name = BEFORE.sub("", name)
        # A number before the one of the take can matter, such as in PHASE2_10.
        said = SAYINGS.get(plain(re.sub(r"_\d+$", "", name)))
        if said:
            return said
        name = re.sub(r"(_?\d+)+$", "", name)
        if re.search(r"emote|response$", name, re.I):
            emote = next((EMOTES[word] for word in EMOTES if word in plain(name)), None)
            return f"Answers “{emote}”" if emote else "Answers an emote"
        answer = re.match(r"respond_(?:to_)?([a-z]+?)(_alt)?$", name, re.I)
        if answer:
            return f"Answers {self._card(answer[1]) or answer[1].capitalize()}"
        who = WHO.match(name)
        about, side = (who[2], who[1].lower()) if who else (name, None)
        said = SAYINGS.get(plain(about)) or SAYINGS.get(plain(name))
        if said:
            return said
        if NOTHING.match(plain(about)):
            return None
        if TALKING.match(about.replace("_", "")) or re.search(r"misc|flavor", about, re.I):
            return "Talking"
        card = self._card(re.sub(r"^trigger_?", "", about, flags=re.I))
        what = card or self._words(about, side)
        if not what:
            return None
        if side == "player":
            return f"Reacts to {what}"
        if side == "kill_shrine":
            return f"Destroys the {what}'s shrine"
        if side and (card or side.startswith("play") or what.startswith(("a ", "an "))):
            return f"Plays {what}"
        return what[0].upper() + what[1:]
