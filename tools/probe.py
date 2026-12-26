import os
os.environ["SCALE"] = "2"
import all_probe
if __name__ == "__main__": all_probe.main(every=1, first=0, show=set("BT_255 DRG_308 LOOT_535 TRL_318 TID_719 CFM_815 BAR_879 EDR_517 JAIL_860 CAP_806 TSC_934".split()), sample=11)
