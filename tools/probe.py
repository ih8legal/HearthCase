"""Scratch: hero cards' own animations. The pictures of the heroes are those of minions for now."""
import json
from pathlib import Path
import taken_probe
if __name__ == "__main__":
    heroes = list(json.loads(Path("tools/heroes.json").read_text())); heroes.remove("EX1_323")
    taken_probe.main(heroes, frames=16, size=(180, 207), raw=False)
