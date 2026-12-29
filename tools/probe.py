"""Scratch: where heroes and weapons lie on a board."""
import re, sys, json, traceback
from board import *
import game_frames as G
WANT = {"STW": "f9e7857518f178f469f1e0b3bcf72fb3", "NAX": "75a741c7a6b9a2c48b505a808bf0f528", "TTN": "561434872abcf8e4cb94a43b01e99f87", "CATA": "e6c29e94d79a55344976d99587f78fbd"}
GROUND = ("PlaySurface", "HeroTray", "HeroBackPlate_player", "_Frame", "Ground_BL", "Ground_BR", "Ground_Bottom")
MORE = {"RLK": None}
def seat(B, D, T, at, wide, tall, up, size):
    """What a phone would show around a place."""
    B.fbo = B.gl.framebuffer([B.gl.texture(size, 4)], B.gl.depth_renderbuffer(size)); B.size = size
    return B.draw(T, (at[0], at[1] + up - tall / 2, wide / 2, tall / 2))
if __name__ == '__main__':
    sys.stdout.reconfigure(line_buffering=True)
    import token_like
    from PIL import Image, ImageDraw
    D = Dia(); B = Board(D, (1300, 975))
    def put(im, thing, at, unit, size, middle):
        """middle: where the place is in the picture"""
        w = round((BOX[1] - BOX[0]) * unit * size); t = thing.resize((w, round(w * thing.height / thing.width)), Image.LANCZOS)
        im.alpha_composite(t, (round(middle[0] + (at[0] + BOX[0] * size) * unit), round(middle[1] - (at[1] + BOX[3] * size) * unit)))
    made = []
    for name, ref in WANT.items():
        try:
            n = D.nodes(ref); T = [t for t in B.things(n) if any(w in t["n"]["path"] for w in GROUND)]
            for t in T:
                x = t["q"]["tex"]
                if "_MainTex" not in x and "_BotTex" in x: x["_MainTex"] = x["_BotTex"]
            print(name, sorted({t["n"]["name"] for t in T}))
            # The phone: 411 by 472 dp
            for what, at, unit, up in (("hero", (-7.77, -8.31), 91., 178), ("weapon", (-9.68, -8.3), 124., 178)):
                k = 1.6; im = seat(B, D, T, at, 411 / unit, 472 / unit, up / unit, (round(411 * k), round(472 * k))).convert("RGBA"); made.append((name, what, at, unit, k, im))
        except Exception: traceback.print_exc(file=sys.stdout)
    pic = lambda a: Image.fromarray(np.asarray(a).astype(np.uint8)).convert("RGBA")
    hero = token_like.Tokens(token_like.make(D.game, D.reader, D.parts, number="ed2af57fa6b571741ab047c2c3e0e663", kind="SKIN"), 520).picture("HERO_08", 0, 0, kind="SKIN")
    axe = token_like.Tokens(token_like.make(D.game, D.reader, D.parts, path="/tmp/cache/axe.json", number="71f767d4f10681a45ac853936d1db800", kind="WIELDED"), 520).picture("CS2_106", 3, 2, kind="WIELDED")
    BOX = token_like.BOX
    hero, axe = pic(hero), pic(axe)
    for name, what, at, unit, k, im in made:
        shot(f"empty-{what}-{name}", im)
        put(im, hero, (-7.77 - at[0], -8.31 - at[1]), unit * k, 1, (411 * k / 2, 178 * k))
        if what == "weapon": put(im, axe, (0, 0), unit * k, 1, (411 * k / 2, 178 * k))
        shot(f"seat-{what}-{name}", im)
