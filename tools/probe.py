"""Scratch: where heroes and weapons lie on a board."""
import re, sys, json, traceback
from board import *
import game_frames as G
WANT = {"STW": "f9e7857518f178f469f1e0b3bcf72fb3", "NAX": "75a741c7a6b9a2c48b505a808bf0f528", "TTN": "561434872abcf8e4cb94a43b01e99f87", "CATA": "e6c29e94d79a55344976d99587f78fbd"}
if __name__ == '__main__':
    sys.stdout.reconfigure(line_buffering=True)
    D = Dia(); B = Board(D, (1300, 975))
    try:
        rows = next(rows for table in G.Tables(D.game).scripts({"BOARD"}) for rows in table.values() if isinstance(rows, list)) if hasattr(G, "Tables") else []
        print("ROW", json.dumps([r for r in rows if "STW" in str(r)][:2], default=str)[:1500])
    except Exception: traceback.print_exc(file=sys.stdout)
    for name, ref in WANT.items():
        try:
            n = D.nodes(ref); T = B.things(n); print("BOARD", name, len(n), "nodes", len(T), "things")
            shot(f"board-{name}", B.draw(T, (-7.75, -4.7, 8.0, 6.0)), 80)
            shot(f"mine-{name}", B.draw(T, (-7.77, -8.0, 4.4, 3.3)))
            shot(f"theirs-{name}", B.draw(T, (-7.77, -1.6, 4.4, 3.3)))
            K = lambda t: any(w in t["n"]["path"] for w in ("PlaySurface", "HeroTray", "HeroBackPlate", "_Frame", "EnemyTray", "FRAME")) and not t["q"]["shader"]["name"].startswith("Hero/Glow")
            shot(f"plain-{name}", B.draw(T, (-7.77, -8.0, 4.4, 3.3), K))
            for t in T:
                if K(t): q = t["q"]; print("  THING", t["n"]["path"][-60:], t["w"].min(0).round(2).tolist(), t["w"].max(0).round(2).tolist(), q["shader"]["name"], q["queue"], {k: (D.tex(v[0])["name"], D.tex(v[0])["size"], v[1], v[2]) for k, v in q["tex"].items()}, q["c"], q["f"], t["m"]["n"])
        except Exception: traceback.print_exc(file=sys.stdout)
