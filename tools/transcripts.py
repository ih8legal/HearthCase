#!/usr/bin/env python3
"""Write down what is said in the sounds that the game has no text for: mostly what minions say.

    pip install UnityPy==1.25.4 faster-whisper==1.2.1 wordfreq rapidfuzz jellyfish spylls==0.1.7
    python3 tools/transcripts.py hear --lists lists --known heard.json --part 0 --of 14 --out part-0.json
    python3 tools/transcripts.py join --known heard.json --out heard.json part-*.json

The folder "lists" has index.json and npcs.json from build_index.py, and game-sounds.json and game-npcs.json.

Two models listen to each sound, and each is told who speaks. Names that they don't know are looked up among the names
on cards and in World of Warcraft's own tables. Only what both of them hear counts: of 201 such lines whose real text
the game has, 172 were right word for word, and of 62 others 13. What each of them heard is kept as well, because that
helps whoever corrects it: {sound: {"words": what both heard, or "", "said": [what each of them heard], "raw": [the same
before the names were corrected], "sure": [how sure each of them is], "names": {name: names like it, or null if it is one}}}.

This takes about 15 seconds for each sound, so the "Transcripts" job shares the work between several computers. What
they find is on the "transcripts" branch. words.py puts it together with what people have corrected.
"""

import argparse
import collections
import csv
import gzip
import io
import json
import pathlib
import re
import time
import urllib.request

from build_index import clip_names

# The models know these from the hint. In 13,163 sounds nobody ever said one of the keywords.
ONLY_TOLD = {"warcraft", "hearthstone", "battlecry", "deathrattle", "lifesteal"}
UA = "HearthCase/0.1 (+https://github.com/ih8legal/HearthCase)"
CARDS_URL = "https://api.hearthstonejson.com/v1/latest/enUS/cards.json"
WARCRAFT_URL = "https://wago.tools/db2/{table}/csv"
WARCRAFT_NAMES = {
    "Achievement": "Title_lang",
    "AreaTable": "AreaName_lang",
    "ChrRaces": "Name_lang",
    "Faction": "Name_lang",
    "ItemSet": "Name_lang",
    "JournalEncounter": "Name_lang",
    "JournalEncounterCreature": "Name_lang",
    "JournalEncounterSection": "Title_lang",
    "Map": "MapName_lang",
    "QuestLine": "Name_lang",
}
MODELS = ("large-v3-turbo", "medium.en")
HEARS = 16000  # samples a second, which is what the models want
WORLD = "World of Warcraft, Hearthstone."
NAME = re.compile(r"[A-Z][A-Za-z']+")
# A word that is more usual in English than this isn't a name. See wordfreq for these numbers.
USUAL = 2.6
# How sure a model is of itself. Below this, it mostly made up some words for a growl.
SURE = -1.0
# What models write when nobody says anything
FROM_SILENCE = {"you", "thank you", "thanks for watching", "bye", "subscribe", "music", "oh"}


def words_in(text):
    """The words that can be heard, so that marks, capitals and hyphens don't make two texts different."""
    text = re.sub(r"[’']", "", text.lower()).replace("-", " ")
    return re.findall(r"[a-z0-9]+", text)


def is_noise(text):
    """Whether it is only a scream, a growl or the like: "Raaargh!", "Ha ha ha!"."""
    words = words_in(text)
    if not words or len(text) > 400:
        return True
    noises = [
        word
        for word in words
        if re.search(r"(.)\1\1", word) or re.fullmatch(r"(h?[aeou]+h*|gr+|ha|heh|hm+|rr+)+", word)
    ]
    return len(noises) == len(words) or (len(words) > 5 and len(set(words)) < 3)


def tidy(texts, names):
    """The same words without the capitals that models use for shouting. `names` has {name in small letters: name}."""
    text = next((text for text in texts if not text.isupper()), None)
    if text is None or sum(map(str.isupper, text)) > len(text) / 2:
        text = texts[0].lower()
        text = re.sub(r"[a-z']+", lambda word: names.get(word[0].replace("'", ""), word[0]), text)
        text = re.sub(r"\bi\b", "I", text)
        text = re.sub(r"(^|[.!?] +)([a-z])", lambda start: start[1] + start[2].upper(), text)
    return re.sub(r"\s+", " ", text).strip()


def agree(one, other, name, names):
    """What was said, or "" if that isn't certain. `one` and `other` are (text, how sure the model is)."""
    (first, sure), (second, also) = one, other
    said = words_in(first)
    if not said or said != words_in(second) or min(sure, also) < SURE or is_noise(first):
        return ""
    return "" if is_told(first, name) else tidy([first, second], names)


