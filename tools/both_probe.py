"""Scratch: what the new tools say about diamond cards that the old ones didn't"""
import json, pathlib, subprocess, sys
HERE = pathlib.Path(__file__).parent
CARDS = "EDR_000 RLK_713 EDR_853 TLC_106".split()
def main():
    for folder in ("old", "."):
        r = subprocess.run([sys.executable, str(HERE / "one_version.py"), str(HERE / folder), f"/tmp/{'new' if folder == '.' else 'old'}.json", *CARDS], capture_output=True, text=True); print("RAN", folder, r.returncode, r.stderr[-1500:])
    old, new = (json.load(open(f"/tmp/{n}.json")) for n in ("old", "new"))
    tex = lambda d, p: json.dumps({k: ({**v, "texture": d["textures"][v["texture"]][:4]} if isinstance(v, dict) and "texture" in v else v) for k, v in p.items()}, sort_keys=True)
    for card in CARDS:
        a, b = (d["models"][d["cards"][card]]["things"] for d in (old, new)); print("CARD", card, len(a), len(b))
        ka, kb = ({(t["about"][0], t["about"][1], t["piece"]): t for t in x} for x in (a, b))
        for k in {**ka, **kb}:
            t, u = ka.get(k), kb.get(k)
            if not t or not u: print("ONLY", "old" if t else "new", k, (t or u)["about"][2], json.dumps((t or u)["paint"])[:300]); continue
            same = tex(old, t["paint"]) == tex(new, u["paint"]) and all(t.get(x) == u.get(x) for x in ("blend", "cull", "flat", "q", "when"))
            if not same:
                print("DIFFERS", k, u["about"][2], u["about"][3]); print("  OLD", t.get("blend"), t.get("cull"), t.get("flat"), tex(old, t["paint"])[:900]); print("  NEW", u.get("blend"), u.get("cull"), u.get("flat"), tex(new, u["paint"])[:900]); print("  MADE", json.dumps(u["about"][4])[:1500], json.dumps(u["about"][5])[:600], json.dumps(u["about"][6])[:500])
