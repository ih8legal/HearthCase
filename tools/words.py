#!/usr/bin/env python3
r"""What is said in the sounds, how sure that is, and who has checked it.

The words of one sound can come from several places. The first one that has any wins:

1. The game's own text.
2. corrections.txt on the "words" branch, which only the owner changes. A line there is "VO_Some_Sound = What it says."
   With nothing behind the "=", nobody speaks in it.
3. people.json next to it: {sound: {"words": "...", "people": 3}}, for what at least two people agree on.
4. heard.json.gz on the "transcripts" branch, if both of its speech models heard the same. See transcripts.py.

build_index.py puts all of this into the lists of cards. The "Card list" job also writes it into tables that people can
read and search on GitHub, one for each set:

    python3 tools/words.py --lists app/src/main/assets --transcripts transcripts.json --heard heard.json \
        --corrections corrections.txt --people people.json --out table
"""

import argparse
import collections
import dataclasses
import json
import pathlib
import re

# So many people have to say the same before everybody gets it.
ENOUGH = 2
GAME, OWNER, PEOPLE, AGREE, DIFFER, NOBODY = "game", "owner", "people", "agree", "differ", "nobody"
HEADER = ("Card", "Sound", "Words", "State", "Computers", "World of Warcraft® names", "People", "Heard as well", "File")


@dataclasses.dataclass
class Said:
    """`names` has the names in the words: those that World of Warcraft or Hearthstone know, and for each of the others
    the ones that sound like it. `guesses` are what the models heard if they don't agree."""

    words: str
    state: str
    people: int = 0
    names: dict = dataclasses.field(default_factory=dict)
    guesses: list = dataclasses.field(default_factory=list)


def read_corrections(text):
    """{sound: words} from the file that the owner can change. What isn't a correction is left out."""
    found = {}
    for line in text.splitlines():
        name, equals, words = line.partition("=")
        if equals and re.fullmatch(r"[\w .'-]+", name.strip()):
            found[name.strip()] = one_line(words)
    return found


def one_line(text):
    return re.sub(r"\s+", " ", text).strip()


def said_in(sound, heard, corrections, people):
    """What is known about a sound that the game has no text for."""
    found = heard.get(sound) or {}
    # Before, there were only the words that both models heard.
    found = {"words": found} if isinstance(found, str) else found
    names = found.get("names", {})
    if sound in corrections:
        return Said(corrections[sound], OWNER)
    voted = people.get(sound)
    if voted and voted["people"] >= ENOUGH:
        words = one_line(voted["words"])
        return Said(words, PEOPLE, voted["people"], names if words == found.get("words") else {})
    if found.get("words"):
        return Said(one_line(found["words"]), AGREE, names=names)
    guesses = list(dict.fromkeys(one_line(text) for text in found.get("said", []) if text.strip()))
    if guesses:
        return Said("", DIFFER, guesses=guesses)
    return Said("", NOBODY)


def marked(names):
    """The names in one text: "+Ragnaros" is known, and "Jared>Jarod|Jaraxxus" isn't, but those sound like it."""
    return ",".join(f"{name}>{'|'.join(alike)}" if alike is not None else f"+{name}" for name, alike in names.items())


def as_row(sound, said):
    """A line for the list of cards: the sound, its words, its state, the names and the guesses. Nothing if there is
    nothing to say."""
    if said.state == NOBODY:
        return None
    state = {OWNER: "owner", PEOPLE: str(said.people), AGREE: "", DIFFER: "?"}[said.state]
    row = [sound, said.words, state, marked(said.names), *said.guesses]
    while not row[-1]:
        row.pop()
    # Nobody speaks in it, and somebody has made sure of that.
    return row if len(row) > 1 else None


def voices(index):
    """(card, name of the sound, file) for each voice, every file once."""
    seen = set()
    for card in index["cards"]:
        for row in card.get("sounds", "").splitlines():
            _, label, *files = row.split("\t")
            for file in files:
                if "vo_" in file.lower() and file not in seen:
                    seen.add(file)
                    yield card, label, file


def table(index, where, heard, corrections, people):
    """{set or place: rows}, sorted by card. `where` is "set" or "place"."""
    written = dict(line.split("\t", 1) for line in index["words"].splitlines())
    found = collections.defaultdict(list)
    for card, label, file in voices(index):
        if file in written:
            said = Said(written[file], GAME)
        else:
            said = said_in(file, heard, corrections, people)
        about = {
            GAME: "From the game",
            OWNER: "Checked by the owner",
            PEOPLE: "Checked by people",
            AGREE: "2 computers agree",
            DIFFER: "Computers disagree",
            NOBODY: "No words",
        }[said.state]
        computers = {AGREE: "2 of 2", DIFFER: "Each heard something else"}.get(said.state, "")
        names = "; ".join(
            f"{name} found"
            if alike is None
            else f"{name} not found" + (f", maybe {' or '.join(alike)}" if alike else "")
            for name, alike in said.names.items()
        )
        row = (
            card["name"],
            label,
            said.words,
            about,
            computers,
            names,
            said.people or "",
            " / ".join(said.guesses),
            file,
        )
        found[card[where]].append(row)
    return {name: sorted(rows, key=lambda row: (row[0], row[1])) for name, rows in found.items()}


def as_tsv(rows):
    # GitHub only shows a table if every row has the same number of cells. A quote has to be doubled.
    def cell(value):
        text = one_line(str(value))
        return '"' + text.replace('"', '""') + '"' if '"' in text else text

    return "\n".join("\t".join(map(cell, row)) for row in (HEADER, *rows)) + "\n"


def read_json(path):
    return json.loads(path.read_text()) if path and path.exists() else {}


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--lists", type=pathlib.Path, required=True, help="the folder with index.json and npcs.json")
    parser.add_argument("--transcripts", type=pathlib.Path, help="only the words, for what isn't in the next one yet")
    parser.add_argument("--heard", type=pathlib.Path)
    parser.add_argument("--corrections", type=pathlib.Path)
    parser.add_argument("--people", type=pathlib.Path)
    parser.add_argument("--out", type=pathlib.Path, required=True)
    args = parser.parse_args()
    corrections = args.corrections and args.corrections.exists() and read_corrections(args.corrections.read_text())
    known = (read_json(args.transcripts) | read_json(args.heard), corrections or {}, read_json(args.people))
    states = collections.Counter()
    for file, where, names in (("index.json", "set", "sets"), ("npcs.json", "place", "places")):
        index = read_json(args.lists / file)
        called = {one["id"]: one["name"] for one in index[names]}
        folder = args.out / ("cards" if where == "set" else "npcs")
        folder.mkdir(parents=True, exist_ok=True)
        for name, rows in table(index, where, *known).items():
            states.update(row[3] for row in rows)
            title = re.sub(r"[^\w' -]+", "", called.get(name, name)).strip()
            (folder / f"{title}.tsv").write_text(as_tsv(rows))
    for state, count in states.most_common():
        print(f"{count:6} {state}")


if __name__ == "__main__":
    main()
