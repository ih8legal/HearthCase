import math
import struct
import unittest
from unittest import mock

import entrance_show as e
from card_frames import NOWHERE, matrix
from diamond_models import turned
from test_game_frames import Things, placed, some_parts, thing
from test_hidden_pictures import script
from test_model_motion import animation, clip, key, part


def machine(*first, variables=None, **states):
    """`first` are the actions that come right away. `states` are {name: ([actions], {event: next state})}."""
    states = {"Birth": (first, {"FINISHED": "Next"} if "Next" in states else {})} | states
    states = {name: {"does": [*does], "ways": onward} for name, (does, onward) in states.items()}
    return {"start": "Birth", "ways": {"Birth": "Birth"}, "states": states, "variables": variables or {}}


def waits(seconds):
    return "Wait", {"time": seconds, "finishEvent": "FINISHED"}


INIT = "SpellInitActorVariables", {"m_actorObject": {"variable": "Minion"}}
MINION = {"variable": "Minion"}


def in_hand(above=6, **more):
    """The hand takes the minion. A thing's number is that of its transform less one."""
    return "SetParent", {"gameObject": MINION, "parent": ("", above - 1), "worldPositionStays": True} | more


def show(does, turn=(0, 0, 0), animations=(), **more):
    """An entrance with an arm and a hand in it. `turn` is how the hand is turned, and `animations` are [(which thing, an
    animation)] of its timeline."""
    things = {1: thing("root", 2), 2: placed(1, 4, position=(9, 9, 9)), 3: thing("arm", 4)}
    things |= {4: placed(3, 6, position=(1, 0, 0)), 5: thing("hand", 6), 6: placed(5)}
    things[6][1]["m_LocalRotation"] = dict(zip("xyzw", turned(turn)))
    effect = {"name": "one", "machine": does, "wait": 0, "sounds": {}, "parts": {}} | more
    begin = e.Show._walk

    def walk(self, *about):
        begin(self, *about)
        if about[1] is None:
            for node, found in animations:
                self.timeline.add("AnimationTrack", "a", node, [(clip(0, 1), {}, found)])

    with mock.patch.object(e.Reading, "effect", return_value=effect), mock.patch.object(e.Show, "_walk", walk):
        return e.Show(some_parts({"one": Things(things)}), ("one", 1))


def rises():
    """An animation of the hand that lets it come down from 4 units within a second."""
    keys = {"m_CurveCount": 3, "m_SampleRate": 1, "m_BeginTime": 0, "m_SampleArray": [0, 4, 0, 0, 0, 0]}
    return 1, animation([part(e.crc("hand"), e.TRANSFORM, e.PLACE)], sampled=keys)


def close(found):
    return [round(n, 3) + 0 for n in found]


class Places(unittest.TestCase):
    def test_a_matrix_can_be_taken_apart(self):
        for degrees in ([0, 0, 0], [10, 200, -30], [180, 0, 0], [0, 180, 0], [0, 0, 180], [90, 90, 0]):
            whole = matrix([1, 2, 3], turned(degrees), [1, 2, 0.5])
            place, turn, size = e.taken_apart(whole)
            self.assertEqual((close(place), close(size)), ([1, 2, 3], [1, 2, 0.5]))
            self.assertEqual(close(matrix(place, turn, size)), close(whole))

    def test_the_angles_of_a_turn(self):
        for degrees in ([0, 0, 0], [10, 200, -30], [180, 0, 0], [0, 180, 0], [90, 20, 0], [-90, 0, 30], [45, 90, 45]):
            again = turned(e.angles_of(turned(degrees)))
            self.assertEqual(close(matrix([0] * 3, again, [1] * 3)), close(matrix([0] * 3, turned(degrees), [1] * 3)))
        self.assertEqual(close(e.angles_of(turned([10, 20, 30]))), [10, 20, 30])

    def test_the_last_thing_that_happened(self):
        events = [(0, "a"), (2, "hidden"), (1, "b"), (1, "c")]  # Some are told ahead of time.
        self.assertEqual(
            [e.last(events, t, "?") for t in (-1, 0, 1, 1.5, 2, 9)], ["?", "a", "c", "c", "hidden", "hidden"]
        )

    def test_what_undoes_a_matrix(self):
        whole = matrix([1, 2, 3], turned([10, 20, 30]), [1, 2, 0.5])
        self.assertEqual(close(e.put_in(whole, e.inverse(whole))), NOWHERE)
        self.assertEqual(e.inverse([0] * 12), NOWHERE)

    def test_ways_to_go_from_one_number_to_another(self):
        for kind in range(24):
            self.assertAlmostEqual(e.ease(kind, 0), 0, places=2)
            self.assertAlmostEqual(e.ease(kind, 1), 1, places=2)
        self.assertEqual([e.ease(kind, 0.5) for kind in (0, 1, 2, 21)], [0.25, 0.75, 0.5, 0.5])