def is_told(text, name):
    """The models were told the name and the world, and some write that down when there is nothing else."""
    said = words_in(text)
    return " ".join(said) in FROM_SILENCE or said == words_in(name) or bool(ONLY_TOLD & {*said})


def wanted(lists, known):
    """{sound file: id of a card that has it} for the voices without words. `lists` are index.json and npcs.json."""
    found = {}
    for index in lists:
        written = {line.split("\t")[0] for line in index.get("words", "").splitlines()}
        for card in index["cards"]:
            for row in card.get("sounds", "").splitlines():
                for file in row.split("\t")[2:]:
                    if "vo_" in file.lower() and file not in written and file not in known:
                        found.setdefault(file, card["id"])
    return found


def clips(games, todo):
    """{number of a clip: its names in the lists}, for the names in `todo`. The two lists can name the same one differently."""
    found = collections.defaultdict(set)
    for game in games:
        for number, name in clip_names(game).items():
            if name in todo:
                found[number].add(name)
    return dict(found)


def share(sizes, part, of):
    """The names that one of `of` computers takes care of, so that each has about the same to do."""
    work = [[0, []] for _ in range(of)]
    for name in sorted(sizes, key=lambda name: (-sizes[name], name)):
        least = min(work, key=lambda one: one[0])
        least[0] += sizes[name]
        least[1].append(name)
    return work[part][1]


def fetch(url):
    request = urllib.request.Request(url, headers={"User-Agent": UA, "Accept-Encoding": "gzip"})
    with urllib.request.urlopen(request, timeout=180) as response:
        raw = response.read()
    return gzip.decompress(raw) if raw[:2] == b"\x1f\x8b" else raw


def all_names(cards):
    """Every name on cards and in World of Warcraft's tables, with the usual words in them."""
    found = set()
    for card in cards:
        text = " ".join(card.get(key) or "" for key in ("name", "text", "flavor"))
        found.update(NAME.findall(re.sub(r"<[^>]*>", " ", text)))
    for table, column in WARCRAFT_NAMES.items():
        try:
            rows = csv.DictReader(io.StringIO(fetch(WARCRAFT_URL.format(table=table)).decode("utf-8", "replace")))
            for row in rows:
                found.update(NAME.findall(row.get(column) or ""))
        except OSError as problem:
            print(f"::warning::No names from World of Warcraft's {table}: {problem}")
    return found


def unusual(found):
    """{name in small letters and without its apostrophe: name} for those that no model can know."""
    from wordfreq import zipf_frequency

    names = {}
    for name in sorted(found):
        name = re.sub(r"'s$", "", name)
        if len(name) > 3 and zipf_frequency(name.lower(), "en") < USUAL:
            names.setdefault(name.lower().replace("'", ""), name)
    return names


def names_in(words):
    """The names in a text: words with a capital that isn't there because a sentence starts."""
    found = []
    for start in re.finditer(r"[A-Za-z][A-Za-z'’]*", words):
        word, before = start[0].replace("’", "'"), words[: start.start()].rstrip(" \"“'")
        if word[0].isupper() and len(word) > 2 and before and before[-1] not in ".!?:…" and not word.startswith("I'"):
            found.append(re.sub(r"'s$", "", word))
    return list(dict.fromkeys(found))


class NameCheck:
    """Looks up the names in what was heard. `names` are all that there are."""

    def __init__(self, names):
        import jellyfish
        from spylls.hunspell import Dictionary

        self._english = Dictionary.from_files("en_US")
        self._sound = jellyfish.metaphone
        self._names = {name.lower().replace("'", ""): name for name in sorted(names) if len(name) > 2}
        self._alike = collections.defaultdict(list)
        for key in self._names:
            self._alike[self._sound(key)].append(key)

    def of(self, words):
        """{name: None if it is one, or up to three others that sound like it}. Usual words with a capital, such as in
        "Snitches Get Stitches", are left out. The dictionary has names like Paris only with their capital."""
        found = {name: self._like(name) for name in names_in(words)}
        return {name: like for name, like in found.items() if like is None or not self._english.lookup(name.lower())}

    def _like(self, name):
        from rapidfuzz import fuzz, process

        key = name.lower().replace("'", "")
        if key in self._names or key.removesuffix("s") in self._names:
            return None
        same = process.extract(key, self._alike[self._sound(key)], scorer=fuzz.ratio, score_cutoff=50, limit=3)
        close = process.extract(key, list(self._names), scorer=fuzz.ratio, score_cutoff=80, limit=3)
        found = sorted({one[0]: one[1] for one in (*same, *close)}.items(), key=lambda one: (-one[1], one[0]))
        return [self._names[one] for one, _ in found[:3]]


