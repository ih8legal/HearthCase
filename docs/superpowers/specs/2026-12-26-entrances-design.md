# Legendary minions come into play in their own way

Asked for by the owner on December 25, 2026: "Another good idea is to replicate the awesome entrance animations of the legendary cards, not all of them have them I don't think." And about hero cards: "I was thinking of having the animation transition to its hero form as in the game to complete the animation then fading away and being replaced by the card, Lord jaraxxus is a good example."

On December 26 he asked for this: "I'd like the token art to be the same size as the card and when the animation is done fade into the card. I'd actually like that for all cards to simulate how playing a card on the board actually looks like, the card fades into a token then slams on the board with corresponding weight. Then have the token fade back into the card seemlessly". And cards that replace the hero should come with "their own animation as they replace the original hero".

It builds on [how a card lands](2026-12-25-card-landing-design.md).

On December 26, 2026 the owner changed how it starts, after a video of Ragnaros: "for those special cards, instead of the card flying into the board view as the others do, the view should open and simulate the entrance as closely as possible to the game, in the case of Rag he burst through the board, so having the card slam and then burst through would be incompatible."

## What people see and hear

- A tap on a minion with an entrance of its own opens its page on the board. Nothing flies there and nothing slams. The card lies on the board and glows blue, like a card that is played in the game. Then it burns away, and the minion comes into play on the empty place: with its fire, water, tentacles or whatever it has. It is about as large as the card there, so we see its entrance from much closer than in the game. When that is over, the minion turns into the card.
- Its music, voice and effects are heard at the moments when the game plays them. "Entrance" on the card's page has all of that too.
- The card glows for as long as the entrance loads, up to 8 seconds. If that isn't enough, it stops glowing and just stays. The next time everything is there already.
- A tap skips the rest. If the phone is busy for a moment, the entrance waits for it and leaves nothing out.
- A card that replaces the hero does the same with its own animation. The hero that its class usually starts with lies there, until the new one has taken its place.
- All other minions and locations turn into their tokens while they rise from the library. They slam down like that, with dust, thud and cracks for what they cost, stay for a second or until a tap, and turn back into the card. A hero card without an animation would land like that as well. If one can't be loaded, the card just stays, like a minion's.
- While a token and its card turn into each other, both have their art in the same place and at the same size. `BoardLook` has the numbers for that, which come from the meshes of the frames: where the whole square of the art would be.
- It is under the same switch as the slam. Without the phone's animations the card is just there.

## Where it comes from