class Minions(unittest.TestCase):
    def test_it_comes_down_with_what_holds_it(self):
        found = show(machine(INIT, in_hand(), ("SpellFinishAction", {"m_Delay": 1.5})), animations=[rises()])
        self.assertEqual([close(found.matrix(e.ACTOR, t))[7] for t in (0, 0.5, 1, 2)], [4, 2, 0, 0])
        self.assertEqual(found.lands, 1.5)

    def test_it_is_held_like_before_the_animation_begins(self):
        # At rest the hand is turned, and the minion isn't. That stays so, whatever the animation does.
        found = show(machine(INIT, in_hand()), turn=(0, 90, 0), animations=[rises()])
        self.assertEqual(close(found.matrix(e.ACTOR, 0.5)), [1, 0, 0, 0, 0, 1, 0, 2, 0, 0, 1, 0])

    def test_right_under_the_camera_nobody_sees_it(self):
        def high(y):
            return "SetPosition", {"gameObject": MINION, "y": y}

        found = show(
            machine(INIT, high(26.0), waits(1), Next=([high(24.0), ("SpellFinishAction", {"m_Delay": 9})], {}))
        )
        self.assertEqual([found.actor.shows(t) for t in (0.5, 1.5)], [False, True])

    def test_some_of_its_place_can_be_reset(self):
        far = "SetPosition", {"gameObject": MINION, "x": 5.0}
        for resets, x in ((True, 1), (False, 5)):
            found = show(machine(INIT, far, in_hand(resetLocalPosition=resets), ("SpellFinishAction", {"m_Delay": 9})))
            self.assertEqual(close(found.matrix(e.ACTOR, 0.5))[3::4], [x, 0, 0])

    def test_it_turns_bit_by_bit(self):
        turns = "iTweenRotateTo", {"gameObject": MINION, "vectorRotation": {"x": 0, "y": 90, "z": 0}, "time": 1.0}
        turns[1].update(easeType=21)
        found = show(machine(INIT, turns, ("SpellFinishAction", {"m_Delay": 9})))
        half = matrix([0] * 3, turned([0, 45, 0]), [1] * 3)
        self.assertEqual(close(found.matrix(e.ACTOR, 0.5)), close(half))
        self.assertEqual(close(found.matrix(e.ACTOR, 2)), close(matrix([0] * 3, turned([0, 90, 0]), [1] * 3)))

    def test_what_moves_it_last_counts(self):
        there = "iTweenMoveTo", {"gameObject": MINION, "vectorPosition": {"x": 2, "y": 0, "z": 0}, "time": 1.0}
        there[1].update(space=1, easeType=21)
        back = "SetPosition", {"gameObject": MINION, "vector": {"x": 0, "y": 0, "z": 0}, "space": 1}
        turn = "SetRotation", {"gameObject": MINION, "yAngle": 90.0, "space": 1}
        found = show(machine(INIT, there, waits(2), Next=([back, turn, ("SpellFinishAction", {"m_Delay": 9})], {})))
        self.assertEqual([close(found.matrix(e.ACTOR, t))[3] for t in (0.5, 1.5, 2.5)], [1, 2, 0])
        self.assertEqual(close(found.matrix(e.ACTOR, 2.5))[:3], [0, 0, 1])

    def test_it_can_be_turned_in_the_world_or_inside_of_what_holds_it(self):
        for space, y in ((0, 0), (1, 90)):
            turn = "SetRotation", {"gameObject": MINION, "vector": {"x": 0, "y": 0, "z": 0}, "space": space}
            held = in_hand(worldPositionStays=False)
            found = show(machine(INIT, held, turn, ("SpellFinishAction", {"m_Delay": 9})), turn=(0, 90, 0))
            self.assertEqual(close(found.matrix(e.ACTOR, 1)), close(matrix([1, 0, 0], turned([0, y, 0]), [1] * 3)))

    def test_angles_that_are_not_given_stay_as_they_are(self):
        for space in (0, 1):
            turns = [
                ("SetRotation", {"gameObject": MINION, axis: 45.0, "space": space}) for axis in ("yAngle", "zAngle")
            ]
            found = show(machine(INIT, *turns, ("SpellFinishAction", {"m_Delay": 9})))
            self.assertEqual(close(found.matrix(e.ACTOR, 1)), close(matrix([0] * 3, turned([0, 45, 45]), [1] * 3)))

    def test_nothing_can_be_a_part_of_its_own_parts(self):
        circle = "SetParent", {"gameObject": ("", 3), "parent": MINION, "worldPositionStays": True}
        found = show(machine(INIT, in_hand(), circle))
        self.assertEqual(close(found.matrix(e.ACTOR, 1)), NOWHERE)

    def test_a_variable_without_a_name_is_nothing(self):
        # Many actions name nothing where they could name something. That isn't the minion.
        init = "SpellInitActorVariables", {"m_actorObject": MINION, "m_rootObject": {"variable": ""}}
        lets_go = "SetParent", {"gameObject": ("", 3), "parent": {"variable": ""}, "worldPositionStays": True}
        found = show(machine(init, lets_go, ("GetPosition", {"gameObject": MINION, "vector": {"variable": ""}})))
        self.assertEqual(found.hung[1], [(0, (e.ORIGIN, True))])
        self.assertEqual(found.stage.value({"variable": ""}, 7)(1), 7)

    def test_the_game_takes_it_out_when_the_entrance_is_over(self):
        # The animation leaves the hand somewhere else, but the minion doesn't care.
        far = "SetPosition", {"gameObject": ("", 5), "y": 7.0, "space": 1}
        found = show(machine(INIT, in_hand(), waits(1), Next=([far, ("SpellFinishAction", {})], {})))
        self.assertEqual((found.lands, found.matrix(e.ACTOR, 2)), (1, NOWHERE))
        self.assertTrue(found.actor.shows(5))

    def test_without_an_end_it_is_there_after_its_last_move(self):
        self.assertAlmostEqual(show(machine(INIT, in_hand()), animations=[rises()]).lands, 1, delta=0.05)
        self.assertEqual(show(machine(INIT)).lands, 0)

    def test_it_can_appear_later(self):
        appears = "ActorSetVisibilityRecursiveAction", {"m_GameObject": MINION, "m_Visible": True}
        found = show(machine(INIT, waits(0.5), Next=([appears], {})))
        self.assertEqual([found.actor.shows(t) for t in (0.4, 0.6)], [False, True])


