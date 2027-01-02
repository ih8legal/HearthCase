# Plan

Manager: Claude

## Goal

A free, unofficial Android app for browsing Hearthstone card art, hearing each card's sounds and sharing them. Design: `docs/superpowers/specs/2026-12-23-hearthsounds-design.md`, for the sounds `docs/superpowers/specs/2026-12-24-game-sounds-design.md`, for golden art `docs/superpowers/specs/2026-12-25-details-and-golden-art-design.md`, for whole cards `docs/superpowers/specs/2026-12-25-whole-cards-design.md`, for diamond cards `docs/superpowers/specs/2026-12-25-diamond-cards-design.md`, for how a card lands on its page `docs/superpowers/specs/2026-12-25-card-landing-design.md`, and for how legendary minions come into play `docs/superpowers/specs/2026-12-26-entrances-design.md`. First build: `docs/superpowers/plans/2026-12-23-first-build.md`.

## Out of scope

Battlegrounds, tokens, other languages, accounts, in-app messages, an app for iPhone.

## Decisions

Newest first, with the reason, so nobody reopens them by accident.

- People correct the transcripts together. Holding a sound opens how sure its words are and lets somebody fix them, and the settings have a page with one line after the other. The card page itself says nothing about how sure they are: the owner doesn't want to show that to everybody, only "Transcript wrong? Long press to help fix it." A fix counts for everybody once two people say the same. The owner's own ones count at once (`corrections.txt` on the branch `words`). `tools/words.py` puts it all together. What nobody has built yet: the small service that collects the fixes from all devices. The owner wants that last. Until then, `Corrections` keeps them on the device.
- What people read about the transcripts says "AI" and "speech-to-text", not "computers": that sounded dumbed down to the owner. The sheet for fixing a transcript has no heart and no share button, because both are right there on the row. Usual words such as "Four" and "Horsemen" aren't listed as names.
- Everything that people can read says "World of Warcraft®" in full, and the notice and the settings say "All rights reserved". The owner asked for both.
- The camera never moves while a minion comes into play. The owner didn't like it panning and zooming, and wanted tokens to jump at whoever watches. So a minion that jumps in the game comes even closer here (`Jump`), but all of it stays on the screen (`Flight`): the owner doesn't want a jump to be cut off by the edges. Those that fly in from the side, such as Deathwing, still do. At the top of its jump it crosses the lower edge of the board, and covers a bit of what is below. The board stays behind the clock: the owner compared that with a bar and a darker strip there, and with jumps over the upper edge. Only its token can be seen outside of the board. Heroes still have a camera (`Camera`) that shows the old one and the new one.
- An entrance waits 0.7 seconds for its sound at most. A late sound joins in where it would be by then. Nothing lands before the board is there. The card smolders from the first moment, so that it can be seen.
- People get the release build. Phones run it much faster than the debug build. The tests on the emulator still use that one.
- What is said in a sound is under its name, and the search finds it: "3 cards" and "41 lines" are next to each other above the results. The words come from the game's own texts (`words` in the card list). It has most lines of heroes and hardly any of minions. The owner also wants those, made by speech recognition on GitHub and checked against World of Warcraft's names.
- NPC heroes and weapons lie on the opponent's side of the board (`Seat.FOES_HERO`, `Seat.FOES_WEAPON`), which is at the same place on all boards. A boss says his line from the start of the game when his page opens, and it is the first one in his list. Only 12 of 910 have music for that. What makes him say the others comes from the names of the sounds (`tools/triggers.py`), because the game's program isn't read. `tools/weapon_owners.json` says whose a weapon is. That was checked by hand, so nothing goes in there that is only a guess. The owner asked for all of this.
- A hero who is among the collectible ones too isn't an NPC, unless he says something else there (`repeats` in `tools/build_index.py`) or has a weapon. The owner didn't want Anduin Wrynn twice. Bosses such as Kel'Thuzad in Naxxramas stay.
- NPCs (what nobody can collect: bosses, tokens and their weapons) get a tab of their own between Cards and Favorites, in dark blue instead of red, and are sorted by adventure. The owner picked this over a switch at the top and a place in the set menu.
- On a computer, the website opens a card's page next to the library (`LibraryAndCard`). It comes in from the right and looks like on a phone. The library makes room and can still be scrolled and searched. The owner asked for this. On a phone the website looks like the app. The Android app never does it, not even on a tablet.
- A weapon is put down softly, and the doors in front of it open with the sound that the game has for all of them (`Doors.kt`). The owner wanted weapons to have their own animation and sound. A few have an effect of their own in the game, which isn't read yet.
- Every card with a sound waits for it, also spells, but for three seconds at most.
- Dust in front of a minion gets thin after it has landed (`Veils.kt`). On the game's board it is small, but from as close as here it hid some of them until they turned into the card.
- The notice says that all content of both games belongs to Blizzard and that the app doesn't include or host any game files, and nothing about where they come from. The owner wants it that short and that general. "No game content" wouldn't be true, because the card list in the app has the cards' names, texts and lines.
- Minions that have an animation of their own in the game come into play with it, and so do 22 weapons and cards that replace the hero. The owner asked for all of them. They are under the switch for the slam. What looked wrong or can't be shown is left out, and those cards just slam: `LeftOut` in `tools/entrances.py`.
- Only minions and locations slam, because the game doesn't put anything else on its board. Whole cards lie on the board that came with their set, by day and by night: the owner didn't like the dust on a dark page. A new set needs its board in `tools/sets.json`, or it gets the first one.
- What is put on the board turns into its token in the air, lands like that, and turns back into the card after a moment. The token lies exactly where the card has its art, and is as large, so the card doesn't move when it takes that place. The owner wants one size from start to end and no pan at that moment: `BoardLook.spot` is the only place for it. `Camera` may follow what is on its way, only goes back if that would look larger or two heroes don't fit, and is at rest before the card comes.
- Heroes and weapons lie in their own places on the board of the card's set, like in the game: `Seat`, painted from `tools/seats.py`, which lists everything solid on a board and the table below it. Cards of a class find its usual hero there (`CardIndex.standing`). A weapon and a starting hero find an empty place. The owner asked for this. When the camera goes back for a hero, the whole board is behind that (`CardBox.BOARD`), and the camera never looks past it.
- A card with its own entrance flies to the board like every other one, and then never just stands there while that loads: it smolders. On Wi-Fi, the app loads what the cards on the screen need before somebody taps one (`Ahead`). It never does that where the internet costs something.
- Favorites live behind a bar at the bottom that hides while somebody scrolls down. The page has a tab for sounds, as pads on boards of the person's own, and one for cards. The owner chose this from mockups. They are kept as one text with the settings (`Favorites`), which Android backs up to the person's Google account, and the browser keeps for the website. What is kept there can't just get another name.
- Backups belong to the application id and the signing key. So the change of both (see below) came before anybody collected favorites for real.
- A hero without a card says hello when its page opens, under the same switch as the entrances.
- Spells have a sound "Cast" that is put together like the game does it, with every whoosh and bang at its time. It also plays when a spell opens, under the same switch as the entrances of minions.
- A card that is played to become another hero also has the view "Hero", with the frame that heroes have on the board and the card's own art.
- The website is made from the same code as the app, with Compose Multiplatform. The owner wants both to stay in sync by themselves, and a second set of screens would have to be changed by hand every time. What both need goes into `shared`.
- The website gets the game's files and the art through a relay of ours (`relay/`), because their servers don't let web pages read them. It only passes them on. Where the website and its relay will run isn't decided. Cloudflare's free plan would do for both (100,000 files a day through the relay), but the owner needs an account there and hasn't said yes.
- A card from the library slams down on its page like a minion in the game, and its music and voice can be heard then. The owner wanted both, with a way to turn them off, so there is a switch for each. Only whole cards do this, so nothing changes with "Art only".
- The app and the README say that the app doesn't include or host any game files. That is only true as long as nothing of Blizzard's is in this repo, so change those texts if T04 is ever needed.
- The app paints the scenes on diamond cards itself too, with OpenGL. Films of them would have to be made and kept in this repo, and they are Blizzard's art.
- The app paints whole cards itself, normal and golden, from the game's own frames, icons and fonts on Blizzard's server. There are no pictures of newer golden cards anywhere, and ready-made normal ones would be ten times as much to download. HearthstoneJSON's pictures are only for when that fails.
- Blizzard's card library and news are only for checking how a card should look. Neither the app nor the lists use their pictures.
- The app draws golden and signature art itself, because there is no picture or film of it to download. The game has a picture for each card with parts missing, and layers that move over it. The list says how to draw each one, the app gets the textures from Blizzard's server, and a small program (AGSL) puts them together. Android can only run that since version 13, so older phones just don't offer these versions.
- The app asks once how much to show, "Art only" or "All the details". The owner wants the app as it was to stay the simple choice, so what is new goes into the details. With them, the library shows whole cards instead of art. The choice can be changed in the settings.
- Everything about sounds comes from the game's own files on Blizzard's download server: which card they belong to when the list is made, and each sound when someone opens a card. The owner wanted nothing of Firestone's left in the project, so there is no backup. If this becomes a problem, we host the sounds ourselves on GitHub (T04). Blizzard hasn't given permission. The owner knows it and won't ask for now. Instead the app says in plain sight that it is a fan app and that the content is Blizzard's.
- The sounds aren't kept in a private repo. The app couldn't read one without a password that anyone could take out of it, and CI can unpack the sounds again in about two minutes.
- Don't use the Hearthstone Wiki (wiki.gg) for anything until its host answers the owner's message.
- No Blizzard art, sounds or logos in this repo. They load at run time.
- The app reads one index file made by `tools/build_index.py`, so changing a data source never touches app code. One is inside the app. The "Card list" job publishes newer ones on the `card-list` branch, and the app picks them up when it opens. An app only asks for the layout that it can read, which is the number in `index-13.json.gz`. How to draw golden and signature art is in a file for each set, how to draw whole cards in `frames.json`, and the scenes on diamond cards in `diamonds.json`. They are in `art-13` next to it and in `assets/art` in the app. The list has a mark (SHA-1) for each of these files, so the app notices when the one it has isn't the right one. Raise `SCHEMA` in that script if the layout changes in a way that installed apps can't read, or if the app starts to need something that older lists don't have. Once the app is released, also keep publishing the old layout for a while.
- Android's standard font and stock Material 3. The owner tried a decorated look and turned it down.
- The app is called HearthCase, like a showcase. It was Hearthsounds before, and so was this repo. GitHub forwards the old address, which older builds still use, so never make another repo called Hearthsounds. The package and the application id still have the old name.
- The application id is `io.github.ih8legal.hearthcase` and the key is only for this app, since 2026-12-30. The build prints both. Neither can change after the first release, because phones would take it for another app. The packages in the code are still called `hearthsounds`, which nobody sees.
- What nobody can collect (bosses and their cards, tokens) has a tab of its own in blue, because the owner wants it distinctly separate. It is a second list, `npcs.json`, that has places (`tools/places.json`) instead of classes, and it is only loaded when somebody wants to see it. `Card.home` says which list a card is in. Battlegrounds and Mercenaries are left out.
- The game has texts for what heroes and bosses say, but hardly any for minions. The "Transcripts" job lets two speech models listen to those, and only what both hear is used. What they found is on the `transcripts` branch. Measured on lines whose text the game has: 86 % of what both hear is right word for word.
- `ih8legal/HearthCase-PlanB` is an empty repo that the owner made in case Blizzard doesn't want its server to be used. Art and sounds would go there, never here, and only if the owner says so. The app can read them only while that repo is public.

