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
- **What only looks alike:** the two `parseId3` (they read different things), Wrapped's two sample slides, the card's two style menus.
- **What only the tests use:** the hooks they need to try things without a phone or an account.
- **Compose's strong skipping:** a switch for the whole app, not a clean.
