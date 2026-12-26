import alone_probe, json
if __name__ == "__main__":
    alone_probe.main(["SW_024"], moments=10)
    d = json.loads((alone_probe.OUT / "SW_024.json").read_text())
    for i, t in enumerate(d["things"]): print("PAINT", i, t.get("about"), t.get("blend"), json.dumps(t["paint"])[:600])
    alone_probe.main(["CORE_REV_514"], moments=10)
    d = json.loads((alone_probe.OUT / "CORE_REV_514.json").read_text())
    for i, t in enumerate(d["things"]):
        if i in (3, 4): print("PAINT", i, t.get("about"), t.get("blend"), json.dumps(t["paint"])[:600])
