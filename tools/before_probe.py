"""Scratch: what the new tools change in all entrances, compared with the published files. Paints the ones that change most, old above new."""
import collections, gzip, hashlib, json, math, multiprocessing, os, pathlib, subprocess, sys, time, traceback, numpy as np
from PIL import Image, ImageDraw
import entr_like, token_like
from card_links import read_tables
from dia import shot
from entr_probe2 import Named
from entrances import Entrances, LeftOut, summons_in
from game_files import Game
from game_parts import Parts
from unity_file import Reader
P = U = None; OUT = pathlib.Path("/tmp/chg"); OLD = pathlib.Path("/tmp/old"); SERVERS = None
WATCH = ("Effects/AddMulDissolveSingleTex", "Hero/Diffuse/DiffuseColor", "Hero/Particle/Particles_Transparent")
def before():
    import entrance_show as es, spell_effects as se, hidden_pictures as hp
    es.Stage._wakes = lambda *_: None; es.Stage.onward = se.Cast.onward; es.Show.holder = lambda *_: None
    old = es.Show._script
    def script(self, place):
        name, is_on = old(self, place); return (name if is_on else None), is_on
    es.Show._script = script
def work_old(job):
    n, cards = job; before()
    try:
        thing = P.numbered(n, "GameObject")
        if thing: made, *_ = Named(P, U).entrance(thing); (OLD / f"{cards[0]}.json").write_text(json.dumps({"servers": SERVERS} | made))
    except LeftOut: pass
    except Exception: traceback.print_exc()
    finally:
        if len(P._files) > 25: P._files.clear()
def work(job):
    n, cards = job; card = cards[0]; makes = Named(P, U); notes = []; t = time.time()
    try:
        thing = P.numbered(n, "GameObject")
        if not thing: return card, None, "gone"
        made, *_ = makes.entrance(thing); (OUT / f"{card}.json").write_text(json.dumps({"servers": SERVERS} | made))
        for key, m in list(makes.materials._known.items()):
            if isinstance(m, dict) and m["shader"] == WATCH[0]: notes.append(("DISSOLVE", m["tree"]["m_Name"], round(m["floats"].get("_DissolveIntensity", -1), 2)))
            if isinstance(m, dict) and m["shader"] == WATCH[1] and not m["textures"]: notes.append(("PLAIN", m["tree"]["m_Name"], [round(v, 2) for v in m["colors"].get("_Color", [])]))
        for x in made["things"]:
            d = x["paint"].get("dissolve"); about = x.get("about") or ["", "", ""]
            if d and about[2] == WATCH[0]: notes.append(("DISSOLVED", about[1], str(d)[:160]))
        return card, {"notes": notes, "odd": dict(makes.odd), "took": round(time.time() - t, 1), "floor": made["things"][0].get("at") == [3, 0, 0, 0, 0, 1, 0, -.12, 0, 0, 3, 0] or any(x["paint"].get("cuts") for x in made["things"][:3]), "films": len(made.get("films", []))}, None
    except LeftOut as e: return card, None, f"left out {e}"
    except Exception: return card, None, traceback.format_exc()[-900:]
    finally:
        if len(P._files) > 25: P._files.clear()
