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
            for x in n:
                if re.search("hero|weapon|bone|slot|power|zone", x["name"], re.I): print("  NODE", x["path"][-90:], x["on"], x["m"][:3, 3].round(2).tolist(), x["kinds"])
            for x in n[0].get("scripts", []): print("  SCRIPT", json.dumps(x, default=str)[:1200])
            for t in T:
                lo, hi = t["w"].min(0), t["w"].max(0)
                main = t["q"]["tex"].get("_MainTex"); print("  THING", t["n"]["path"][-70:], "x", lo[0].round(1), hi[0].round(1), "y", lo[1].round(2), hi[1].round(2), "z", lo[2].round(1), hi[2].round(1), "|", t["q"]["name"], "|", t["q"]["shader"]["name"], t["queue"], main and (D.tex(main[0])["name"], D.tex(main[0])["size"]))
            shot(f"board-{name}", B.draw(T, (0., 0., 13., 9.75)))
            shot(f"near-{name}", B.draw(T, (0., -6., 5.2, 3.9)))
        except Exception: traceback.print_exc(file=sys.stdout)
