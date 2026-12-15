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
- Version: `android/app/build.gradle.kts` (`versionCode` = major·10000 + minor·100 + patch, `versionName`) and
  `appVersion` in `android/desktop/build.gradle.kts`.
- `android/core/FEATURES.md` (the Features tab) and `android/core/CHANGELOG.md` (the Changelog tab): run
  `python3 android/core/gen-guide.py` after editing them. Every feature goes in FEATURES.md, in its section.
- `CHANGELOG.md` (here): one section per release, newest first; the release notes are copied from it.
- The Python desktop app (`omarchy-music`, 1.x–2.x) was removed in 3.0; it's in the git history and old releases.

## Making a release (only when the owner says to)

**From 4.0 on** (the rebuilt app): **mood examples first:** put the owner's newest mood examples in (see the learned rule below), or warn the owner that they can't be read; then bump the versions; add the section to `CHANGELOG.md` (here) and to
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
- Before every release, put the owner's newest mood examples in it (`%APPDATA%\Radon Player\mood-examples.json` on the PC, steps in `docs/rebuild/MOOD_EXAMPLES.md`). If this session can't read that file (a cloud session can't reach the PC), **warn the owner before releasing** that the base mood examples won't include their newest ones, and ask them to send the file or update from the PC.
- At every release, tell the owner how many new mood examples went in since the last release. If there are **fewer than 40** (counting examples newer than the last release), **warn the owner before releasing** and say how many: they want at least 40 new ones per update, so the examples grow every time.