- The `android-app-build` skill describes a log viewer that isn't copied here. It is GPL-3.0 code and this app doesn't need it.

## Lessons

- Blizzard's download server hands out the game's files one by one, and any part of a file, so nothing needs an emulator or an installed game. In CI, reading the 2 GB with sounds takes two to three minutes, once per game version.
- A whole card comes from a "prefab", a tree of things with meshes and materials. `tools/card_frames.py` explains how the tools read it. The numbers of the prefabs are in `tools/game_frames.py`. If one is missing after an update of the game, look for a new prefab of the same name (`Card_Hand_Ally`, `Card_Hand_Ability_Premium` and so on) in the manifest.
- The scene on a diamond card is a prefab too, but numbers in the game's newer files can stand for several things in one file. `Parts.numbered` picks the one with the right kind. `tools/diamond_models.py` explains the rest.
- Thirteen of the oldest scenes on diamond cards are run by a state machine (PlayMaker), and the others by a timeline. `tools/model_machine.py` and `tools/model_motion.py` explain them.
- How a legendary minion comes into play is a prefab as well ("…_CustomSummon"). `tools/entrance_show.py` plays its machine and its timeline, and `tools/particles.py` reads its particles. The spec says how we found out what the settings of its materials mean.
- What can be seen through needs an alpha here that says how much of the board it hides, because the app paints entrances on a see-through surface over it. The game paints right on its board, so some of its programs never cared.
- The figures on diamond cards have no bones. A texture has the place of each point in every few frames ("VAT"). Its pixels are numbers, so it must not be smoothed or made smaller.
- The game changes some numbers of its texts for each language (`m_LocaleAdjustments`). Without them, the names of locations are too large.
- Only the front of a card has the texture of its class. The other parts keep the one from the prefab, even if it says another class.
- Blizzard's servers sometimes drop a connection right away. The next try works.
- Golden art comes from a "material" and an "animation" for each card. `tools/art_looks.py` explains what is in them, `Look.kt` what the numbers mean, and `LookShader.kt` writes the program that draws it. The textures lie in about 900 files with 7 GB, and the first 400 KB of each say where they are.
- The numbers of the game's drawing programs are only names. Two programs draw nearly all golden and signature art, and what they do was worked out from their compiled code.
- The game links cards to sounds by number, and `tools/card_links.py` explains how. Everything starts at two of its files: `asset_manifest.unity3d` says where each number is, and `dbf.unity3d` has the card tables.
- What a spell sounds like isn't linked to its card. It comes from inside the effect that the game shows (`m_SpellPath` in a card's definition), and `tools/spell_effects.py` follows that through time without showing it. 1,037 spells have one with sounds. The other 1,300 have none there, or a silent one.
- The game also stores a volume and a delay for each sound that plays together with others. Only the "Entrance" rows follow them, which are a card's voice and music together.
- What happens when a minion comes into play is in the prefabs `Card_Play_Ally_SummonIn`, `…_Medium_PM` and `…_Large_PM`: the fall and tilt is their clip `AllyInPlaySpawn`, and they have the dust, the thud and the shaking camera as well. `landing/Landing.kt` has these numbers.
- Android's `cameraDistance` of a layer counts in 72 pixels, whatever the phone's density is.
- The game's sounds are Vorbis without the header that describes the codes. The vgmstream project has a table of all of them, and 7 are enough for the cards. If the job prints "Unknown Vorbis header", look for a newer version of that table.
- `ByteBuffer.position()` and the like return a plain `Buffer` on Android, so chained calls that work on a desktop don't compile.
- GitHub stops scheduled jobs after 60 days without any activity in the repo. If the card list gets old, start the "Card list" job by hand.
- About three in four pictures from HearthstoneJSON have flat bars around them: mostly white, sometimes gray, black or colored, and old ones can be ragged. `ArtTrim` was tuned on 780 cards. 512 px is the largest size they have.
- Heroes and minions can share a name (Ragnaros the Firelord), so look cards up by id.

