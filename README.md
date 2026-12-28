# HearthCase

A free, unofficial Android app for browsing Hearthstone cards and their art, hearing each card's sounds, and sending a clip to a friend.

Work in progress. Nothing is released yet.

## Try it

Every push builds a test version. Open the newest green run under [Actions](https://github.com/ih8legal/HearthCase/actions/workflows/build.yml), download `hearthcase-apk`, unzip it and install the APK. It needs Android 11 or later.

## Where things come from

Card details and normal art: [HearthstoneJSON](https://hearthstonejson.com). Sounds, golden and signature art, the frames, icons and letters of whole cards, and the figures on diamond cards: the game's own files on Blizzard's download server. The app draws the cards itself. The table of Vorbis headers, which the game leaves out of its sounds: [vgmstream](https://github.com/vgmstream/vgmstream). The tool that reads the game's art files: [UnityPy](https://github.com/K0lb3/UnityPy). A shared clip is an MP4 with H.264 and AAC. When the browser has no AAC encoder of its own, the page loads [FFmpeg](https://ffmpeg.org)'s AAC-LC encoder, compiled to WebAssembly (LGPL-2.1-or-later) and published as [@audio/encode-aac](https://www.npmjs.com/package/@audio/encode-aac) 1.3.0. That file is `aac.wasm.js`, loaded on its own so it can be replaced. Its license is [third_party/ffmpeg-aac/LICENSE.ffmpeg](third_party/ffmpeg-aac/LICENSE.ffmpeg).

## Unofficial

HearthCase is a fan project. It isn't affiliated with, sponsored by or endorsed by Blizzard Entertainment®. All card art, sounds, names and texts from Hearthstone® are © Blizzard Entertainment, Inc.

None of the art or sounds are hosted here. The app loads them from Blizzard's and HearthstoneJSON's servers. This repo only has a list of the cards, with their texts and with where their art and sounds are.

Hearthstone and Blizzard Entertainment are trademarks or registered trademarks of Blizzard Entertainment, Inc. in the U.S. and/or other countries.
