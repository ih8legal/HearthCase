#!/usr/bin/env python3
"""List the sounds of what nobody can collect, like game_sounds.py does it for all other cards.

    pip install UnityPy==1.25.4
    python3 tools/npcs.py --out npc-cards.json
    python3 tools/game_npcs.py --npcs npc-cards.json --out game-npcs.json

What a boss says during a fight isn't linked to him. The game's program plays it at the right time. But the names of
these sounds begin with his card's id, so build_index.py finds out whose they are. The list has two more things than the
one from game_sounds.py:

- pictures: the cards that have art.
- fights: the clips from the files with what is said in fights.
"""

import argparse
import json
import pathlib
import re
import sys

import vorbis_headers
from card_links import match_case, read_definition, read_tables
from game_files import Game, check, unpack
from game_parts import Parts
from game_sounds import LANDINGS, add_headers, clips_in, music_of, prefabs_in, words_in
from unity_file import Reader, UnityFile

FIGHTS = re.compile(r"soundmission_(adventure|base)_")
PICTURE = "m_PortraitTexturePath"


def definitions_in(job):
    """{number of a card: (its moments with sounds, whether it has art)}"""
    file, stored, numbers, unity = job
    things = UnityFile(check(file, unpack(stored)), unity)
    out = {}
    for number in numbers:
        card = things.inside.get(number)
        if card:
            out[number] = read_definition(things, card), any(tree.get(PICTURE) for tree in things.parts(card))
    return out


def read_npcs(game, wanted):
    """`wanted` has the ids of the cards."""
    reader = Reader(game)
    parts = Parts(game, reader)
    where = parts.where
    tables = read_tables(reader.one("dbf.unity3d"))
    cards = {card: number for card, number in parts.cards.items() if card in wanted}

    definitions, prefabs = {}, {}
    for _, found in reader.many("Card definitions", set(cards.values()), where, definitions_in):
        definitions |= found
    needed = {prefab for moments, _ in definitions.values() for _, prefab in moments}
    for _, found in reader.many("Sound prefabs", needed, where, prefabs_in):
        prefabs |= found
    links = {}
    for card, number in cards.items():
        entries = []
        for moment, prefab in definitions.get(number, ([], False))[0]:
            music, lines, _ = prefabs.get(prefab, (False, [], {}))
            if lines:
                entries.append([music_of(moment) if music else moment, lines])
        if entries:
            links[card] = entries
    lines = [line for entries in links.values() for _, lines in entries for line in lines]
    match_case(lines, tables.names)

    fights = {number for number, file in where.items() if FIGHTS.match(file)}
    linked = {clip for line in lines for clip in line[0]}
    files, sounds = [], {}
    for file, (first, found, _) in reader.many("Sounds", linked | fights | {*LANDINGS}, where, clips_in):
        key, start, _ = game.where(file)
        for number, (name, *place) in found.items():
            if number in linked or number in fights or number in LANDINGS:
                sounds[number] = [name, place[0], len(files), *place[1:]] if place else [name]
        files.append([key, start + (first or 0)])

    asked = {line[1][2] for line in lines if len(line) > 1 and line[1][1] == "card"}
    return {
        "cards": links,
        "pictures": sorted(card for card, number in cards.items() if definitions.get(number, ([], False))[1]),
        "fights": sorted(fights & sounds.keys()),
        "landings": LANDINGS,
        "heroes": {card: who for card, who in tables.heroes.items() if card in cards or card in asked},
        "characters": tables.characters,
        "names": {card: tables.names[card] for card in sorted(asked) if card in tables.names},
        "runes": {},
        "words": words_in(game, sounds),
        "files": files,
        "sounds": sounds,
    }


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--npcs", type=pathlib.Path, required=True, help="made by npcs.py")
    parser.add_argument("--out", type=pathlib.Path, required=True)
    args = parser.parse_args()
    known = vorbis_headers.download()
    game = Game()
    found = read_npcs(game, {card["id"] for card in json.loads(args.npcs.read_text())})
    add_headers(found, known)
    if len(found["cards"]) < 2000 or len(found["fights"]) < 10000 or len(found["words"]) < 8000:
        counts = ", ".join(f"{len(found[what])} {what}" for what in ("cards", "fights", "words"))
        sys.exit(f"Not written: only {counts}")
    head = {"version": game.version, "servers": game.servers}
    part = args.out.with_suffix(".part")
    part.write_text(json.dumps(head | found, ensure_ascii=False, separators=(",", ":")))
    part.replace(args.out)  # so a half-written list never counts as one
    print(f"{len(found['cards'])} NPCs with sounds, {len(found['fights'])} sounds from fights")
    print(f"{len(found['words'])} of {len(found['sounds'])} sounds have words")


if __name__ == "__main__":
    main()
