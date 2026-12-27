import taken_probe, game_parts
was = game_parts.Lists.texture
def loud(self, thing):
    try: return was(self, thing)
    except ValueError as e: print("TEXTURE", e, {k: v for k, v in self._parts.tree(thing).items() if k in ("m_Name", "m_Width", "m_Height", "m_TextureFormat", "m_MipCount")}); raise
game_parts.Lists.texture = loud
STRIP = "t = texture(stripTexture, within(vec2(t.r * stripBy, 0.5), stripTexture));"
TWICE = STRIP.replace("t.r * stripBy", "t.r * 2.0 * stripBy") + " t.a *= 0.5;"
TIMES = {"CORE_ULD_178": [.05 + .15 * k for k in range(16)], "BOT_411": [.12 + .17 * k for k in range(16)], "BOT_700": [.04 + .16 * k for k in range(16)], "SCH_159": [.03 + .13 * k for k in range(16)]}
if __name__ == "__main__": taken_probe.main(cards=list(TIMES), moments=TIMES, variants={"twice": (STRIP, TWICE)})
