package org.omarchy.music

import org.omarchy.music.SettingInfo.Info

/** Part 2: SoundCloud's set-up, Last.fm and the history imports, the Scanner's tools (your files, lyrics and moods),
 *  this device's own switches (start-up, battery saver, slow frames), Discord, the phone remote and Sync. */
internal object SettingInfoPart2 {
    val all: Map<String, Info> = mapOf(
        "SoundCloud: setting it up" to Info("""SoundCloud only lets an app in through a SoundCloud “app” registered by the person using it, so you make one of your own. It is free and takes a few minutes, once.

How to set it up:
• Tap Make an app. It opens SoundCloud's page for your apps; sign in there.
• Register a new app. Where it asks for a redirect URI, type the address shown under this setting, exactly as written.
• SoundCloud then gives the app a Client ID and a Client secret. Paste both into the boxes here and tap Connect.
• Sign in to SoundCloud on the page that opens, and allow the app.

Once the Client ID and secret are saved, searching SoundCloud works even before you sign in. Signing in adds your likes, your playlists and artists, all under SoundCloud (☰, then the service chips). The secret is kept: the box stays empty afterwards, and you only type in it again to change it.

SoundCloud's songs stream from SoundCloud itself (AAC, about 160 kbps). Its rules for apps like this one are strict: nothing can be downloaded or kept offline, and its songs can't be mixed with songs from anywhere else. So they play in a queue of their own, and can't go into your playlists or your favorites here: like them on SoundCloud instead."""),

        "Last.fm" to Info("""Last.fm is a free website that keeps a list of every song you play (a “scrobble”). Connected, Radon Player sends each song you listen to there, and reads your whole list back to work out your stats.

What it does once connected:
• Every song is scrobbled once you have heard half of it, or four minutes of it, whichever comes first. Songs of 30 seconds or less are not sent.
• Last.fm shows what you are playing right now.
• Songs played with no internet are kept and sent later. Last.fm only takes plays from the last two weeks, so ones older than that are dropped.
• A song you favorite here is also marked as loved on Last.fm.
• All your scrobbles from all time, including ones made by other apps, become the base of Most played, Artists, the DJ's knowledge of your taste and Wrapped.

Without Last.fm, the stats use the plays this app counted itself. Histories you import (Spotify, Apple Music and the others, under Import your history) are added on top either way.

How to connect: Last.fm asks every app for an “API account”. Tap Make an API account, fill in the short form on Last.fm (any name will do), then paste the API key and the Shared secret it shows into the boxes here and tap Connect. A Last.fm page opens for you to allow the app, and it connects by itself once you have.

Disconnect stops the scrobbling and the stats go back to the app's own counts. If you remove the app's access on Last.fm's website, it signs out here by itself."""),

        "Spotify history" to Info("""Brings back years of listening on Spotify. The plays are added alongside your Last.fm scrobbles in your stats and Wrapped, each play counted once.

How to get it: tap Get the zip, and on Spotify's privacy page ask for your data. The “extended streaming history” goes back furthest and can take Spotify some days to send; the past year's history comes sooner but says less. When Spotify emails you the zip, tap Import zip and pick it (one of the .json files inside it works too).

What counts: a play counts from 30 seconds, as Spotify counts streams. Podcasts and videos are left out. Importing the same zip again never adds a play twice: it only adds plays you didn't have yet. The extended history also says which songs you skipped and which you heard to the end, and that goes into the Skips tab and Wrapped; importing it again adds that to plays imported before.

If Spotify is connected (Settings › Accounts), your latest plays also come in each time the app starts, and Sync fetches them at once. Spotify only remembers the last 50, so the zip is what brings the years back.

After any import the app also looks through the plays for repeats: a song played again the moment it ended. The Repeats tab, the DJ and Wrapped use what it finds. No service says a song was on repeat, so these are a good guess.

Clear removes the imported plays. The ones from the zip come back if you import it again; the last plays picked up through the connection don't. Nothing here is sent to Last.fm, and imported histories don't travel with Sync: import the zip on each device, or carry it across with a backup."""),

        "Apple Music history" to Info("""Brings your Apple Music listening into Most played, Artists and Wrapped, added alongside your Last.fm scrobbles. Importing again never adds a play twice.

There are two ways to get it:
• Tap Get the zip and, on Apple's privacy page, choose Get a copy of your data and tick Apple Media Services information. Apple emails you when the zip is ready (it can take a few days); tap Import and pick the zip, or one of the .csv files in it.
• Or export your library from the Music app on a computer (File › Library › Export Library…) and import that file. It only holds each song's all-time count.

What Apple's files say differs. The Play Activity file lists every play with the exact time it began; a play counts from half the song. Another file only counts a song's plays per day, and an exported library has only all-time counts.

That matters for the Repeats tab: a repeat (a song played again the moment it ended) can only be found from plays with exact times, so only the Play Activity file can show them. Under this setting the app says how many such plays it kept. If it says none, import the zip again: they are read for Repeats, and your plays are not counted twice.

Clear takes these plays out of your stats; they come back if you import again. Imported histories don't travel with Sync: import on each device, or use a backup."""),

        "YouTube Music history" to Info("""Brings your YouTube Music listening into Most played, Artists and Wrapped, added alongside your Last.fm scrobbles. Importing it again never adds a play twice.

How to get the file from Google:
• Tap Get the file. It opens takeout.google.com; sign in.
• Tap Deselect all, then tick “YouTube and YouTube Music”.
• Tap “All YouTube data included” and leave only history ticked.
• Tap “Multiple formats” and set history to JSON.
• Tap Next step, then Create export.

Google emails you a zip, which can take a while. Tap Import and pick the zip, or the watch-history.json file inside it. That file lists everything you watched on YouTube; only the songs played in YouTube Music are counted, not videos.

Clear takes these plays out of your stats; they come back if you import the file again. Imported histories don't travel with Sync: import on each device, or use a backup."""),

        "Tidal history" to Info("""Brings your Tidal listening into Most played, Artists and Wrapped, added alongside your Last.fm scrobbles. Importing it again never adds a play twice.

How to get the file: Tidal has no download button for it. You ask Tidal for a copy of your personal data (a data request, from Tidal's privacy page or its support); Get the file opens the page that says how. Tidal emails the data to you. Tap Import and pick the zip, or the streaming history file inside it (a CSV or JSON file).

A play of under 30 seconds isn't counted, the same as for the other services.

Clear takes these plays out of your stats; they come back if you import the file again. Imported histories don't travel with Sync: import on each device, or use a backup."""),

        "Deezer history" to Info("""Brings your Deezer listening into Most played, Artists and Wrapped, added alongside your Last.fm scrobbles. Importing it again never adds a play twice.

How to get the file: tap Get the file, and in Deezer's privacy settings (My account › Privacy settings › My personal data) download your data. It is a spreadsheet (.xlsx) with your listening history in it. Tap Import and pick the .xlsx, or the zip it came in; a .csv export works too.

The Import button lets you pick any file, because phones label Deezer's spreadsheet in different ways; the file is checked once you have picked it, and if it isn't the right one the app says what it found in it. Only plays of 30 seconds or more count.

Clear takes these plays out of your stats; they come back if you import the file again. Imported histories don't travel with Sync: import on each device, or use a backup."""),

        "This app's own play history" to Info("""What Radon Player counted itself, as one file you can move to another device or another install of the app.

It holds three things:
• The plays the app counted. These are what your stats fall back on when Last.fm isn't connected, and what Recently played shows.
• The songs you skipped and the ones you heard to the end.
• The listening diary: where your music came from, which devices and outputs you used, your playlists, time listened.

Export… writes them to a file. Import… brings such a file in and adds what this device hasn't got. A play both devices know is counted once, and importing the same file twice adds nothing. A song from the other device that isn't a file here is kept by its name, and shows and plays as your own copy wherever you have one.

Not in the file: your Spotify, Apple Music and other imported histories (import those again where you want them), and your playlists and settings (Settings › Backup has those).

If your phone and PC are paired, Sync already sends all of this across, so you only need this for a device you can't pair, or to keep a copy."""),

        "Prevent album cover changes" to Info("""A lock on the cover pictures inside your songs' files. Off to begin with.

While it is on, nothing changes a cover by itself: no sync (Tags & covers match), no scan (Covers from folders, the cover Fix albums and artists gives a single) and no automatic tagging puts a cover in, replaces one or takes one off. A scan that could change covers shows a note saying so while this is on.

The one thing that still works is a cover you pick yourself, with Cover… in the Tagger or Pick a cover in Songs without covers. That goes in whatever this switch says.

Turn it on if your covers have ever been swapped for the wrong ones, or once they are all how you want them."""),

        "Storage and damaged files" to Info("""Two things from one pass over your song files: what takes up the space, and which files are damaged. Nothing is played, changed or deleted: it only tells you.

Check… looks at every file's size and its first few bytes, so it is quick. It lists what takes the space by kind of file, by artist and by album, with the biggest songs. It also finds files that are damaged in a way that shows without playing them: empty, not a music file at all, or far too small for the song's length (cut short while copying or downloading).

Full check… reads every file from start to end and checks the sound itself (the checksums in FLAC and Ogg files, an MP3's frames one after another, the parts of WAV and M4A files). It finds a fault anywhere inside a file that is otherwise whole. It reads your whole library, so it takes a long time; Stop ends it and shows what it found so far.

For damaged files, Choose what to do lets you go song by song: download a new copy of the ones you tick, listen to a song from just before the damage to hear it for yourself, or tell the check never to list a song again (Check them again brings those back). Nothing is replaced unless you tick it, because a search for a song that was never released could find a different song of the same name.

Copy puts the whole report on the clipboard."""),

        "New playlists sync" to Info("""Decides whether a playlist you make from now on is set to sync with your other device. On to begin with, because most people want every playlist on both.

On: every new playlist made on this device is marked ⇄ SYNCED: normal playlists, smart playlists (their rules go across with them), discovery playlists and Listen later. Off: a new playlist stays on this device until you switch it on yourself.

Marked to sync does not mean sent as you go. A synced playlist goes across when you tap Sync now (Settings › Remote & sync › Sync). Only if you also turn on Auto playlist sync there do synced playlists go across by themselves.

Either way, every playlist has its own switch in Settings › Remote & sync › Playlists that sync, and every list of playlists marks which ones sync and which are this device's only. Playlists you already have are not changed by this switch."""),

        "One main artist for downloads" to Info("""For keeping every song under one artist only, instead of “Artist A, Artist B”, which splits their plays and songs between several names. Off to begin with.

Off: downloads are tagged as the service has them, with every artist.

On: when you download a song by several artists, the app shows all their names and asks which one it goes under. The one you tap is written into the song's tags alone, as its artist and its album artist, and its file goes in that artist's folder. Several songs by the same artists get one answer. The download doesn't wait for you: if it's in before you answer, it's tagged when you do. The playing song's file is tagged once it ends.

You aren't asked when the song was listed under just one of its artists where you tapped Download (it goes under that one), or when you had it before and had put it under one. Leave as it is keeps every name. A duo or band that should never be split goes in Names that stay whole.

Songs you already have aren't changed. To find those, open Artists and pick Show › Several artists only."""),

        "Fix albums and artists" to Info("""Tidies how your songs are grouped into albums and artists, by correcting the tags inside their files.

It looks for:
• Albums split up by featured artists (an album under “Quinn XCII & Jeremy Zucker” for one song and “Quinn XCII” for the rest).
• An album sitting beside its own deluxe, extended or anniversary edition, or an album in parts.
• Singles and remixes of songs that are on an album you have.

For each one it shows what it would change, and you choose: Change, Leave alone, or pick another album yourself. Nothing is written until you say so. It changes only the artist, album artist, album and track number. Song titles are never changed. Albums are looked up online (on Deezer) to see what belongs together, so it needs the internet. A single with no cover of its own gets its album's.

Afterwards the files can be moved into the right Artist/Album folders if you like; your queue and playlists keep working. Songs in Folders to leave alone are skipped. With Sync, these tag changes are made to the same songs on your other device.""",
            phone = """On the phone, your own files can only be changed with All files access (Settings › Tagger). Without it, only the songs the app downloaded are changed, and files can't be moved."""),

        "Folders to leave alone" to Info("""Folders that the file scans never touch and never even look in. Their songs are never retagged, renamed or moved, and no songs are moved into them.

It applies to Fix albums and artists, Live in song names, Soundtrack notes in names, Fix genre names and Empty folders.

Handy for unreleased songs, studio sessions, bootlegs and anything you have arranged by hand and don't want “corrected”. Tap Choose… to add or remove folders. None are chosen to begin with. The list goes across to your other device with Sync.

This is not the same as Settings › Remote & sync › Folders sync leaves alone, which keeps a folder's tags and covers out of a sync."""),

        "Empty folders" to Info("""Finds folders inside your music folders that have no songs left in them, only pictures, lyrics files or nothing at all. They are often left behind after songs are moved or deleted.

Clean up… lists each one with its size and what is in it, and you pick which to delete. A folder is looked at again just before it goes, and is left if any music is in it. Folders in Folders to leave alone are not listed.""",
            phone = """On the phone this needs All files access (Settings › Tagger); the setting doesn't show without it. The phone has no Recycle Bin: a folder you pick is deleted for good, together with what's left in it.""",
            pc = """On the PC the folders you pick go to the Recycle Bin with what's in them, so you can get them back. On a system with no Recycle Bin they are deleted."""),

        "Live in song names" to Info("""Finds songs named as live recordings, such as “Song (Live)” or “Song - Live at Wembley”, that you would rather have under their plain name.

For each one you choose. If you pick it, the live part is taken off the title in the file's tags and the rest of the name is kept. The ones you choose to keep as they are get remembered and are not offered again. Songs in Folders to leave alone are skipped.

Why you might want it: a live version named plainly sits under the same name as the song everywhere. If you like knowing which recordings are live, leave them.""",
            phone = """On the phone, your own files can only be changed with All files access (Settings › Tagger). Without it, only the songs the app downloaded are changed."""),

        "Soundtrack notes in names" to Info("""Finds songs whose names carry a note about where they are from, such as “(From the Original Motion Picture …)”, “[From “Barbie”]” or “- From the Netflix Series …”, and takes the note off, keeping the rest of the name.

You choose each one. The ones you decide to keep as they are get remembered and are not offered again. The change is written into the file's tags. Songs in Folders to leave alone are skipped.""",
            phone = """On the phone, your own files can only be changed with All files access (Settings › Tagger). Without it, only the songs the app downloaded are changed."""),

        "Fix genre names" to Info("""Finds genres that are spelt more than one way in your files, such as “Hip-Hop/Rap” and “Hip-Hop-Rap”, or “R&B” and “R and B”, and puts their songs under one name.

For each group you pick which name to use (it starts on the one most of the songs have), type a name of your own, leave the group alone, or tell it never to show that group again. The name you pick is written into the genre tag of those songs' files. Songs in Folders to leave alone are not looked at.

Worth doing if your Genres list shows the same genre several times.""",
            phone = """On the phone, your own files can only be changed with All files access (Settings › Tagger). Without it, only the songs the app downloaded are changed."""),

        "Songs without covers" to Info("""Finds the albums whose songs show no cover anywhere in the app: none in the file, none saved or picked in the app, and none from a streaming service.

They are listed by album. For each one, Pick a cover opens the cover chooser: covers are searched for you online, or you can use a picture of your own. You can do one album, or go through all of them in turn. The list is looked at again after each pick.

A cover picked here is one you chose yourself, so it goes in even while Prevent album cover changes is on."""),

        "Save covers into folders" to Info("""Saves one picture of each album, EP and single into its folder, beside its songs, as cover.jpg. A folder that holds several releases gets one picture for each, named after its album.

The picture comes from a song's own cover in its file; if the file has none, the cover you picked or the app shows for it is used. A release that already has a picture in its folder is left as it is. The songs' files are not changed.

Why: it is a safety copy. If covers are ever lost from the files (a bad tag edit, another program), Covers from folders puts them back. Many other players and file managers also show a folder's cover.jpg.""",
            phone = """On the phone it needs All files access (Settings › Tagger), since it writes into your music folders."""),

        "Covers from folders" to Info("""The other half of Save covers into folders. It takes the cover picture in each song's folder (its album's, EP's or single's own picture if there is one, else the folder's cover) and puts it into every song there that has no cover in its file.

Songs that already have a cover are left as they are, so it never replaces one. A song that is playing is not rewritten.

It does nothing while Prevent album cover changes is on (Settings › Scanner), and says so.""",
            phone = """On the phone, your own files can only be changed with All files access (Settings › Tagger). Without it, only the songs the app downloaded get their covers."""),

        "Lyrics scanner" to Info("""Goes through your songs, finds each one's lyrics and writes them into the song's file, so any player shows them and they work offline. Timed lyrics (the lines that follow the song) are saved when there are some.

Lyrics are looked for where the Lyrics tab finds them: in the file itself, the ones already kept in the app, then lyrics sites online. Songs with lyrics in their file already are skipped, including ones another app or your other device wrote. Streamed songs are not scanned, since there is no file to write into; theirs are found as they play and kept in the app.

Show… opens the scanner: Find lyrics starts it, and Stop keeps what is done. Afterwards it lists the songs it found nothing for. For each you can leave it alone (remembered), say it is an instrumental, type the lyrics in, search the web, or search again with a looser title. Apart from those it lists the songs that have their words but no timing: auto-sync can time them by listening to the song, and can write down the words of songs with none.

The three numbers under the setting are: songs with lyrics in their file, songs whose lyrics are kept in the app, and songs still to find.

A song is not rewritten while it plays: its lyrics go in once it has finished. With Battery saver on, the scan waits until the device is plugged in.""",
            phone = """On the phone the lyrics go into the files of songs the app downloaded, and into your own files if the app has All files access (Settings › Tagger). For any other song they are kept in the app instead, and still show."""),

        "Lyrics files (.lrc)" to Info("""Saves a .lrc file beside each song that has lyrics in its file, with the same name as the song. A .lrc file is a small text file of lyrics that most music players and many portable players read, so the lyrics travel with the folder wherever it is copied.

Timed lyrics are saved with their times; lyrics that are only words are saved as plain lines.

Each scan goes through every song and replaces the .lrc files already there with the lyrics now in the songs' files, so lyrics you have edited or timed since reach them. Two things are left alone: a .lrc that already says the same, and a timed .lrc beside a song whose file has only the words (its timing is not thrown away).

Run the Lyrics scanner first, so the songs have lyrics in their files to save.""",
            phone = """On the phone it needs All files access (Settings › Tagger), since it writes into your music folders."""),

        "Moods from lyrics" to Info("""How a song's words are used to work out its moods. Scan moods (here, or on the Moods tab) hears each song's sound and also reads its lyrics.

The words are read on this device, as whole lines and sayings and not single words: “wash my blues away” is relief, not sadness. If you have saved an Anthropic key (AI reading of lyrics, below), Claude reads them instead.

The scan has learnt from over a thousand songs whose moods were set by hand. For each mood it weighs how the whole song sounds (over a hundred things measured from start to end), what its words are about, its genre and its artist’s tags, and says how likely that mood is. Every song is one of Calm, Groovy and Energetic, whichever is likeliest, and has at most one of Happy, Bittersweet and Sad. Friendship goes by the words. A song it isn’t sure of is in Check these, the least sure first. A song whose words Claude hasn’t read gets Calm, Groovy or Energetic the same way, and its other moods more simply, from its sound and its words as this device reads them.

A song's moods are written into its file only once its sound and its words are both done. Stop keeps what has been read, and the next scan carries on from there.

Scan moods only ever does new songs: one never heard on this device, or whose words were never read. A song heard or read once is never heard or read again by it, after an update too (only Settings › Reset mood and lyrics scans does that). One exception: songs heard before version 9.2 are heard once more, since the scan listens for more now; their words are not read again. It never starts by itself: only when you tap it. Before it starts it says what it will do (how many new songs to hear, how many songs' words to read, how many files only get their moods written, with nothing heard again). The songs whose moods come from your main device (Tags match or Moods match) are never scanned on the other one. With Battery saver on it waits until the device is plugged in.

Songs need lyrics for this to help: run the Lyrics scanner first. A song with no lyrics, or an instrumental, gets its moods from its sound alone."""),

        "Reset mood and lyrics scans" to Info("""Four ways to start the moods again, from the gentlest to the most thorough. Use them if moods look wrong after a sync, or songs only have one mood. Each asks before it does anything, and each only ever changes the mood tags in a file: artist, album, title and every other tag stay exactly as they are.

• Reset moods: works every song's moods out again from what the scans already heard and read. Nothing is heard again, so it is quick. Moods that came from a sync, a backup or another app are dropped. Tap Scan moods afterwards to write the new moods into your files.

• Reset sound scan: forgets what the sound scan heard, so every song is heard again by the next Scan moods (as long as the first time). The readings of the lyrics are kept.

• Clear my moods: forgets the moods you picked yourself in the Tagger, and what your fixes taught the scans. Those songs' moods are then worked out from their sound and words like the rest.

• Remove all moods: takes moods out of the files and forgets what the scans heard and read, so Scan moods starts those songs from the very beginning. It asks which moods go:
  – Only the ones the scan found: the moods you chose yourself and your mood examples stay, in the app and in their files.
  – The scan's and the ones you chose: only your mood examples stay (their songs keep the moods you gave them).
  – Every mood, your mood examples too: a completely fresh start, as if no mood had ever been given.
The moods you chose yourself and the mood examples it takes are backed up first: Restore removed moods (here, and on the Moods tab) puts them back, with no scan (a song you've given a new mood or example since keeps the new one). The backup is kept until you restore it, or until Remove all moods takes newer ones in its place. It's apart from Back up moods on the Moods tab (every song's moods, kept when you ask).
Streamed songs in your library are cleared the same way as your files.

The first two keep the moods you picked yourself. None of them can run while a scan is running: wait for it, or stop it, first. If Remove all moods can't change some files, it says how many, and Settings › Problems says which and why."""),

        "Read the words again (review)" to Info(WordsReviewRules.INFO),
        "AI model" to Info("""Which Claude reads your lyrics, once you've saved an Anthropic key. Each costs about this on your Anthropic account:
• Cheapest (Claude Haiku 5.5): under 0.05¢ a song, about $1.50 for 4,000 songs. Fast and nearly free; good on plain lyrics, more likely to take words at face value.
• Balanced (Claude Sonnet 5.5): about 0.65¢ a song, about $26 for 4,000 songs. Much better at reading between the lines.
• Best (Claude Opus 5.5): about 1.3¢ a song, about $52 for 4,000 songs. The best at what lyrics really mean: sad words in a song about getting past them, love songs that never say love, irony.
Long lyrics cost a little more, songs with no words nothing. Every song is read once, so a library is paid for once; after that only the songs you add (and the songs you choose to have read again: Read the words again). Changing the model doesn't read again the songs read already. The model only reads the words: Energetic, Calm and Groovy come from the sound, the same with every model."""),
        "AI reading of lyrics (optional)" to Info("""Lets Claude, Anthropic's AI, read your songs' lyrics for their mood instead of the reader built into the app. You don't need it: without a key the words are read on this device, for free.

What it adds: the AI scores every mood and reads what the singer means: irony, a sad story told cheerfully, sayings. It uses the song's title and artist too. It reads with the model you choose under AI model.

What it costs and sends: it needs your own Anthropic API key, which is separate from a Claude.ai subscription and paid by use. Each song costs well under a cent on your Anthropic account; a library of 3,000 songs is roughly one to three dollars, once, because a song the AI has read is never read again. For each song its title, artist and lyrics are sent to Anthropic. Nothing else is sent.

The key stays on this device. It is not in backups or in Sync, is never shown or logged, and goes nowhere but Anthropic. Keep it to yourself: anyone with it can spend your credits.

The switch turns on by itself when you save a key, and you can turn it off to go back to reading on the device. With the switch on, the steps for getting a key are shown underneath. Credits must be added to the Anthropic account first, or every request is refused; Test the key checks both with one tiny request. To stop for good, clear the box and tap Save, or delete the key on Anthropic's site.

After saving a key, tap Scan moods on the Moods tab.

How to get your key:
1. Turn the switch on and tap Get a key (or go to platform.claude.com), then sign up or log in. It's separate from a Claude.ai subscription.
2. Go to Settings › Billing and add credits. The smallest amount ($5) is plenty: reading 3,000 songs costs about $1 to $3, once.
3. Go to API keys and tap Create key. Name it "Radon Player".
4. Copy the key straight away (it starts with sk-ant-). It's only shown once.
5. Paste it in the box under this setting and tap Save.
6. Tap Scan moods on the Moods tab: it reads each song's words with the AI as it hears its sound. Songs the AI has read aren't read again.

Credits must be added first (step 2), or Anthropic refuses every request. Test the key checks both.

Keep the key to yourself: anyone with it can spend your credits. To stop, clear the box and tap Save, or delete the key at platform.claude.com."""),

        "Keyboard shortcuts" to Info("""The computer's keyboard shortcuts. Show all lists every one: play and pause with Space, the next and previous song with the arrow keys, louder and quieter with + and -, Alt and a number to go to a page, Ctrl+, for Settings, and more.

The single keys (Space, N, R, W…) work whenever you aren't typing in a box, so typing a search never sets one off. On the computer only: the phone has its own buttons and gestures."""),

        "Start with Windows or Linux" to Info("""Starts Radon Player by itself each time you sign in to your computer. It starts quietly in the system tray (the small icons by the clock) without opening its window. Click the tray icon to open it.

Why you would want it: your keyboard's media keys work straight away, the phone can use this PC as its speakers (Phone remote) and sync with it without you opening the app first, and Discord shows what you play.

Off to begin with. It costs a little memory while the app sits in the tray. It only works for the installed app: a copy run some other way can't be started by the system, and the switch says so. This is the PC's own setting; it isn't synced or put in backups.

On Windows it is listed with your other start-up apps (Task Manager › Startup apps), where it can also be turned off. On Linux it is an entry in your desktop's autostart folder."""),

        "Names that stay whole" to Info("""When a song credits several artists, as in “Post Malone, Swae Lee” or “A & B”, the app splits the credit into its artists so each gets the play in your stats and their own place in Artists.

That is wrong for an artist whose own name has a comma or an “&” in it. The app already knows the well-known ones: Tyler, The Creator; Earth, Wind & Fire; Crosby, Stills & Nash (and Young); Emerson, Lake & Palmer; Peter, Paul and Mary; Blood, Sweat & Tears; Now, Now.

If the app splits another name wrongly (you see “Tyler” and “The Creator” as two artists, for example), tap Edit… and add it: one artist a line, written as on their songs. Capital letters don't matter.

When you save, your artists and stats are counted again with the new names. The list goes across to your other device with Sync."""),

        "Record slow frames" to Info("""A tool for tracking down lag: stutter you can feel but can't easily show someone.

How to use it: turn it on, do the thing that feels laggy (scroll the list, open the screen), turn it off, and tap Copy. While it is on, every frame the app draws is timed. The ones that took too long are noted with the screen they happened on, and the worst ones are kept. Copy puts a short report on the clipboard to send with a bug report. Clear throws the recording away.

While recording, the row shows how many frames were drawn, how many were slow and the worst one so far.

It is off unless you turn it on, and turns itself off after ten minutes, because timing every frame keeps the screen drawing and costs a little battery. Nothing is sent anywhere: the report only leaves the device if you paste it somewhere."""),

        "Battery saver" to Info("""Makes the heavy background scans wait until the device is plugged in. These are the scans that go through every song: the lyrics scanner, the mood scan (hearing songs and reading their words) and auto-sync listening to songs to time their lyrics.

Playing music, syncing and everything else work as usual. If you start one of these scans by hand while it must wait, the app says so; scans the app starts by itself just wait quietly. Plug in and they can run.

Off to begin with. Each device has its own switch: it is not synced and not put in backups.""",
            phone = """On the phone it also comes on by itself whenever Android's own battery saver is on, whatever this switch says. The row says so when that is the case.""",
            pc = """On the PC it matters for a laptop running on its battery. A desktop PC always counts as plugged in, so there it changes nothing."""),

        "Discord" to Info("""Shows the song you are playing on your Discord profile, the way Spotify does: the song's title and artist, its cover, and how many times you have played it. When the DJ put the song on, it says so. The end of the line says where it was queued from: “queued from” and the queue’s name (a playlist, an album, an artist, My music), or “queued with hands-free mode” for a song you asked for by voice. What you typed in a search is never shown, only “Search”. It is cleared when you pause or stop.

It works without signing in: your songs go through the Discord app on this device, and show while it is running. Off to begin with on the phone, on to begin with on the PC, and each device has its own switch.

Always show (optional): sign in to Discord only if you want your songs to show even when the Discord app is closed. You sign in once, on Discord's own page, by approving a short code the app shows you; Radon Player never sees your password. Your songs then go straight to Discord, so it needs the internet, and pausing takes them away. Discord's page also mentions your friends list, because Discord has no smaller permission for this: Radon Player only sends the song and reads your name. Discord doesn't publish how this works, so it may change; if it stops working, your songs go through the Discord app again by themselves, and the setting says so. The sign-in stays on this device: it isn't in backups and doesn't sync, so sign in on each device you want it on. Sign out is in the same place.

Refresh makes a new connection and sends the song again, for when it isn't showing.

Once it is on, Show it as chooses how Discord lists it:
• Listening to (the one to begin with): “Listening to Radon Player”, as Spotify shows. A game you play shows over it.
• Like a game: “Playing Radon Player”. Discord shows one Playing at a time, the latest, so a game started after it takes its place.
• Always on top: “Competing in Radon Player”. Nothing shows over it, not a game and not Go Live.
If your Discord won't take the one you picked, it shows as Listening to and the setting says so; pick it again to retry.

The cover: Discord can only show a picture that is on the internet, so it can't take the one in your song's file. The app finds the same cover online and gives Discord its address: the song's album on Deezer first, then the song itself on Deezer, your services and Genius. An album of sessions or demos (“Smoke + Mirrors - Sessions”) shows the cover of the album it belongs to, or its own if Genius has it. When nothing is found, Radon Player's icon shows. If the cover is wrong or missing, long-press (or right-click) the song or album, open Options and pick Wrong Discord cover displayed…: tap the right cover, or paste the address of a picture you found. Once is enough for the whole album.

Under it you can enter a Discord application ID of your own, which changes the name Discord shows.

Change the name: Discord shows the name of the Discord application the app uses, and it can only be set on Discord's site. To have it say "Listening to Radon Player":
1. Open discord.com/developers/applications and sign in with your Discord account.
2. Tap New Application, name it Radon Player and create it.
3. Copy its Application ID (on its General Information page), tap Change the name here, paste it and tap Save.
To sign in with an application of your own, also turn on Public Client for it (on its OAuth2 page).""",
            phone = """How to set it up on the phone:
1. Install Discord from the Play Store, or update it if you have it (it needs a 2026 version). Get or update Discord, under this setting, opens its page.
2. Open Discord and sign in.
3. In Discord: tap your picture (bottom right) › the cog › Activity Privacy, and turn on sharing your activity.
4. Back here, turn on Show on Discord and play a song. Your profile shows “Listening to Radon Player” with the song within a few seconds.

This uses a service inside the Discord app that Discord made for other apps but doesn't publish. If a Discord update changes it, this stops showing until Radon Player is updated; nothing else is affected.

On the phone it works anywhere, with no computer needed. You need the Discord app on this phone, up to date and signed in, with activity sharing turned on in Discord (your picture › the cog › Activity Privacy). The steps are under the setting (How to set it up). Your profile shows the song within a few seconds of it starting.

If it stops showing with the screen off, let both Radon Player and Discord use the battery without restriction in the phone's Settings › Apps.

It uses a service inside the Discord app that Discord made for other apps but doesn't publish. If a Discord update changes it, this stops showing until Radon Player is updated; nothing else is affected.""",
            pc = """On the PC, the Discord app (or Vesktop) must be open on this computer; Discord in a web browser doesn't work. If Discord isn't open the setting says so, and it starts showing by itself when you open Discord."""),

        "Phone remote" to Info("""Lets the Radon Player phone app use this PC as its speakers and control it from across the room. Off to begin with.

Turn it on and a six-digit pairing code appears. On the phone, go to Settings › Remote & sync › Play on your other device: the phone finds this PC on your home network by itself; pick it and enter the code. If the phone doesn't list this PC (another network, or Tailscale), type one of the addresses shown under the code into Desktop address on the phone.

Once paired, switching on Play on in the phone app makes the music play here: the phone can play, queue and skip songs, set the volume, run the DJ and see what is playing. Songs stored only on the phone are streamed to this PC over your network.

The same switch is on Now playing: the computer and remote at the top, next to C EQ, red while on.

Pairing is also what makes Sync possible, and the Sync settings only show on this PC while Phone remote is on and a phone is paired. Nothing syncs by pairing alone.

Safety: a code pairs one phone, then a new code is made. After five wrong guesses the code changes and pairing rests for a minute. Paired phones are listed underneath; Forget unpairs one. Both devices have to be able to reach each other: the same home network, or a private network such as Tailscale."""),

        "Sync album covers" to Info("""Decides whether a sync also carries album covers. It only matters when Tags & covers match (below) is on, which keeps the songs you have on both devices the same. On to begin with.

On: a sync compares every album cover with the other device's and sends the ones that differ. That can take a while, even when they already match, and many covers can take several rounds.

Off: a sync leaves album covers alone, so it is done much sooner. Tags, playlists and everything else still sync.

The usual way to use it: leave it on until the covers match on both devices, then turn it off. Turn it on again for one sync when you have changed covers.

The switch that counts is the one on the device where you tap Sync now. Whatever this switch says, no cover is changed on a device that has Prevent album cover changes on (Settings › Scanner)."""),

        "Sync with phone or PC" to Info("""Makes your phone and your PC agree. The two apps swap their data and merge it, both ways, in one go. It only shows once the devices are paired (Phone remote on the PC, Play on your other device on the phone).

It syncs when you tap Sync now, here or on the other device. The one thing that can go by itself is your synced playlists, and only if you turn on Auto playlist sync below. Preview shows what a sync would change on each device before anything is changed.

What goes across:
• The app's own stats, so both show the same: plays, skips, songs heard to the end and the listening diary (time listened, playlists, outputs, searches). Each is counted once however often you sync.
• Synced playlists (⇄, chosen in Playlists that sync below) are kept exactly the same on both. Other playlists stay on their device.
• Playlist folders, favorites, pins, songs' playback speeds, the lists of things you said never to show again, sorts and tabs, the DJ's settings and most other settings.
• Sound presets, headphone corrections, and each Bluetooth, USB or car output's EQ.
• Moods, when Moods match (below) is on: the main device's moods go to the other, and the main device takes the other's for the songs it has no moods for yet (not scanned or set there), so a scan on either one is used.
• Songs downloaded on one device are downloaded on the other (each once), and tag changes you make on one are made to the same songs on the other.

For each thing the newest change wins, something only one device has is kept, and something deleted on one is deleted on the other.

What stays put: your music folders and download folder, the queue and what is playing, sign-ins, sizes, and settings that belong to one device (battery saver, Discord, start-up, sound card settings). Imported histories and Last.fm are not sent: import them on each device.

The line under the name says when the last sync was and what it did, and the button below it lists what changed here. Undo last sync appears after a sync.

While a sync runs, the line says what it is doing: looking for the other device, found it and sending, waiting for it to put the two sides together, bringing its side back. A sync that took longer than half a minute says how long, how much was sent and how long the PC worked on it. A sync that didn't go through says why, here and in Settings › Problems. Moods the other device sends are given to your songs in the background after the sync is done, so they can take a minute or two to show.

If the connection drops while the PC is putting the two sides together, the PC finishes anyway and keeps its answer, and the phone asks for it every few seconds (for up to 20 minutes) and takes it when it's ready. Cancel, beside the line while a sync runs, stops it on that device (on the phone, the PC stops too): nothing it would have changed is changed, and you can sync again at once. A sync the PC took half a minute or more on is noted in the PC's Settings › Problems with how long each step took.

Once the phone's side has reached the PC, both say "Connected to" the other, and what the PC is doing right then and for how long. A sync usually takes well under a minute, two at most for a big one: past 5 minutes both say so, and to Cancel and copy the PC's Settings › Problems (a step that goes on a minute or more is noted there with exactly where it was).

On the phone, a sync goes on with another app in front (a map, say) or the screen off: a quiet "Syncing with your PC" notification shows while it runs (Android keeps an app working out of sight only with one) and goes the moment it's done.""",
            phone = """Tapped on the phone, the sync starts at once, as long as the PC's app is running and reachable.""",
            pc = """Tapped on the PC, the sync waits for the phone, which looks for a waiting sync every 20 seconds while its app is on the screen and about every two minutes otherwise. Open Radon Player on the phone, on the same network, and it starts. The PC waits five minutes, then gives up; Cancel stops waiting."""),

        "Songs' own volumes and EQs" to Info("""Decides whether a sync also carries the settings you gave single songs: a song's own volume and its Custom EQ.

Off to begin with, on purpose. Those settings are made by ear for the headphones or speakers you use with each device, and what sounds right on the phone's earbuds may be wrong on the PC's speakers. So they stay on the device they were made on.

Turn it on if you use the same headphones with both and want a song's volume and EQ to follow you. It must be on on both devices: if either one has it off, they don't go across.

This is separate from Sound presets and the EQ of a Bluetooth, USB or car output, which always sync."""),

        "Undo last sync" to Info("""Puts this device's data back as it was just before the last sync: playlists, favorites, stats, moods and settings. It only shows after a sync, and says how long ago that sync was. It asks before doing anything.

Things to know:
• Changes made here since that sync go too, not only what the sync brought.
• Only this device is put back. The other device keeps what the sync gave it: use Undo there too if you want both back.
• It puts back the app's data. Songs the sync downloaded and tag changes it already wrote into song files stay.
• It can be used once per sync.

After an undo, the next sync starts afresh, as a first sync between the two. That way what was undone here isn't taken for something you deleted."""),
    )
}