class Others(unittest.TestCase):
    def test_things_can_be_switched_on_and_off(self):
        off = "ActivateGameObject", {"gameObject": ("", 3), "activate": False, "recursive": False}
        on = "ActivateGameObject", {"gameObject": ("", 3), "activate": True, "recursive": False}
        found = show(machine(off, waits(1), Next=([on], {})))
        self.assertEqual(
            [[found.shows(i, t) for i in range(3)] for t in (0.5, 1.5)], [[True, False, False], [True] * 3]
        )
        self.assertEqual(found.wakes(2), [1])

    def test_numbers_of_a_machine_change_a_material(self):
        fades = "EaseFloat", {"fromValue": 0.0, "toValue": 4.0, "time": 2.0, "easeType": 21}
        fades[1]["floatVariable"] = {"variable": "Strength"}
        sets = "SetMaterialFloat", {"gameObject": ("", 5), "namedFloat": "_Intensity", "everyFrame": True}
        sets[1]["floatValue"] = {"variable": "Strength"}
        found = show(machine(fades, sets, variables={"Strength": 9}))
        self.assertEqual([found.timeline.numbers(2, 0, t)["_Intensity"] for t in (0.5, 1, 3)], [1, 2, 4])

    def test_the_board_gets_darker(self):
        dark = "SetAmbientColorAction", {"m_Color": dict(zip("rgba", (0, 0.42, 0.82, 1))), "m_EveryFrame": False}
        found = show(machine(waits(1), Next=([dark], {})))
        self.assertEqual([close(found.shade(t)) for t in (0.5, 1.5)], [[1, 1, 1], [0, 0.5, 1]])

    def test_the_camera_shakes_less_and_less(self):
        shakes = "MainCameraShakerAction", {"m_Amount": {"x": 0.1, "y": 0.5, "z": 0}, "m_Time": 2.0, "m_Delay": 1.0}
        [(begins, lasts, much, strength)] = show(machine(shakes)).shakes
        self.assertEqual((begins, lasts, much, strength(0.25)), (1, 2, 0.5, 0.75))

    def test_what_is_heard(self):
        plays = "AudioPlayClipAction", {"m_Sound": ("", 5), "m_Delay": 0.5}
        voice = "ActivatePlaySoundSpellsAction", {}
        with mock.patch.object(e, "read_things", return_value={5: ("clip", "roar")}):
            found = show(machine(plays, waits(1.2), Next=([voice], {})))
        self.assertEqual([(one.at, one.clips) for one in found.stage.heard], [(0.5, ["roar"])])
        self.assertEqual(found.stage.voice, 1.2)

    def test_actions_that_nobody_knows_are_counted(self):
        self.assertEqual(show(machine(("Strange", {}))).stage.unknown, {"Strange": 1})


