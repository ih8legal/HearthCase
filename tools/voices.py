"""Scratch: how good automatic transcripts are, measured with the lines whose text the game has."""
import collections, csv, gzip, io, json, pathlib, random, re, time, traceback, urllib.request
import numpy as np
from card_links import read_tables
from game_files import Game, check, unpack
from game_parts import Parts
from game_sounds import definitions_in, prefabs_in
from unity_file import Reader, UnityFile
from wordfreq import zipf_frequency
from rapidfuzz import fuzz, process
from rapidfuzz.distance import Levenshtein
import jellyfish
UA = {"User-Agent": "HearthCase/0.1 (+https://github.com/ih8legal/HearthCase)"}
def get(u): return urllib.request.urlopen(urllib.request.Request(u, headers=UA), timeout=120).read()
def words(t): return re.findall(r"[a-z0-9']+", re.sub(r"<[^>]*>", "", t).lower().replace("’", "'").replace("-", " "))
def bare(ws): return [w.replace("'", "") for w in ws]
def errors(truth, said):
    a, b = bare(words(truth)), bare(words(said)); return Levenshtein.distance(a, b), len(a)
def audio_in(job):
    file, stored, wanted, unity = job
    import UnityPy, UnityPy.config
    UnityPy.config.FALLBACK_UNITY_VERSION = unity; out = {}
    for o in UnityPy.load(check(file, unpack(stored))).objects:
        if o.type.name == "AudioClip":
            c = o.read()
            if c.m_Name in job_names():
                try:
                    for d in c.samples.values(): out[c.m_Name] = d; break
                except Exception as e: out[c.m_Name] = repr(e)
    return out
def decode_audio(b):
    import wave
    w = wave.open(b); n, width, rate = w.getnchannels(), w.getsampwidth(), w.getframerate(); raw = w.readframes(w.getnframes())
    a = np.frombuffer(raw, {2: '<i2', 4: '<i4'}[width]).astype(np.float32) / (1 << (8 * width - 1)); a = a.reshape(-1, n).mean(axis=1)
    k = max(1, int(rate / 16000)); a = np.convolve(a, np.ones(k) / k, 'same') if k > 1 else a
    return np.interp(np.arange(0, len(a), rate / 16000), np.arange(len(a)), a).astype(np.float32)
