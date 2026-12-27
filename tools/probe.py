import taken_probe
STRIP = "t = texture(stripTexture, within(vec2(t.r * stripBy, 0.5), stripTexture));"
if __name__ == "__main__": taken_probe.main(variants={"with the picture's alpha": (STRIP, "float fa = t.a; " + STRIP + " t.a *= fa;")})
