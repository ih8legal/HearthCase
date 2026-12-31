#!/usr/bin/env python3
"""Checks the GitHub Actions steps of a repo without running a build.

    python3 check-actions.py [REPO_DIR ...]

Reads each `uses:` under .github, gets that action's own action.yml at that version, and reports:
  - versions that don't exist
  - actions that run on an older Node than the newest actions/checkout does ("Node.js 20 is deprecated"),
    also the ones inside composite actions
  - settings under `with:` that the action doesn't have, and required ones that are missing
It also names the newest version of each action. Exits with 1 if there is a problem.
Needs git, PyYAML and access to github.com.
"""
import atexit, functools, os, re, shutil, subprocess, sys, tempfile

try:
    import yaml
except ImportError:
    sys.exit("PyYAML is missing: pip install pyyaml (add --break-system-packages if pip asks for it)")

CACHE = tempfile.mkdtemp(prefix="actions-")
atexit.register(shutil.rmtree, CACHE, ignore_errors=True)


def git(*args, **kw):
    return subprocess.run(["git", *args], capture_output=True, text=True, **kw)


def split(uses):
    path, _, ref = uses.partition("@")
    owner, repo, *folder = path.split("/")
    return f"{owner}/{repo}", "/".join(folder), ref


@functools.cache
def fetched(repo, ref):
    """A folder with that version of the action, or None. Works for tags, branches and commits."""
    folder = os.path.join(CACHE, re.sub(r"\W", "_", f"{repo}@{ref}"))
    git("init", "-q", folder)
    git("-C", folder, "remote", "add", "origin", f"https://github.com/{repo}")
    got = git("-C", folder, "fetch", "-q", "--depth", "1", "origin", ref)
    return folder if got.returncode == 0 else None


@functools.cache
def definition(uses):
    repo, path, ref = split(uses)
    folder = fetched(repo, ref)
    for name in ("action.yml", "action.yaml"):
        text = folder and git("-C", folder, "show", "FETCH_HEAD:" + f"{path}/{name}".lstrip("/"))
        if text and text.returncode == 0:
            return yaml.safe_load(text.stdout)
    return None


@functools.cache
def newest(repo):
    """The tag to use: the newest vN, or the newest full version if its vN was never made."""
    tags = [l.split("refs/tags/")[1] for l in
            git("ls-remote", "--tags", "--refs", f"https://github.com/{repo}").stdout.splitlines()]
    full = [t for t in tags if re.fullmatch(r"v\d+(\.\d+){1,2}", t)]
    full.sort(key=lambda t: [int(n) for n in t[1:].split(".")])
    majors = sorted((t for t in tags if re.fullmatch(r"v\d+", t)), key=lambda t: int(t[1:]))
    if full and (not majors or int(majors[-1][1:]) < int(full[-1][1:].split(".")[0])):
        return full[-1]
    return majors[-1] if majors else None


def node(action):
    m = re.fullmatch(r"node(\d+)", str(action["runs"]["using"]))
    return int(m[1]) if m else None


def old_nodes(uses, current, seen=()):
    """Every action that runs on an old Node: this one, or one inside it."""
    action = definition(uses)
    if action is None or uses in seen:
        return []
    found = [f"{uses} runs on Node {node(action)}"] if node(action) and node(action) < current else []
    for step in action["runs"].get("steps") or []:
        inner = step.get("uses", "")
        if inner and not inner.startswith(("./", "docker://", "$")):
            found += old_nodes(inner, current, (*seen, uses))
    return found


def steps(file):
    text = yaml.safe_load(file) or {}
    for job in (text.get("jobs") or {}).values():
        yield from job.get("steps") or []
    yield from (text.get("runs") or {}).get("steps") or []


def problems(step, current):
    uses, given = step["uses"], step.get("with") or {}
    action = definition(uses)
    if action is None:
        return ["this version, or its action.yml, was not found"]
    inputs = {k.lower(): v or {} for k, v in (action.get("inputs") or {}).items()}
    out = old_nodes(uses, current)
    out += [f"has no setting called {k}" for k in given if k.lower() not in inputs]
    out += [f"needs the setting {k}" for k, v in inputs.items()
            if str(v.get("required")).lower() == "true" and "default" not in v
            and k not in {g.lower() for g in given}]
    return out


def main(roots):
    current = node(definition("actions/checkout@" + (newest("actions/checkout") or "main")) or
                   sys.exit("Couldn't reach github.com"))
    count, bad, used = 0, 0, {}
    for root in roots:
        for here, _, names in os.walk(os.path.join(root, ".github")):
            for name in sorted(n for n in names if n.endswith((".yml", ".yaml"))):
                path = os.path.join(here, name)
                if not (os.path.basename(here) == "workflows" or name.startswith("action.")):
                    continue
                with open(path, encoding="utf-8") as file:
                    for step in steps(file):
                        uses = step.get("uses", "")
                        if not uses or uses.startswith(("./", "docker://")):
                            continue
                        count += 1
                        used.setdefault(uses, None)
                        for problem in problems(step, current):
                            bad += 1
                            print(f"PROBLEM  {path}: {uses}: {problem}")
    for uses in sorted(used):
        print(f"{uses:<48} newest: {newest(split(uses)[0])}")
    print(f"{count} steps checked, {bad} problems (Node {current} is current)")
    return 1 if bad or not count else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:] or ["."]))
