import os
os.environ["SCALE"] = "3"
import all_probe
CARDS = set("AT_070 CATA_213 CORE_GIFT_01 EDR_209 EDR_487 EDR_517 GIL_618 KAR_096 RLK_803 SW_079 TIME_009 TRL_253".split())
if __name__ == "__main__": all_probe.main(every=1, first=0, cards=CARDS, show=CARDS)