def main(most=70, frames=8):
    global P, U, SERVERS
    t0 = time.time(); OUT.mkdir(exist_ok=True); OLD.mkdir(exist_ok=True); game = Game(); reader = Reader(game); P = Parts(game, reader); U = reader.unity; SERVERS = game.servers; collectible = read_tables(reader.one("dbf.unity3d")).collectible
    by = {n: card for card, n in P.cards.items() if card in collectible}; wanted = {}
    for _, found in reader.many("Card definitions", set(by), P.where, summons_in):
        for n, x in found.items(): wanted.setdefault(x, []).append(by[n])
    jobs = sorted(((x, sorted(c)) for x, c in wanted.items()), key=lambda j: P.where.get(j[0]) or "")
    with multiprocessing.get_context("fork").Pool(4) as pool: pool.map(work_old, jobs, chunksize=4)
    print("OLD MADE", round(time.time() - t0), "s", flush=True)
    with multiprocessing.get_context("fork").Pool(4) as pool: found = pool.map(work, jobs, chunksize=4)
    print("MADE", len(found), round(time.time() - t0), "s", flush=True); good = {}
    for card, about, why in found:
        if about: good[card] = about
        else: print("OUT", card, why)
    odd = collections.defaultdict(list); notes = collections.defaultdict(list)
    for c, a in good.items():
        for k in a["odd"]: odd[k].append(c)
        for k in a["notes"]: notes[json.dumps(k)].append(c)
    for k, v in sorted(odd.items(), key=lambda z: -len(z[1])): print("ODD", len(v), k, v[:5])
    for k, v in sorted(notes.items()): print("NOTE", k, len(v), v[:4])
    print("FLOOR", [c for c, a in good.items() if a["floor"]]); print("FILMS", [c for c, a in good.items() if a["films"]])
    changed = {}
    cards_of = {sorted(c)[0]: sorted(c) for c in wanted.values()}
    for c in good:
        if not (OLD / f"{c}.json").exists(): changed[c] = (1e9, "new"); continue
        a, b = json.loads((OLD / f"{c}.json").read_text()), json.loads((OUT / f"{c}.json").read_text())
        for t in [*a["things"], *b["things"]]: t.pop("about", None); t.pop("q", None)
        what = [k for k in ("length", "lands", "card", "shake", "shade", "films") if a.get(k) != b.get(k)]
        if len(a["things"]) != len(b["things"]): what.append(f"things {len(a['things'])}->{len(b['things'])}")
        elif a["things"] != b["things"]: what.append("things")
        if what: changed[c] = (0, " ".join(what))
    print("CHANGED", len(changed), "of", len(good), collections.Counter(w for _, w in changed.values()).most_common(30), flush=True)
    jobs = []
    for c in changed:
        length = json.loads((OUT / f"{c}.json").read_text())["length"]; times = ",".join(f"{length * (k + .5) / frames * .85:.3f}" for k in range(frames))
        for side, folder in (("old", OLD), ("new", OUT)):
            if (folder / f"{c}.json").exists(): jobs.append((folder / f"{c}.json", folder / f"{c}-played", times))
    for i in range(0, len(jobs), 40): entr_like.play(jobs[i:i + 40])
    print("PLAYED", round(time.time() - t0), "s", flush=True)
    tokens = token_like.Tokens(token_like.make(game, reader, P), 260)
    for c in changed:
        try: np.save(OUT / f"{c}-token.npy", tokens.picture(c, 8, 8))
        except Exception as e: print("NO TOKEN", c, repr(e)[:80])
    import concurrent.futures
    names_ = list(changed); chunks = [names_[i:i + 6] for i in range(0, len(names_), 6)]
    def paint(some):
        while some:
            r = subprocess.run([sys.executable, "tools/paint_two.py", *some], capture_output=True, text=True); done = [l.split()[1] for l in r.stdout.splitlines() if l.startswith("PAINT")]
            bad = [l for l in (r.stdout + r.stderr).splitlines() if not l.startswith(("PAINT", "DIFF"))]
            if bad: print("PAINTING", r.returncode, chr(10).join(bad)[-1500:], flush=True)
            for l in r.stdout.splitlines():
                if l.startswith("DIFF"): c, d = l.split()[1:3]; diffs[c] = float(d)
            if r.returncode == 0: return
            some = some[len(done):] if done else []
    diffs = {}
    with concurrent.futures.ThreadPoolExecutor(4) as pool: list(pool.map(paint, chunks))
    order = sorted(diffs, key=lambda c: -diffs[c]); print("DIFFS", [(c, round(diffs[c], 1), changed[c][1]) for c in order][:400])
    for k in range(0, min(most, len(order)), 5):
        rows = [Image.open(OUT / f"{c}-two.png") for c in order[k:k + 5]]; s = Image.new("RGB", (rows[0].width, sum(r.height + 3 for r in rows)), (255, 0, 0)); y = 0
        for r in rows: s.paste(r, (0, y)); y += r.height + 3
        shot(f"two-{k // 5:02d}", s, 72)
    print("DONE", round(time.time() - t0), "s")
