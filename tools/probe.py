import os
os.environ["SCALE"] = "3"
import all_probe
CARDS = set("DAL_064 DAL_417 CORE_DAL_729 CORE_LOE_079 DMF_088 LOOT_357 UNG_843 ETC_395 ULD_288 TTN_940 TID_709 TSC_658 DRG_209 SW_113 JAIL_831 JAIL_875 JAIL_882 END_037 JAIL_458 AV_223 BE_337".split())
if __name__ == "__main__": all_probe.main(every=1, first=0, cards=CARDS, show=CARDS)
