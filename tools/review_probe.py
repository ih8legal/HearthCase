"""Scratch: how often what the review found happens in the game."""
import collections, json, multiprocessing, time, traceback
import entrance_show
from entrances import Entrances, summons_in, AFTER
from entrance_show import Show, Stage
from card_links import read_tables
from game_files import Game
from unity_file import Reader
from game_parts import Parts
P = U = None; NOTES = []
def wrap(name, note):
    plain = getattr(Stage, name)
    def does(self, given, now, *more):
        try: note(self, given, now)
        except Exception as e: NOTES.append(("NOTE FAILED", name, repr(e)[:100]))
        return plain(self, given, now, *more)
    setattr(Stage, name, does)
def turn(self, given, now):
    v = self._vector(given, now, ("xAngle", "yAngle", "zAngle")); thing = self.thing(given.get("gameObject"))
    NOTES.append(("TURN", "world" if given.get("space") == 0 else "own", "holes" if any(x is None for x in v) and any(x is not None for x in v) else "none" if all(x is None for x in v) else "whole", v, thing if isinstance(thing, str) else "thing" if thing is not None else None, round(now, 2)))
def animate(self, given, now):
    t = given.get("time")
    if isinstance(t, dict): NOTES.append(("TIME", t, self.now(t, now, None) if t.get("variable") else None, (given.get("animCurve") or {}).get("lasts")))
wrap("do_SetRotation", turn)
for n in ("do_AnimateFloat", "do_AnimateFloatV2"): wrap(n, animate)
def unsorted(events): return any(b[0] < a[0] - 1e-6 for a, b in zip(events, events[1:]))
def work(job):
    n, card = job; NOTES.clear(); rows = []
    try:
        thing = P.numbered(n, "GameObject")
        if not thing: return card, rows
        makes = Entrances(P, U); s = Show(P, thing)
        for what in ("active", "visible", "emits", "hung", "started"):
            for i, events in getattr(s, what).items():
                if unsorted(events): rows.append(("UNSORTED", what, s.nodes[i].name if isinstance(i, int) else i, [(round(max(a, -9), 2), b if isinstance(b, bool) else type(b).__name__) for a, b in events][:8]))
        for what, events in (("actor seen", s.actor.seen), ("actor held", s.actor.held)):
            if unsorted(events): rows.append(("UNSORTED", what, [(round(max(a, -9), 2), str(b)[:12]) for a, b in events][:8]))
        for i, poses in [*s.poses.items(), ("actor", s.actor.poses)]:
            for what, events in poses.items():
                if unsorted(events): rows.append(("UNSORTED pose", what, i, [round(a, 2) for a, _ in events][:8]))
        rows += [tuple(x) for x in NOTES]
        for i, node in enumerate(s.nodes):
            if node.system and (node.drawn or i in s.visible):
                m = node.system.get("InheritVelocityModule") or {}
                if m.get("enabled"): rows.append(("INHERITS", "always" if m["m_Mode"] == 1 else "once", "world" if node.system.get("moveWithTransform") == 1 else node.system.get("moveWithTransform"), node.name[:30], round(m["m_Curve"].get("scalar", 0), 3), s.shows(i, 1)))
        NOTES.clear(); makes = Entrances(P, U); made, sounds, voice = makes.entrance(thing); by = collections.defaultdict(set)
        for clip, at, *more in sounds: by[str(clip)].add(round(at, 2))
        again = {k: sorted(v) for k, v in by.items() if len(v) > 1}
        if again: rows.append(("AGAIN", len(sounds), list(again.values())[:5]))
    except Exception: rows.append(("BAD", traceback.format_exc()[-200:].replace("\n", " ")))
    P.forget(12)
    return card, rows
def main():
    global P, U
    t0 = time.time(); game = Game(); reader = Reader(game); P = Parts(game, reader); U = reader.unity; collectible = read_tables(reader.one("dbf.unity3d")).collectible; by = {n: c for c, n in P.cards.items() if c in collectible}; wanted = {}
    for _, found in reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items(): wanted.setdefault(x, []).append(by[n])
    jobs = sorted(((x, sorted(c)[0]) for x, c in wanted.items()), key=lambda j: P.where.get(j[0]) or "")
    with multiprocessing.get_context("fork").Pool(4) as pool: found = pool.map(work, jobs, chunksize=4)
    tally = collections.Counter(); cards = collections.defaultdict(set)
    for c, rows in found:
        for r in rows:
            k = " ".join(map(str, r[:3])) if r[0] == "TURN" else " ".join(map(str, r[:3])) if r[0] == "INHERITS" else " ".join(map(str, r[:2])) if r[0].startswith("UNSORTED") else r[0]
            tally[k] += 1; cards[k].add(c)
    for k, n in tally.most_common(): print("TALLY", n, k, len(cards[k]), sorted(cards[k])[:12])
    seen = collections.Counter()
    for c, rows in found:
        for r in rows:
            if r[0] == "INHERITS" and r[1] == "once": continue
            seen[r[0]] += 1
            if seen[r[0]] <= 45: print("ROW", c, *r)
    print("ALL", round(time.time() - t0), "s")
