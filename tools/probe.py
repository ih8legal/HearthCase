"""Scratch: hero cards' own animations: their machines, and how they look with today's tools."""
import json, traceback
from pathlib import Path
import machine_probe, taken_probe
if __name__ == "__main__":
    heroes = list(json.loads(Path("tools/heroes.json").read_text())); heroes.remove("EX1_323")
    try: machine_probe.main(["ICC_833", "AV_200", "CORE_EX1_323", "DRG_610", "AV_113", "TOY_829", "WW_0700"])
    except Exception: traceback.print_exc()
    taken_probe.main(heroes, frames=16, size=(180, 207), raw=False, wide=12.0)
