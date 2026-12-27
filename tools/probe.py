"""Scratch: what hero cards and locations have in the game for coming into play."""
import collections, json, re, traceback
import machine_probe
from card_links import read_tables
from entrances import summons_in
from game_files import Game, check, unpack
from game_parts import Parts
from unity_file import Reader, UnityFile
def defs_in(job):
    file, stored, numbers, unity = job; things = UnityFile(check(file, unpack(stored)), unity); out = {}
    for n in numbers:
        for tree in things.parts(things.inside[n]) if things.inside.get(n) else []:
            if "m_CustomSummonSpellPath" in tree or any("Summon" in k for k in tree): out[n] = {k: (v if not isinstance(v, (list, dict)) else str(v)[:120]) for k, v in tree.items() if v not in (None, "", [], 0, False) and k not in ("m_GameObject", "m_Script")}
    return out
def main():
    game = Game(); reader = Reader(game); P = Parts(game, reader); reader.unity; t = read_tables(reader.one("dbf.unity3d")); collectible = t.collectible
    from pathlib import Path
    heroes = json.loads(Path("tools/heroes.json").read_text())
    by = {n: c for c, n in P.cards.items() if c in heroes}; found = {}
    for _, x in reader.many("Card definitions", set(by), P.where, defs_in): found |= x
    sums = {}
    for _, x in reader.many("Card definitions", set(by), P.where, summons_in): sums |= x
    print("HEROES", len(by), "with a summon", len(sums))
    for n, c in sorted(by.items(), key=lambda x: x[1]):
        name = None
        if n in sums:
            g = P.numbered(sums[n], "GameObject"); name = P.tree(g)["m_Name"] if g else "?"
        print("HERO", c, heroes[c], "SUMMON", name)
    one = next(iter(found.values()), {}); print("FIELDS", json.dumps(one, default=str)[:3000])
    print("ATTRS", [a for a in dir(P) if not a.startswith("__")])
    names = collections.Counter()
    for k in (P.where or {}): names[type(k).__name__] += 1
    print("WHERE", names, list(P.where.items())[:3])
    for attr in ("names", "paths", "titles"):
        v = getattr(P, attr, None)
        if v: print("HAS", attr, len(v), list(v.items())[:3] if isinstance(v, dict) else list(v)[:3])
if __name__ == "__main__": main()
