"""Scratch: which NPCs have art that anybody hosts."""
import collections, concurrent.futures, json, random, re, time, urllib.request, urllib.error
from npcs import PLACES_FILE, pick
UA = {"User-Agent": "HearthCase/0.1 (+https://github.com/ih8legal/HearthCase)"}
def there(card):
    for _ in range(3):
        try:
            with urllib.request.urlopen(urllib.request.Request(f"https://art.hearthstonejson.com/v1/512x/{card['id']}.webp", headers=UA, method="HEAD"), timeout=30) as r: return r.status == 200
        except urllib.error.HTTPError as e:
            if e.code in (403, 404): return False
        except Exception: pass
        time.sleep(2)
    return None
def main():
    cards = json.loads(urllib.request.urlopen(urllib.request.Request("https://api.hearthstonejson.com/v1/latest/enUS/cards.json", headers=UA)).read())
    npcs = pick(cards, json.loads(PLACES_FILE.read_text())); t = time.time()
    with concurrent.futures.ThreadPoolExecutor(8) as pool: got = dict(zip([c["id"] for c in npcs], pool.map(there, npcs)))
    print("ART", collections.Counter(got.values()), round(time.time() - t), "s")
    n = collections.defaultdict(collections.Counter)
    for c in npcs: n[c["place"], c["type"]][got[c["id"]]] += 1
    for k, v in sorted(n.items()): print("PLACE", *k, dict(v))
    gone = [c for c in npcs if not got[c["id"]]]
    print("GONE HEROES", [(c["id"], c["name"]) for c in gone if c["type"] == "HERO"][:300])
    print("TUTORIAL", [(c["id"], c["name"], got[c["id"]]) for c in npcs if c["place"] == "TUTORIAL" and c["type"] == "HERO"])
main()