class Speller:
    """Finds the names that a model wrote down the way they sound."""

    def __init__(self, names):
        import jellyfish

        self._names, self._sound = names, jellyfish.metaphone
        self._alike = collections.defaultdict(list)
        for key in names:
            self._alike[jellyfish.metaphone(key)].append(key)

    def mend(self, text, near):
        """`near` has the names on the card, which are more likely than others."""
        return re.sub(r"[A-Za-z][A-Za-z']*", lambda word: self._name(word[0], near), text)

    def _name(self, word, near):
        from rapidfuzz import fuzz, process
        from wordfreq import zipf_frequency

        key, end = word.lower().replace("'", ""), ""
        if word.lower().endswith("'s"):
            key, end = key[:-1], "'s"
        if len(key) < 4 or zipf_frequency(key, "en") >= USUAL:
            return word
        if key in self._names:
            return self._names[key] + end
        best = process.extractOne(key, near, scorer=fuzz.ratio, score_cutoff=72) if near else None
        if not best:
            among = self._alike.get(self._sound(key)) or list(self._names)
            best = process.extractOne(key, among, scorer=fuzz.ratio)
        close = 76 if best and self._sound(best[0]) == self._sound(key) else 84
        return self._names[best[0]] + end if best and best[1] >= close else word


def samples(wav):
    """The sound as numbers from -1 to 1, with one channel and as many a second as the models want."""
    import wave

    import numpy as np

    with wave.open(io.BytesIO(wav)) as file:
        channels, width, rate = file.getnchannels(), file.getsampwidth(), file.getframerate()
        raw = file.readframes(file.getnframes())
    heard = np.frombuffer(raw, {2: "<i2", 4: "<i4"}[width]).astype(np.float32) / (1 << (8 * width - 1))
    heard = heard.reshape(-1, channels).mean(axis=1)
    wide = max(1, rate // HEARS)
    heard = np.convolve(heard, np.ones(wide) / wide, "same")
    return np.interp(np.arange(0, len(heard), rate / HEARS), np.arange(len(heard)), heard).astype(np.float32)


def sounds_in(job):
    """{number: the sound as a WAV file} for one of the game's files."""
    from game_files import check, unpack
    from unity_file import UnityFile

    file, stored, numbers, unity = job
    things = UnityFile(check(file, unpack(stored)), unity)
    out = {}
    for number in numbers:
        if number in things.inside:
            for sound in things.read(things.inside[number]).samples.values():
                out[number] = sound
    return out


class Listener:
    def __init__(self, cards, names):
        from faster_whisper import WhisperModel

        self._cards, self._names, self._speller = cards, names, Speller(names)
        self._models = [WhisperModel(name, device="cpu", compute_type="int8", cpu_threads=4) for name in MODELS]

    def _listen(self, model, sound, hint, near):
        parts, _ = model.transcribe(
            sound, language="en", beam_size=5, initial_prompt=hint, condition_on_previous_text=False
        )
        parts = list(parts)
        text = " ".join(part.text.strip() for part in parts)
        return self._speller.mend(text, near), min((part.avg_logprob for part in parts), default=-9), text

    def hear(self, sound, card):
        """What is kept about a sound, see above."""
        card = self._cards.get(card, {})
        name = card.get("name", "")
        about = re.sub(r"<[^>]*>", " ", f"{name} {card.get('text') or ''} {card.get('flavor') or ''}")
        near = [
            key
            for key in dict.fromkeys(word.lower().replace("'", "") for word in NAME.findall(about))
            if key in self._names
        ]
        hint = f"{WORLD} {name}. {', '.join(self._names[key] for key in near)}"
        both = [self._listen(self._models[0], sound, hint, near)]
        # When the first one only hears a growl, the other one can't change that.
        if both[0][1] >= SURE and not is_noise(both[0][0]):
            both.append(self._listen(self._models[1], sound, hint, near))
        words = agree(both[0][:2], both[1][:2], name, self._names) if len(both) == 2 else ""
        return {
            "words": words,
            # What was only made up isn't worth anything to anybody.
            "said": [text for text, sure, _ in both if sure >= SURE and not is_noise(text) and not is_told(text, name)],
            "raw": [raw for _, _, raw in both],
            "sure": [round(sure, 2) for _, sure, _ in both],
        }


def read_lists(folder):
    return [json.loads((folder / name).read_text()) for name in ("index.json", "npcs.json")]


def count(args):
    """Prints the numbers of the computers that are needed."""
    todo = wanted(read_lists(args.lists), json.loads(args.known.read_text()))
    print(json.dumps([*range(min(args.most, -(-len(todo) // args.each)))]))


def hear(args):
    from game_files import Game
    from game_parts import Parts
    from unity_file import Reader

    started = time.monotonic()
    known = json.loads(args.known.read_text()) if args.known.exists() else {}
    todo = wanted(read_lists(args.lists), known)
    games = [json.loads((args.lists / name).read_text()) for name in ("game-sounds.json", "game-npcs.json")]
    numbers = clips(games, todo)
    game = Game()
    reader = Reader(game)
    where = Parts(game, reader).where
    sizes = collections.Counter(where[number] for number in numbers if number in where)
    mine = {*share(sizes, args.part, args.of)}
    numbers = {number: names for number, names in numbers.items() if where.get(number) in mine}
    print(f"{len(todo)} sounds have no words, and {len(numbers)} of them are for this computer", flush=True)

    cards = json.loads(fetch(CARDS_URL))
    listener = Listener({card["id"]: card for card in cards}, unusual(all_names(cards)))
    out = {}
    for _, found in reader.many("Sounds", numbers, where, sounds_in):
        for number, sound in found.items():
            if time.monotonic() - started > args.minutes * 60:
                break
            names = sorted(numbers[number])
            try:
                out |= dict.fromkeys(names, listener.hear(samples(sound), todo[names[0]]))
            except (ValueError, EOFError, KeyError) as problem:
                print(f"{names[0]} can't be read: {problem!r}")
        else:
            args.out.write_text(json.dumps(out, ensure_ascii=False))
            continue
        print("There is no time for the others. The next run goes on with them.")
        break
    args.out.write_text(json.dumps(out, ensure_ascii=False))
    print(f"{sum(bool(one['words']) for one in out.values())} of {len(out)} sounds have words now")
    for name in sorted(out)[::40]:
        print(f"  {name}: {out[name]['words'] or ' / '.join(out[name]['said']) or '-'}")


def join(args):
    found = json.loads(args.known.read_text()) if args.known.exists() else {}
    before = len(found)
    for part in args.parts:
        found |= json.loads(part.read_text())
    check = NameCheck(all_names(json.loads(fetch(CARDS_URL))))
    for one in found.values():
        # What was kept before may be something that is_told didn't know yet.
        one["said"] = [text for text in one["said"] if not is_told(text, "")]
        one["words"] = "" if is_told(one["words"], "") else one["words"]
        one["names"] = check.of(one["words"])
    found = dict(sorted(found.items()))
    args.out.write_text(json.dumps(found, ensure_ascii=False, indent=0))
    print(
        f"{len(found) - before} new sounds. {sum(bool(one['words']) for one in found.values())} of {len(found)} have words."
    )
    names = collections.Counter(
        (name, *(like or ())) for one in found.values() for name, like in one["names"].items() if like is not None
    )
    print(f"{names.total()} names that nobody knows, such as:")
    for (name, *like), times in names.most_common(60):
        print(f"  {times:4} {name}: {', '.join(like) or '-'}")
    if args.plain:
        # The lists of older versions only know the words.
        plain = json.loads(args.plain.read_text()) if args.plain.exists() else {}
        plain |= {name: one["words"] for name, one in found.items()}
        args.plain.write_text(json.dumps(dict(sorted(plain.items())), ensure_ascii=False, indent=0))


def main():
    parser = argparse.ArgumentParser()
    commands = parser.add_subparsers(required=True)
    first = commands.add_parser("count")
    first.add_argument("--most", type=int, required=True, help="how many computers there can be")
    first.add_argument("--each", type=int, default=1000, help="how many sounds one of them can listen to")
    first.set_defaults(run=count)
    one = commands.add_parser("hear")
    one.add_argument("--part", type=int, required=True)
    one.add_argument("--of", type=int, required=True)
    one.add_argument("--minutes", type=int, default=300, help="when to stop and leave the others for the next run")
    one.set_defaults(run=hear)
    other = commands.add_parser("join")
    other.add_argument("parts", type=pathlib.Path, nargs="+")
    other.add_argument("--plain", type=pathlib.Path, help="a file with only the words, to bring up to date")
    other.set_defaults(run=join)
    for command in (first, one):
        command.add_argument("--lists", type=pathlib.Path, required=True, help="a folder with index.json and so on")
    for command in (first, one, other):
        command.add_argument("--known", type=pathlib.Path, required=True, help="what was found before, if anything")
    for command in (one, other):
        command.add_argument("--out", type=pathlib.Path, required=True)
    args = parser.parse_args()
    args.run(args)


if __name__ == "__main__":
    main()
