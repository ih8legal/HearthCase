#!/usr/bin/env python3
"""Fails when the phone grows a screen the website does not share, or a feature list drifts.

The phone may keep a file under app/.../ui only when phone_ui.txt says why.
Sort orders, card views, filters, ways to share and the settings are read from shared and must match features.txt.
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
UI = ROOT / "app/src/main/kotlin/io/github/ih8legal/hearthsounds/ui"
PHONE = Path(__file__).with_name("phone_ui.txt")
FEATURES = Path(__file__).with_name("features.txt")


def enum_constants(text, name):
    match = re.search(rf"enum class {name}\b[^{{]*\{{", text)
    if not match:
        return None
    depth = 1
    body = []
    for ch in text[match.end() :]:
        if ch == "{":
            depth += 1
        elif ch == "}":
            depth -= 1
            if depth == 0:
                break
        if depth == 1:
            body.append(ch)
    constants = "".join(body).split(";")[0]
    names = []
    for line in constants.splitlines():
        match = re.match(r"\s*([A-Z][A-Z0-9_]*)\s*(?:\(|,|$)", line)
        if match:
            names.append(match.group(1))
    # One line, several names, no arguments: enum class ShareResult { SHARED, SAVED }
    if len(names) <= 1 and "," in constants and "(" not in constants:
        names = re.findall(r"\b([A-Z][A-Z0-9_]*)\b", constants)
    return names


def section(lines, title):
    out = []
    on = False
    for line in lines:
        if line.startswith("# "):
            on = line[2:].strip() == title
            continue
        if on and line.strip():
            out.append(line.strip())
    return out


def live_features():
    shared = ROOT / "shared/src/commonMain/kotlin/io/github/ih8legal/hearthsounds"
    sort = enum_constants((shared / "data/Library.kt").read_text(), "Sort")
    views = enum_constants((shared / "ui/CardView.kt").read_text(), "CardView")
    share = enum_constants((shared / "share/ShareService.kt").read_text(), "ShareResult")
    filters = re.findall(r"val (costs|types|rarities)\b", (shared / "data/Library.kt").read_text())
    settings = re.findall(
        r"Res\.string\.(slam_cards|play_entrance|all_details|art_only)\b",
        (shared / "ui/SettingsScreen.kt").read_text() + (shared / "ui/WelcomeScreen.kt").read_text(),
    )
    return {
        "sort": sort,
        "views": views,
        "filters": filters,
        "share": share,
        "settings": sorted(set(settings)),
    }


def main():
    problems = []
    allowed = {}
    for line in PHONE.read_text().splitlines():
        if not line.strip() or line.startswith("#"):
            continue
        name, _, why = line.partition(" ")
        if len(why.strip()) < 8:
            problems.append(f"{name} needs a reason")
        allowed[name] = why.strip()
    found = sorted(p.name for p in UI.glob("*.kt"))
    extra = [name for name in found if name not in allowed]
    missing = [name for name in allowed if name not in found]
    if extra:
        problems.append("phone ui files with no reason: " + ", ".join(extra))
    if missing:
        problems.append("phone ui list names files that are gone: " + ", ".join(missing))

    text = FEATURES.read_text().splitlines()
    live = live_features()
    for key, values in live.items():
        if not values:
            problems.append(f"could not read {key} from shared")
            continue
        listed = section(text, key)
        if listed != values:
            problems.append(f"{key} drifted\n  shared: {values}\n  listed: {listed}")

    if problems:
        print("\n".join(problems))
        return 1
    print(f"same: {len(found)} phone ui files, features match")
    return 0


if __name__ == "__main__":
    sys.exit(main())
