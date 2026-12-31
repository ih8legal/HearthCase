"""Scratch: the game's texts for voices, what cards say about weapons, and which cards nobody can collect."""
import collections, gzip, json, pathlib, re, urllib.request
from card_links import read_definition, read_tables, number
from game_files import Game, check, unpack
from game_parts import Parts
from unity_file import Reader, UnityFile

def flat(node, path=""):
    if isinstance(node, dict):
        for k, v in node.items(): yield from flat(v, f"{path}.{k}")
    elif isinstance(node, list):
        for v in node: yield from flat(v, path + "[]")
    elif isinstance(node, str) and node: yield path, node

def job(j):
    file, stored, numbers, unity = j; things = UnityFile(check(file, unpack(stored)), unity); out = {}
    for n in numbers:
        if not things.inside.get(n): continue
        card = things.inside[n]; tree = next((t for t in things.parts(card) if "m_PlayEffectDef" in t), None)
        if tree: out[n] = (list(flat(tree)), read_definition(things, card), sorted(tree))
    return out

def main():
    g = Game(); r = Reader(g); parts = Parts(g, r)
    names = [f[0] for f in g.files]
    print("EXT", collections.Counter(n.rsplit(".", 1)[-1] for n in names).most_common(15))
    texts = [f for f in g.files if re.search(r"strings|\.txt$", f[0], re.I)]; print("TEXTS", [(f[0], f[2]) for f in texts][:60])
    strings = {}
    for f in texts:
        if not f[0].lower().endswith(".txt"): continue
        body = r_read(g, f).decode("utf-8-sig", "replace"); n = 0
        lines = body.splitlines()
        for line in lines:
            p = line.split("\t")
            if len(p) > 1 and p[1].strip(): strings[p[0]] = (p[1], f[0].rsplit("/", 1)[-1].rsplit("\\", 1)[-1]); n += 1
        print("FILE", f[0], n, "VO", sum("VO_" in l.split("\t")[0] for l in lines), lines[:3])
    vo = {k: v for k, v in strings.items() if "VO_" in k}; print("VOKEYS", len(vo), collections.Counter(v[1] for v in vo.values()), list(vo.items())[:25])
    low = {re.sub(r"^.*?(VO_)", r"\1", k).lower(): v for k, v in vo.items()}
    ours = json.load(gzip.open("tools/our_rows.json.gz", "rt")); clips = {c for row in ours for c in row[4] if "VO_" in c}
    hit = {c for c in clips if c.lower() in low}; print("CLIPS", len(clips), "with text", len(hit), sorted(hit)[:15], "without", sorted(clips - hit)[:15])
    by = collections.defaultdict(lambda: [0, 0])
    for _, kind, group, label, cs in ours:
        v = [c for c in cs if "VO_" in c]
        if v: by[(kind, label if len(label) < 14 else "…")][0] += 1; by[(kind, label if len(label) < 14 else "…")][1] += any(c in hit for c in v)
    print("BYROW", sorted(((k, *v) for k, v in by.items()), key=lambda x: -x[1])[:45])
    tables = read_tables(r.one("dbf.unity3d"))
    all_cards = json.loads(urllib.request.urlopen(urllib.request.Request("https://api.hearthstonejson.com/v1/latest/enUS/cards.json", headers={"User-Agent": "HearthCase"})).read())
    kinds = {c["id"]: c for c in all_cards}; print("JSON", len(all_cards), collections.Counter((c.get("type"), bool(c.get("collectible"))) for c in all_cards))
    found = {}
    for _, got in r.many("Definitions", set(parts.cards.values()), parts.where, job): found |= got
    print("DEFS", len(found), "of", len(parts.cards))
    first = next(iter(found.values())); print("FIELDS", first[2])
    emote = next(v for v in found.values() if any("emote" in p.lower() for p, _ in v[0])); print("EMOTE", [x for x in emote[0] if "mote" in x[0]][:12])
    # texts of what heroes say
    keys = {}
    for flatd, _, _ in found.values():
        pend = None
        for p, v in flatd:
            if p.endswith("m_emoteSoundSpellPath"): pend = v
            elif "tring" in p and "mote" in p: keys[pend] = v
    print("EMOTEKEYS", len(keys), [(k, v, strings.get(v, ("?",))[0]) for k, v in list(keys.items())[:12]], "resolved", sum(v in strings for v in keys.values()))
    use = collections.defaultdict(collections.Counter); own = collections.defaultdict(list)
    for card, n in parts.cards.items():
        if n not in found: continue
        c = kinds.get(card, {}); t = c.get("type") if card in tables.collectible else "npc " + str(c.get("type"))
        for p in {p for p, _ in found[n][0]}: use[t][p] += 1
        if t == "WEAPON":
            for p, v in found[n][0]:
                if "Spell" in p and "Sound" not in p: own[p].append((c.get("name"), v.split(":")[0].rsplit("/", 1)[-1]))
    for t in ("WEAPON", "MINION"): print("USES", t, use[t].most_common(60))
    for p, v in own.items(): print("WEAPONOWN", p, len(v), collections.Counter(x[1] for x in v).most_common(150)); print("  ", v[:40])
    rows = collections.Counter(); art = collections.Counter(); snd = collections.Counter(); ex = collections.defaultdict(list); sets = collections.Counter()
    for card, c in kinds.items():
        if card in tables.collectible or c.get("collectible"): continue
        n = parts.cards.get(card); t = c.get("type"); rows[t] += 1
        if n in found:
            pic = [v for p, v in found[n][0] if "Portrait" in p and "Texture" in p]; has = found[n][1]
            art[t] += bool(pic); snd[t] += bool(has)
            if has and pic: sets[(t, c.get("set"))] += 1; ex[t].append(c.get("name"))
    print("NPC rows", rows, "art", art, "sounds", snd); print("NPCSETS", sets.most_common(60)); 
    for t, v in ex.items(): print("EX", t, len(v), "names", len(set(v)), v[::max(1, len(v) // 40)][:40])

def r_read(g, f):
    try: return g.read(f)
    except Exception as e: print("!!", f[0], e); return b""
main()