The game has a prefab for each of these minions (`m_CustomSummonSpellPath` in the card's definition), usually called "…_CustomSummon". It holds meshes, particle systems and sounds. A PlayMaker machine says what happens when, mostly by starting a timeline that moves everything and swaps the minion in.

`tools/entrances.py` runs on GitHub when the game changes, and turns each prefab into a file for the app. It takes the machine and the timeline apart:

| Module | What it does |
|---|---|
| `entrance_show.py` | Plays the machine and the timeline: when each thing is there, where it is, and what moves it. It also follows the minion, which hangs on different things on its way. |
| `particles.py` | A particle system's numbers: how many, from where, how fast, how long, and how they look |
| `hidden_pictures.py` | Pictures that an entrance takes of its own things all the time, and shows instead of them |
| `mesh_points.py` | The points of meshes that are held by bones |
| `model_paints.py` | What each material does, as the few steps that the app can mix. Diamond cards use the same. |
| `entrances.py` | Puts all of that into one file for each entrance, with the places of its textures and meshes on Blizzard's server |

There is no art in those files. The app gets textures and meshes from Blizzard's server when it needs them, like it does for diamond cards.

In the app, `entrances/` has what plays them. `Entrances` loads one, `EntranceShow` says what there is to paint at a moment, `ParticleCloud` moves the particles, and `EntranceStage` paints everything with OpenGL on a see-through part of the screen above the board. `ui/OwnEntrance.kt` connects that with the page.

## What we found out

- The game's camera is 32 units above its board, and the minion is 0.92 of the size that it was made with. Ours sees about 2.7 units from side to side once everything is in its place, and up to 2.3 times as much while something is still on its way. `Camera` finds out when that has to be, from where the minion is.
- A machine takes its first steps before any animation moves something. After it says that the minion has landed, the minion is at rest, whatever still moves its old place.
- Particles are random. They have the same seed each time here, so an entrance always looks the same.
- The oldest animations name each part of a color by itself (`_TintColor.a`), and belong to the material instead of to what paints it.
- The app paints on something see-through, and not on the board itself. So everything also needs an alpha that says how much of the board it hides.
- `FX/CommonFX` is the program behind most of it. The game keeps a description of each of its settings. Where that wasn't enough, all entrances together told the rest: an effect that the game's animation slides or dissolves away must be gone at the end. That is how we know that a texture is placed before it is swapped, that a mask only counts for the alpha, and that what dissolves by its second texture is gone when the factor is at 0.5.
- Materials that take their alpha from their colors ("ColorAsAlpha") can't be seen without any strength (`_Intensity`). Glows fade away like that, and particles hide of which only the trail should be seen.
- `_VertexMask` is a window that slides over a mesh, so that one end of it appears first and goes first.
- The colors of edges (`_FRESNEL_ON`) come after the colors were multiplied with the alpha. So an alpha of 0 there doesn't hide a thing: it makes it light, such as the flames of candles. Squares that lie flat on the board face away from us in the game, so all of each has the color of its edge.
- A variable without a name in one of the game's actions means nothing, and not the minion. That matters for what an entrance leaves on the board while the minion flies away.
- The board hides what is under it. Neptulon has a fish down there.
- A machine starts before the game tells it anything. What its first state does counts too: it hides runes that light up later, for example.
- Animations switch things on that are off at first, and scripts as well. One script holds the minion while it is on: Brann swings in on his vine that way, and Hadronox comes down on a thread.
- An animation can also tell the machine to go on.
- Playing a timeline doesn't hold a machine up, unless the action says that it waits for the end. Shaking the camera does, for as long as it shakes.
- Rend Blackhand waits right under the camera before he falls. The app shows nothing of a minion that high, or he would cover the whole board. This is a guess.
- The prefab that a hero card names only has a script, `HeroCustomSummonSpell`, and `m_NewHeroFX` in there is the one with the animation. All 36 can be played. The hero before isn't a part of them. That it goes once the new one is in its place for good is a guess, and it looks right.
- Weapons and one spell have entrances too, but those aren't on the board of minions, so the app doesn't use them.
- A shadow (`Custom/ContactShadow`) has no alpha: its texture is bright where it is dark. Some textures of `FX/CommonFX` have an alpha that only says when a part of them dissolves, and their colors say where something is.

### Hidden pictures

13 entrances take pictures of a few of their own things all the time (`RenderToTexture`), such as those of Ragnaros and The Lich King. A camera right above the board looks straight down, and a square or a part of the board shows what it sees. `EntranceStage` takes the same pictures before it paints everything else. We compared 12 of them with videos of the game:

- Smoke is only light and dark in the picture, and gets its colors and its alpha from a strip. Its strength is for the alpha.
- A hole has two pictures: what can be seen in it, and black rocks that fall away from something white. The second one says how much of the first can be seen, so the hole opens bit by bit.
- The script replaces a material's color with its own tint. It only uses that material if its kind is 0. If it has none then, the thing that shows the picture keeps its own, with its color.
- Rogues have a smoke of their own that gets dark purple from two colors instead of a strip.
- The Lich King's frost is about twice as bright on videos as its numbers say. We don't know why, so that is a number of our own.

`FX/DissolveFX` is only in the entrance of The Lurker Below. Its water is our own version, made from the names of its settings and a video.

## Left out

- The light around things that shine very brightly, because that would need several more passes.
- How the other minions on the board react.

## Approaches

| Approach | Good | Bad |
|---|---|---|
| Play the game's own effects from their data (chosen) | They look like in the game, new ones come by themselves, and nothing of Blizzard's is in our repo | A lot to rebuild, and some look a bit different |
| Films of each entrance | Exactly like in the game | Blizzard's art would be in our repo or on our server, several hundred MB of it |
| A few effects of our own, by the kind of minion | Little to load | Not what makes the game's entrances special |
