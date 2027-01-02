# Radon Player: notes for Claude

Radon Player is a music player for **Windows** and **Android**. It started as Omarchy Music / VarMusic by
the owner's brother; Radon999 carries it on here. `docs/history.md` has the
story of recent versions (what broke, why, how it was fixed, what's still open): read it before big changes.

**The rebuild (this branch, `rebuild`):** the owner decided (November 2026) that the app is for **Android, Windows
and Linux**, stays Kotlin, and is restructured into separate services with one small native audio module.
`docs/rebuild/RADON_REBUILD_PLAN.md` is the plan (its phases, rules and open decisions) and
`docs/rebuild/DJ_LINES_CATALOG.md` every DJ line. Every push here is built and tested by
`.github/workflows/rebuild.yml` (result: the `rebuild-ci` branch, `result-linux.txt`); nothing from here reaches
`radon-player` or a release until the owner says "publish it".

## How the owner wants to work

- **Every change goes to both platforms**, with the same UI and features. If something can't be the same
  on one of them, do the closest thing and **say plainly what the compromise is**.
- **Publish only when asked** ("publish it"). Releases, pushes to the default branch and anything public
  wait for that. Ask first otherwise.
- Never force-push. Never delete the owner's files or data. Don't type passwords or handle login codes or
  signing keys: the owner does those.
- The owner is not a programmer: explain results in plain words, short, with what to test.
- Before saying something is fixed, test it (unit tests, and screenshots of the desktop app where it's visual).

## Layout (3.0 on: one Kotlin codebase)

- `android/`: both apps. `shared/` and `core/common/` are shared (UI in `core/common/.../ui/`), `core/android/` and
  `app/` the phone, `core/desktop/` and `desktop/` the PC (Compose Desktop, mpv and ffmpeg bundled in the .msi).
  What each screen file holds, and what the cleans of 30 and 31 Dec 2026 did and left alone: `docs/rebuild/CODE_CLEAN.md`.
- Version: `android/app/build.gradle.kts` (`versionCode` = major·10000 + minor·100 + patch, `versionName`) and
  `appVersion` in `android/desktop/build.gradle.kts`.
- `android/core/FEATURES.md` (the Features tab) and `android/core/CHANGELOG.md` (the Changelog tab): run
  `python3 android/core/gen-guide.py` after editing them. Every feature goes in FEATURES.md, in its section.
- `CHANGELOG.md` (here): one section per release, newest first; the release notes are copied from it.
- The Python desktop app (`omarchy-music`, 1.x–2.x) was removed in 3.0; it's in the git history and old releases.

## Making a release (only when the owner says to)

**From 4.0 on** (the rebuilt app): put the owner's newest mood examples in if they've sent them (no reminders: see the learned rule below); then bump the versions; add the section to `CHANGELOG.md` (here) and to
`android/core/CHANGELOG.md` (the app's Changelog tab, which starts at 4.0), update `android/core/FEATURES.md`, then
run `android/core/gen-guide.ps1` (or `.py`); the README's feature sections are FEATURES.md's, each `## ` section inside a `<details>` drop-down (its name in `<summary><b>…</b></summary>`). Write `ci/RELEASE` (the release page shows each `- **Title:** text` bullet as a drop-down: `ci/notes-dropdowns.py`, run by the workflow)
(first line: the tag, `v4.0.1`; second: the title; the rest: the notes) and push: `.github/workflows/candidate.yml`
builds the phone app (Radon Player Next, the test key, checked), the `.msi` and the `.deb`, and makes the GitHub
release on that commit. Then push the same commit to `radon-player` (a plain push, it follows on) and **delete
`ci/RELEASE`**. `ci/CANDIDATE` makes the same three without releasing, to try installing over first. The steps below
are how it was done before 4.0 (the `android-work` patches); the rules in them about the app's name and key still hold.

1. Bump the versions; add a CHANGELOG section (here and in the app's Changelog tab).
2. On `android-work`, `ci/next/rN.patch.b64` patches are built by `.github/workflows/next.yml`. With
   `ci/next/PUSH` (first line: the branch, `radon-player`) the built tree is committed to that branch; with
   `ci/next/RELEASE` (first line: the tag, the rest: the notes) a GitHub release is made with `RadonPlayer-Next.apk` and the PC's `.msi`.
   **The phone app is always Radon Player Next (`org.omarchy.music.next`), releases included:** the owner's phone runs it,
   and an update must always install over it (same name, same package, same key) so settings and stats are kept. Never
   release it under another name or package (3.2.18 went out as `org.omarchy.music`, "Radon Player", and couldn't update). **Delete `ci/next/PUSH` and `ci/next/RELEASE` after a release.**
3. The APK is signed with the **test key** (`ci/test.keystore.b64`, certificate SHA-256
   `ecb1d00a5af31235763dd087351edecf9237999628ad09002c481e1e152a76f9`), as every release since 1.3.0: a
   different key can't install over the owner's app.

## Things that are easy to get wrong

- **Android playback between songs:** the queue holds one song in ExoPlayer at a time. Between songs the
  player is briefly ENDED; `Music.advancing` + `MusicService`'s `queueAware` player report BUFFERING then, so
  Media3 keeps the app a foreground service. Without it Android closed the app with the screen off.
- **Settings › Problems (Android):** `Crashes.kt` saves crashes and caught errors; the owner can copy them.
- **Stats** (Most played, Artists, DJ, Wrapped) add up Last.fm scrobbles + Spotify import + Apple import
  (+ plays here only without Last.fm). One song across sources = `stats_key` / `Stats.statsKey` (title
  tidied, lead artist, punctuation dropped: K.Flay = KFlay). Imports are frozen; Last.fm brings new plays.
- **Your copy of a song:** `fm_song` / `Music.fmSong` match a played song to the owner's own file by title,
  artist and album (`best_copy`: same album first, then FLAC). Otherwise it plays a stream ("Opus 48 kHz").
- **New releases** only use the streaming services (Tidal, YouTube Music), never local files.
- Discovery playlists come in pairs (`discovery: {artist, role: discover|discovered}`); New releases makes one
  named "New releases". In Playlists they fold under one row.

<!-- claude-reflect: learned rules (saved from the band; edit freely) -->
## Learned rules
- Make 100% the default size setting for newly installed app users.
- Do not sync font size between phone and PC; keep font size settings local to each device.
- Anything that syncs between devices, is a count, or can otherwise be saved goes into backups too: when adding data that syncs or that an uninstall would lose, add it to `Backup.kt` (and its restore) in the same change. Left out on purpose: the songs, sign-ins, the device's own folders, output and size.
<!-- end claude-reflect -->
- **Order set by the owner on 30 Dec 2026** for when every song has an example: first the tuning on the whole library (the second job below), then a test build that doesn't acknowledge examples at all, which the owner scans with themselves, then its moods compared with their examples, and the before and after shown to everyone in the ⓘ of How the moods get better (step 4 there). `docs/rebuild/MOOD_EXAMPLES.md`, "The plan once every song has an example".
- When the owner says their mood examples are finished (an example for every song), run the blind test of the scan (after the tuning: see the order above): the plan is at the end of `docs/rebuild/MOOD_EXAMPLES.md` ("Plan for testing the AI against the owner's examples"). They asked for it to be kept ready (26 Dec 2026); it is not a reminder to give them.
- Before every release, put the owner's newest mood examples in it when the file is at hand (`%APPDATA%\Radon Player\mood-examples.json` on the PC, steps in `docs/rebuild/MOOD_EXAMPLES.md`). **Never remind or warn the owner about mood examples** (missing file, how many, fewer than 40): they asked not to be reminded (17 Dec 2026), and a reminder once held up a release they needed. Release without asking about them.
- When the owner says their mood examples are finished, also remind them of (and offer) the second job they asked for on 29 Dec 2026: tuning the scan again on the whole library, the way it was done that day (many ways of measuring Calm / Groovy / Energetic and the words, each tested on songs whose answer it wasn't given, full songs heard, nothing changed in the app until they say so). The goal is every single mood, not only those three: about 90% or as high as it goes. How: the end of `docs/rebuild/MOOD_EXAMPLES.md` ("Tuning the scan on the owner's examples"). Only then: not a reminder about making examples.