class OldAnimations(unittest.TestCase):
    def setUp(self):
        curve = {"m_Curve": [{"time": 0, **{f: dict(zip("xyz", v)) for f, v in self.three((0, 0, 0))}}]}
        curve["m_Curve"].append({"time": 2, **{f: dict(zip("xyz", v)) for f, v in self.three((4, 0, 0))}})
        fades = {"path": "", "classID": 23, "attribute": "material._Color.a", "curve": {"m_Curve": [key(0, 0.5)]}}
        tree = {"m_PositionCurves": [{"path": "arm", "curve": curve}], "m_FloatCurves": [fades], "m_WrapMode": 2}
        self.animation = e.OldAnimation(tree)

    @staticmethod
    def three(value):
        return (("value", value), ("inSlope", (2, 0, 0)), ("outSlope", (2, 0, 0)))

    def test_they_can_be_asked_the_same_as_newer_ones(self):
        self.assertEqual(self.animation.at(e.crc("arm"), e.TRANSFORM, e.PLACE, 1), [2, 0, 0])
        self.assertIsNone(self.animation.at(e.crc("leg"), e.TRANSFORM, e.PLACE, 1))
        self.assertEqual((self.animation.ends, self.animation.repeats), (2, True))
        self.assertEqual(self.animation.material(e.crc(""), {1: ("_Color", True)}, 1), {"_Color": {3: 0.5}})
        self.assertEqual([e.inside_of(self.animation, t) for t in (0.5, 2.5, 5)], [0.5, 0.5, 1])

    def test_the_oldest_ones_say_it_in_another_way(self):
        curves = {"_TintColor.a": 0.5, "_MainTex.offset.y": 2, "_Strength": 3}
        floats = [
            {"path": "", "classID": 21, "attribute": name, "curve": {"m_Curve": [key(0, value)]}}
            for name, value in curves.items()
        ]
        names = {1: ("_TintColor", True), 2: ("_MainTex_ST", True), 3: ("_Strength", False)}
        found = e.OldAnimation({"m_FloatCurves": floats}).material(e.crc(""), names, 1)
        self.assertEqual(found, {"_TintColor": {3: 0.5}, "_MainTex_ST": {3: 2}, "_Strength": 3})

    def test_a_machine_can_change_how_fast_they_are(self):
        half = self.animation.faster(0.5)
        self.assertEqual([half.at(e.crc("arm"), e.TRANSFORM, e.PLACE, t) for t in (1, 2)], [[1, 0, 0], [2, 0, 0]])
        self.assertEqual((half.ends, half.repeats), (4, True))
        self.assertEqual(half.material(e.crc(""), {1: ("_Color", True)}, 1), {"_Color": {3: 0.5}})
        slows = "SetAnimationSpeed", {"gameObject": ("", 3), "animName": "falls", "speed": 0.5}
        plays = "PlayAnimation", {"gameObject": ("", 3), "animName": "falls"}
        with mock.patch.object(e.Show, "old_animation", return_value=self.animation):
            [(at, animation)] = show(machine(slows, plays)).started[1]
        self.assertEqual((at, animation.ends), (0, 4))

    def test_one_that_is_over_lets_go(self):
        actor = e.Actor(mock.Mock(posed=e.Show.posed, matrix=lambda *_: NOWHERE, holder=lambda _: None))
        self.animation.repeats = False
        actor.playing.append((0, self.animation))
        self.assertEqual([actor.at(t)[3] for t in (1, 3)], [2, 4])
        actor.poses["place"].append((2.5, [9, 0, 0]))
        self.assertEqual([actor.at(t)[3] for t in (1, 2.4, 3)], [2, 4, 9])
        self.assertEqual(actor.at(-math.inf, still=True), NOWHERE)


