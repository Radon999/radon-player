# Radon Player

**All your music in one place, on your phone and your computer.**

Radon Player plays your own music files and the streaming services you already use, in one app for **Android**, **Windows** and **Linux**. Songs play in FLAC (hi-res where it's available), with a full equalizer and real sound-quality tools. It sorts every song into moods, has a personal DJ that talks over the music like a radio host, keeps your listening stats, and makes you a Wrapped any time you like.

The three apps are **one app built from the same code** (Kotlin and Compose Multiplatform), so every screen and feature matches. Pair a phone and a computer and the phone becomes its remote, and the two keep each other in sync.

(Formerly VarMusic, and before that Omarchy Music, made by Xavier Reid: the history of both is kept here.)

## Download

Get the latest version from the [releases page](https://github.com/Radon999/radon-player/releases):

| | File | How |
|---|---|---|
| **Android** | `RadonPlayer-Next.apk` | Open it on your phone (allow installing from your browser or files app when Android asks). |
| **Windows** | `Radon-Player-x.y.z.msi` | Run it. It brings its own player (mpv) and ffmpeg. |
| **Linux** | `radon-player_x.y.z_amd64.deb` | `sudo apt install ./radon-player_x.y.z_amd64.deb` (mpv and ffmpeg come with it). |

After that, updates come from inside the app (Settings › Update). **Works best with** a Tidal subscription plus your own song files.

**See it before you install:** the [website](https://radon999.github.io/radon-player/) has pictures of every part of the app and of all its scenes.

**Free and open source, and it always will be.** There's no company behind it and nothing to pay for.

## What it does

Tap a heading to open it. The same text is the app's own **Features** page (☰ menu). What each version changed is in [CHANGELOG.md](CHANGELOG.md).

<details>
<summary><b>Playing music</b></summary>

- **Now playing:** the big cover, with ☆ to favorite and ⋯ for options. Swipe the cover for the next or previous song, swipe up for the queue (scrolled down it, **↑ Top** goes back to its top and **↓ Back** then returns to where you were; the widgets have them too), tap for lyrics, double-tap to pause.
- **↑ Top and ↓ Back on every list:** scrolled down any list, ↑ Top goes to its top and ↓ Back then returns to where you were (the queue, your music, search, New releases…), on the phone, the PC and the PC's widgets.
- **Quality badge:** says exactly what you're hearing ("FLAC 24-bit/96 kHz", a stream's quality, "Offline"). On a stream, **⤓ FLAC** saves it.
- **Your copy first:** wherever a song turns up (a playlist, search, a radio, the DJ), your own file plays if you have it, with its cover and tags, even when your history names it a little differently. For an unreleased song listed under another name, **This is a song of mine…** (a song's Options) links it to your file once.
- **Streaming or on this device:** every song says where it plays from: its format ("FLAC 24", "MP3", ⤓ for a download) or **Streaming**.
- **Shuffle, three ways** (Settings › Playback › Shuffle): **Random** is pure chance; **Smart** favours songs you love but haven't heard in a while; **Unheard and neglected** plays only what you've never played or not for a long time. In Unheard and neglected, a song you've heard waits until the rest of the list has had its turn, across queues and restarts; a skipped song doesn't count as heard.
- **Repeat and Autoplay:** repeat a song or the list. Autoplay keeps similar songs coming when the queue ends; off, the music stops there (with Queues on, your next queue carries on first). Play after the last song starts it again. With the DJ on, only Repeat one is used.
- **Autoplay that knows you:** the songs autoplay and song radios bring are put in an order that fits you: songs you often play after the one playing, artists you love and the ones you play alongside them, your own copies, songs that sound alike (tempo and loudness) or share the mood or genre, and the artists you play at this time of day and on this output (the car, earbuds, the PC). Left out: anything you heard in the last three hours, songs you keep skipping (above all in their first seconds), and what you said no to. No artist twice in a row.
- **More like this, Less like this, Not for autoplay:** in a song's Options and an artist's menu. Autoplay, radios and the DJ follow them, and they sync between your phone and computer.
- **Per song:** its own volume (−12 to +12 dB), EQ and speed, remembered.
- **Mono** puts both sides in one earbud; **casting** sends music to a Chromecast, a Google speaker or a TV.
- **It remembers** the queue, your place in the song (to within a few seconds, after the app is closed too) and every setting.

### The queue

- **Yours first:** what you add comes first, then the rest of what you started. Drag to reorder.
- **More than one queue:** switch **Queues** on (Settings › Your music) and every album, playlist and folder keeps its own queue where you left it; **Q** on Now playing lists them to jump between, and Now playing's queue shows them all under **Your queues**, at its top (the one playing first), a dropdown that folds to one line. Off, there's one queue. (Up next & queues went in 5.2.10: Now playing's queue does all it did.)
- **Undo** at its top takes back a clear, a shuffle, a move, a removal or an addition, up to ten steps, without stopping the song.
- **Transition pairs** (Settings › Playback): pick a song, then the song that must follow it (your own songs, the ones in your playlists, or any the streaming service finds). Whenever the first plays, the second is put next in the queue, shuffled or not. Each pair has its own crossfade choice, asked as you add it: No crossfade for songs that transition into each other, or keep crossfade for two songs you just want to hear together (recommended if they don't transition well). They sync and are in backups. **Smart transitions**, beside it, keeps songs of one album from crossfading.
- **Add twice, or not:** Play next and Add to queue put a song in again if it's already waiting; **Move, don't duplicate** (Settings › Playback) moves it instead.

</details>

<details>
<summary><b>Your library</b></summary>

Everything is in the ☰ menu, and **Menu entries** (Settings) takes out what you never use. Each page is a list, a grid or a compact grid, with its own search and sort, remembered.

- **My music, Albums, EPs, Singles, Artists, Genres, Folders,** from your files and downloads. Albums has a second tab, **Low song count albums** (one to four songs here). A release tagged "- Single" or "- EP", or in a folder named so, goes in that tab; the Tagger can move one by hand.
- **Compilations are one album:** an album whose songs are by different artists is one album under its album artist (read from your files with each song's track and disc number). A song with a guest (“Band feat. Guest”, “Guest & Band”) whose file names no album artist stays on its album too, under the artist most of the album is by.
- **What a Refresh found:** reading your music again ends with how many songs are new, changed or gone, and on the PC any folder that isn't connected (its songs are left alone).
- **Your songs, streaming, or both (Artists):** a dropdown at the top of the Artists tab chooses which of an artist's songs are meant: everything, only your music (downloads and files), or only streaming. Selecting artists (for a playlist, the queue, a download) takes just those, and each artist's own page opens on the same choice; change it on the page and the tab follows.
- **The same choice on every list of both kinds:** a playlist, Favorites, Recently played, Listen later, Most played and Skips get the dropdown too when they hold both your own songs and streaming ones: everything, only your music, or only streaming. Each list keeps its own choice, and Play, Shuffle and Select take what is shown.
- **Create artist playlist asks which songs:** only the ones on this device, or every song of theirs with the streaming ones too. Your own copy of a song is always the one taken; a streamed one only for songs you haven't got.
- **Review a discovered playlist:** the songs you heard to the end, each to **Download**, put in a **Playlist** of yours (it then leaves the discovered playlist), or **Remove**.
- **Discovery playlist asks which songs:** the artist's songs you haven't downloaded (to go through what isn't on the device), or the ones you have nowhere: not downloaded and in none of your playlists or favorites.
- **Names that stay whole** (Settings › Scanner › Last.fm & your stats): artists with a comma or “&” in their own name (Tyler, The Creator; Earth, Wind & Fire) are never taken for two; add your own.
- **Each playlist keeps its own sort,** smart playlists and mood lists too.
- **Plays everywhere:** every song, album, artist, playlist, genre, folder and mood shows how often you've played it.
- **What you have of an album:** each album says how many of its songs are on this device and how many you'd only stream. **Missing from this album** lists the rest to play, put on Listen later, or download.
- **Select all:** a button beside **Sort** and **Show** on every list of songs (My music, Recently played, Favorites, Listen later, the play lists, playlists, genres, folders, an album's page, FLACs, Downloads). On an artist's page each drop-down has its own (Albums and singles ticks the releases; Featured on, Every song, Your songs, Top songs and Left out the songs), and it picks only what is in that drop-down. In Featured on and Left out, which hold songs and releases together, it takes both: the releases are ticked and their songs picked with the rest. It picks every song **listed**: with Show on **Favorites only** it picks just those, not the ones Show hides. All picked: it reads **Deselect all**.
- **Soundtracks:** a tab in the Music menu for your game, film and show soundtracks: the albums with **soundtrack** or **OST** in their name, and any you mark yourself (hold an album › **Mark as a soundtrack**, or Select several). A soundtrack spread over many artists and albums in one folder: in **Utilities › Folders**, hold the folder › **Mark as a soundtrack** (or Select several folders) and every album in it is marked at once. **Not a soundtrack** takes one out. Your marks sync between the phone and the PC.
- **A star on every favorite:** a song that's a favorite of yours shows a small **★** wherever songs are listed: on its row beside its length and format, in the corner of its cover in a grid, in Now playing's queue and in the widgets' lists.
- **Show: only the songs you want to see:** beside **Sort** on every list of songs (My music, playlists, an artist's songs, genres, folders, Downloads…), **Show: All ▾** narrows the list or grid to one kind: favorites or non-favorites, on this device or streaming, played or never played, with or without lyrics, lossless or not, with a mood or none yet, added in the last 30 days, not played in the last year, often skipped, not in any playlist, missing tags, or one decade (By decade ›, from the year in each song's file). Play and Shuffle follow. Kept for each list while the app is open.
- **Artist pages:** their albums and singles, your songs, **Every song** of theirs (each once), and **Featured on**. Show everything, only your music or only streaming; sort, pin or hide releases (**Show what's left out** puts them back); **Sort with Genius** when a service mixed two bands under one name; change the picture; **Merge into…** for an artist written two ways. Plus their Discovery playlist (their songs you don't have) and an artist playlist.
- **Hide Genius-only (an artist's page):** beside Select and the sort in Albums and singles, it leaves out the releases only Genius lists, so you look through just what your service (and you) have. A tap brings them back; kept for every artist.
- **Playlists:** make, sort, fold into folders, give a cover, import and export (.m3u8). **Your own files first:** a streaming song you have as your own file or download goes in as your file, and one already in a playlist is swapped for it. **Rearrange songs** (a playlist's Options) puts its songs in your own order, and **Rearrange…** (Your order) the playlists themselves: drag them, or move one place at a time. **Find duplicates** (every playlist's buttons) lists the songs in it more than once, the same way Duplicates finds them, the copy that plays from this device first, each copy with **Keep** or **Remove**, and **Not a duplicate**; Remove only takes a copy out of the playlist, your files stay. **Smart playlists** fill themselves by rules (genre, mood, plays, format, skips, length…), with ready-made ones.
- **Listen later:** put a song, album or EP aside. **Review** lists the ones you haven't got, to download, keep streaming or remove.
- **More lists:** Favorites, Recently played, Downloads, Skips, Duplicates, **Unreleased** (your songs in folders named Unreleased, or ones you add), and Pinned at the top of the menu.
- **File type:** a tab for each kind of file you have (FLAC, 24-bit and 32-bit FLAC, MP3, M4A, WAV, Ogg…), for when one kind needs fixing or tagging.
- **Pick several:** hold a song (right-click on a computer), then pick songs, albums, playlists or folders to play, queue, download, tag or delete together. In Search, holding an artist or album picks all its songs.
- **Search** ignores symbols ("acdc" finds AC/DC) and takes voice; the best fit comes first, in the Search tab and in every page's own search (the song named just what you typed is on top, as **Best match** in the Search tab, then whole words before letters inside a word); Back returns to your search. **Recent searches:** the Search tab and every page's own search (Albums, Artists, a playlist…) each keep their own last ten, shown under the empty search bar: tap one to search it again, × to forget it. **↻** in any tab reads your files again.
- **Covers looked after:** found for songs without one (Deezer, your service, Last.fm, iTunes, Genius), or taken from the folder's picture.
- **Moved files are followed,** so playlists still find them, even a file named with its track number ("11 Ruby") or with no artist. **A song that can't be played is taken away:** a file gone from this device is linked to your copy of it, else it streams, and one that's on neither is taken out of your playlists, the queue and favorites (listed in Settings › Problems). **Nothing is deleted without asking.**

</details>

<details>
<summary><b>Streaming &amp; downloads</b></summary>

- **One song, once, in a streaming search:** a service's listings of the same song that differ in nothing are shown once; the ones that differ say how (Explicit or Clean, the album each is on). Quality never makes two: you get the quality chosen in Settings. Your own songs are always all listed.
- **Tidal:** streams and downloads in FLAC; its favorites, playlists and radios work as a library. **Tidal first:** a song only falls back to YouTube's audio when Tidal doesn't answer, and Tidal is tried again next time.
- **Spotify, Apple Music, Deezer, YouTube Music:** sign in to bring your library and playlists over (**Import all into my playlists**); their songs play from Tidal, or YouTube when Tidal doesn't have one.
- **SoundCloud** with your own sign-in: search, likes, playlists, artists and radio. Streaming only.
- **Search any of them,** or paste a link from another app. **Genius** finds artists and releases no service lists (they play if Tidal or YouTube has them).
- **Downloads:** from Tidal with full tags, cover and genre, into Music › Artists › the artist › the release. Whole playlists too, skipping what you have. A song you already have isn't downloaded twice; for a near match, **Copies** (Settings › Your music) decides: ask, keep both or replace.
- **Each possible duplicate has its own answer:** when a download finds songs you may already have, each one is listed with what you have of it and three choices, Keep both, Replace mine or Leave out; All: answers for every one at once.
- **Downloads that carry on:** songs still waiting when the app closes are picked up when it opens again, and the ones that failed or couldn't be found are listed at the top of Downloads with why, to **Try again** or **Clear**.
- **Upgrade** (Settings › Your music): swaps your MP3s and other lossy files for Tidal's FLAC, and 16-bit ones when Tidal has them in 24-bit. Playlists keep working, and the old files go to the Recycle Bin.
- **Quality:** FLAC 24-bit, FLAC 16-bit or 320 kbps, set separately for streaming and downloads, and **Clean or explicit** where Tidal has both. Not signed in to Tidal, the app says so when it starts (streams are YouTube's audio, about 160 kbps Opus, until you sign in), with **Sign in to Tidal**, **Not now** and **Don't show again** for using it with your own files only.
- **No waiting between songs:** the next streamed song is fetched while this one plays (**Fetch the next song ahead**, Settings › Playback; switch it off to save data).
- **New releases** from the artists you have, for the last week, month or year (streaming services only). **New releases by themselves** (Settings › Playback) checks once a day while the app is open and shows a count on the bell; no notification. A release's menu also has **Add to Listen later** (Select: for all the ones picked), and so do the New releases widgets (the PC's right-click menu, with Discovery playlist…; the phone's rows have a clock and ✦ for the two).
- **Other device's songs** (Settings › Remote & sync): after a Sync, the songs your other device has and this one hasn't, as a checklist to copy or leave out. Each comes as its own file copied from your other device over the Sync connection (no USB), never downloaded from a streaming service; each row says it's on your phone (or PC), not Streaming. A song you already have here (a file or a download, however it's named over there) isn't listed. Both apps must be open and able to reach each other, as for Sync now.

</details>

<details>
<summary><b>Moods</b></summary>

Every song gets up to four moods from twelve: Happy, Energetic, Party, Hype, Chill, Calm, Dreamy, Focus, Romantic, Sad, Dark and Intense. The best fit is its main mood.

- **How:** **Scan moods** (the Moods tab) hears each song whole (energy, tempo, brightness, key) and reads what its words mean, then writes the moods into the file's MOOD tag.
- **Only when you ask:** a scan runs when you tap it, shows the time left, and can be stopped and carried on. A song is scanned once, and one whose file already has moods (from your other device, say) is left as it is.
- **AI reading (optional):** add your own Anthropic API key and Claude reads the lyrics, catching irony and sad stories told cheerfully. Without one, it works on its own.
- **Fix one** in the Tagger, and songs that sound like it learn from your fix.
- **Queued mood edits** (Utilities): select songs anywhere (in a DJ set, say) and pick **Queue a mood edit**; look at them all later, tick and untick their moods, and **Save to the file**, written into the files as the Tagger does.
- **The sound check:** worked-out moods that the sound plainly says otherwise of (a loud, fast song only Chill, a soft, slow one only Hype) follow the sound. **Check moods against the sound** (Queued mood edits) hears your songs, only their sound (no words, no AI), and lists the ones whose moods in the file don't fit it, each with what it should be and why; **Use it**, or **Use every suggestion**.
- **Your controls:** **Prevent auto mood scans** freezes every mood; Settings › Reset mood and lyrics scans starts over (moods only, the sound scan, your own picks, or everything).
- **Used in** smart playlists, the DJ, Most played and Wrapped, and they go across with Sync and backups.

</details>

<details>
<summary><b>The DJ</b></summary>

Short sets from your own listening, with a voice like a radio host's.

- **Sets of one kind each:** on repeat, this time of day, most played, throwbacks, loved and forgotten, ten mood sets, a genre, new music like yours, deep cuts, an artist spotlight, an album moment, on this day, a decade trip, one-hit wonders, second chances, your unreleased songs, streaks, and four from the songs you repeat.
- **From your whole library,** files, downloads and playlists. **Include new songs** brings in new music like yours; off, only what you have.
- **New music picked from your taste:** new songs start from the songs you love most (heard to the end, favourites, More like this, repeats, artists you've just fallen for) as well as recent ones; artists suggested by several of your favourites come first, and ones you've drifted from don't lead anywhere. What you said no to, songs you skip early and artists whose new songs you keep skipping are left out, and the rest is ranked against your taste before the set is picked.
- **It takes turns:** every kind plays before one comes back, no song returns until 300 others have played, no artist twice in a row, and each set flows by mood and in the order you tend to play things (what you usually play after what).
- **The voice** talks over the start of the song with the music turned down, never paused: a hello, milestones (a song's 100th play), a word about a song or your repeats, facts about your listening. Each thing has a few wordings, taking turns. The natural voice (about 95 MB, from DJ › Voice settings) is the same on phone and computer; or use the phone's own voice, or none. **Voice volume** (DJ › Voice settings) sets how loud it is, from 25% to 200%; let go of the slider to hear it.
- **Instant:** the first set is ready before you tap DJ, and each next set is lined up as soon as a set starts, so skipping past a set's end goes straight on to the next. **Switch it up** (✦) jumps to another kind; on headphones, pause then Next does the same.
- **Ask for something:** an artist, a genre, a decade, a mood or "workout".

</details>

<details>
<summary><b>Stats &amp; Wrapped</b></summary>

- **Your plays, from everywhere:** Last.fm and the histories you import (Spotify, Apple Music, Deezer, YouTube Music, Tidal), added together and never twice; a song is one song across all of them. Without Last.fm, the app's own plays count.
- **Bring your history:** Settings › Last.fm & your stats takes each service's data file (it says where to get it). Importing again adds only new plays; **Reset plays** undoes a wrong import. Spotify's history also brings your skips.
- **Most played:** top songs, albums, artists and moods for any period, by plays or time, with charts of when you listen. **Sort** it by plays, title or artist. Plus Milestones, Skips, On this day and **On repeat**.
- **Repeats:** each time a song starts over on Repeat one counts, with its longest run, for all time, a year, 30 or 7 days, every song repeated in that time listed, and a collage. Older repeats are worked out from your history (Apple Music only from its Play Activity file, the one with exact times).
- **Unplayed and neglected:** songs you've never played, or not in 3 months to 2 years, to play or shuffle.
- **Milestones** (Statistics): every milestone you've reached, each song and artist getting to 100, 250, 500, 1,000… plays, with the day it happened. Songs, artists or both; newest first (by year) or biggest first. Tap a song of yours to play it, an artist to open their page.
- **Taste** (Statistics): what autoplay, radios and the DJ learn from. Your phases (new loves, rising, long-time favourites, faded), the artists you skip most and songs skipped in their first seconds, the songs you always hear to the end, the new songs the DJ and autoplay brought and how they went (kept, heard out or skipped; artists whose new songs keep getting skipped aren't brought again), and everything you said, each undone with a tap.
- **Skips:** pressing Next with more than 15 seconds left. Going back, picking another song or the app moving on aren't skips.
- **Plays not in your music** (Statistics): every counted play that belongs to no song of yours (not a file, a download or in a playlist), with the plays of your songs counted on another album (marked "not on your copy's album (…)"; This is a song of mine… gives them to your copy). **This is a song of mine…** (hold a song in a stats list) merges that song's plays into the song of yours you pick, under every name they have in your histories; each stats page says so, and if a song still isn't merged once the plays are added up again, the app says why (details in Settings › Problems). **Duplicates** finds the ones that may be a song of yours under another name or on another album, always by the same artist; **Merge into…** gives your song their plays, **Not the same** isn't asked again. **Select all to merge** in a group picks every row at once (nothing is merged until you tap Merge), so you only unpick the few that are wrong.
- **Remembered merges** (next to Duplicates over the play lists): every merge the app keeps, each as "this name merges into that song" with the plays it carries. All are left the same unless ticked; the ticked ones are removed and their plays counted on their own again, as before the merge.
- **All plays** (Statistics): every song your stats have a play of, on the device or not, from Last.fm and every imported history, in one list.
- **Tidy stats** (Settings › Last.fm & your stats): **Similar artists** (merge an artist written two ways, or keep them apart), **Duplicates in Most played** (one song counted under two names), and a song's plays are counted by album where you have it on more than one (two different songs of one name, a compilation's copy), **Joint artists** (whose plays a duet's are). Each has **Never show** for one that's right as it is, with Undo, **See them…** (every hidden one by name, with a search, and Show again on each, so one comes back without the rest) and Show them all again; the Scanner's tools and Plays not in your music › Duplicates (Hidden (N)…) have the same.
- **Hide from stats:** long-press (right-click) a song, album or artist in a stats list, or a row in Wrapped; it's no longer shown, in the stats lists or anywhere in Wrapped (top lists, Least skipped and Most skipped, Repeats, milestones, each month's top), and the next one moves up into its place straight away. Settings › Hidden from stats brings it back: one at a time (Show again, with a search to find it) or all of them.
- **Wrapped,** for a week, month, year or all time: top 15 songs, artists, albums, singles, EPs, genres and moods, minutes, streaks, discoveries, obsessions and repeats, your listener type and a summary card. Every slide saves or shares as a picture, in a style you pick or make. Long-press a wrong cover to pick another.
- **Collages** of your top covers, and **Export / Import** of the app's own play history (Settings › Accounts).

</details>

<details>
<summary><b>Lyrics</b></summary>

- **Queued lyrics edits** (Utilities): a song whose lyrics are wrong and no time to fix them? Select it anywhere (My music, a playlist, the queue) and pick **Queue a lyrics edit**. Later, go through them all: each shows what it has now, **Listen**, and **Edit lyrics** to change, type or paste them; **Save** writes them into the song's file (kept in the app for a streamed song) and takes it off the list. The list syncs between your devices. With words that have no times, press Listen and tap a line to hear about where it's sung (a close guess). Untick **Tap a line to go to it in the song** above the editor to keep listening while you edit.
- **Queued song cuts** (Utilities): songs with silence to cut off and no time to do it? Or a hidden track to separate? Select them anywhere and pick **Queue a cut/separate**, which asks which. Later, go through them all (**All**, only the **Cuts**, or only the **Separates**): each has Listen and **Cut…** or **Separate…** (as in a song's options), and comes off the list once it is done. Only files of yours; the list goes across with Sync.
- **Covers read for the colour you see:** a cover's colours are ranked by how much of it each fills: the main colour is the one there is most of, the first sub-colour the next, the second one there is a little of. A dark red cover with some bright red is Red, not Very dark (dark shades count as their colour when it shows brighter too); black borders count half.
- **Sub-colours in scenes** (Personalization › Effects, under Scenes from the cover; on to begin with): the scene's backdrop starts in the cover's main colour, over the top half and more, and runs into its sub-colours. Off: the main colour alone decides the whole scene. The sub-colours are still read and kept either way.
- **Scene colour correction** and **Queued colour corrections** (Utilities): the app took a cover for the wrong colour, so its scenes don't suit it? Select the song and pick **Scene colour correction…** to choose the colour it really is, out of the seventeen, and up to two sub-colours for a cover of several colours (the backdrop runs through them); it holds for the song and the rest of its album, for Scenes from the cover and the Now playing look. **Queue a colour correction** puts songs aside to correct later, in their own tab.
- **Lyrics, Cards, and Clips** (Utilities): every lyrics card, song card, collage, Wrapped picture and clip you saved with **Save**, in one place, newest first. **All**, **Lyrics**, **Cards** and **Clips** sort them; tap one to see it bigger and **Share…** it again (on the PC: **Copy** and **Show in folder**), or **Open** it. They are your own files (the Gallery's Pictures › Radon Player and Movies › Radon Player; on the PC, Downloads › Radon Player): the app never removes one, and they are not part of a backup.
- **Change order** (the ☰ menu's foot): drag the entries of each drop-down of the menu into your own order (the ≡, or ▲ ▼). An entry stays in its drop-down; **Back to the app's order** undoes it.
- **Autumn tree, Blossom tree and Wind** (Effects: the trees in Weather and nature, Wind in Sky and space): a big tree in the middle, its crown across the top of the screen, shedding its autumn leaves, one the same in pink blossom shedding petals, and gusts of wind now and then. With Wind on together with either tree, Autumn leaves, Falling petals or Dandelion seeds, each gust blows the leaves, petals and seeds away, and bends the Wheat field as it passes.
- **Lightning in the distance** (Effects): Lightning and Bass lightning strike behind the scenery (mountains, trees, the skyline…) and under the visualizer, in front of the sky only, so a storm looks far away.
- **Ocean** (Effects › Weather and nature): under the sea, with rays of sunlight coming down from the surface. Drawn behind every other effect, so Jellyfish, Koi and Coral swim in it. Abyss, Jellyfish bloom, Reef, Koi pond, Whirlpool, Deep water, Kelp forest and The deep (Scenes from the cover) have it.
- **Synced lyrics** light up line by line (tap a line to jump); **Genius** shows them as written, with annotations.
- **Edit lyrics** in the Lyrics tab (the words, and the times of synced lines): saved straight into the song's file. With timed lines, tapping a line in the editor plays the song from that line, so you can hear the one you doubt and put it right. The song playing gets them the moment it ends (shown at once); a file the app may not change, or a streamed song, keeps them in the app.
- **Lyrics cards:** full-screen (1080 × 1920, a phone's whole screen, as song clips are); tick up to 25 lines, one at a time (**Select all between** ticks a whole run from the first to the last ticked) for a picture to share or save, in one of 60 styles, your look, Now playing's colours, or your own.
- **In the Lyrics tab and the lyrics card, for a song with no lyrics or no timing:** **Scan for lyrics** searches online once more; only when nothing is found is **Listen for the lyrics** offered (the app hears the song and writes its words down: a last resort, it can mishear). **Sync automatically** times the words a song has by listening. Listening needs the song's file.
- **The website goes with what you share:** cards, clips and collages say **Radon Player · radon999.github.io/radon-player** at the foot, and on the phone the link is sent along as words to tap (where the app it goes to takes words). A card or clip that shows the app's own look also names the scene or preset it is, under that line (**Scene - Default - Embers**, **Preset - Custom - yours**).
- **With the song's sound:** the card as a short video with the song playing over the lines you ticked, or between Starts and Ends you set yourself. The card's effects move in the video as they do in the app (snow falls, rain comes down, however long the clip is; **Moving effects** in the box switches that off for a still card made sooner; the card in the box stays a picture either way). Untick it for a plain picture, which stands still.
- **Clips with sound:** a song's Options makes a short video of its cover and a filling seek bar, with the song playing from where you say to where you say (3 seconds to the whole song). Streamed songs too.
- **Picture cards** share a song with a line of your own. Cards and clips show your play count (Personalization switches it off).
- **Lyrics scanner:** finds lyrics for every song on this device and writes them into the files; type the ones it can't find, or mark them instrumental. Streamed songs aren't in it (there's no file to write to): their lyrics are found as they play and kept in the app, offline too. **Lyrics but no timing** is at the top of its screen. **Lyrics files (.lrc)** goes through every song each time and replaces the .lrc files with the lyrics in the songs' files, so edits reach them.
- **Auto-sync:** after the scan, the songs with words but no timing are listed apart from the ones with no lyrics. **Start auto-syncing missing synced lyrics** looks each one up once more, and the ones nobody has timed (your unreleased songs) it listens to on the device, hears when each line is sung, and times them itself. **Listen for their lyrics** does the songs with no lyrics at all: it writes down the words it hears, timed (English songs; a first go to correct with Edit). The lyrics go into the song's file, so Sync takes them to your other device. Songs done stay done and are listed; each start only does the ones left. The Lyrics tab marks them **Timed by Radon** or **Heard by Radon**, with **Time again** / **Listen again** and **Remove**. Phone and PC, each its own songs; the listening model is a one-time download of about 100 MB.

</details>

<details>
<summary><b>Sound</b></summary>

- **Equalizer for each output:** speaker, wired headphones, each Bluetooth device, a USB DAC, the car, switched by itself. 3 to 31 bands, presets and your own, and **Auto EQ** headphone correction by name.
- **Is this a car?** (the phone, Settings › Playback): off for every Bluetooth device until you turn it on for the one playing, and remembered for each. A device you mark gets the car's EQ and counts for Car always wins; the app never decides it for you.
- **Reset sound to defaults** (Settings › Sound quality): the playing output's equalizer flat and the sound switches off; your saved presets and other outputs' EQs are kept.
- **Presets for each output:** under the output picked in the Equalizer (Now playing's and the tab's), a drop-down with its name lists its own presets. **Save as preset…** keeps its whole EQ (Sound, bands, correction, bass and treble, Boost) under a name, and can make it the **default** (★): switched in each time the sound goes to that output. The presets and defaults of the outputs both devices meet (Bluetooth headphones and speakers, a USB DAC, the car) sync; all of them go into backups.
- **Edit and save over presets:** change the EQ after putting on a preset of yours (an output's, or one of your Sound presets) and a **Save over “its name”** button puts the change into it, no new copy. ✎ beside an output's preset renames it, makes it the default or not, and puts it on to change its sound; a Sound preset of yours picked has **Rename**.
- **Boost, Crossfeed and Crossfade** (off until you set it; streamed songs fade too, but only with Fetch the next song ahead on; never inside an album that flows with Smart transitions, in Settings › Playback, nor between a Transition pair set to No crossfade). **Dual volume** decides whether a song's own volume and Boost go together.
- **Bit-perfect** to a USB DAC (phone) or the computer's sound card: each song arrives untouched at its own rate and bit depth. On phones without a bit-perfect mode (Samsung's) the app drives the DAC itself. **Bass and Treble** can stay on with it. Off, the EQ and the rest come back. **Bit-perfect by itself** (on as it comes) turns it on with a USB DAC and off without one; switch that off to do it by hand.
- **Sound quality** (each its own switch): clip guard, smoothing of harsh loud masters, dither, high-quality resampling and detail (on at first), and loudness compensation (off at first). On the phone, **Android's own FLAC decoder** for phones whose maker's decoder drops sound now and then.
- **Bluetooth rules,** all optional: **Ignore Bluetooth devices** (so the car doesn't take the music: it stays on your headphones, the app asking Android to play on them again when the phone puts the car in front of them (Android 14 on, with Nearby devices allowed); with none connected it plays from the phone's own speaker, as with the car not there), **Newest Bluetooth device wins**, **Car always wins** (phone). An ignored device coming or going can cause a moment's stutter, but the music always carries on by itself, even when the car or the earbuds send a pause of their own just then. For no stutter at all, Settings shows how to switch the car's Media audio off in Android's Bluetooth settings (Calls stay on). Switching Ignore Bluetooth devices off gives the car the music, and the phone pauses and plays once a few seconds after the car is connected, so the car's sound starts (if it doesn't, pause and play yourself).

</details>

<details>
<summary><b>Personalization</b></summary>

Settings › Personalization (or the palette on Now playing). Every menu shows each choice as live screens to swipe through (an effect with the others you have on, as they would look together), and each device keeps its own.

- **Search in the menus:** every long menu of choices (Scenes, Effects, Look, Theme, Layout, Presets, the visualizer menus…) has a search box at its top that finds as you type, by name first, then by description or section.
- **Vibrancy** (the first line of Personalization): a slider from 0% (the colours as they are) to 100% (as strong as they go) for the app's own colours: the look's background and accent, the scenes, the visualizers and the effects' own colours, on cards and clips too. Album covers, pictures, white, grey and black stay as they are.
- **Song options menu:** leave the options you never use out of the menu a song opens (Settings › Personalization › Song options menu), so it is shorter, and put the rest in the order you like; a tick brings any back, and the menu's foot says when some are hidden.
- **Looks** (the colours): Light, Dark, **Now playing** (every screen in the cover's colours) and over ninety more, neon, and places and materials (Stained glass, Blueprint, Tea house…), and **Music scenes**: thirty looks of kinds of music (Jazz club, Punk, Disco, Techno, Concert hall…), each with an effect that moves to the music.
- **Themes** (how things are drawn): 45, from Rounded and Glass to Retro and Brutalist, with any look.
- **Layouts** (where things are): the ☰ menu, a bottom bar, a side rail or top tabs, the mini player, and how Now playing is arranged: 45 ready-made. In your own, hold a bar button and drag it to put the buttons in order.
- **Effects:** 158, from stars, aurora and rain to lanterns and kites, each in its own colour. Thirty **move to the music** (beat rings, lasers, a disco ball, fireworks, a heart monitor…), as the visualizers do.
- **Presets:** 90 ready-made setups of everything together (Midnight drive, Cherry blossom, Cathedral…), thirty of them for the Music scenes (Smoky jazz, Mirror ball, Warehouse, The drop…), each with effects that move to the music and a visualizer round the cover. **Follows the cover** changes with every song (Scenes from the cover: 170 scenes, ten for each colour of cover, one picked by chance for each album; **Preview** shows every one, folded by section and then by colour, and lets you take any out of the rotation, favourite or edit it, or add it to your Personalization presets to use outside the scenes, and **Custom** makes scenes of your own for a colour, starting from scratch or from any scene of that colour: tap one to see it, again to pick it); **Glass cover** blurs the cover behind the whole app. **Preset Shuffle** puts on another favourite every 5 to 30 minutes, and **Presets by time of day** picks one for each part of the day; both off until you turn them on, and one at a time (turning one on turns the other off). Two switches make presets leave your middle or bottom visualizer alone. Under **Save as a preset**, a line says what a preset saved now would hold.
- **Your menus, your way:** **Select several** (in every menu with favourites; on the phone, hold one to start it, and each one you tick shows its picture under it) to favourite or unfavourite choices together, hide them (under Hidden, a tap brings them back) or copy their codes; ★ favourites go to the top. Edit a ready-made preset's effects and visualizers; **Reset default preset edits** puts them back. Nothing ready-made is ever deleted.
- **Colours** (Personalization › Colours): every colour in one place. Every visualizer at once, or each one in use on its own (Now playing's, its bottom one, the Visualizer tab's), and each effect you have on. A visualizer you made keeps the colour you made it with as its default, and **As it comes** puts that back; no need to make or edit one to change its colour. Scenes from the cover overrides them while it's on.
- **Make your own:** a look, a theme (corners, fonts, italics, weight, sizes, letter spacing, room, covers, icons, cards, frames and lines), a layout, a visualizer (shape, mirror, spin, glow, colours, or **Dual**), a lyrics card, a clip and a Wrapped style, each shown live, with **Start from** (any ready-made one or one of yours), **Copy** (your look, layout or visualizer as it is now) and **Randomize** to begin with. Save the whole setup as a preset, or with **Save edits to…** over one of yours (the one put on last first).
- **Share codes:** **Copy code** on any choice gives one line of text to paste under Share on someone else's app (or your other device). What you make goes into backups and to your other device at each Sync.

</details>

<details>
<summary><b>Visualizer</b></summary>

- **90 styles** and over eighty colours and blends: along the bottom (bars, blocks, waves, flames, 8-bit…), round the cover (rings, starfield, galaxy, mandala…), and thirty that are things (organ pipes, piano keys, a lotus, a kite).
- **On Now playing:** slim bars, any style, **Dual** (one round the cover and one along the bottom), full screen behind everything, or none. With **Dual** on, **In the middle** and **Along the bottom** each have their own picker. **Around the cover** (a switch, then a picker of 30: glow, bars, waves, ripples, flames, orbits, sparkles and more) goes round the cover from its edge outward, never over it, in the cover's shape and size from the layout (square, rounded, a circle like a record); while it's on, no middle visualizer is drawn, the bottom one still is. Make your own from them too (Make your own, with **Around the cover** on: only the ones made to go round the cover are offered); yours go in its menu, and Dual's **In the middle** offers them all. It only hears the app's own sound; nothing is recorded.
- **Now playing's visualizer button** opens the Visualizer tab; Now playing's own visualizer (style, Dual, colour, strength) is set in Settings › Personalization.
- **Visualizer tab, Same as Now playing:** the tab shows Now playing's visualizer (Dual's bottom one too) full screen, and follows it as you change it there.
- **Smoothest screen** (phone, Settings › Playback): asks a 90, 120 or 144 Hz screen for its highest rate. Off at first.

</details>

<details>
<summary><b>Tags &amp; tidying</b></summary>

- **Tagger:** a song's tags (**Find tags online** shows every change first), cover, info, lyrics, mood, and which tab a release goes in. Change the artist or album and the file moves to match. On the phone, any of your files once you allow All files access.
- **Scanner tools** (Settings › Scanner): **Fix albums and artists**, **Live in song names**, **Soundtrack notes in names**, **Fix genre names**, **Duplicates** (a song in more than one file; a track number or signs in front of a name, "11 Ruby", "11. Ruby", "(11) Ruby", and a file with no artist don't hide one, though those are never marked Remove until you say so), **Songs without covers**, **Covers from folders** and **Save covers into folders**, **Identify by sound** and **Empty folders**. Each shows what it would change first, and has **Never show** for what's right as it is. **Folders to leave alone** keeps chosen folders out of every scan. On the phone they work on your own files with All files access.
- **Queued clean/explicit changes** (Utilities): a song you have in the wrong version (DumpMedia and other downloaders often give the clean one when you wanted explicit, or the other way round): select it anywhere and pick **Queue a clean/explicit change**. Choose **Change to: Explicit** or **Clean** beside **Scan**; the scan reads each song's name, artist, album and length and finds that version on Tidal. **▶ Found version** plays it beside the music to check. **Replace** (or **Replace all found**) downloads it, then deletes the version it replaces (a download at once; your own file into the trash or Recycle Bin, one question for all of them), the new one taking its place in your playlists, queue and plays. Needs Tidal; the list goes across with Sync.
- **Storage and damaged files** (Settings › Scanner): how much room your music takes, and any damaged song files. **Full check** reads every file through and finds every damaged spot, with **Listen** to hear it. **Show replacements** shows what each would be replaced with; **Download new copies** gets exactly those, keeping your playlists and plays.
- **Safe writes:** a tag or cover change is made on a copy, checked, then put in place, and never to the song playing or the next one. **Prevent album cover changes** (Settings › Scanner) stops every cover change.
- **Correct the length** (one song's options): reads the song's file and puts its length right where the app shows the wrong one.
- **A song keeps its plays when its name changes:** rename a song of yours (Edit tags) or separate it, and the plays it had stay with it: the name it had counts as it from then on. After a separate the song that stays keeps all its plays; the new song starts at none unless you tick the box.
- **Edit plays…** (one song's options): put a song's play count right by hand, for plays the app couldn't count (heard in another app, or a song separated before its plays could come along). All time only; please keep it true.
- **Cut/Separate… (one song's options):** take silence, or anything unwanted, off the start or the end of a song's file for good (an unreleased song with a minute of nothing at its end). Set where it should start and end with two sliders, or tap **Find the silence** and the app listens for it; **Hear the new start** and **Hear the new end** play it before anything is done. The part that stays isn't converted or touched (a FLAC stays bit for bit the same), the tags and cover stay, and timed lyrics move with a start that's cut. It asks once more before it changes the file, and it can't be undone. Every kind of song file, the same on the phone and the PC: FLAC, MP3, M4A (AAC and ALAC), AAC, Ogg, Opus, WAV, AIFF and DSF. Only WMA is cut on the PC alone (and an M4A with chapters in it). Only for one song at a time, and only a file the app may change (a download, or your own files; on the phone those need All files access). Tick **Separate** to make part of the song its own song instead (a hidden track, or two songs in one file): two sliders for where the first ends and the second starts, the new song a new file with the same tags and the name you give it, starting at no plays, while the first keeps its plays. Permanent, and it asks first. The app remembers what you separated: the whole song, as streaming services still list it, stays a song you have (not offered in discovery playlists), whatever you rename the parts to. A tick box gives the new song the plays the song had, for a hidden track you always heard with it. Most played never lists a song of yours a second time as a stream. Tap the time beside a slider (here, in a lyrics card's sound and in a song's clip) to type it exactly.

</details>

<details>
<summary><b>Phone + computer together</b></summary>

- **Sync now** (Settings › Remote & sync), on either device: plays, skips, favorites, EQs, downloads, tag edits, covers you picked, synced playlists, and every choice you made in the scans and stats screens (Never show included) come together, nothing counted twice, with **Undo last sync**. Where both devices changed the same thing, the newer change wins (or the device you tapped Sync now on, when nothing says which is newer).
- **Playlists that sync:** a switch for each playlist (smart playlists and Listen later too), marked ⇄ SYNCED, CHANGES WAITING or THIS DEVICE ONLY. New playlists sync by themselves unless you switch that off. **Auto playlist sync** does it whenever both apps are open.
- **Send a playlist** to the other device once, without syncing it.
- **Send songs as files:** pick a song, several, or an album, open Options and choose **Send to the PC** (or **Send to the phone**): their own files go across into the other device's music. From the PC the phone takes them within about 20 seconds with the app open. A song that only streams has no file to send.
- **Preview a sync:** **Preview**, beside Sync now, shows what a sync would change on each device before anything is changed.
- **Sync album covers:** a switch above Sync now. Off, a sync skips the album covers and is done much sooner; turn it on for the sync where you changed covers (the switch where you tap Sync now counts).
- **Tags match** and **Moods match:** pick a main device, and the other device's copies of your songs are made the same (title, artist, album, genre, year, lyrics, moods, cover). Only what's certain is changed; nothing is guessed.
- **Phone remote:** play, queue, skip and set the volume on the computer from the phone (switch it on on the computer and enter its code). The computer shows its addresses to type on the phone if it isn't found by itself: the home network's and, away from home, Tailscale's.
- **Continue where you left off** on the other device, and **back up and restore** everything in one file (**Back up by itself** daily or weekly, if you like). A backup holds everything the app would lose if it were uninstalled: playlists (with their folders and pictures), favorites, your plays and skips counted here, the imported histories, every merge and fix from Duplicates, what you hid from the stats, moods, the listening diary, lyrics you typed in, pictures you picked, your looks, presets and settings. It leaves out the songs themselves and your sign-ins. **Back up…** shows this list (what is kept, what is not) before it makes the file.

</details>

<details>
<summary><b>Phone only</b></summary>

- **Show on Discord** (Settings › Remote & sync, off at first): the song you're playing on your Discord profile with no computer, through the Discord app on the phone. Install or update Discord, sign in, turn on sharing your activity (Discord › Activity Privacy), then turn the switch on; the steps are under it. Radon Player never asks for your Discord sign-in.
- **Android Auto** with covers, Favorite and Shuffle, and the car's own EQ.
- **Lock screen player, notification and home screen widget** in the song's colours, and a picture-in-picture mini player. With **Shuffle button in the notification** off, a Download button takes its place on a streamed song.
- **Home screen widgets:** besides Now playing with the queue, add **DJ** (a tap starts it, with its Only my songs / New songs too switch), **Now playing + playlists**, **Playlist shortcut** (one playlist, picked when you add it, in order or shuffled; its **Change** button picks another), **Pinned**, **Most played** (every song of the period, scrolled), **Wrapped** (weekly, monthly or all time), a big **Lyrics** widget (the line being sung lit up, tap a line to jump there, share a lyrics card, ✎ to edit them in the app) and **New releases** (every one the app found from your artists in the period picked; a tap plays one). The DJ, playlists and new releases start playing without opening the app; the others open the app straight on their place.
- **The Now playing widget's queue and your queues (phone):** each song up next has **▲** and **▼** to move it a place up or down, never above the song playing (a home screen widget can't be dragged, so it's a place at a time; in the app the same song is dragged). With more than one queue, **⇄ Queues** at the widget's foot lists them all, the one playing first: tap one to go back to it where you left it, and ▲ ▼ put them in your order.
- **Swipe a song** to queue, favorite or more; you choose what each side does (or nothing).
- **Auto mono** for the earbuds you choose: on while the music is playing on them (not merely connected: with the car connected too, mono is off while the car has the music); the app's own mono, so Android's Mono audio setting (Accessibility) isn't changed and still shows off, but the music plays in mono. Mono comes before bit-perfect: while Mono or Auto mono is on, bit-perfect is set aside. A plain **Mono** switch is beside it in Settings › Playback (the same as Now playing's headphones button). On the phone that switch's line says whether the two sides are really being mixed right now (measured while music plays), or why not.
- **Keep playing** (Settings › Playback, on at first): no other app pauses the music, not even one that takes the sound and plays nothing (a car connecting nearby). One that takes it for a moment (voice typing, the assistant, a spoken direction) turns the music down instead, and a call pauses it until the call is over. Off: Android's way.

</details>

<details>
<summary><b>Computer only (Windows and Linux)</b></summary>

- **Close application**, at the bottom of the ☰ menu on the phone and the PC: closes the app completely (out of the background on Android, out of the tray on the PC; the music stops). It asks first.
- **Mini player** that stays on top, with your look, effects, visualizer and queue, and the **system tray**.
- **Media keys** on the keyboard or a headset, and the system's own controls (Windows' media flyout; MPRIS on Linux).
- **Start with Windows / Linux** (Settings › General) and **keyboard shortcuts** (Space, ←/→, W for Wrapped, E for the equalizer, / to search) with right-click menus everywhere.
- **Discord status** (on at first; Discord or Vesktop): the song, its artist and your plays of it ("Halo - Beyoncé - 12 plays", with "DJ · " in front when the DJ is playing it), the cover and time; the song and its plays show in Discord's lists too (Direct Messages, Friends, members), and a click on the app's little icon opens its website. **Show it as** **Listening to** (the Spotify look; the one at first), **Always on top** ("Competing in", above games and Go Live) or **Like a game** ("Playing"). If your Discord won't show the kind picked, it shows as Listening to by itself, and Settings › Discord says so.
- **Desktop widgets:** from the tray icon's Widgets or Settings › General, small windows in the cover's colour that stay where you put them, at their size (Always on top if you like): Now playing with the queue or your playlists, the DJ (Only my songs or New songs too), a Playlist shortcut (in order or shuffled, with a **Change** button for another playlist), Pinned, Most played (every song of the period with its plays, scrolled past the top 25), Wrapped (week, month, year, all time), Lyrics (Edit changes the words or their times right in the widget), New releases (a click plays one), Visualizer (Now playing's visualizer in its colours, resting while paused) and Shortcuts (the shortcuts you made, as one-click buttons on your screen). With **A widget's X closes every widget** on (Settings › General), the X on one clears the desktop of all of them until the app starts again or you press Show widgets again.
- **Volume on every widget that plays:** the widgets with play/pause (Now playing, Now playing + playlists and Lyrics on the phone; Now playing with the queue or your playlists and Visualizer on the PC) have the volume too: on the PC a slider as Now playing's, on the phone a bar with − and + (a home screen widget can't be dragged).
- **Moving a PC widget:** drag the strip along its top, where a window's title bar is (beside its full screen, ⚙ and ✕ buttons); the corner at its bottom right sizes it. Below the strip a drag belongs to what's under it: a song's **≡**, the volume, a list.
- **The PC's Now playing widget, its queue as in the app:** every song up next has **≡** to drag it up or down, exactly as in Now playing's queue (the others slide out of its way, and the list scrolls under it near its top or foot). Above the songs, **Your queues** (when you have more than one) opens to all of them: click one to go back to it where you left it; ↑ ↓ and ≡ put them in order; rename, delete and Remove all others ask in the app's window.
- **Songs in the PC's widgets, as in the app:** right-click a song (in Up next, Most played or New releases) for the app's own options; ctrl- or shift-click to pick several, then right-click or Options for all of them. A song's artist and album, and a new release's artist and its Single, EP or Album, are links to their pages in the app. A widget says at its foot what it's doing, and why a song can't play (a new release only on Deezer so far, Tidal not signed in, no connection); new releases are looked up ahead, so they play at once.
- **The ☰ menu's sections:** Music (your songs, albums, EPs, singles, artists, playlists, downloads, recently played, the DJ), **Categories** (Genres, Moods), **Streaming** (the library of the service picked), **Discography diving** (Discovery, Listen later), File type, Statistics and favorites (with Wrapped), and **Utilities** (the Visualizer, New releases, Followed artists, Folders, Unreleased, the Equalizer, the Mini player, Duplicates, the queued edits).
- **Followed artists (New releases):** New releases looks for the artists you follow. With **Follow artists by themselves** on (Settings › General, on at first), the artists of the songs on your device and of your Radon Player playlists are followed as they come (a streaming service's own playlists never count). Follow or unfollow anyone from their menu (right-click or hold an artist, or a song's options, for several at once), or **Hide** an artist in New releases. **Utilities › Followed artists** lists them, to unfollow one or several. An unfollow always stays; switching following by themselves off unfollows no one, and on again follows those added meanwhile. Under the switch, **Follow all my artists** and **Unfollow all my artists** do every artist of your songs and playlists at once.
- **Full screen on the PC's widgets:** each widget's full screen button opens its own place in the app, in front: the Visualizer tab, the DJ, Most played, New releases, Now playing's lyrics for the song playing, and so on. The options list (right-click a song) has ✕ at its top right to close it, in the widgets and the app.
- **Favorite artists (New releases):** a shorter list of the artists you really want to hear about, beside everyone you follow (who all stay in the whole list). **★ Favorites** (next to Refresh… and Select, and on the PC widget) shows only theirs, and its bell only their new releases, with a count of its own. Add or remove one from a release's menu (right-click or hold it), several picked at once, or in Utilities › Followed artists.
- **The right artist of a name (New releases):** two artists can share a name; the one whose releases share titles with your own songs and albums by that name is the one looked at, so a stranger of the same name never shows (and hiding him can't hide yours). If one still slips through, **Not my …** on the release (right-click or hold it) says that artist is someone else: their releases go for good and yours of that name stays followed.
- **Selecting in New releases:** Select (or a release's menu) starts picking, on any tab; the bar at the bottom says how many are picked and has Discovery playlist, Listen later, Add to favorite artists, Hide these artists, Clear and Cancel. The tabs (All, Albums, Singles, EPs, Artists) list what Refresh… found and what the bell found since.
- **New releases the same everywhere:** the New releases tab, its PC widget and its phone widget all say where each release plays from, follow Hide Deezer-only, and say why one can't play (the phone's in its note); Not my … and Hide the artist are in the tab and the PC widget's menu (a phone home screen widget has no menu: a tap opens the release in the app, where they are).
- **Hide Deezer-only (New releases and its widget):** one switch for both shows only the releases you can play (on Tidal or YouTube Music); off, the ones only on Deezer show too, so you know something new came out that you'd get some other way.
- **Where each new release plays from:** new releases are found on Deezer, then looked for on Tidal first and YouTube Music next. Each one says where it plays from (Tidal, YouTube Music, or "Deezer only: can't play yet"), in New releases and on its widget.
- **Choose the period on the widgets:** Most played (this week, month, year or all time) and New releases (the last week, month or year; all, albums, EPs or singles on the PC) choose right on the widget; on the phone a tap on the period or the name goes round them.
- **The PC's widgets stay out of the taskbar:** only Radon Player itself has a button there and in Alt+Tab, and widgets layer like any window (in front only while used, unless Always on top is on). Anything a widget opens in the app (a Lyrics card, an artist) brings the app's window to the front.
- **Widgets your way** (Settings › Personalization › Widgets, the phone's and the PC's): the PC's **Visualizer widget** (the phone has none) follows Now playing's visualizer (Dual's bottom one too) as soon as you change it, or shows the Visualizer tab's or one of its own, in the app's colour for it or one of its own. **Widgets in the app's look** dresses every widget in the look in use instead of the cover's colour: a preset's look when one is on, else the look you picked (its background, writing and accent; light looks get dark writing). Only the look: never its effects. On the PC it's also in each widget's ⚙.
- **Widget layout:** **Save widget layout** (Settings › General) keeps every open widget's exact place, size, workspace and choices, and the app's window; with **Open this layout when the app starts** on, the app opens them that way every time, and **Put widgets back** restores it whenever you like. Moving a widget afterwards doesn't change the saved layout until you save again.
- **Shortcuts:** **Make desktop shortcuts…** makes one-click shortcuts with plain names and their own icons (a playlist's cover) to play a playlist, start the DJ, open Most played, Lyrics, Wrapped or New releases, and play/pause or skip: in the Start menu or app menu, on the Windows desktop, and on the Shortcuts widget. The pin beside one puts it on Omarchy's taskbar or GNOME's dash; on Windows, pin one by hand from the shortcuts folder.
- **Linux:** a .deb that brings mpv and ffmpeg. On desktops with no tray (Hyprland, Sway…) closing hides the window while music plays. If the window flickers or stays black, start it once with RADON_RENDER=software.

</details>

<details>
<summary><b>Help</b></summary>

- **Transfer (Personalization only):** in Scenes and effects, and in Presets, look, theme and layout, **Transfer…** copies that group (what you made and edited, your favourites and hidden choices) from the phone or the PC, whichever you pick, to the other, replacing the other's, with nothing else synced. The cover colours you corrected are put together instead, so none made on either device is lost. What each device is wearing now stays as it is.
- **Settings in drop-downs:** each section of Settings (General, Personalization, Playback…) opens to smaller drop-downs of its own (Personalization: Presets, look, theme and layout · Scenes and effects · Colours · Now playing's visualizer · Wrapped, lyrics cards and clips · Widgets · Menus · Creation tools and sharing), all shut to begin with, so you open only what you need.
- **Favorite settings:** star (☆) the settings you use most and they sit together at the top of Settings. **New drop-down…** there makes drop-downs of your own: name one, tap Choose… and tick the starred settings that go in it; rename, reorder (▲ ▼) or delete it when it's open.
- **Battery saver** (Settings › General): the lyrics, mood and listening scans wait until the device is plugged in; on the phone it also follows Android's own battery saver. On the PC it holds the scans back on a laptop's battery.
- **Record slow frames** (Settings › General): when something stutters, turn it on, do what feels laggy, turn it off and Copy what it noted. It stops by itself after ten minutes.
- **One player at a time:** opening Radon Player while it's running brings up the one that's open (with the song or command you opened it with), whatever version it is; never a second player.
- **Size of everything** (Settings › General): the whole app bigger or smaller, 80% to 250%; each device keeps its own.
- **Size of Now playing** (Settings › General): the Now playing screen alone smaller or bigger, 50% to 125%: its cover, the song's name, its buttons and its visualizer together (over the cover, around it and along the bottom; full screen ones still fill the screen), for a big monitor where the cover takes more room than it needs. Under it, two sliders: **Now playing visualizer size** (25% to 200%: over the cover, round it and along the bottom) and **Album cover size** (30% to 100%), each on its own; once either is moved, Size of Now playing switches itself off (both back at 100% and it's on again, as it was). On the phone and the PC; each device keeps its own.
- **Concert dates** on an artist's page, with a free Ticketmaster key of your own; add your city for shows near you.
- **Setlists** on an artist's page, with a free setlist.fm key of your own (Settings › Remote & sync › Setlists): their recent shows' songs in order (encores marked) and what they've been playing on this tour, each ready to play or to make into a playlist named after the show, your own files first and missing songs listed.
- **Song credits:** a song's Options › **Credits** lists who wrote, produced, played on, mixed and mastered it, from Tidal when you're signed in, else Genius or MusicBrainz, kept so they show offline. Tap a name for your songs that person worked on; **Look through my music** (also in Settings › Scanner) looks up your whole library's credits in the background, gently (on the phone only while charging).
- **Wake-up timer:** start a playlist at a time you set, while the app is open.
- **Updates:** checked at each start; **Update** in Settings installs it, and a card says what's new.
- **Problems** (Settings) lists anything that went wrong lately, and **Details for support** copies what someone helping you would ask for (no sign-ins or song names), with Clear for when it's fixed.
- **Clear unimportant cache and data** (Settings › General): shows the leftovers it found and their sizes, and clears them once you say so: pieces of downloads cut short, covers copied out of songs played before, an installed update, short-lived files (the DJ's last line, a sync's or an import's copy, pictures you shared), cut-short downloads of the DJ's voice or the listening model, copies of songs left by a tag change cut short, and the sign-in pages' web cache. Only files untouched for an hour. Settings, playlists, favorites, stats, equalizers and presets, lyrics and the lyrics scan, moods, sign-ins, backups, the DJ's voice, the listening model and the caches that make the app fast all stay.
- **Changelog and Features** are in the ☰ menu.

</details>

---

## Building it yourself

The code is in `android/`: `shared/` and `core/common/` for all three apps, `core/android/` and `app/` for the phone, `core/desktop/` and `desktop/` for Windows and Linux.

```
cd android
tools/tidal-keys.sh                  # Tidal's app keys (needs Python with tidalapi)
./gradlew :app:assembleRelease       # the phone app
./gradlew :desktop:packageMsi        # the Windows installer (on Windows)
./gradlew :desktop:packageDeb        # the Linux package (on Linux; then ci/linux-deps.sh on it)
./gradlew :shared:test :desktop:test # the tests
```

Forks are welcome: ideas and changes that fit may make it into the main release.

## License

MIT. See `LICENSE`.
