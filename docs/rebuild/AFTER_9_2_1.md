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
