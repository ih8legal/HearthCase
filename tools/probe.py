"""Scratch: the machines of some entrances, and each part by itself."""
import machine_probe, alone_probe, traceback
if __name__ == "__main__":
    machine_probe.main("BRM_029 GVG_014 DRG_209 CORE_LOE_077 LOOT_420 CORE_ICC_835".split())
    try: alone_probe.main("GVG_014 NX2_037 DRG_209 TTN_717 VAC_503".split())
    except Exception: traceback.print_exc()
