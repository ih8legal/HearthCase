"""Scratch: entrances as they are now, and where a weapon's art is."""
import json, traceback, importlib, numpy as np
import game_frames as G, token_like, new_views, survey_probe as S
from old_art import art_of
from card_frames import NOWHERE
from dia import shot
from game_files import Game
from game_parts import Parts, Lists
from unity_file import Reader
from PIL import Image
def main():
    import sys; sys.stdout.reconfigure(line_buffering=True)
    game = Game(); reader = Reader(game); P = S.P = Parts(game, reader)
    new_views.main(game, reader, P, ["DRG_620", "EX1_543", "CATA_190h", "SC_400"])
    import survey_seen; survey_seen.main()
if __name__ == "__main__":
    try: main()
    except Exception: traceback.print_exc()
