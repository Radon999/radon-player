# What went into 9.2.1 (after 9.2.0)

**The owner tested 9.2.0 and said to release this (30 Dec 2026).** They test 9.2.1 next; the deep code clean comes only once
everything works.

- **Hands-free through a USB DAC with bit-perfect:** the beep (and the "done" sound) goes to the DAC as the DJ's voice does
  (`BeepRules`, `Voice.dacTone`); listening starts once it was heard; the paused song keeps its queue and its place
  (`UsbDirect.songFrames`); the volume isn't read while the app has the phone's sounds muted to listen. PC: bit-perfect's
  hold on the output is lent while the voice or the beep sounds (`MpvEngine.lend`).
- **A speaker's pause, skip and back:** the app now writes down each press that reaches it (Sound lately). Phone: silence
  played Android's way as bit-perfect music starts, so Android gives the buttons to this app. Windows: mpv no longer signs
  up for the media buttons itself. **Settled (30 Dec 2026):** the
  owner's speaker (wired, through a DAC) does the same in Tidal: Pause stops the sound while the seek bar goes on, skip and
  back do nothing. It silences itself and sends nothing over that cable, so there is nothing to fix in the app for it.
- **The DJ's genre sets take turns** (the owner's, 30 Dec 2026): a genre set was always one of the three genres played most, so
  nearly always Alternative. Now every genre with three songs or more has its set before one comes back (`KindRules.genreOrder`,
  `dj_genre_history`: kept across restarts and in the backup; one asked for counts as its turn; Christmas only in December).
  "You've been playing a lot of it" is only said of the three played most, and "keeping the alternative going" between sets not
  for a genre said in the last three times. To add when it goes into a version: FEATURES.md (the DJ's sets of one kind), both changelogs.
- **Song clip length up to 2 minutes** (the owner's, 30 Dec 2026): 90 seconds and 2 minutes added (`ClipRules.LENGTHS`).
- **Wrapped style, Lyrics card style and Song clip style moved** into Presets, look, theme, layout and effects (a preset saves
  them); the section they were in is now **Lyrics cards and clips settings** (Song clip length, Lyrics cards with sound, Plays on
  cards). Stars go by the setting's name, so they stay. FEATURES.md's section names are done; the changelogs are to add.
- **Wrapped in Your look, its pictures in the Style menu** (the owner's, 30 Dec 2026): with the Simple look they came out as in
  Simplistic mode, without the effects; with any look, effects you had picked were missing. They show the app as it is now
  (`WrapPages`, live), and a preset's pictures show the preset's effects. The slides of Wrapped themselves had them already.
- **The sizes are in Personalization › Size and part of a preset** (the owner's, 30 Dec 2026): Size of everything, Size of Now
  playing, Now playing visualizer size, Album cover size. A preset holds the phone's and the PC's apart (`PresetMoreRules.Sizes`,
  the last two fields of its line), so the owner's rule stands: sizes aren't synced. Ready-made presets and ones saved before
  leave them; a share code goes without; Size can be left out of the shuffle. FEATURES.md is done; the changelogs are to add.
- **Vibrancy moved** to Personalization › Colours, and **the two Presets leave my … visualizer switches** to Now playing's
  visualizer (the owner's, 30 Dec 2026).
- **Multiple queues moved** to Playback › Queue and shuffle, and **Folders** is in Your music by itself, in no drop-down of its own
  (the owner's, 30 Dec 2026).
- **Neon frame (the effect) follows the screen's round corners** and is thicker, with a glow (the owner's, 30 Dec 2026): Android 12 on
  tells the app how round they are (`screenCorners`, `edgeLine`); the PC follows its window's. Pulsing frame too.
- **Neon frame round the cover bumps with the music** (the owner's, 30 Dec 2026): it followed the bass's level, always at the top in a
  loud song; now it follows how far the music rises above its own quiet moments (`LevelLift`).
- **Previews are what you'd get, with the song playing** (the owner's, 30 Dec 2026): one place says how a look looks now (`SeenLook.kt`,
  `seenLook`), and every preview is drawn from it: Simple's and Now playing's were a made-up cover's; every look's visualizer was in the
  colour across the wheel; the visualizers', effects', themes' and layouts' pictures had a flat colour where Simple has the blurred
  cover. Presets, Looks, Themes, Layouts, Effects, Colours, Visualizers, Wrapped's Your look, the preset's lyrics card, the menu's dots.
- **A lyrics card's visualizer moves smoothly and with the beat** (the owner's, 30 Dec 2026: "extremely choppy and seemingly not timed
  correctly"): its video has 60 pictures a second, not 24 (30 for a card whose effects move without a visualizer); the bars ease as on Now
  playing instead of trembling (`Spectrum.levels`); each picture has the sound of its own moment (they came 40 ms early), and on the phone
  the pictures wait for the silence its sound coder puts first (`ClipMaker.soundLate`). The card's still parts are brought down once, not
  for every picture. Checked by ClipBeatTest, CardVideoBeatTest (PC) and `ci/phone-size.sh` with `ci/clip-beat.py` (Android). The video's
  file is somewhat bigger. FEATURES/changelog: say 60 a second.
- **The visualizers go on after Size of everything is changed on the phone** (the owner's, 30 Dec 2026): Android remakes the screen in one
  go, and Now playing asked for the sound in the moment the app wasn't "on the screen" yet: nothing asked again (`SpectrumHub.acquire`).
  Checked on Android by `ci/phone-size.sh` (phone-gallery.yml, check: phone-size).
- **The DJ says "you've been playing a lot of it lately" only of genres you have**: the last 30 days' songs, a third or more of the first's.
- **Your queues' heading is whole** with a theme of round corners (`QHead`: the tap's shape cut the words).
- Compiled for the phone, the PC and Linux; not tried on a real DAC.
- **9.2.0, tested by the owner on 30 Dec 2026:** moods, Personalization, cards and Wrapped, the DJ, Discord and the rest all work. Left to try at work: the car and headphones (hands-free with the car ignored, the sound staying in the earbuds, Pause on these devices, the volume after voice to text).
- **Friendship and rescans** (the owner's, 30 Dec 2026: "it never really seems to add songs to friendship when I do a rescan"): right. Friendship goes by
  the words only, and AI_VERSION stayed 5 when Friendship was added to what the AI is asked (8.4.25), so the readings made before weren't made again. In the
  owner's moods.json of 29 Dec: 3,626 songs read by the AI, 84 with a Friendship score; 59 songs whose themes name friendship or loyalty have none. Tried for
  free instead: the app's own word reader on the 1,173 examples with words gives only wrong ones more (38 of 48 found either way). What helps is Read the
  words again (review), or raising AI_VERSION, which would spend the owner's money without asking: not done.
