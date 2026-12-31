import unittest

from hidden_pictures import FILM
from model_paints import CUTS, paint

HALVES = [0, 0, 0.5, 0.5]


def material(shader, *slots, floats=(), colors=(), keywords=(), defaults=()):
    """A material whose textures are named after their slots. Each can have its place: (slot, width, height, right, up)."""
    places = [(slot, 1, 1, 0, 0) if isinstance(slot, str) else slot for slot in slots]
    saved = {"m_TexEnvs": [], "m_Floats": [*dict(floats).items()], "m_Colors": []}
    return {
        "shader": shader,
        "keywords": set(keywords),
        "floats": dict(floats),
        "colors": dict(colors),
        "defaults": dict(defaults),
        "textures": {slot: (slot, [w, h], [x, y]) for slot, w, h, x, y in places},
        "tree": {"m_SavedProperties": saved},
        "follow": lambda reference: reference,
    }


def step(texture, part=(1, 1, 0, 0), roll=(0, 0), **more):
    return {"texture": texture, "part": [*part], "roll": [*roll]} | more


class Paints(unittest.TestCase):
    def test_a_plain_one_has_no_holes(self):
        found = paint(material("VAT/Unlit_Diffuse", "_MainTex", colors={"_Color": [0.5, 0.6, 0.7, 0]}), {})
        self.assertEqual(found, {"main": step("_MainTex"), "color": [0.5, 0.6, 0.7, 1], "solid": True})

    def test_an_unknown_one_is_painted_plainly(self):
        self.assertEqual(paint(material("Some/New", "_MainTex"), {})["solid"], True)
        self.assertIsNone(paint(material("Some/New"), {}))
        self.assertEqual(paint(material(CUTS), {}), {"cuts": True})

    def test_strength_counts_for_the_alpha_too(self):
        own = material("VAT/Unlit_Transparent", "_MainTex", floats={"_Intensity": 2}, colors={"_Color": [1, 1, 0, 0.5]})
        self.assertEqual(paint(own, {})["color"], [2, 2, 0, 1])
        self.assertEqual(paint(own, {"_Intensity": 0.5, "_Color": {3: 1}})["color"], [0.5, 0.5, 0, 0.5])

    def test_light_without_strength_is_nothing(self):
        """Particles of which only the trail is to be seen, and glows that fade away, have no strength."""
        colors = {"_TintColor": [0.5, 0.25, 0, 0.5]}
        own = material("Hero/Particle/Particles_Transparent_ColorAsAlpha", "_MainTex", colors=colors)
        found = paint(own, {"_Intensity": 2})
        self.assertEqual((found["main"]["kind"], found["color"]), (4, [2, 1, 0, 2]))
        self.assertEqual(paint(own, {"_Intensity": 0})["color"], [0, 0, 0, 0])

    def test_a_shadow_is_never_darker_than_its_color(self):
        found = paint(material("Hero/Multiply/Multiply", "_MainTex", colors={"_Color": [0.25, 0.25, 0.25, 1]}), {})
        # Black becomes 0.25, and white stays white.
        self.assertEqual([found["color"], found["light"]], [[0.75, 0.75, 0.75, 1], [0.25]])
        self.assertTrue(found["darkens"])

    def test_edges_can_fade(self):
        colors = {"_FresnelColor": [1, 0.5, 0, 0.25]}
        own = material(
            "Hero/Unlit/Unlit_Transparent_Fresnel", "_MainTex", floats={"_FresnelIntensity": 2}, colors=colors
        )
        self.assertEqual(paint(own, {})["rim"], {"color": [2, 1, 0], "width": [1], "alpha": [0.5]})

    def test_what_a_material_does_not_say_comes_from_its_shader(self):
        own = material("VAT/Unlit_Transparent", "_MainTex", defaults={"_Intensity": 3, "_Color": [1, 0, 0, 1]})
        self.assertEqual(paint(own, {})["color"], [3, 0, 0, 3])

    def test_speeds_are_in_seconds(self):
        floats = {"_MainTexScrollX": 20, "_MainTexScaleY": 2, "_MaskScrollY": -5, "_MaskUVSource": 1}
        found = paint(
            material("VAT/Simple_Scroll_Masked", ("_MainTex", 1, 3, 0, 0.5), "_MaskTexture", floats=floats), {}
        )
        self.assertEqual(found["main"], step("_MainTex", (1, 6, 0, 1), (1, 0)))
        self.assertEqual(found["mask"], step("_MaskTexture", roll=(0, -0.25), second=True))

    def test_a_texture_that_moves_with_the_timeline(self):
        own = material("VAT/Unlit_Transparent", ("_MainTex", 2, 2, 0, 0))
        self.assertEqual(paint(own, {"_MainTex_ST": {2: 0.5}})["main"]["part"], [2, 2, 0.5, 0])

    def test_smoke_gets_its_colors_from_a_strip(self):
        floats = {"_Intensity": 2, "_RampIntensity": 0.5, "_Alpha": 0.75}
        own = material("Custom/FX/FX_AreaEffect_Render", "_MainTex", "_RampTex", floats=floats)
        found = paint(own, {})
        self.assertEqual(found["color"], [1, 1, 1, 1.5])
        self.assertEqual(found["strip"], step("_RampTex", clamps=True, by=[0.5]))

    def test_smoke_with_two_colors(self):
        colors = {"_Color": [1, 0.5, 0, 1], "_SecondColor": [0, 0.5, 0, 0.5]}
        found = paint(material("Custom/FX/FX_SneakySmoke", "_MainTex", colors=colors), {})
        self.assertEqual((found["main"]["kind"], found["color"]), (1, [1, 1, 1, 1]))
        self.assertEqual((found["ramp"]["dark"], found["ramp"]["light"]), ([0, 0.5, 0], [1, 0.5, 0]))
        self.assertEqual((found["ramp"]["middle"], found["ramp"]["alphas"]), ([0.5, 0.5, 0], [0.5, 0.75, 1]))

    def test_a_hidden_picture_with_sharper_edges(self):
        own = material(FILM, "_MainTex", floats={"": 1.5, "Intensity": 2, "AlphaIntensity": 0.5})
        found = paint(own | {"colors": {"_Color": [0.5, 0.25, 0, 1]}}, {})
        self.assertEqual((found["color"], found["sharp"]), ([1, 0.5, 0, 0.5], [1.5, 0]))
        self.assertNotIn("sharp", paint(material(FILM, "_MainTex"), {}))

    def test_a_shadow_is_where_its_texture_is_bright(self):
        own = material(
            "Custom/ContactShadow",
            "_MainTex",
            floats={"_Alpha": 1.5, "_Intensity": 0.5},
            colors={"_Color": [0, 0, 0, 1]},
        )
        found = paint(own, {})
        self.assertEqual((found["main"]["kind"], found["color"]), (1, [0, 0, 0, 0.75]))

    def test_a_plain_color_needs_no_texture(self):
        colors = {"_Color": [0, 0.5, 0, 0]}
        self.assertEqual(
            paint(material("Hero/Diffuse/DiffuseColor", colors=colors), {}), {"color": [0, 0.5, 0, 1], "solid": True}
        )
        self.assertIsNone(paint(material("Hero/Unlit/Unlit_TextureColor", colors=colors), {}))
        self.assertIsNone(paint(material("Custom/FX/FX_LightningBoltFlipbook", "_MainTex"), {}))

    def test_a_mask_can_be_only_its_green(self):
        floats = {"_ScrollMainX": 20, "_ScaleMainY": 3, "_ScaleMaskX": 2, "_Intensity": 2}
        name = "Hero/Unlit/Unlit_Transparent2uvScrollMaskScroll"
        found = paint(material(name, "_MainTex", "_MaskTex", floats=floats), {})
        self.assertEqual((found["main"], found["color"]), (step("_MainTex", (1, 3, 0, 0), (1, 0)), [2, 2, 2, 2]))
        mask = step("_MaskTex", (2, 1, 0, 0), second=True, channels="g", fades=True)
        self.assertEqual(found["mask"], mask)
        changed = paint(material(name, "_MaskTex", floats={"_ModIntensity": 1}), {})
        self.assertEqual(changed["mask"]["channels"], "rgb")
        self.assertEqual(paint(material(name, "_MaskTex"), {}).keys(), {"color", "mask"})

    def test_a_slash_only_shows_where_its_sweep_is(self):
        found = paint(material("Custom/FX/FX_SneakySlash", "_MainTex", "_AlphaTex"), {})
        self.assertEqual(found["mask"], step("_AlphaTex", whole=True, fades=True))

    def test_a_tentacle_has_the_colors_that_it_glows_with(self):
        colors = {"_EdgeColor": [0, 0, 1, 1], "_InnerGlowColor": [0.25, 0, 0.5, 1], "_GradientMaxColor": [1, 0.5, 1, 0]}
        found = paint(
            material("Custom/TentacleFX", "_InnerGlowTex", floats={"_InnerGlowIntensity": 2}, colors=colors), {}
        )
        self.assertEqual(found["ramp"], {"dark": [0, 0, 1], "middle": [0.5, 0, 1], "light": [1, 0.5, 1], "at": [0.5]})

    def test_what_appears_where_its_alpha_is_highest(self):
        def found(**floats):
            return paint(material("Effects/AddMulDissolveSingleTex", "_MainTex", floats=floats), {})["dissolve"]

        self.assertEqual([found(_DissolveIntensity=n)[0] for n in (0, 0.5)], [1, 0.4])
        self.assertAlmostEqual(found(_DissolveIntensity=20)[0], -0.2)

    def test_water(self):
        floats = {
            "_TextureType": 3,
            "_ChannelPrimaryIntensity": 2,
            "_DissolveAmount": 0,
            "_ColorMul": 2,
            "_Opacity": 0.5,
        }
        floats |= {"_RampFloor": 0.4, "_RampCeiling": 0.8, "_MiddlePointPos": 0.7, "_DistanceFadeout": 1}
        floats |= {"_DistanceFadeoutPosY": 0.1, "_DistanceFadeoutDistance": 2}
        colors = {"_LastColor": [0, 0, 1, 1], "_MidColor": [0, 0.5, 1, 0.5], "_WhiteColor": [1, 1, 1, 0]}
        colors |= {"_ChannelPrimaryTransform": [2, 1, 0, 0.5]}
        found = paint(material("FX/DissolveFX", "_MainTex", "_SecondTex", floats=floats, colors=colors), {})
        self.assertEqual((found["main"]["kind"], found["color"], found["sinks"]), (3, [2, 2, 2, 0.5], [0.1, 2]))
        self.assertEqual((found["with"]["part"], found["dissolve"][0]), ([2, 1, 0, 0.5], 1))
        # The second one says where it is first, and nothing else.
        self.assertEqual((found["with"]["by"], found["with"]["color"][3]), ([0, 0], 2))
        self.assertEqual((found["ramp"]["range"], found["ramp"]["alphas"]), ([0.4, 0.8], [1, 0.5, 0]))
        alone = paint(material("FX/DissolveFX", "_MainTex", floats={"_ChannelPrimaryChannel": 4}), {})
        self.assertFalse({"with", "dissolve", "sinks"} & alone.keys())

    def test_light_on_top(self):
        floats = {"_FXIntensity": 0.5, "_FXRotate": 1, "_FXScrollX": 10}
        slots = ("_MainTex", "_FXTex")
        found = paint(
            material("VAT/Diffuse_Additive_Scroll", *slots, floats=floats, colors={"_FXTint": [1, 0, 2, 1]}), {}
        )
        self.assertEqual(found["glow"], step("_FXTex", roll=(0.5, 0), turn=[1, 0], color=[0.5, 0, 1]))

    def test_the_mask_can_be_for_how_far_it_is_pushed(self):
        slots = ("_MainTex", "_DistortionTexture", "_MaskTexture")
        floats = {"_DistortionIntensity": 2, "_MaskIntensity": 3}
        found = paint(material("VAT/Distortion_MaskedDistortion", *slots, floats=floats), {})
        self.assertEqual(found["push"]["by"], [0.02])
        self.assertEqual((found["push"]["mask"]["by"], "mask" in found), ([3], False))
        self.assertIn("mask", paint(material("VAT/Distortion_Masked", *slots), {}))

    def test_older_programs_have_other_names(self):
        floats = {"_FxIntensity": 3, "_FxScrollX": 20, "_ScrollY": 20}
        slots = ("_MainTex", "_FxTex", "_MaskTex")
        found = paint(material("Hero/AlphaDistortion/AlphaDistortion_MaskedDistortion", *slots, floats=floats), {})
        self.assertEqual((found["main"]["roll"], found["push"]["roll"], found["push"]["by"]), ([0, 1], [1, 0], [0.03]))
        self.assertTrue(found["points"])

    def test_an_effect(self):
        colors = {"_EffectBlend": [1, 0, 0, 2], "_EffectTranslate": [0.1, 0, 20, 0], "_EffectDistort": [0.3, 0.4, 9, 9]}
        own = material("VAT/Diffuse_Effect", "_MainTex", "_EffectTex", colors=colors, floats={"_UseAlpha": 0})
        found = paint(own, {})
        expected = {"size": [1, 1, 0.5, 0.5], "turn": HALVES, "move": [0.1, 0, 1, 0], "color": [1, 1, 1, 1]}
        expected |= {"how": [1, 0, 0, 2], "push": [0.3, 0.4], "share": "alpha"}
        self.assertEqual((found["effect"], found["even"]), (step("_EffectTex") | expected, True))
        self.assertNotIn("even", paint(material("VAT/Diffuse_Effect", "_MainTex", "_EffectTex"), {}))

    def test_where_a_mask_or_a_flow_map_says_how_much_of_the_effect_shows(self):
        slots = ("_MainTex", "_EffectTex", "_MaskTexture", "_FlowMapTex")
        found = paint(material("VAT/Diffuse_Effect_Masked", *slots, floats={"_MaskIntensity": 4}), {})
        self.assertEqual((found["effect"]["share"], found["effect"]["by"], "mask" in found), ("mask", [4], True))
        colors = {"_FlowMapScale": [3, 1, 0.5, 0.5], "_FlowMapTranslate": [0, 0, -1, 10]}
        found = paint(material("VAT/Unlit_Diffuse_Flowmap", *slots, colors=colors), {})
        flow = {k: found["effect"][k] for k in ("flow", "flowSize", "flowMove")}
        self.assertEqual(flow, {"flow": "_FlowMapTex", "flowSize": [3, 1, 0.5, 0.5], "flowMove": [0, 0, -0.05, 0.5]})
        self.assertNotIn("effect", paint(material("VAT/Unlit_Diffuse_Flowmap", "_MainTex", "_EffectTex"), {}))

    def test_two_pictures_in_one_texture(self):
        own = material("VAT/Unlit_Diffuse_FadeTexture", "_MainTex", floats={"_VAT_UVStart": 0.6})
        self.assertEqual(paint(own, {"_MainTex_Blend": 0.25})["fade"], [0.3, 0.25])


