import json, taken_probe, entrances
from entr_probe2 import Named
was = Named.entrance
def entrance(self, thing):
    out = was(self, thing)
    for i, t in enumerate(out[0]["things"]):
        if "system" in t and t.get("about", [""])[0] in ("FX_CloudSwirls", "FX_InteriorClouds", "FX_CloudIntake", "FX_CloudLayer1", "FX_CloudMotes"): print("SYSTEM", i, t["about"][0], json.dumps(t["system"])[:1500], "FACE", t["face"], "AT", json.dumps(t["at"])[:200])
    return out
Named.entrance = entrance
V = {"CORE_ULD_178": [.25, .3, .35, .4, .45, .5, .55, .6, .7, .8, .9, 1.0, 1.1, 1.3, 1.5, 1.7], "OG_300": [.05 + .16 * k for k in range(16)]}
if __name__ == "__main__": taken_probe.main(cards="GVG_042 CORE_ICC_314 CS3_036 OG_300 CORE_ULD_178 BOT_243".split(), moments=V)