- With `mainClock.autoAdvance = false`, a Compose test can stop at any moment of an animation and take a real screenshot. `ArrivalTest` puts several next to each other. Compose's test rule doesn't know the phone's animation setting, so things move there even though CI has animations off.
- Android's `UiAutomation` remembers what it was told about the screen and often misses what changes just then. Call `refresh()` on every node before you look at it, like `MovingArtTest` does. Without that, a card that was there wasn't found in 24 of 60 tries.
- Compose's test clicks wait until the screen stops changing. While a sound plays that is only at its end, so tests tap with `input tap`.

- In the scenes of cards that replace the hero, both portraits have the frame `Card_Play_Hero`, which is smaller than the one we paint (`Card_Hero_Skin`) and a quarter of a unit lower. `BoardLook.HERO` has both numbers.
- On the website, Compose and our painters share one WebGL context, and Compose leaves its samplers, masks and switches behind. `PageGl.draw` clears them first. Without that, things had holes and textures only showed their edge.

## Build and check

- `python3 -m unittest discover -s tools` checks the tools. It needs only Python.
- The app needs a card list in `app/src/main/assets/index.json`. CI makes it on every build: `tools/entrances.py`, `tools/game_sounds.py`, `tools/game_art.py`, `tools/game_frames.py` and `tools/diamond_models.py` read the game, and `tools/build_index.py` makes the list and the folders `art` and `entrances` next to it. After an update of the game, or a change in `tools`, that takes about 25 minutes, and most of it is for the entrances. To get one without reading 2 GB, take the published one: `mkdir -p app/src/main/assets && curl -s https://raw.githubusercontent.com/ih8legal/HearthCase/card-list/index-13.json.gz | gunzip > app/src/main/assets/index.json`. `npcs-13.json.gz` is the same for `npcs.json`, the list with what nobody can collect. The app downloads what it needs of these folders by itself.
- `./gradlew :app:testDebugUnitTest :app:assembleRelease` needs the Android SDK, so in most cloud sandboxes only CI can run it.
- CI also runs the app on an emulator and prints small screenshots into that step's log as base64 JPEGs, between SHOT-BEGIN and SHOT-END lines. Pictures whose name ends with "-large" are printed larger. After REPORT come measurements from the tests, such as how long the card list takes to load.

