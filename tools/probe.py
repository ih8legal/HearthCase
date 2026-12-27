"""Scratch: where the machines of entrances go on after a time that was guessed."""
import collections, multiprocessing, traceback
from card_links import read_tables
from entrance_show import Show, Reading
from entrances import summons_in
from game_files import Game
from game_parts import Parts
from unity_file import Reader
P = None
def work(job):
    n, card = job
    try:
        thing = P.numbered(n, "GameObject"); s = Show(P, thing); m = Reading(P.file(thing[0])).effect(thing[1])["machine"]; out = []
        for key, state in s.stage.guessed:
            before = [name for name, st in m["states"].items() if state in st["ways"].values()]
            out.append((state, [[(a, {k: v for k, v in g.items() if "inish" in k or "m_AnimName" in k or "StateName" in k}) for a, g in m["states"][b]["does"] if "Play" in a or "Timeline" in a] for b in before][:2]))
        tl = [bool(g.get("finishOnTimelineStopped")) for st in (m or {"states": {}})["states"].values() for a, g in st["does"] if a == "TimelinePlay"]
        return card, round(s.lands, 2), out, tl
    except Exception: return card, None, traceback.format_exc()[-300:], []
    finally:
        if len(P._files) > 25: P._files.clear()
def main():
    global P
    game = Game(); reader = Reader(game); P = Parts(game, reader); reader.unity; collectible = read_tables(reader.one("dbf.unity3d")).collectible
    by = {n: card for card, n in P.cards.items() if card in collectible}; wanted = {}
    for _, found in reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items(): wanted.setdefault(x, []).append(by[n])
    jobs = sorted(((x, sorted(c)[0]) for x, c in wanted.items()), key=lambda j: P.where.get(j[0]) or "")
    with multiprocessing.get_context("fork").Pool(4) as pool: found = pool.map(work, jobs, chunksize=4)
    global FOUND; FOUND = found
    tl = collections.Counter(tuple(t) for *_, t in found); print("TIMELINES", tl)
    g = [(c, l, o) for c, l, o, _ in found if o]; print("GUESSED", len(g), "of", len(found)); kinds = collections.defaultdict(list)
    for c, l, o in g:
        if isinstance(o, str): print("BAD", c, o); continue
        for state, acts in o: kinds[str(sorted({a for b in acts for a, _ in b}))].append(c); print("G", c, l, state, str(acts)[:300])
    for k, v in sorted(kinds.items(), key=lambda x: -len(x[1])): print("KIND", len(v), k, v[:12])
def quick(job):
    n, card = job
    try:
        import spell_effects as se
        thing = P.numbered(n, "GameObject"); out = []
        for new in (False, True):
            keep = se.Cast.lasts
            if not new: se.Cast.lasts = lambda self, key, name, given, variables: (0, True) if name.endswith("CameraShakerAction") else keep(self, key, name, given, variables)
            s = Show(P, thing); se.Cast.lasts = keep
            out.append((round(s.lands, 2), s.stage.finished, sorted((i, tuple(v)) for i, v in s.active.items()).__repr__(), repr(sorted((i, tuple(v)) for i, v in s.emits.items()))))
        return card, [a for a in range(4) if out[0][a] != out[1][a]], [o[:2] for o in out], [m for m in (out[0][2][-160:], out[1][2][-160:])]
    except Exception: return card, None, traceback.format_exc()[-200:], []
    finally:
        if len(P._files) > 25: P._files.clear()
if __name__ == "__main__":
    game = Game(); reader = Reader(game); P = Parts(game, reader); reader.unity; collectible = read_tables(reader.one("dbf.unity3d")).collectible
    by = {n: card for card, n in P.cards.items() if card in collectible}; wanted = {}
    for _, found in reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items(): wanted.setdefault(x, []).append(by[n])
    jobs = sorted(((x, sorted(c)[0]) for x, c in wanted.items()), key=lambda j: P.where.get(j[0]) or "")
    with multiprocessing.get_context("fork").Pool(4) as pool: found = pool.map(quick, jobs, chunksize=4)
    for f in found:
        if f[1]: print("SHAKES", f[0], f[1], f[2])
        elif f[1] is None: print("BAD", f[0], f[2])