class Films(unittest.TestCase):
    def test_what_takes_hidden_pictures(self):
        def shown(name, is_on=1, machine=None):
            things = {1: thing("root", 2, 3), 2: placed(1), 3: ("MonoBehaviour", script(of=1)), 4: ("MonoScript", name)}
            raw = {3: (struct.pack("<iqiiq", 0, 1, is_on, 0, 4), 0)}
            effect = {"name": "one", "machine": machine, "wait": 0, "sounds": {}, "parts": {}}
            with mock.patch.object(e.Reading, "effect", return_value=effect):
                return e.Show(some_parts({"one": Things(things, raw=raw)}), ("one", 1))

        films, other = {"m_ClassName": "RenderToTexture"}, {"m_ClassName": "Spell"}
        found = shown(films)
        [film] = found.films
        # The game makes a square for it, which moves with the script's thing.
        self.assertEqual((film.thing, film.of, film.on, found.below(0)), (0, 0, 1, [0, 1]))
        self.assertTrue(found.draws(1, 1))
        # Something can switch it on later, in two ways, and off again.
        first = "EnableBehaviour", {"gameObject": ("", 1), "behaviour": "RenderToTexture", "enable": 1}
        enabled = {"TargetObject": ("", 3), "TargetTypeName": "RenderToTexture", "PropertyName": "enabled"}
        second, third = (("SetProperty", {"targetProperty": enabled | {"BoolParameter": on}}) for on in (1, 0))
        for switch in (first, second):
            does = machine(waits(1), Next=([switch, waits(1)], {"FINISHED": "Last"}), Last=([third], {}))
            later = shown(films, is_on=0, machine=does)
            self.assertEqual([later.draws(1, time) for time in (0.5, 1.5, 2.5)], [False, True, False])
            self.assertEqual(later.seen(1, 4), [[1, 2]])
        # If nobody knows what does that, it is on.
        self.assertEqual(shown(films, is_on=0).seen(1, 4), None)
        self.assertEqual(shown(other).films, [])


class Machines(unittest.TestCase):
    """What a machine does by itself, and what it is told by the things of the entrance."""

    hides = "ActivateGameObject", {"gameObject": ("", 5), "activate": False}
    appears = "ActivateGameObject", {"gameObject": ("", 5), "activate": True}

    def test_it_does_something_before_the_game_tells_it_anything(self):
        def found(start, **states):
            does = machine(INIT, waits(1), Next=([self.appears], {}), **states)
            there = show(does | {"start": start})
            return [there.shows(2, t) for t in (0, 0.9, 1.1)]

        self.assertEqual(found("Birth"), [True, True, True])
        self.assertEqual(found("Asleep", Asleep=([self.hides, ("SpellFinishAction", {})], {})), [False, False, True])
        goes_on = {"Asleep": ([], {"FINISHED": "Hides"}), "Hides": ([self.hides], {})}
        self.assertEqual(found("Asleep", **goes_on), [False, False, True])
        goes_on["Asleep"] = [waits(1)], {"FINISHED": "Hides"}
        self.assertEqual(found("Asleep", **goes_on), [True, True, True])  # The game doesn't wait for that.

    def test_an_animation_tells_it_to_go_on(self):
        plays = "AnimatorPlay", {"gameObject": ("", 5), "stateName": "Play"}
        turns = animation([part(0, e.TRANSFORM, e.TURN)], still=[0, 0, 0, 1])
        does = machine(INIT, self.hides, plays, Shows=([self.appears], {}))
        does["ways"]["Show"] = "Shows"
        begin = e.Show._component

        def component(self, node, kind, place):
            node.tells = "Show" if node.path == "arm/hand" else None
            begin(self, node, kind, place)

        def found(*events):
            turns.events = [*events]
            changed = {"state": lambda *_: turns, "_component": component}
            with mock.patch.multiple(e.Show, **changed):
                there = show(does)
            return [there.shows(2, t) for t in (0.4, 0.6)]

        self.assertEqual([found(), found(0.5)], [[False, False], [False, True]])

    def test_a_script_holds_the_minion(self):
        def found(events, animations=(), turn=(0, 0, 0)):
            with mock.patch.object(e.Show, "_component", lambda *_: None):
                there = show(machine(INIT, ("SpellFinishAction", {"m_Delay": 9})), turn=turn, animations=animations)
            there.holds, there.switches[2] = [2], events
            there._known.clear()
            return there

        self.assertEqual(found([(-math.inf, False)]).actor.at(1), NOWHERE)
        held = found([(-math.inf, False), (0.5, True), (2, False)])
        self.assertEqual([held.actor.at(t)[3] for t in (0.4, 0.6, 2.1)], [0, 1, 0])
        self.assertEqual(held.actor.at(1, still=True), NOWHERE)
        switch = animation([part(0, e.SCRIPT, e.crc("m_Enabled"))], still=[1])
        self.assertEqual(found([(-math.inf, False)], [(2, switch)]).actor.at(0.5)[3], 1)


if __name__ == "__main__":
    unittest.main()
