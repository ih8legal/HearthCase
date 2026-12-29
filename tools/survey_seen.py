"""Scratch: how well a minion can be seen after it has landed, in every published entrance."""
import gzip, io, json, multiprocessing, pathlib, sys, time, traceback, urllib.request
import numpy as np
BASE = "https://raw.githubusercontent.com/ih8legal/HearthCase/card-list/"
def get(p):
    for go in range(5):
        try: return json.load(gzip.open(io.BytesIO(urllib.request.urlopen(BASE + p, timeout=60).read())))
        except OSError: time.sleep(1 + go)
AFTER = (.3, .7, 1.1, 1.6, 2.2)
def work(job):
    k, names = job; import entr_like
    out = pathlib.Path(f"/tmp/seen{k}"); out.mkdir(exist_ok=True); jobs = []; when = {}
    for n in names:
        d = get(f"entrances-8/{n}.json.gz"); (out / f"{n}.json").write_text(json.dumps(d)); when[n] = d["lands"], d["length"]; end = d["length"]
        jobs.append((out / f"{n}.json", out / f"{n}-played", ",".join(f"{min(d['lands'] + a, end - .02):.3f}" for a in AFTER)))
    import contextlib
    with contextlib.redirect_stdout(io.StringIO()): entr_like.play(jobs)
    s = entr_like.Shower(size=(80, 92), wide=2.7); s.view = (2 / 2.7, 0, 2 / 2.7 * 80 / 92, 0); rows = []
    yy, xx = np.mgrid[0:92, 0:80]; X = (xx - 39.5) / 40 * 1.35; Z = -(yy - 45.5) / 40 * 1.35; inner = (X / .5) ** 2 + (Z / .62) ** 2 < 1
    h, w = 300, 260; ty, tx = np.mgrid[0:h, 0:w]; shape = ((tx / w * 2.6 - 1.3) / .6) ** 2 + ((ty / h * 3 - 1.55) / .8) ** 2 < 1
    for path, played, _ in jobs:
        n = path.stem
        try:
            got = []
            for v in (255, 0):
                t = np.zeros((h, w, 4), "u1"); t[shape] = (v, v, v, 255)
                with contextlib.redirect_stdout(io.StringIO()): f = s.frames(path, str(played), token=t)
                got.append([np.asarray(p, "f4")[inner].mean(0) / 255 for _, p in f])
            rows.append((n, [round(float((a - b).mean()), 2) for a, b in zip(*got)], [round(float(b.mean()), 2) for b in got[1]]))
        except Exception as e: rows.append((n, repr(e)[:80], None))
    return rows
def main():
    index = get("index-8.json.gz"); by = {}
    for c in index["cards"]:
        if c.get("scene"): by.setdefault(c["scene"], []).append(c)
    done = set(pathlib.Path(__file__).with_name('seen_already.txt').read_text().split()); names = sorted(n for n in by if n not in done); t = time.time(); jobs = [(i, names[i:i + 14]) for i in range(0, len(names), 14)]
    with multiprocessing.get_context("spawn").Pool(2, maxtasksperchild=1) as pool:
        for rows in pool.imap_unordered(work, jobs):
            for n, v, b in rows: print("SEEN", n, json.dumps(v), json.dumps(b), by[n][0]["type"], by[n][0]["id"], by[n][0]["name"], flush=True)
    print("SEEN DONE", round(time.time() - t))
if __name__ == "__main__": main()
