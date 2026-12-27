import taken_probe
V = {"CORE_EX1_298": [.05 + .15 * k for k in range(8)] + [1.35 + .3 * k for k in range(8)], "KAR_044": [.1 + .15 * k for k in range(16)], "OG_300": [.1 + .15 * k for k in range(16)]}
if __name__ == "__main__": taken_probe.main(cards="CORE_EX1_298 CORE_OG_229 GVG_042 LOOT_541 CORE_ICC_314 CS3_036 KAR_044 OG_300 SCH_159".split(), moments=V)