## Agents

| Agent | Smoke test passed | Notes (limits, reset time) |
|---|---|---|
| Claude | yes | Manager |
| Antigravity | yes | Free plan. Runs in Google's cloud, started by the owner at antigravity.google.com with the task's branch. How much it can do is counted per week. On December 26, 2026, that was enough for two steps of T11. |
| Codex | yes | Comments on pull requests can't start it at the moment, so the owner does, with the task's branch. It only has internet and can only build in an environment of Codex Cloud where that is switched on. |
| Grok | yes | Grok Build has agents in the cloud. The owner starts them. It did all of the website's tasks up to T23 on its own. |

## Tasks

The website's tasks are for Grok, which works on its own as `.agents/WEBSITE.md` says. Nothing goes into `main` until the owner and Claude have looked at it.

Live status comes from `python3 .agents/relay.py status`, not this table.

| ID | Task | Depends on |
|---|---|---|
| T01 | First build. Merged as #1 | |
| T02 | Get sounds from Blizzard's server, publish the index twice a day and let the app fetch it. Merged as #3 | |
| T04 | Only if Blizzard's server becomes a problem: unpack the sounds and host them on GitHub. Suggested: a public repo with nothing else in it | The owner's word |
| T05 | Read which sound belongs to which card from the game too, so nothing depends on Firestone. Merged as #4 | T02 |
| T06 | Give each class its own page, add Blizzard's sort orders, and show the unofficial notice. Merged as #5 | |
| T07 | Let people choose between art only and all the details, with golden and signature art. Merged as #6 | |
| T08 | Show whole cards, normal and golden, in the library and on a card's page, and turn the About page into settings. Merged as #7 | T07 |
| T09 | Show diamond cards with their moving scenes. Not the particles, and not the twelve heroes that have one. Merged as #8 | T08 |
| T10 | Let a card slam down on its page like in the game, with dust, thud and entrance, and add "Entrance" as a sound. Merged as #9 | T09 |
| T15 | Let legendary minions come into play in their own way, and hero cards show their hero first. Merged as #11 | T10 |
| T16 | Open the page of a legendary minion on the board instead of flying its card there, and play the 14 entrances that were left out. Merged as #12 | T15 |
| T17 | Show tokens as large as the card, let everything that is put on the board land as its token and turn back into the card, play the animations of cards that replace the hero, and greet with heroes that have no card. Merged as #13 | T16 |
| T11 | The website: library, card pages with art, and sounds, from the same code as the app. In pull request #10 | T10 |
| T12 | The website: settings, all facts, moving golden and signature art, and the picture in full screen | T11 |
| T18 | The website: whole cards, normal and golden, and one layer over OpenGL and WebGL | T12 |
| T20 | The website: a card lands on its page like in the app, with its sounds | T18 |
| T19 | The website: diamond cards | T18 |
| T21 | The website: own entrances of minions and heroes | T19, T20 |
| T22 | The website: share a clip with art | T11 |
| T13 | The website: a layout for large screens, mouse and keyboard | T21 |
| T23 | The website: compare it with the app, make it fast, try other browsers, and add a check that keeps both together | T13, T21, T22 |
| T25 | Weapons with their own sound and doors, heroes in one size, a steady camera, thinner dust, every card waits for its sound, and a shorter notice | T17, T23 |
| T26 | Favorites: cards and single sounds, on a page of their own, kept in Android's backup and in the browser. Heroes and weapons in their own places on the board, and nothing pans when the card comes | T25 |
| T24 | The website: what the review found | T26 |
| T14 | Publish the website and its relay, and again after every change on `main`. Set a limit per visitor for the relay | T24, and the owner's Cloudflare account |
| T03 | Release build and signing | T01, the owner's signing secrets |
