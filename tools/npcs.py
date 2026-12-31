#!/usr/bin/env python3
"""List what nobody can collect: bosses, what cards put on the board or into somebody's hand, and what bosses play.

    python3 tools/npcs.py --out npc-cards.json

The cards come from HearthstoneJSON. Each gets the "place" where players met it, such as an adventure. places.json has
all of those. Battlegrounds and Mercenaries are games of their own with thousands of cards, so they stay out of this.
"""

import argparse
import json
import pathlib
import re

CARDS_URL = "https://api.hearthstonejson.com/v1/latest/enUS/cards.json"
PLACES_FILE = pathlib.Path(__file__).with_name("places.json")

TYPES = ("HERO", "MINION", "WEAPON", "SPELL", "LOCATION")
# Games of their own, the old versions of cards, the people who made the game, and other looks of heroes.
OTHER_SETS = {"BATTLEGROUNDS", "LETTUCE", "VANILLA", "CREDITS", "HERO_SKINS", "CORE_HIDDEN"}
# Names that only its makers were meant to see
INNER_NAME = re.compile(r"\{\d\}|\(DNT\)|^\[|\bTEST\b|^Test ", re.I)


def place_of(card, places):
    """The id of the place for a card. How its own id begins says more than its set. One place is for all the rest."""
    rules = (
        lambda place: "ids" in place and re.match(place["ids"], card["id"]),
        lambda place: card.get("set") in place.get("sets", ()),
        lambda place: place.get("rest"),
    )
    return next(place["id"] for fits in rules for place in places if fits(place))


def pick(cards, places):
    """The NPCs among all of the game's cards, each with its place."""
    known = {(card.get("name"), card.get("type")) for card in cards if card.get("collectible")}
    found = []
    for card in cards:
        name, kind = card.get("name"), card.get("type")
        if card.get("collectible") or not name or kind not in TYPES or card.get("set") in OTHER_SETS:
            continue
        # A boss is another one than the card with his name. Everything else would only be there twice.
        if INNER_NAME.search(name) or (kind != "HERO" and (name, kind) in known):
            continue
        found.append(card | {"place": place_of(card, places)})
    return found


def main():
    from build_index import fetch

    parser = argparse.ArgumentParser()
    parser.add_argument("--out", type=pathlib.Path, required=True)
    args = parser.parse_args()
    found = pick(fetch(CARDS_URL), json.loads(PLACES_FILE.read_text()))
    args.out.write_text(json.dumps(found, ensure_ascii=False, separators=(",", ":")))
    print(f"{len(found)} cards that nobody can collect")


if __name__ == "__main__":
    main()