def job_names(): return json.loads(pathlib.Path("/tmp/names.json").read_text())
def main():
    t0 = time.time(); random.seed(7); g = Game(); r = Reader(g); parts = Parts(g, r); strings = {}
    for f in g.files:
        if f[0].endswith("_AUDIO.txt"):
            for line in g.read(f).decode("utf-8-sig", "replace").splitlines():
                p = line.split("\t")
                if len(p) > 1 and "VO_" in p[0] and p[1].strip(): strings[re.sub(r"^.*?(VO_)", r"\1", p[0]).lower()] = p[1].strip()
    cards = json.loads(get("https://api.hearthstonejson.com/v1/latest/enUS/cards.json")); by = {c["id"]: c for c in cards}
    # Names: from the cards, and from World of Warcraft's own tables
    names = collections.Counter()
    for c in cards:
        for k in ("name", "text", "flavor"):
            for w in re.findall(r"[A-Z][A-Za-z']+", re.sub(r"<[^>]*>", " ", c.get(k) or "")): names[w] += 1
    print("FROM CARDS", len(names))
    for table, cols in (("AreaTable", ("AreaName_lang",)), ("Faction", ("Name_lang",)), ("JournalEncounter", ("Name_lang",)), ("Map", ("MapName_lang",)), ("ChrRaces", ("Name_lang",)), ("JournalEncounterCreature", ("Name_lang",)), ("QuestLine", ("Name_lang",)), ("ItemSet", ("Name_lang",))):
        try:
            rows = list(csv.DictReader(io.StringIO(get(f"https://wago.tools/db2/{table}/csv").decode("utf-8", "replace")))); n = len(names)
            for row in rows:
                for k in cols:
                    for w in re.findall(r"[A-Z][A-Za-z']+", row.get(k) or ""): names[w] += 1
            print("TABLE", table, len(rows), "rows", len(names) - n, "new", list(rows[0])[:4] if rows else "")
        except Exception as e: print("TABLE", table, repr(e)[:200])
    odd = {}
    for w in names:
        k = re.sub(r"'s$", "", w)
        if len(k) > 3 and zipf_frequency(k.lower(), "en") < 2.6: odd.setdefault(k.lower().replace("'", ""), k)
    print("ODD NAMES", len(odd), random.sample(sorted(odd.values()), 40))
    rows = json.load(gzip.open("tools/our_rows.json.gz", "rt")); pool = {"minion": [], "hero names": [], "hero": [], "unknown": []}; seen = set()
    for card, kind, group, label, clips in rows:
        for c in clips:
            if "VO_" not in c or c in seen or "ANNOUNCER" in c.upper(): continue
            seen.add(c); text = strings.get(c.lower())
            if text and len(words(text)) < 2 and kind == "HERO": continue
            if not text: pool["unknown"].append((card, label, c, None)) if kind == "MINION" and label in ("Play", "Attack") and by.get(card, {}).get("rarity") == "LEGENDARY" else None
            elif kind != "HERO": pool["minion"].append((card, label, c, text))
            else: pool["hero names" if any(w in odd for w in bare(words(text))) else "hero"].append((card, label, c, text))
    print("POOL", {k: len(v) for k, v in pool.items()}); take = []
    for k, n in (("minion", 90), ("hero names", 110), ("hero", 70), ("unknown", 60)): take += [(k, *x) for x in random.sample(pool[k], min(n, len(pool[k])))]
    pathlib.Path("/tmp/names.json").write_text(json.dumps(sorted({x[3] for x in take})))
    own = {n: c for c, n in parts.cards.items() if c in {x[1] for x in take}}; prefabs = set()
    for _, found in r.many("Definitions", set(own), parts.where, definitions_in): prefabs |= {p for moments, _ in found.values() for _, p in moments}
    clips = set()
    for _, found in r.many("Prefabs", prefabs, parts.where, prefabs_in): clips |= {c for _, lines, _ in found.values() for line in lines for c in line[0]}
    sound = {}
    for _, found in r.many("Sounds", clips, parts.where, audio_in): sound |= found
    bad = {k: v for k, v in sound.items() if isinstance(v, str)}; sound = {k: v for k, v in sound.items() if not isinstance(v, str)}
    print("SOUNDS", len(sound), "of", len({x[3] for x in take}), "bad", list(bad.items())[:3], round(time.time() - t0), "s")
    from faster_whisper import WhisperModel
    heard = {c: decode_audio(io.BytesIO(d)) for c, d in sound.items()}; take = [x for x in take if x[3] in heard]; print("SECONDS", round(sum(len(a) for a in heard.values()) / 16000))
    def hint(card):
        c = by.get(card, {}); extra = [w for w in re.findall(r"[A-Z][A-Za-z']+", re.sub(r"<[^>]*>", " ", (c.get("text") or "") + " " + (c.get("flavor") or ""))) if w.lower().replace("'", "") in odd]
        return f"World of Warcraft, Hearthstone. {c.get('name', '')}. " + ", ".join(dict.fromkeys(extra))
    out = collections.defaultdict(dict); runs = (("turbo", "large-v3-turbo", False), ("turbo+name", "large-v3-turbo", True), ("medium+name", "medium.en", True)); model = last = None
    for run, which, hinted in runs:
        t = time.time()
        if which != last: model, last = WhisperModel(which, device="cpu", compute_type="int8", cpu_threads=4), which
        for x in take:
            if x[3] in out[run]: continue
            segments, info = model.transcribe(heard[x[3]], language="en", beam_size=5, initial_prompt=hint(x[1]) if hinted else None, condition_on_previous_text=False, vad_filter=False)
            segments = list(segments); out[run][x[3]] = (" ".join(s.text.strip() for s in segments), min((s.avg_logprob for s in segments), default=-9), max((s.no_speech_prob for s in segments), default=1))
        print("RUN", run, round(time.time() - t), "s for", len(out[run]), flush=True)
    keys = sorted(odd); codes = collections.defaultdict(list)
    for k in keys: codes[jellyfish.metaphone(k)].append(k)
    def mended(text, card):
        near = [w.lower().replace("'", "") for w in re.findall(r"[A-Za-z']+", hint(card))[3:]]
        def one(m):
            w = m[0]; k = w.lower().replace("'", ""); s = ""
            if k.endswith("s") and "'" in w[-2:]: k, s = k[:-1], "'s"
            if len(k) < 4 or k in odd or zipf_frequency(k, "en") >= 2.6: return odd[k] + s if k in odd and len(k) > 3 and zipf_frequency(k, "en") < 1.5 else w
            best = process.extractOne(k, near, scorer=fuzz.ratio) if near else None
            if not best or best[1] < 72: same = codes.get(jellyfish.metaphone(k), []); best = process.extractOne(k, same or keys, scorer=fuzz.ratio)
            return odd[best[0]] + s if best and best[1] >= (76 if jellyfish.metaphone(best[0]) == jellyfish.metaphone(k) else 84) and best[0] in odd else w
        return re.sub(r"[A-Za-z][A-Za-z']*", one, text)
    for run in ("turbo+name", "medium+name"):
        cards_of = {x[3]: x[1] for x in take}; out[run + "+wow"] = {c: (mended(v[0], cards_of[c]), *v[1:]) for c, v in out[run].items()}
    for k in ("minion", "hero names", "hero"):
        part = [x for x in take if x[0] == k]
        for run in out:
            e = [errors(x[4], out[run][x[3]][0]) for x in part]; hits = total = 0
            for x in part:
                said = set(bare(words(out[run][x[3]][0])))
                for w in bare(words(x[4])):
                    if w in odd: total += 1; hits += w in said
            print("SCORE", k, run, "words wrong", round(100 * sum(a for a, _ in e) / max(1, sum(b for _, b in e)), 1), "% lines all right", sum(not a for a, _ in e), "of", len(e), "names", hits, "of", total)
    known = [x for x in take if x[4]]
    a, b = out["turbo+name+wow"], out["medium+name+wow"]
    for what, part in (("AGREE", [x for x in known if not errors(a[x[3]][0], b[x[3]][0])[0]]), ("DIFFER", [x for x in known if errors(a[x[3]][0], b[x[3]][0])[0]])):
        e = [errors(x[4], a[x[3]][0]) for x in part]; print(what, len(part), "lines all right", sum(not n for n, _ in e), "words wrong", round(100 * sum(n for n, _ in e) / max(1, sum(m for _, m in e)), 1), "%")
    u = [x for x in take if x[0] == "unknown"]; print("UNKNOWN agree", sum(not errors(a[x[3]][0], b[x[3]][0])[0] for x in u), "of", len(u))
    for x in take: print("LINE", x[0], "|", by.get(x[1], {}).get("name"), "|", x[2], "| TRUE", x[4], "| PLAIN", out["turbo"][x[3]][0], "| NAME", out["turbo+name"][x[3]][0], "| WOW", a[x[3]][0], "| MEDIUM", b[x[3]][0], "|", round(out["turbo+name"][x[3]][1], 2))
main()
