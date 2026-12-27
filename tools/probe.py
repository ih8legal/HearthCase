"""Scratch: what Neptulon's machine does, before and after its start state counts."""
import machine_probe, taken_probe, entrance_show
if __name__ == "__main__":
    machine_probe.main(["GVG_042"])
    taken_probe.main(["GVG_042"], frames=24, size=(300, 345), raw=False)
    entrance_show.Stage._wakes = lambda *_: None
    print("WITHOUT"); taken_probe.main(["GVG_042"], frames=24, size=(300, 345), raw=False)
