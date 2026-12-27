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
def later():
    import json, pathlib, taken_probe
    old = json.loads(pathlib.Path("tools/lands.json").read_text()); print("LANDS", collections.Counter(round(l - old[c], 1) for c, l, *_ in FOUND if c in old and l is not None).most_common(40)); far = [c for c, l, *_ in FOUND if c in old and l is not None and abs(l - old[c]) > .3]; print("FAR", len(far), far)
    taken_probe.main("WC_035 SW_078 AV_142t AV_223 AV_141t DED_522 BAR_333 SW_081 BAR_902 BAR_334 SW_323 BRM_029".split() + far[:40:10], frames=16, size=(180, 207), raw=False)
if __name__ == "__main__": main(); later()
