"""Scratch: events of animations, scripts that are off, and what start states do, in all entrances."""
import collections, json, multiprocessing, time, traceback
from card_links import read_tables
from entrance_show import Show, Reading
from entrances import summons_in
from game_files import Game
from game_parts import Parts
from model_motion import crc
from unity_file import Reader
P = None
def work(job):
    n, card = job
    try:
        thing = P.numbered(n, "GameObject"); f = P.file(thing[0]); effect = Reading(f).effect(thing[1]); m = effect["machine"]; out = {"start": [], "scripts": [], "events": [], "ways": sorted((m or {"ways": {}})["ways"])}
        if m:
            st = m["states"].get(m["start"]); first = next((e for e in ("Birth", "Idle", "Action", "Death") if e in m["ways"]), None)
            if st and m["ways"].get(first) != m["start"]: out["start"] = [a for a, _ in st["does"]] + (["-> " + e for e in st["ways"]])
        todo = [thing[1]]
        while todo:
            p = todo.pop(); todo += f.children(p)
            for c in f._components(p):
                k = f.kind(c)
                if k == "MonoBehaviour":
                    t = f.tree(c); s = P.follow(thing[0], t["m_Script"]); cls = P.tree(s)["m_ClassName"] if s else "?"
                    if cls in ("RenderToTexture", "SendPMEvent") or not t["m_Enabled"] or (cls == "PlayMakerFSM" and p != thing[1]): out["scripts"].append((cls, bool(t["m_Enabled"]), f.tree(p)["m_Name"]))
        clips = collections.Counter()
        show = Show(P, thing)
        seen = set()
        def clip_events(ref):
            if not ref or ref in seen: return
            seen.add(ref)
            t = P.tree(ref)
            for e in t.get("m_Events") or []: out["events"].append((round(e["time"], 2), e["functionName"], e.get("data") or e.get("stringParameter"), t["m_Name"]))
        for name in {thing[0]}:
            pass
        for i, node in enumerate(show.nodes):
            for a in list(show.started.get(i, ())): 
                src = getattr(a[1], "tree", None) or getattr(a[1], "_tree", None)
                out.setdefault("attrs", sorted(vars(a[1]))[:12])
        return card, out
    except Exception: return card, {"bad": traceback.format_exc()[-400:]}
    finally:
        if len(P._files) > 25: P._files.clear()
def main():
    global P
    t0 = time.time(); game = Game(); reader = Reader(game); P = Parts(game, reader); reader.unity; collectible = read_tables(reader.one("dbf.unity3d")).collectible
    by = {n: card for card, n in P.cards.items() if card in collectible}; wanted = {}
    for _, found in reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items(): wanted.setdefault(x, []).append(by[n])
    jobs = sorted(((x, sorted(c)[0]) for x, c in wanted.items()), key=lambda j: P.where.get(j[0]) or "")
    with multiprocessing.get_context("fork").Pool(4) as pool: found = pool.map(work, jobs, chunksize=4)
    print("ALL", len(found), round(time.time() - t0)); scripts = collections.defaultdict(list); acts = collections.defaultdict(list)
    for c, o in found:
        if "bad" in o: print("BAD", c, o["bad"]); continue
        for s in o["scripts"]: scripts[s[:2]].append(c)
        for a in o["start"]: acts[a].append(c)
    for k, v in sorted(scripts.items(), key=lambda x: -len(x[1])): print("SCRIPT", k, len(v), len(set(v)), sorted(set(v))[:30])
    for k, v in sorted(acts.items(), key=lambda x: -len(x[1])): print("START", k, len(v), len(set(v)), sorted(set(v))[:6])
    print("ATTRS", next((o["attrs"] for _, o in found if "attrs" in o), None))
if __name__ == "__main__": main()
