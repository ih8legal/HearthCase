import edges_probe, machine_probe, traceback
if __name__ == "__main__":
    edges_probe.main()
    try: machine_probe.main({"CAP_806", "JAIL_118"})
    except Exception: traceback.print_exc()
