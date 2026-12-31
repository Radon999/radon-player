# The code clean after 9.2.2 (30 Dec 2026)

The owner asked for it once everything was working ("Everything is working, go ahead and do the code cleaning"). Nothing in it should look
or work differently: a difference is a fault of the clean.

## What was done

- **Code nothing reaches, out.** Found with the shrinker's list of what's never reached (both apps, all libraries), then each looked at by hand. Among them: the
  ElevenLabs voices' code (the voices themselves left long ago), the DJ's "reading the room", the "keep for good" question's leftovers, old wrappers in `Music`,
  the desktop's own tag check.
- **Doubled code joined:** the byte readers of the tag code (`TagBytes`), the tag library's part of `ExtraTags` (`TagLibrary`), Spotify's sign-in
  (`SpotifyLogin`), unpacking on the PC (`PcTar`), what the imports keep (`KeptPlays`), the rows of the queues, Wrapped's glow, the "clear this history?" box, a
  clip falling back to a still card (`makeCardClip`).
- **The four biggest screen files split by topic**, moved line for line (`ui/`):
  - `Sheets` → `SettingsRows` (what a row is built from), `SettingsConnect`, `SettingsTools`, `SettingsPlayback`, `SettingsLook`, `EqSheet`, `SongDialogs`
  - `Screens` → `SearchTab`, `MusicDupes`, `DjScreen`, `PlaylistsView`, `ArtistPages`, `MusicLists`, `MostPlayed`
  - `VisualizerTab` → `VisDrawing`, `VisState`, `VisColours`, `ChoiceMenu` (the drop-down used everywhere), `MyVis`
  - `Makers` → `MakerParts`, `LookMaker`, `LayoutMaker`, `VisMaker`, `MyPresets`, `Favs`, `WrapMaker`
- A new row of Settings goes in a file whose name begins with `Settings` (or in `Sheets.kt`): `SettingInfoTest` reads those to check that each has its ⓘ.

## Left alone, on purpose

- **The effects' and visualizers' repeated set-up lines:** each part sets up its own numbers. Joining them makes functions too long to be compiled, or more work each frame.
- **What only looks alike:** the two `parseId3` (they read different things), the card's two style menus.
- **What only the tests use:** the hooks they need to try things without a phone or an account.
- **Compose's strong skipping:** a switch for the whole app, not a clean.

# The tidy after 9.2.6 (31 Dec 2026)

The owner asked for it once 9.2.6 was out ("go ahead and take a look at the code and tidy it up"). Again nothing in it should look or work differently.
("Skip to this set", in the same version, is a feature of its own: a commit apart.)

## What was done

- **Names imported, not written out:** `org.omarchy.music.X` in full (about 2,350 times), and the platforms' and Compose's own names used more than once
  in a file (about 2,250), are imports now, in order. Left in full: a name used once in a file (theirs), one that would mean something else there
  (`java.awt.Color` beside Compose's), and a call where a parameter or a function has the same name (`Downloader`'s `httpBytes`, `Stats.statsKey`).
- **Notes back on their code:** some 50 had been cut off from their function by something put in between.
- **Doubled code joined:** the phone's unpacking (`PhoneTar`, three times), a tag's words (`TagBytes.words`, six times), the widgets' drawing and pickers
  (`HomeWidgets.draw`, `WidgetSetup`), the sign-ins' secret (`loginSecret`), Queue History's and DJ History's saving (`SaveSoon`), sharing a card or a clip on
  the phone (`sendFile`), the tools that are one press (`OnePressScreen`), Wrapped's sample slides (`WrapSampleFrame`).
- **Split by topic** (`ui/`): `Library` → `MoodsTab`, `SongOptions`; `WrappedScreen` → `WrapStyles` (the styles, `WS`), `WrapSamples` (the sample slides).
- Out: what nothing reached (an old reading's `aiOutdated`, a count of the words read here), unused imports, doubled blank lines.

## Left alone, on purpose (besides the above)

- **The four services' start in front** (`UpdateService`, `ClipSaveService`, `SyncService`, `DjMicService`): a few lines each, and what Android closes an app for.
- **The queues' lists** (`CutQueue`, `LyricsQueue`, `MoodQueue`) and the kept answers (`SongYears`, `FlacDepths`, `LyricsScan`, `LyricsAutoSync`): alike in shape, each its own data.

# What nothing reached (31 Dec 2026, 9.2.9)

The owner asked for every unused screen and piece of code to go, after a scan the notes named turned out to have no button.

- **Screens without a way in:** Albums, EPs and singles (`AlbumTruth` keeps the look-up Wrapped's top singles use), Songs alone in an album,
  Loudness check (out since 3.0.0; what was left of its file is `IdentifySound`).
- **Settings taken out in 3.0.0 whose sound code still ran, always neutral:** ReplayGain, Balance, Tilt (`EqProcessor`, `MpvEngine`, `EqControl`).
- **New releases' daily look** (off since 9.0): the bell with what it had found before went in 9.2.10 (the owner's); what it held of the time shown is folded into the tabs' list once (`NewReleaseRules.withBell`).
- Kept in state.json and read by nothing (`art_colors`, `mic_asked`, `replay_gain`, `top_mine_only`); an older file that has them still reads.
- **How it was looked for:** every declaration, member by member, for a use outside itself and outside what is unused itself; every `ui.tool`, sheet and page
  key for something that opens it; every ⓘ for its row; pictures, values and the compiler's warnings. Mind what only looks unused: names made up as they are
  used (`"$key-login"`), objects under a short name (`import … as B`), and what the tests alone use (left, as above).
