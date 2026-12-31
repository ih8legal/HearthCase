from card_links import read_definition
from game_files import check, unpack
from unity_file import UnityFile
def flat(node, path=""):
    if isinstance(node, dict):
        for k, v in node.items(): yield from flat(v, f"{path}.{k}")
    elif isinstance(node, list):
        for v in node: yield from flat(v, path + "[]")
    elif isinstance(node, str) and node: yield path, node

def job(j):
    file, stored, numbers, unity = j; things = UnityFile(check(file, unpack(stored)), unity); out = {}
    for n in numbers:
        if not things.inside.get(n): continue
        card = things.inside[n]; tree = next((t for t in things.parts(card) if "m_PlayEffectDef" in t), None)
        if tree: out[n] = (list(flat(tree)), read_definition(things, card), sorted(tree))
    return out

