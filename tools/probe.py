"""Scratch: where a hero and a weapon lie on the board, and how well minions can be seen."""
import json, traceback, numpy as np
import game_frames as G, survey_probe as S, survey_seen, token_like
from card_frames import NOWHERE, matrix, walk as each, purposes, everything
from dia import shot, trs
from game_files import Game
from game_parts import Parts
from model_motion import Clip
from unity_file import Reader
from PIL import Image
def main():
    game = Game(); reader = Reader(game); P = S.P = Parts(game, reader)
    hero = None
    f0 = P.file(P.where.get("71f767d4f10681a45ac853936d1db800") or P.where.get("23b7de16184fa8042bf6b734e7ca4d60"))
    for n, places in f0.together.items():
        for p in places:
            if f0.kind(p) == "GameObject" and f0.tree(p)["m_Name"] in ("Card_Play_Hero", "Card_Hero_Skin", "Card_Play_Weapon", "Card_InPlay_Hero"): print("PREFAB", n, f0.tree(p)["m_Name"]); hero = n if f0.tree(p)["m_Name"] == "Card_Play_Hero" else hero
    for label, guid in (("HERO", hero), ("SKIN", "ed2af57fa6b571741ab047c2c3e0e663"), ("WEAPON", "71f767d4f10681a45ac853936d1db800"), ("TOKEN", "23b7de16184fa8042bf6b734e7ca4d60")):
        try:
            g = G.Gatherer(P); tree = g.tree(P.numbered(guid, "GameObject"), NOWHERE); cond, _ = purposes(tree)
            for node, at, only, drawn in each(tree, cond):
                if not node["mesh"]: continue
                m = np.array(at).reshape(3, 4); b = {"m_Center": dict(x=0, y=0, z=0), "m_Extent": dict(x=.5, y=.5, z=0)} if node["mesh"] == "quad" else P.tree(node["mesh"])["m_LocalAABB"]
                c, e = (np.array([b[k][a] for a in "xyz"]) for k in ("m_Center", "m_Extent")); mid = m[:, :3] @ c + m[:, 3]; ext = np.abs(m[:, :3]) @ e
                print("PART", label, node["name"], "drawn", drawn, only, "x", np.round([mid[0] - ext[0], mid[0] + ext[0]], 3).tolist(), "z", np.round([mid[2] - ext[2], mid[2] + ext[2]], 3).tolist(), "y", np.round([mid[1] - ext[1], mid[1] + ext[1]], 3).tolist(), [g.materials[q]["shader"] for q in node["materials"] if q in g.materials], [(P.tree(t[0])["m_Name"] if t[0] else None) for q in node["materials"] if q in g.materials for t in g.materials[q]["textures"].values()][:4])
        except Exception: traceback.print_exc()
    name, root = P.numbered("71f767d4f10681a45ac853936d1db800", "GameObject"); f = P.file(name); nodes = []; S.walk(f, root, nodes)
    for path, place, t in nodes:
        for c in t["m_Component"]:
            i = c["component"]["m_PathID"]
            if f.kind(i) == "Animation":
                for a in f.tree(i)["m_Animations"]:
                    clip = P.follow(name, a)
                    if not clip: continue
                    tr = P.tree(clip); print("CLIP", path, tr["m_Name"], "legacy", tr.get("m_Legacy"), "rate", tr.get("m_SampleRate"), "wrap", tr.get("m_WrapMode"))
                    for kind in ("m_PositionCurves", "m_EulerCurves", "m_RotationCurves", "m_ScaleCurves", "m_FloatCurves"):
                        for q in tr.get(kind, []): print("  ", kind, q.get("path"), q.get("attribute"), [(round(k["time"], 3), {a: round(v, 3) for a, v in k["value"].items()} if isinstance(k["value"], dict) else round(k["value"], 3)) for k in q["curve"]["m_Curve"]][:16])
                    for e in tr.get("m_Events", []): print("   EVENT", e["time"], e["functionName"], e.get("data"))
            if f.kind(i) == "Transform" and ("Sheathe" in path or "Attack" in path or "Health" in path or path.endswith("Mesh") or path == "/RootObject"):
                q = f.tree(i); print("PLACE", path, t["m_IsActive"], {k: [round(v, 4) for v in q[k].values()] for k in ("m_LocalPosition", "m_LocalRotation", "m_LocalScale")})
    try:
        tokens = token_like.Tokens(token_like.make(game, reader, P, "/tmp/cache/weapon-frame.json", "71f767d4f10681a45ac853936d1db800", "BLADE"), 420); o = Image.new("RGB", (1260, 485), (120, 90, 50))
        print("BLADE", json.dumps(json.load(open("/tmp/cache/weapon-frame.json"))["frames"])[:6000])
        for k, c in enumerate(("EX1_411", "CS2_106", "DMF_521")):
            im = Image.fromarray(np.asarray(tokens.picture(c, 3, 2, elite=k == 2, kind="BLADE"))); o.paste(im, (k * 420, 0), im)
        shot("blade", o, 85)
    except Exception: traceback.print_exc()
    try:
        import entr_like, io, gzip
        for n, which in (("eee6d286a5", (13, 12)), ("24c79e972a", (0,))):
            s = entr_like.Shower(size=(80, 92)); d = survey_seen.get(f"entrances-8/{n}.json.gz"); open("/tmp/x.json", "w").write(json.dumps(d)); s.load("/tmp/x.json")
            for w in which:
                t = s.texture(w); a = np.frombuffer(t.read(), "u1").reshape(t.height, t.width, 4); print("TEXTURE", n, w, a.shape, "mean", a.reshape(-1, 4).mean(0).round(1), "corner", a[4, 4], a[-5, 4], a[-5, -5], "middle", a[t.height // 2, t.width // 2], "zero share", (a < 3).mean((0, 1)).round(3)); shot(f"tex{n[:3]}{w}", Image.fromarray(np.hstack([a[::-1, :, :3], np.repeat(a[::-1, :, 3:], 3, 2)])), 85)
    except Exception: traceback.print_exc()
    survey_seen.main()
if __name__ == "__main__":
    try: main()
    except Exception: traceback.print_exc()
