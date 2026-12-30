"""Scratch: whole boards, Jaraxxus's machine, and pictures of heroes in entrances."""
import json, pathlib, re, sys, traceback, collections
import numpy as np
from PIL import Image, ImageDraw
import game_frames as G, seats as S
from dia import shot
from game_files import Game
from game_parts import Parts, Lists
from unity_file import Reader
def boards(game, reader, parts):
    lists = Lists(parts, reader.unity)
    sets = {of: about["board"] for of, about in json.loads(G.SETS_FILE.read_text()).items() if "board" in about}
    tables = reader.one("dbf.unity3d"); rows = next(rows for table in tables.scripts({"BOARD"}) for rows in table.values() if isinstance(rows, list))
    bs = G.boards_of(parts, rows, sets)
    S.NAMES = ("PlaySurface", "HeroTray", "HeroBackPlate_player", "Ground_", "EnemyTray", "HeroBackPlate_opponent")
    for n in list(bs)[:60]:
        for name, at, f, shape, r in S.things_on(parts, bs[n]):
            if name.endswith("Frame"):
                m = parts.follow(f, r["m_Materials"][0]); t = parts.tree(m); sh = parts.follow(m[0], t["m_Shader"]); mesh = parts.tree(parts.follow(f, shape["m_Mesh"]))
                try: shn = parts.tree(sh)["m_ParsedForm"]["m_Name"]
                except Exception: shn = "?"
                print("FRAME", n, name, shn, [(k, bool(v["m_Texture"]["m_PathID"]), list(v["m_Scale"].values()), list(v["m_Offset"].values())) for k, v in t["m_SavedProperties"]["m_TexEnvs"]][:4], len(mesh["m_SubMeshes"]), mesh["m_VertexData"]["m_VertexCount"], [c["dimension"] for c in mesh["m_VertexData"]["m_Channels"]])
    seats = G.seats_of(parts, lists, bs)
    d = {"servers": game.servers, "frames": {}, "textures": lists.textures, "meshes": lists.meshes, "fonts": lists.fonts, "pieces": lists.pieces, "files": lists.files}
    from app_like import Painter
    size, box = (480, 360), (-8, 8, -2.7, 9.3)
    for n, s in seats.items(): d["frames"][n] = {"normal": {"parts": [{"mesh": q["mesh"], "piece": q["piece"], "at": q["at"], "paint": "plain", "textures": [q["texture"]], "colors": []} for q in s], "texts": {}}}
    pathlib.Path("/tmp/cache/wide.json").write_text(json.dumps(d)); p = Painter("/tmp/cache/wide.json", size, box); ims = []
    for n in seats:
        c = {"kind": n, "has": set(), "classes": ["NEUTRAL"], "art": None, "texts": {}, "rarity": "COMMON"}; p.frame(c); im = Image.fromarray(np.asarray(p.shot()).astype(np.uint8)).convert("RGB"); ImageDraw.Draw(im).text((4, 4), n, (255, 255, 255)); ims.append(im)
    for k in range(0, len(ims), 20):
        sheet = Image.new("RGB", (5 * 482, (len(ims[k:k + 20]) + 4) // 5 * 362))
        for i, im in enumerate(ims[k:k + 20]): sheet.paste(im, (i % 5 * 482, i // 5 * 362))
        shot(f"wide{k // 20}", sheet, 78)
def scenes(game, reader, parts):
    import entrances as E, entrance_show as W
    from unity_file import UnityFile
    from card_frames import NOWHERE
    from card_links import read_tables
    T = read_tables(reader.one("dbf.unity3d")); makes = E.Entrances(parts, reader.unity)
    cards = {n: c for c, n in parts.cards.items() if c in T.collectible}; wanted = {}
    for _, found in reader.many("Card definitions", set(cards), parts.where, E.summons_in):
        for n, e in found.items(): wanted.setdefault(e, []).append(cards[n])
    pics = {}
    for e, ids in wanted.items():
        thing = parts.numbered(e, "GameObject")
        if not thing: continue
        try:
            inner = makes.of_a_hero(thing)
            if not inner and not any(i.startswith("CORE_") or True for i in ids): continue
            show = W.Show(parts, inner or thing); say = lambda *a: print(*a)
            if "EX1_323" in ids or "ICC_834" in ids or "BRM_027" in ids or "ICC_314" in ids:
                print("== SCENE", ids, "lands", show.lands, "finished", show.stage.finished, "unknown", dict(show.stage.unknown))
                for key, (kind, eff) in show.stage.things.items():
                    m = kind == "effect" and eff["machine"]
                    if not m: continue
                    print("  MACHINE", key, "start", m["start"], "ways", m["ways"], "vars", str(m["variables"])[:600])
                    for name, st in m["states"].items():
                        print("   STATE", name, {k: v for k, v in st.items() if k != "does"})
                        for a, g in st["does"]: print("      ", a, str(g)[:420])
                print("  HEARD", [(h.at, h.volume, h.ends) for h in show.stage.heard]); print("  SHAKES", [s[:3] for s in show.shakes])
                print("  ACTOR held", show.actor.held, "seen", show.actor.seen, "poses", {k: str(v)[:300] for k, v in show.actor.poses.items()}, "playing", [(a, x.begins, x.ends) for a, x in show.actor.playing])
                for i, node in enumerate(show.nodes):
                    if show.started.get(i) or show.active.get(i) or show.visible.get(i): print("   NODE", i, node.name, "above", node.above, "act", node.active, "started", [(a, round(x.begins, 2), round(x.ends, 2)) for a, x in show.started[i]], "active", show.active[i][:4], "visible", show.visible[i][:4])
            for i, node in enumerate(show.nodes):
                if not node.materials or node.system or not node.mesh or isinstance(node.mesh, int): continue
                mesh = parts.tree(node.mesh)["m_Name"]
                for key in node.materials:
                    if not key: continue
                    try: mat = parts.tree(key)
                    except Exception: continue
                    for slot, v in mat["m_SavedProperties"]["m_TexEnvs"]:
                        tx = v["m_Texture"]["m_PathID"] and parts.follow(key[0], v["m_Texture"])
                        if not tx: continue
                        tn = parts.tree(tx)["m_Name"]
                        text = f"{node.name} {mesh} {mat['m_Name']} {tn}"
                        if inner and slot == "_MainTex" and re.search("portrait|hero|frame|card", text, re.I) or re.search("portrait", text, re.I):
                            lengthy = [t / 10 for t in range(0, 60) if show.shows(i, t / 10)]
                            at = show.at(i, lengthy[0]) if lengthy else NOWHERE
                            print("PIC", ids[:2], "hero" if inner else "minion", "|", node.name, "|", mesh, "|", mat["m_Name"], "|", slot, "|", tn, "|", (lengthy[0], lengthy[-1]) if lengthy else None, [round(x, 1) for x in at[3::4]])
                            if lengthy and slot == "_MainTex": pics.setdefault(tx, (tn, ids[0]))
        except Exception: print("BAD", ids); traceback.print_exc(file=sys.stdout, limit=-2)
    ims = []
    for tx, (tn, who) in pics.items():
        try:
            im = parts.file(tx[0])._things[tx[1]].read().image.convert("RGB").resize((150, 150)); ImageDraw.Draw(im).text((2, 2), f"{who}\n{tn}"[:44], (255, 255, 0)); ims.append(im)
        except Exception as x: print("NOIMG", tn, repr(x)[:80])
    sheet = Image.new("RGB", (12 * 152, (len(ims) + 11) // 12 * 152))
    for i, im in enumerate(ims): sheet.paste(im, (i % 12 * 152, i // 12 * 152))
    shot("pics", sheet, 80)
def corners(game, reader, parts):
    """Every opaque thing of each board, flattened."""
    from diamond_models import Materials
    from card_frames import rounded, times
    from game_parts import UV
    from app_like import Painter
    import app_like
    lists = Lists(parts, reader.unity); mats = Materials(parts)
    sets = {of: about["board"] for of, about in json.loads(G.SETS_FILE.read_text()).items() if "board" in about}
    tables = reader.one("dbf.unity3d"); rows = next(rows for table in tables.scripts({"BOARD"}) for rows in table.values() if isinstance(rows, list))
    bs = G.boards_of(parts, rows, sets); d = None; ims = []; frames = {}
    for n, b in bs.items():
        out, why = [], collections.Counter()
        for name, at, file, shape, r in S.things_on(parts, b):
            mesh = parts.follow(file, shape["m_Mesh"])
            if not mesh: continue
            box = parts.tree(mesh)["m_LocalAABB"]; c = [*box["m_Center"].values()]; mid = [sum(at[k * 4 + i] * c[i] for i in range(3)) + at[k * 4 + 3] for k in range(3)]
            for piece, ref in enumerate(r["m_Materials"]):
                key = parts.follow(file, ref)
                if not key: continue
                try: m = mats[key]
                except Exception as e: why[repr(e)[:50]] += 1; continue
                slot = next((s for s in ("_MainTex", "_BaseMap", "_BotTex", "_DiffuseTex", "_BaseTex") if s in m["textures"]), None)
                if not slot: why["no tex " + m["shader"]] += 1; continue
                if m["queue"] > 2500: why["clear " + m["shader"]] += 1; continue
                tx, sc, of = m["textures"][slot]
                try: q = {"mesh": lists.mesh(mesh, UV), "piece": piece, "at": rounded([x * (.12 if 4 <= i < 8 else 1) for i, x in enumerate(times(S.AROUND, at))]), "texture": [lists.texture(tx), *rounded((*sc, *of))]}
                except Exception as e: why[repr(e)[:50]] += 1; continue
                out.append(q); why["ok " + m["shader"]] += 1
        frames[n] = out; print("BOARD", n, len(out), dict(why))
    d = {"servers": game.servers, "frames": {n: {"normal": {"parts": [{"mesh": q["mesh"], "piece": q["piece"], "at": q["at"], "paint": "plain", "textures": [q["texture"]], "colors": []} for q in s], "texts": {}}} for n, s in frames.items()}, "textures": lists.textures, "meshes": lists.meshes, "fonts": lists.fonts, "pieces": lists.pieces, "files": lists.files}
    pathlib.Path("/tmp/cache/all.json").write_text(json.dumps(d)); print("SIZE", pathlib.Path("/tmp/cache/all.json").stat().st_size)
    p = Painter("/tmp/cache/all.json", (480, 360), (-8, 8, -2.7, 9.3))
    for n in frames:
        try: p.frame({"kind": n, "has": set(), "classes": ["NEUTRAL"], "art": None, "texts": {}, "rarity": "COMMON"}); im = Image.fromarray(np.asarray(p.shot()).astype(np.uint8)).convert("RGB")
        except Exception as e: print("NOPE", n, repr(e)[:200]); continue
        ImageDraw.Draw(im).text((4, 4), n, (255, 255, 255)); ims.append(im)
    for k in range(0, len(ims), 20):
        sheet = Image.new("RGB", (5 * 482, (len(ims[k:k + 20]) + 4) // 5 * 362))
        for i, im in enumerate(ims[k:k + 20]): sheet.paste(im, (i % 5 * 482, i // 5 * 362))
        shot(f"corner{k // 20}", sheet, 78)
def waits(game, reader, parts):
    """Entrances in which something goes on once a sound is over: when does it, and when is the minion there?"""
    import entrances as E, entrance_show as W, spell_effects as C
    from card_links import read_tables
    T = read_tables(reader.one("dbf.unity3d")); makes = E.Entrances(parts, reader.unity); lens = {}
    cards = {n: c for c, n in parts.cards.items() if c in T.collectible}; wanted = {}
    for _, found in reader.many("Card definitions", set(cards), parts.where, E.summons_in):
        for n, e in found.items(): wanted.setdefault(e, []).append(cards[n])
    class L(dict):
        def __contains__(s, c):
            if MODE == "guess": return False
            if c not in lens:
                try: t = parts.numbered(c, "AudioClip"); lens[c] = parts.tree(t)["m_Length"]; NAMES[c] = parts.tree(t)["m_Name"]
                except Exception as x: lens[c] = None; NAMES[c] = repr(x)[:60]
            return lens[c] is not None
        def __getitem__(s, c): return 0 if MODE == "now" else lens[c]
    NAMES = {}
    old = W.Stage.__init__
    def init(self, show, things, beside): old(self, show, things, beside); self.lengths = L()
    W.Stage.__init__ = init; asked = []
    lasts = C.Cast.lasts
    def spy(self, key, name, given, variables):
        out = lasts(self, key, name, given, variables)
        if name == "AudioPlaythroughAction": asked.append((given.get("m_FinishedEvent"), self.sound(key, given, variables)[1][:1]))
        return out
    C.Cast.lasts = spy
    for e, ids in wanted.items():
        thing = parts.numbered(e, "GameObject")
        if not thing: continue
        rows = []
        try:
            inner = makes.of_a_hero(thing) or thing
            for MODE in ("guess", "now", "real"):
                globals()["MODE"] = MODE; asked.clear(); show = W.Show(parts, inner); own = show.lands; show.actor.rests = None
                away = [t for t in W.moments(6) if not W.is_close(show.actor.at(t), W.NOWHERE)]
                rows.append((MODE, round(own, 2), round(max(away, default=0) + .017, 2), [round(s[0], 2) for s in show.shakes], sorted({round(h.at, 2) for h in show.stage.heard}), len(show.stage.guessed)))
            a = sorted({(x, NAMES.get(c[0]) if c else None, c and lens.get(c[0]) and round(lens[c[0]], 2)) for x, c in asked}, key=str)
            if rows[0][1:5] != rows[1][1:5] or rows[0][1:5] != rows[2][1:5]: print("WAIT", ids[0], "HERO" if inner != thing else "", rows, a)
        except Exception: print("BAD", ids); traceback.print_exc(file=sys.stdout, limit=-1)
    print("DONE", len(wanted))
def portraits(game, reader, parts):
    from card_links import read_tables, number
    from unity_file import UnityFile
    from game_files import check, unpack
    T = read_tables(reader.one("dbf.unity3d")); cards = {n: c for c, n in parts.cards.items()}
    for want in ("ICC_834", "ICC_831", "TLC_522", "RLK_071", "ICC_833", "AV_200"):
        try:
            name, place = parts.numbered(parts.cards[want], "GameObject"); f = parts.file(name)
            for c in f.tree(place)["m_Component"]:
                p = c["component"]["m_PathID"]
                if f.kind(p) != "MonoBehaviour": continue
                t = f.tree(p)
                for k, v in t.items():
                    if "ortrait" in k or "exture" in k:
                        n = number(v) if isinstance(v, str) else None; q = n and parts.numbered(n); print("DEF", want, k, v, q and parts.tree(q).get("m_Name"), q and parts.kind(q))
        except Exception: print("BAD", want); traceback.print_exc(file=sys.stdout, limit=-1)
def look(game, reader, parts):
    """The boards from the list, near and far, how much they load, and Garrosh."""
    from app_like import Painter
    lists = Lists(parts, reader.unity)
    sets = {of: about["board"] for of, about in json.loads(G.SETS_FILE.read_text()).items() if "board" in about}
    tables = reader.one("dbf.unity3d"); rows = next(rows for table in tables.scripts({"BOARD"}) for rows in table.values() if isinstance(rows, list))
    seats = G.seats_of(parts, lists, G.boards_of(parts, rows, sets)); print("SEATS", len(seats), len(json.dumps(seats)))
    size = lambda place: place[1] if len(place) > 1 else 0
    for n, s in seats.items():
        for name, (l, r, b, t) in (("hero", (-3.2, 3.2, -3.6, 5.4)), ("weapon", (-5.1, 1.3, -3.6, 5.4)), ("all", (-8.5, 8.5, -6, 9.6))):
            q = [x for x in s if x["box"][0] < r and x["box"][1] > l and x["box"][2] < t and x["box"][3] > b]
            tx = {x["texture"][0] for x in q}; ms = {x["mesh"] for x in q}; pc = {k for m in ms for k in (lists.meshes[m]["points"][0], lists.meshes[m]["corners"][0])}
            print("LOAD", n, name, len(q), "textures", len(tx), "MB on chip", round(sum(lists.textures[k][1] * lists.textures[k][2] * 4 * 4 / 3 for k in tx) / 1e6), "MB load", round((sum(lists.textures[k][7] for k in tx) + sum(lists.pieces[k][2] for k in pc)) / 1e6, 1))
    d = {"servers": game.servers, "frames": {}, "textures": lists.textures, "meshes": lists.meshes, "fonts": lists.fonts, "pieces": lists.pieces, "files": lists.files}
    for n, s in seats.items(): d["frames"][n] = {"normal": {"parts": [{"mesh": q["mesh"], "piece": q["piece"], "at": q["at"], "paint": "plain", "textures": [q["texture"]], "colors": []} for q in s], "texts": {}}}
    pathlib.Path("/tmp/cache/wide.json").write_text(json.dumps(d))
    for tag, size, box, names in (("far", (850, 780), (-8.5, 8.5, -6, 9.6), ("ICC", "ALT", "STW", "TOY")), ("near", (240, 336), (-3.2, 3.2, -3.6, 5.36), list(seats)), ("weapon", (240, 336), (-5.11, 1.29, -3.6, 5.36), list(seats))):
        p = Painter("/tmp/cache/wide.json", size, box); ims = []
        for n in names:
            if n not in seats: continue
            p.frame({"kind": n, "has": set(), "classes": ["NEUTRAL"], "art": None, "texts": {}, "rarity": "COMMON"}); im = Image.fromarray(np.asarray(p.shot()).astype(np.uint8)).convert("RGB"); ImageDraw.Draw(im).text((4, 4), n, (255, 255, 255)); ims.append(im)
        w = 2 if tag == "far" else 9; sheet = Image.new("RGB", (w * size[0], (len(ims) + w - 1) // w * size[1]))
        for i, im in enumerate(ims): sheet.paste(im, (i % w * size[0], i // w * size[1]))
        shot(tag, sheet, 78)
def garrosh(game, reader, parts):
    import entrances as E
    out = pathlib.Path("/tmp/cache/e"); out.mkdir(exist_ok=True)
    found = E.read_entrances(game, out, ("CORE_ICC_834", "ICC_834", "EX1_323", "GIL_504", "BOT_238", "ICC_831", "CORE_ICC_831", "CFM_621"))
    print("FOUND", found)
    for c, n in found["cards"].items():
        e = json.loads((out / f"{n}.json").read_text()); print("ENT", c, n, e["lands"], e["length"], len(e["textures"]), [t[1:4] for t in e["textures"]][:8])
def spells(game, reader, parts):
    """Which spells change when nobody waits for a sound that tells nothing."""
    import spell_effects as C, game_sounds as S2
    from card_links import read_tables
    T = read_tables(reader.one("dbf.unity3d")); cards = {c: n for c, n in parts.cards.items() if c in T.collectible}; defs = {}
    for _, found in reader.many("Card definitions", set(cards.values()), parts.where, S2.definitions_in): defs |= found
    eff = {c: defs[n][1] for c, n in cards.items() if n in defs}; eff = {c: e for c, e in eff.items() if e and c in T.spells}
    things, roots = C.load(reader, parts, eff.values()); lens = {}
    for _, (first, found, lasts) in reader.many("Sounds", C.clips_of(things), parts.where, S2.clips_in): lens |= lasts
    new = {e: C.cast(things, k, parts.beside, lens) for e, k in roots.items()}; old_lasts = C.Cast.lasts
    def before(self, key, name, given, variables):
        if name == "AudioPlaythroughAction": given = given | {"m_FinishedEvent": given.get("m_FinishedEvent") or "FINISHED"}
        return old_lasts(self, key, name, given, variables)
    C.Cast.lasts = before; old = {e: C.cast(things, k, parts.beside, lens) for e, k in roots.items()}; n = 0
    for c, e in eff.items():
        if new.get(e) != old.get(e): n += 1; print("SPELL", c, "OLD", [(r[1], r[3:], round(lens.get(r[0], 0), 1)) for r in old[e]], "NEW", [(r[1], r[3:], round(lens.get(r[0], 0), 1)) for r in new[e]])
    print("SPELLS", n, "of", len(eff))
def golden_heroes(game, reader, parts):
    """Prefabs of heroes in the files of the known ones."""
    names = {parts.where.get(v) for p in G.PREFABS.values() for v in p.values()}; print("FILES", names); hits = {}
    for name in names:
        f = parts.file(name)
        for number, place in f.inside.items():
            if f.kind(place) != "GameObject": continue
            n = f.tree(place)["m_Name"]
            if re.search("hero", n, re.I): hits[number] = n
    for k, n in sorted(hits.items(), key=lambda x: x[1]): print("HERO?", k, n)
    known = set(G.PREFABS["SKIN"].values())
    for k, n in sorted(hits.items(), key=lambda x: x[1]):
        if not (k in known or re.search("premium|golden|skin", n, re.I)) or re.search("fx|glow|spell|summon|button|picker|tray", n, re.I): continue
        try:
            gather = G.Gatherer(parts); tree = gather.tree(parts.numbered(k, "GameObject")); print("TREE", k, n)
            def walk(node, at):
                from card_frames import times
                here = times(at, node["at"]); yield node, here
                for b in node["below"]: yield from walk(b, here)
            for node, at in walk(tree, G.NOWHERE):
                if node["drawn"] and node["mesh"]:
                    ms = [gather.materials.get(m, {}) if m else {} for m in node["materials"]]
                    print("   ", node["active"], node["name"], "|", parts.tree(node["mesh"])["m_Name"] if node["mesh"][0] in parts._files or True else "?", "|", [m.get("name") or m.get("shader") for m in ms], [round(x, 2) for x in at[3::4]])
        except Exception as e: print("NO", n, repr(e)[:200])
def golden2(game, reader, parts):
    ids = {"skin": "ed2af57fa6b571741ab047c2c3e0e663", "play": "42cbbd2c4969afb46b3887bb628de19d", "display": "507dfb15a6ef5f14896a2d3e6b3dbd11"}
    for tag, k in ids.items():
        name, root = parts.numbered(k, "GameObject"); f = parts.file(name); seen = set()
        def go(place, depth):
            if place in seen or depth > 7: return
            seen.add(place); t = f.tree(place)
            for c in t["m_Component"]:
                q = c["component"]["m_PathID"]; kind = f.kind(q)
                if kind is None: continue
                x = f.tree(q)
                if kind == "MeshRenderer":
                    for m in x["m_Materials"]:
                        mk = parts.follow(name, m)
                        if mk: mt = parts.tree(mk); print(tag, "MESH", t["m_IsActive"], t["m_Name"], mt["m_Name"], [(a, parts.tree(parts.follow(mk[0], b["m_Texture"]))["m_Name"]) for a, b in mt["m_SavedProperties"]["m_TexEnvs"] if b["m_Texture"]["m_PathID"]][:5])
                if kind == "MonoBehaviour":
                    for a, b in x.items():
                        if re.search("premium|gold|frame|portrait", a, re.I):
                            r = b if not isinstance(b, dict) or "m_PathID" not in b else (parts.follow(name, b) and parts.tree(parts.follow(name, b)).get("m_Name", "?")); print(tag, "FIELD", t["m_Name"], a, str(r)[:160])
                if kind in ("Transform", "RectTransform"):
                    for ch in x["m_Children"]:
                        o = f.owner(ch["m_PathID"])
                        if o: go(o, depth + 1)
        go(root, 0)
    # A golden hero's own definition
    for c in ("HERO_01", "HERO_08", "HERO_10", "HERO_10a", "HERO_01a"):
        n = parts.cards.get(c)
        if not n: print("NOCARD", c); continue
        name, place = parts.numbered(n, "GameObject"); f = parts.file(name)
        for comp in f.tree(place)["m_Component"]:
            q = comp["component"]["m_PathID"]
            if f.kind(q) == "MonoBehaviour": print("DEF", c, {a: b for a, b in f.tree(q).items() if re.search("premium|gold|frame|material|actor", a, re.I) and b})
def main():
    sys.stdout.reconfigure(line_buffering=True)
    game = Game(); reader = Reader(game); parts = Parts(game, reader)
    for what in (golden2,):
        try: what(game, reader, parts)
        except Exception: traceback.print_exc(file=sys.stdout)
if __name__ == "__main__": main()
