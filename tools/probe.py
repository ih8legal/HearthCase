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
def main():
    sys.stdout.reconfigure(line_buffering=True)
    game = Game(); reader = Reader(game); parts = Parts(game, reader)
    for what in (corners,):
        try: what(game, reader, parts)
        except Exception: traceback.print_exc(file=sys.stdout)
if __name__ == "__main__": main()
