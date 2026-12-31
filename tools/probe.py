"""Scratch: where the game keeps what bosses say during a fight."""
import collections, concurrent.futures, json, re, time, urllib.request
from card_links import read_tables
from game_files import Game, check, unpack
from game_parts import Parts
from game_sounds import key_of, read_words
from unity_file import Reader
def clips(job):
    file, stored, unity = job
    import UnityPy, UnityPy.config, warnings; warnings.simplefilter("ignore"); UnityPy.config.FALLBACK_UNITY_VERSION = unity; out = []
    try:
        for o in UnityPy.load(check(file, unpack(stored))).objects:
            if o.type.name == "AudioClip": out.append(o.peek_name())
    except Exception as e: return file[0], file[2], repr(e)[:80]
    return file[0], file[2], out
def main():
    t = time.time(); g = Game(); r = Reader(g); parts = Parts(g, r)
    all_ = [f for f in g.files if f[0].endswith(".unity3d")]; pat = collections.defaultdict(lambda: [0, 0])
    for f in all_: k = re.sub(r"[0-9a-f]{6,}|\d+", "#", f[0].rsplit("/", 1)[-1]); pat[k][0] += 1; pat[k][1] += f[2]
    print("PATTERNS", len(pat), sorted(((k, n, round(b / 1e6)) for k, (n, b) in pat.items()), key=lambda x: -x[2])[:60])
    words = read_words([g.read(f).decode("utf-8-sig", "replace") for f in g.files if f[0].endswith("_AUDIO.txt")]); print("WORDS", len(words))
    cards = json.loads(urllib.request.urlopen(urllib.request.Request("https://api.hearthstonejson.com/v1/latest/enUS/cards.json", headers={"User-Agent": "HearthCase"})).read())
    todo = [f for f in all_ if re.search(r"sound|audio|vo|dialog|music", f[0].rsplit("/", 1)[-1], re.I)] or all_
    print("LOOK", len(todo), round(sum(f[2] for f in todo) / 1e6), "MB"); found = {}
    with concurrent.futures.ThreadPoolExecutor(8) as net, concurrent.futures.ProcessPoolExecutor(4) as cpu:
        for i in range(0, len(todo), 32):
            part = todo[i:i + 32]
            for name, size, got in cpu.map(clips, [(f, s, r.unity) for f, s in zip(part, net.map(g.download, part))]):
                if isinstance(got, str): print("BAD", name, got)
                elif got: found[name] = (size, got)
            if time.time() - t > 4200: print("STOP at", i); break
    print("DONE", round(time.time() - t), "s", len(found), "files with sounds,", round(sum(s for s, _ in found.values()) / 1e6), "MB", sum(len(c) for _, c in found.values()), "clips")
    names = {c for _, cs in found.values() for c in cs}; said = [c for c in names if key_of(c) in words]; print("WITH WORDS", len(said))
    ids = sorted(((c["id"], re.sub(r"[^a-z0-9]", "", c["id"].lower())) for c in cards), key=lambda x: -len(x[1])); npc = {c["id"]: c for c in cards if not c.get("collectible")}
    by = {}; short = {k: i for i, k in ids}
    for c in names:
        if "VO_" not in c: continue
        k = key_of(c)[2:]
        for n in range(min(len(k), 24), 5, -1):
            if k[:n] in short: by.setdefault(short[k[:n]], []).append(c); break
    boss = {i: v for i, v in by.items() if i in npc and npc[i].get("type") == "HERO"}; print("BOSSES", len(boss), "clips", sum(map(len, boss.values())), "with words", sum(key_of(c) in words for v in boss.values() for c in v))
    for i, v in list(boss.items())[::max(1, len(boss) // 40)]: print("  ", i, npc[i].get("name"), npc[i].get("set"), sorted(v)[:9])
    rest = [c for c in names if "VO_" in c and key_of(c) in words and not any(c in v for v in by.values())]; print("NOBODY", len(rest), sorted(rest)[::max(1, len(rest) // 80)][:80])
    where = collections.Counter(); 
    for n, (_, cs) in found.items():
        for c in cs:
            if key_of(c) in words: where[re.sub(r"[0-9a-f]{6,}|\d+", "#", n.rsplit("/", 1)[-1])] += 1
    print("WHERE", where.most_common(30))
main()
