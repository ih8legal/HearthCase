"""Scratch: who the NPCs are, with pictures for a mockup."""
import base64, collections, io, json, urllib.request
from PIL import Image
from card_links import read_definition, read_tables
from game_files import Game
from game_parts import Parts
from unity_file import Reader
from texts_job import job
UA = {"User-Agent": "HearthCase/0.1 (+https://github.com/ih8legal/HearthCase)"}
def get(u): return urllib.request.urlopen(urllib.request.Request(u, headers=UA), timeout=60).read()
def shot(name, data):
    print("SHOT-BEGIN", name); t = base64.b64encode(data).decode()
    for i in range(0, len(t), 2000): print(t[i:i + 2000])
    print("SHOT-END")
def main():
    g = Game(); r = Reader(g); parts = Parts(g, r); tables = read_tables(r.one("dbf.unity3d"))
    cards = json.loads(get("https://api.hearthstonejson.com/v1/latest/enUS/cards.json")); by = {c["id"]: c for c in cards}
    want = {n for c, n in parts.cards.items() if c in by and c not in tables.collectible and by[c].get("type") in ("HERO", "MINION", "WEAPON", "SPELL", "LOCATION")}; found = {}
    for _, got in r.many("Definitions", want, parts.where, job): found |= got
    groups = collections.defaultdict(lambda: collections.defaultdict(dict))
    for card, n in parts.cards.items():
        if n not in found or card not in by: continue
        c = by[card]; pic = any("Portrait" in p and "Texture" in p for p, _ in found[n][0]); snd = len({m for m, _ in found[n][1]})
        if pic: groups[c.get("set")][c["type"]].setdefault(c.get("name"), []).append((card, snd))
    for s, kinds in sorted(groups.items(), key=lambda x: -len(x[1].get("HERO", {}))):
        print("SET", s, {k: (len(v), sum(any(x[1] for x in l) for l in v.values())) for k, v in kinds.items()})
        print("   HEROES", [(name, [i for i, n in l if n][:1], max(n for _, n in l)) for name, l in kinds.get("HERO", {}).items() if any(n for _, n in l)][:90])
    pick = ["The Lich King", "Kel'Thuzad", "Anub'Rekhan", "Grand Widow Faerlina", "Emperor Thaurissan", "Nefarian", "Ragnaros the Firelord", "Prince Malchezaar", "Magic Mirror", "Arch-Thief Rafaam", "King Togwaggle", "Hagatha the Witch", "Hogger", "Illidan Stormrage", "Lorewalker Cho", "Millhouse Manastorm", "King Mukla", "Sapphiron", "Madame Lazul", "Dr. Boom", "Onyxia", "Lord Marrowgar", "Blood-Queen Lana'thel", "Patchwerk", "The Curator", "Archmage Vargoth", "Vanndar Stormpike", "Bob the Bartender"]
    for name in pick:
        ids = [i for s in groups.values() for i, n in sorted(s["HERO"].get(name, []), key=lambda x: -x[1])]
        for i in ids:
            try: im = Image.open(io.BytesIO(get(f"https://art.hearthstonejson.com/v1/512x/{i}.webp"))).convert("RGB")
            except Exception: continue
            b = io.BytesIO(); im.save(b, "JPEG", quality=82); shot(f"hero-{i}", b.getvalue()); print("PICKED", name, i, by[i].get("set"), im.size); break
        else: print("NOPIC", name, ids[:3])
    lots = ["Boar", "Ethereal Lackey", "Msshi'fn Prime", "Rattlegore", "Sindragosa's Wing", "Goblin Lackey", "Frog", "Sheep", "Mechanical Dragonling", "Bananas", "Jaina Proudmoore", "Emerald Drake", "Imp", "Violet Apprentice", "Silver Hand Recruit", "Ashbringer", "Whelp", "Squire", "Treant", "Frostmourne"]
    for name in lots:
        for i in [c["id"] for c in cards if c.get("name") == name and not c.get("collectible") and c.get("type") in ("MINION", "WEAPON", "SPELL") and c.get("set") not in ("BATTLEGROUNDS", "LETTUCE", "VANILLA")][:8]:
            try: im = Image.open(io.BytesIO(get(f"https://art.hearthstonejson.com/v1/render/latest/enUS/256x/{i}.png"))).convert("RGBA")
            except Exception: continue
            b = io.BytesIO(); im.save(b, "WEBP", quality=85); shot(f"card-{i}", b.getvalue()); print("CARD", name, i, by[i].get("set"), im.size); break
        else: print("NOCARD", name)
main()