class Common(unittest.TestCase):
    def of(self, *keywords, floats=(), **colors):
        colors = {f"_{name}": value for name, value in colors.items()}
        own = material("FX/CommonFX", "_MainTex", "_SecondTex", floats=floats, colors=colors, keywords=keywords)
        return paint(own, {})

    def test_the_least_it_does(self):
        found = self.of(floats={"_ColorMul": 2, "_AlphaMul": 0.5}, Color=[1, 0.5, 0, 0.8])
        main = step("_MainTex", kind=0)
        expected = {"main": main, "color": [2, 1, 0, 0.4], "ready": True, "light": [0], "points": True}
        self.assertEqual(found, expected)

    def test_its_keywords_count_more_than_its_numbers(self):
        found = self.of(
            "_TEXTURETYPE_AAAA", "_SECONDTEXTURE_MASK", "_SECONDTEXTURETYPE_RGBR", floats={"_TextureType": 1}
        )
        self.assertEqual((found["main"]["kind"], found["with"]["kind"]), (2, 1))

    def test_light_on_black_without_an_alpha(self):
        def kind(keyword, **floats):
            floats = {f"_{name}": value for name, value in ({"PremultipliedRGBTexture": 1} | floats).items()}
            own = material("FX/CommonFX", "_MainTex", keywords=[keyword], floats=floats)
            return paint(own | {"glows": lambda slot: slot == "_MainTex"}, {})["main"]["kind"]

        self.assertEqual([kind("_TEXTURETYPE_RGBA"), kind("_TEXTURETYPE_RGBR")], [4, 1])
        # What hides everything behind it is solid, and no light.
        self.assertEqual(
            [kind("_TEXTURETYPE_RGBA", ZWrite=1), kind("_TEXTURETYPE_RGBA", PremultipliedRGBTexture=0)], [0, 0]
        )

    def test_a_second_texture(self):
        move = [0.5, 0, 0.1, 0.2]
        found = self.of("_SECONDTEXTURE_NOISEUV", SecondTexSpeed_NoiseForce=move)
        self.assertEqual((found["with"]["roll"], found["with"]["by"]), ([0.5, 0], [0.1, 0.2]))
        found = self.of("_SECONDTEXTURE_ADD", floats={"_ColorMul2": 3}, Color2=[1, 0, 0, 0.5])
        self.assertEqual((found["with"]["adds"], found["with"]["color"]), (True, [3, 0, 0, 0.5]))
        self.assertNotIn("with", self.of("_SECONDTEXTURE_FLOWMAP"))

    def test_a_mask_only_says_how_much_can_be_seen(self):
        found = self.of("_SECONDTEXTURE_MASK", Color2=[0, 0, 0, 0], floats={"_SecondTexSwapUV": 1})
        self.assertEqual((found["with"]["fades"], found["with"]["swap"], "color" in found["with"]), (True, True, False))

    def test_colors_from_dark_to_light(self):
        ramp = {"LastColor": [0, 0, 1, 0], "MidColor": [0, 1, 1, 0], "WhiteColor": [1, 1, 1, 0]}
        found = self.of("_COLORING_RAMP", floats={"_MiddlePointPos": 0.8}, **ramp)
        self.assertEqual(found["ramp"], {"dark": [0, 0, 1], "middle": [0, 1, 1], "light": [1, 1, 1], "at": [0.8]})

    def test_what_can_be_seen_through_a_window(self):
        part = [0.5, 1, 0.2, 0]
        found = self.of(
            "_VERTEXMASK_ON",
            floats={"_VertexMaskAlphaMul": 3},
            VertexMaskUVScaleOffset=part,
            VertexMaskLinearGradient=HALVES,
        )
        self.assertEqual(found["window"], {"part": part, "by": [3], "corners": HALVES})
        self.assertNotIn("window", self.of(VertexMaskUVScaleOffset=part))

    def test_what_fades_close_to_the_board(self):
        found = self.of("_DISTANCEFADEOUT_ON", floats={"_FadeoutY": 0.1, "_FadeoutDistance": 0.4})
        self.assertEqual(found["sinks"], [0.1, 0.4])

    def test_textures_that_are_not_repeated(self):
        found = self.of("_SECONDTEXTURE_MASK", floats={"_ClampUV": 1, "_SecondTexClampUV": 1, "_SecondUVSet": 1})
        self.assertEqual([found[name].get("clamps") for name in ("main", "with")], [True, True])
        self.assertEqual([found[name].get("second") for name in ("main", "with")], [None, True])

    def test_the_color_of_its_edges(self):
        colors = {"FresnelFrontColor": [1, 1, 1, 0], "FresnelBorderColor": [0, 1, 0, 1]}
        floats = {"_FresnelBorderColorMultiplier": 2, "_FresnelPower": 0.5}
        rim = {"color": [0, 2, 0, 1], "front": [1, 1, 1, 0], "power": [0.5]}
        self.assertEqual(self.of("_FRESNEL_ON", floats=floats, **colors)["rim"], rim)
        found = self.of("_FRESNEL_ON", floats=floats | {"_FresnelBlend": 1}, **colors)
        self.assertEqual(found["rim"], rim | {"adds": True})

    def test_the_least_alpha(self):
        floats = {"_DissolveFactor": 0.4, "_DissolveSmoothness": 0.199, "_MinAlpha": 0.5}
        found = self.of("_DISSOLVE_MAINALPHA", "_SECONDTEXTURE_MASK", floats=floats)
        self.assertEqual((found["dissolve"], found["with"]["least"]), ([0.4, 0.2], [0.5]))
        self.assertNotIn("least", self.of("_SECONDTEXTURE_MASK", floats=floats)["with"])

    def test_dissolving(self):
        floats = {"_DissolveFactor": 0.2, "_DissolveSmoothness": 0.1}
        found = self.of("_DISSOLVE_MAINALPHA", floats=floats)
        self.assertEqual((found["dissolve"], "dissolvesWithSecond" in found), ([0.2, 0.101], False))
        # What the second texture hides is gone at 0.5 already: 0.5 / (1 - 0.5) is as much as its alpha can be.
        for start, expected in ((0.2, [0.25, 0.12625]), (0.5, [1, 0.202])):
            found = self.of("_DISSOLVE_SECONDALPHA", "_SECONDTEXTURE_MASK", floats=floats | {"_DissolveFactor": start})
            self.assertEqual([round(n, 5) for n in found["dissolve"]], expected)
            self.assertTrue(found["dissolvesWithSecond"])


if __name__ == "__main__":
    unittest.main()
