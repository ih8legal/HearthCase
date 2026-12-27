"""Scratch: how dark the art of tokens is."""
import json, numpy as np, io, urllib.request
from PIL import Image
from dia import shot
import token_like
from game_files import Game
from game_parts import Parts
from unity_file import Reader
game = Game(); reader = Reader(game); P = Parts(game, reader); path = token_like.make(game, reader, P); d = json.load(open(path)); art = [p for p in d["frames"]["TOKEN"]["normal"]["parts"] if "art" in p.get("use", ())]
print("ARTPART", json.dumps(art)); rows = []
for many in (1, 2):
    e = json.loads(json.dumps(d))
    for p in e["frames"]["TOKEN"]["normal"]["parts"]:
        if "art" in p.get("use", ()): p["colors"][1][:3] = [c * many for c in p["colors"][1][:3]]
    open("/tmp/cache/t.json", "w").write(json.dumps(e)); T = token_like.Tokens("/tmp/cache/t.json", 400); rows.append(np.hstack([np.array(T.picture(i, 8, 8), copy=True)[:, :, :3] for i in ("EX1_298", "CORE_EX1_543", "LOE_077", "NEW1_010")]))
    if many == 1:
        t = art[0]["textures"][1]; s = T.p.d["textures"][t[0]]; print("SECOND", t, s)
        for c in ("EX1_298",): pass
arts = [Image.open(io.BytesIO(urllib.request.urlopen(urllib.request.Request(f"https://art.hearthstonejson.com/v1/512x/{i}.webp", headers={"User-Agent": "Hearthsounds/0.1"}), timeout=60).read())).convert("RGB").resize((400, 400)) for i in ("EX1_298", "CORE_EX1_543", "LOE_077", "NEW1_010")]
rows.append(np.hstack([np.array(a) for a in arts])); shot("dark", Image.fromarray(np.vstack(rows)), 85)
