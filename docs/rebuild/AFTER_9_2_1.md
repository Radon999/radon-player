# What goes into 9.2.2 (on the branch claude/speaker-dac)

The owner's go-ahead (30 Dec 2026): release it if hands-free through the DAC works ("flawlessly", the same day); if 9.2.2 then has no issues, the deep code clean is next.

- **Confirmed by the owner in 9.2.1 (30 Dec 2026):** the Neon frame effect round the screen ("looks really good. I love it"); changing
  sizes no longer stops the visualizer ("did not bug it out this time. Everything worked correctly"); "Your queues" is whole; the previews have the song's colours and your effects.
- **Neon frame round the cover:** the bright line stays on the cover, exactly as in silence; its faint glow swells out with the music and comes back,
  always joined to the line (the owner's: "The actual neon frame around the album cover shouldn't be lifting and moving off of it. I dislike that
  heavily"; the outline "shouldn't be detaching at all, just moving with the music"). In 9.2.1 the whole tube leapt out, thicker as it went. The glow
  stops before the phone's edges.
- **Previews showed a visualizer that isn't on (Vinyl):** one round the cover is kept apart from the middle one picked before it, which Now playing hides
  and the previews drew. `Vis.onNow()` says what Now playing shows; the look and effects previews, the Colours menu's, the Visualizer tab's "Same as Now
  playing" and the PC's Visualizer widget all ask it. The last two have no cover to go round, so they show the one along the bottom (none: the Visualizer
  tab's own). The previews' cover has the layout's shape (a circle, square…), and the one along the bottom shows with it.
- **Card videos on Facebook ("still a little choppy", smooth when the file is played):** it is said to show 30 pictures a second at most (guides by others; no
  page of Meta's was found, and nobody has measured it here), and leaves out half of 60. `ClipRules.SHARED_FPS`: one made for it has 30, each two of the sixty
  blended, the sound's levels spread (`Spectrum.spread`). Measured on a made-up beat: the biggest leaps 0.25 of the height, 0.27 at 60, 0.45 with half left out.
  The phone's pictures are now all the same time apart (the first stood 45 ms longer). **To confirm: how it looks on Facebook itself.**
- **A card's corners flickering:** 21 to 28 of the 1,848 pictures of the owner's 62 s video had the phone's round corners. `fxCorners`, `fxMid`, `starReach`, `Around.reachScale`
  and `MyVis.part` were one for the whole app, set by the screen's drawing while the video was drawn on another thread; each thread has its own now (`PerThread`).
- **Seen, not done:** the effects that move to the beat (`FxSound`) follow what is playing while a card's video is made, not the video's own sound.
- **Only Facebook gets the 30:** Instagram and the rest looked "really smooth" to the owner at 60, and they want to keep it there.

## Smoothness (the owner's, 30 Dec 2026: "a deep dive into the app… buttery smooth in every aspect")

Read through by two helpers (lists and screens; effects and visualizers), each find checked in the code before it was changed. How skipping is timed: `ci/phone-skip.sh`
(dispatch phone-gallery.yml with `check=phone-skip`; 24 songs with 3,000-pixel covers, skipped every 1.5 s, 0.4 s and 0.15 s).

- **Covers when skipping:** a cover inside a file wasn't kept in memory at all; in a playlist the song read ahead was the entry as the playlist kept it, not your song as it is
  now, so its cover was got ready under another key. `CoverStamp` (a cover's edition), `FileArtFetcher.Key`, `SongLook` (what's around the song, read in order).
- **The whole window made again at each frame for 0.7 s a song:** the window's background colour was read while composing (Main.kt). It's read where it's painted now. The slim
  bars, the mini player's line and the timed lyrics had the same fault on a smaller scale.
- **Measured on the check's phone** (no graphics card, so slower than a real one; skips 1.5 s, 0.4 s and 0.15 s apart, 55 in all): before, 1 cover of 55 came before the next skip and the
  last one 7 to 10 s after stopping; with the above, 42 of 55, the last one within 0.8 s. Then small copies of twenty covers around the song (`SongLook.small`), shown until the sharp one is read. With those: 55 of 55, the slowest 0.1 s.
- **A fault of this work's own, caught before it went out:** `NowVisOver` recorded into a layer with `once.record { }`: inside a drawing, the layer's density then asks the drawing's and the
  drawing's the layer's, without end (StackOverflowError), so any look with a visualizer over the cover stopped the app. All tests passed; the build's pictures showed an error box. Give
  `record` a `Density` of its own. `DrawnEachFrameTest.everyVisualizerOverTheCoverIsDrawn` and `ci/pc-look.sh` (the PC app put through looks, its Problems printed) look for it now.
- **A look is put on in one go** (`C.together`): it was set to a plain look, then to the cover's, twice a song, and with Scenes the last cover's colours showed behind the new one first.
- **Functions too long to be compiled:** drawVis, drawVis2, drawVis3, drawFx, drawFx2, 3, 4, 6, 7 and 8 are in parts. `DrawnEachFrameTest` fails if one drawn each frame reaches
  8,000 bytes again (Java's limit; Android's is 10,000 instructions).
- **Still effects** (mountains, grain, honeycomb…) are drawings of their own beside the moving ones, not worked out each frame. No pictures: those made the scene stop at a new song (8.4.8).
- **Lists:** `rememberAway` gathers what goes through all your music away from the screen, showing what the page showed last meanwhile. Most hung on `musicVersion`, which a counted
  play bumps too, so they were made again in the middle of every song; `songsVersion` is only your songs.
- **Switches** (`Prefs`): one map to Compose, so any switch written redrew everything that reads any. Each has its own mark now. The PC writes the file 0.12 s later, once.
- **Found, not done** (small, or not measured): the Glass cover's blur on the PC may be worked out each frame; `YourCopies`' lists are made by whoever asks first after a change to your music,
  sometimes the screen; the effects' clock starts again every ten minutes; Compose's strong skipping is off (a wide switch: with the code clean, if at all).
