package org.omarchy.music

import org.omarchy.music.SettingInfo.Info

internal object SettingInfoPart1 {
    val all: Map<String, Info> = mapOf(
        "Update" to Info("""A newer version of Radon Player is out, and this row gets it for you. It shows in place of the Version row for as long as there is something newer than what you have.

Tap Update and the app first looks once more for the very newest version (the one it found earlier can be hours old), then downloads it. Your settings, playlists, stats and sign-ins all stay: the new version goes in over this one.

The download goes on in the background: a bar here shows how far it is, and you can use other apps meanwhile. If the internet drops, it waits and goes on from where it was. Cancel stops it, and nothing is changed.

If something goes wrong, the row says what, and you can tap Update again.""",
            phone = """A notification with a bar shows how far the download is, with another app in front or this one closed. Android does the installing and asks you to confirm, which it can only do on the screen: if you are elsewhere when the download is done, another notification says so. Tap it and Android asks; or open the app, which brings the question too (Install in this row asks again). The music stops while the update goes in. The first time, Android also asks whether Radon Player may install apps: allow it, come back and tap Update again.

If the row says this copy is signed differently, the app on the phone was not installed from a release: uninstall it once and install the release, after making a backup (Settings › Backup).""",
            pc = """You can close the window while it downloads: the tray icon by the clock says how far it is (Quit, in its menu, stops the download). If another program is in front when it is done, a note says so and nothing is closed under you: Install, in this row or in the tray icon's menu, goes on with it. On Windows the installer is then started, and Radon Player closes so it can be replaced: start it again once the installer has finished. On Linux the update is saved to your Downloads folder and opened with your system's own installer, which asks for your password: close Radon Player first. A copy of the app kept in your own folders (not installed by the system) updates and restarts by itself. If there is no installer for your system, the release's web page opens instead."""),

        "Version" to Info("""The version of Radon Player you have now, and whether it is the latest.

The app looks for a newer version by itself: a few seconds after it starts, every 12 hours while it is open, and when you open Settings (if the last look was more than ten minutes ago). Check looks right now and tells you what it found. Looking needs the internet; if it could not look, the row says so beside your version.

When a newer version is found, this row turns into Update, with a button that downloads and installs it. Nothing is ever installed without you tapping it.

What changed in each version is under Changelog, in the ☰ menu."""),

        "Follow artists by themselves" to Info("""Followed artists are the ones New releases looks at: when one of them puts out an album, EP or single, it shows there.

On (as it is at first): the artists of the songs on this device, and of the playlists you keep in Radon Player, are followed as they arrive, without you doing anything. A streaming service's own playlists do not count, only playlists that are yours here.

Off: nobody new is followed by themselves, and nobody is unfollowed. Turn it on again and everyone added in the meantime is followed at once.

An unfollow always stays. Each artist is offered for following only once, so someone you unfollowed is never followed again by this switch; follow them again yourself from their menu.

The two buttons under the switch work whatever the switch says: Follow all my artists follows every artist of your songs and playlists now (including ones you unfollowed before), and Unfollow all my artists unfollows them all, after asking.

The whole list is in ☰ › Utilities › Followed artists. It is carried to your other device by Sync and kept in backups."""),

        "Size of everything" to Info("""Makes the whole app bigger or smaller: the text, the buttons, the covers and the spacing all together. Use it when everything comes out too small (a very sharp screen, or a desktop that does not scale apps) or too big.

The choices run from 80% to 250%. 100% is the usual size, and what a newly installed app starts with.

It is kept on this device only. It is not sent to your other device by Sync and is not in backups, because a size that suits one screen rarely suits another.

A preset you save holds it too, for the phone and the PC apart: putting the preset on brings back the size it was saved with on that device.

Now playing can be sized on its own as well: see Size of Now playing just below.""",
            phone = """On the phone the screen is drawn again when you change it, so it may flicker for a moment."""),

        "Size of Now playing" to Info("""Makes the Now playing screen alone smaller or bigger as a whole: the cover, the song's name, the buttons and the visualizer together. It is meant for a big screen where the cover takes more room than it needs. The rest of the app stays as Size of everything has it.

The choices run from 50% to 125%. 100% is the usual size.

It switches itself off when either slider below it (Album cover size or Now playing visualizer size) is moved away from 100%, because those size the parts of Now playing themselves. The row then says Off. Your choice is kept: put both sliders back to 100% (each has a 100% button) and it is in use again.

Like Size of everything, it is kept on this device only: not synced and not in backups. A preset you save holds it too, for the phone and the PC apart."""),

        "Details for support" to Info("""One block of text to paste into a message when something is wrong, so nobody has to ask you one question at a time. Copy puts it on the clipboard.

It holds: the app's version, the kind of device and its model or name, how many songs and playlists you have, the free space where downloads go, the look, theme and layout, whether you are paired with your other device and how the last sync went, whether the DJ and Autoplay are on, whether something is playing, where the sound is going now (the name of the speaker or headphones) and what changed with the sound lately. After that comes everything Problems has noted.

It never holds a sign-in, a key, a folder's location or the name of a song, playlist or artist.

The row says how many problems are in it now. Clear empties those (they are the same ones as the Problems row below), which is worth doing once a problem is fixed, so that the details then show only what goes wrong from then on."""),

        "Clear unimportant cache and data" to Info("""Frees the space taken by leftovers the app no longer needs, and nothing else.

Look… first finds them and shows each kind with its size; nothing is deleted until you say Yes. If there are none, it says so.

What counts as a leftover:
• pieces of downloads that were cut short
• covers copied out of songs played before (made again when the song plays)
• short-lived files: the DJ's last spoken line, a sync's or an import's working copy, pictures and clips you shared
• unfinished downloads of the DJ's voice or the listening model, and unfinished backups
• copies of songs left by a tag change that was cut short

Only files that have not been touched for an hour are taken, so nothing being downloaded, shared or written right now is lost.

Everything else stays: your songs and downloads, settings, playlists, favourites, plays and stats, equalizers and presets, lyrics, moods, sign-ins, backups, pictures you picked, the DJ's voice, and the caches that make the app fast (covers, artist photos, lyrics found online).""",
            phone = """On the phone it also clears an app update that was already installed (or not wanted) and the web cache of the sign-in pages. The sign-ins themselves are not in that cache and stay."""),

        "The PC's problems" to Info("""(The phone, paired with the PC.) The PC's own Settings › Problems, fetched from it over the paired connection (at home, or from anywhere with Tailscale) and copied here, so you can send them on without being at the PC. The PC's app must be running, and 8.4.18 or newer. Only this way round: the PC can't fetch the phone's."""),
        "Problems" to Info("""What went wrong lately, kept so that it can be fixed. The row only appears when there is something to show.

Two kinds of thing are noted: the app closing by itself (a crash), and errors the app ran into but carried on from. Each has the date and time, the app's version and technical details of where it happened. The newest is first, and only the most recent ones are kept. The row shows what the latest one was and when.

Copy puts the whole text on the clipboard so you can send it to whoever is helping. Clear deletes it, after asking; do that once a problem is fixed, so new ones stand out.

The same text is included in Details for support, above. It holds no sign-ins or passwords."""),

        "Play on" to Info("""Chooses where the music sounds: on this phone, or on your PC with this phone as its remote control.

Off: music plays here, as usual.

On: whatever the phone was playing stops, and every button (play, pause, next, the queue, the volume) goes to Radon Player on the PC instead. Now playing, the notification and the lock screen show what the PC is playing. Songs that are only on the phone can still be played: they are sent to the PC over your network while the phone is its remote.

The same switch is on Now playing: the computer and remote at the top, next to C EQ, red while on. A tap there first checks that the PC answers, so your music isn't stopped when the PC is off.

It needs pairing once. On the PC, open Settings › Remote & sync and switch on Phone remote: it shows a code. On the phone, just below this row, pick the PC (the phone finds it by itself on your network, or you can type its address) and enter the code. The switch only appears once you are paired. Forget, below, undoes the pairing.

Both devices must be on the same network (the same Wi-Fi, usually) with Radon Player open on the PC. If the PC can't be reached the row says so: check the PC is on, the app is running there and both are on the same network. If the PC has forgotten this phone, pair again.

While the phone is the PC's remote, lyrics are not written into files from the phone (Settings › Your music › Lyrics into files)."""),

        "Before you import" to Info("""Important: don't import an app's data if you used Last.fm with that app.

For instance, if you used Spotify with Last.fm scrobbling at the same time, only connect Last.fm: importing your Spotify data too would count those plays twice.

Import the data of any app you didn't use Last.fm with, then add Last.fm on top. That won't duplicate anything: Last.fm's scrobbles add on to whatever you import.

If you imported an app's data by mistake (Spotify's, say, when you used Last.fm with it), Reset plays at the bottom of this section clears every imported play, so you can import again the right way alongside Last.fm.

Songs you play in this app are never counted twice: while Last.fm is connected, your stats use only Last.fm's scrobbles. The app keeps its own count of your plays just as a fallback, used only when Last.fm isn't connected."""),

        "Coming from another service" to Info("""Radon Player works best with a Tidal subscription and your own song files. Tidal is the only way to stream or download in FLAC (lossless) here, and with it everything plays and downloads in the best quality in one place. With the other services, streaming and downloading are lower quality.

Without a Tidal subscription the app is still very useful and convenient as an offline player for your own files. But it isn't recommended for streaming or downloading unless you have Tidal. Moving over is very easy, and a free Tidal trial is a good way to test the app out.

Spotify makes signing in a little tricky (it asks for an API key). If that gets in your way, move your Spotify playlists and data to Tidal with the free apps already available for that, then bring them from Tidal into this app: no Spotify key needed.

Tidal is the only way to get FLAC quality downloads and streams. Without it YouTube is used: Opus at about 160 kbps, which is well below FLAC.

Signing in to Spotify, Apple Music, Deezer or YouTube Music is purely for bringing your data over: your library, playlists, favorites and listening info. It doesn't bring their sound, which they lock to their own apps. Their songs play from Tidal when it's connected, and without Tidal from YouTube at lower quality (about 128 to 160 kbps, never FLAC), even if you pay for them.

Thinking of switching to Tidal? You can bring everything with you first, safely, without losing anything:
• Playlists: sign in to your old service in this section, open its library, and pick Import all into my playlists (or open one playlist's options and pick Import to my playlists). They become your own playlists here and stay after your old subscription ends; with Tidal they play in FLAC, and you can download a whole playlist in one go.
• Listening history: import your plays from Spotify, Apple Music, Deezer, YouTube Music or Tidal (under Last.fm & your stats) so Most played, Artists and Wrapped keep counting from where you were.
• Songs from Spotify, Apple Music, Deezer or YouTube Music as files: DumpMedia, a paid app for your computer (see Downloading from Spotify, Apple Music and others, in Your music), saves them as files you can put in your music folders to play here as your own songs. A file can't sound better than what the service streams.

Stream and download quality are in Your music."""),

        "Sign in to a streaming service" to Info("""Signing in to YouTube Music, Apple Music or Deezer brings your data from that service into Radon Player: your library, favourites and playlists show under the service in the ☰ menu, and you can search it, play from it and import its playlists as your own.

It brings the lists, not the sound. These services keep their audio locked to their own apps, so their songs play from Tidal in FLAC (lossless) where Tidal has them and Tidal is connected, and otherwise from YouTube at lower quality (about 128 to 160 kbps). That is true even if you pay for the service. For the best sound, connect Tidal as well, just below.

Sync (the switch that appears once you are signed in): with Tidal connected, every song in your favourites and playlists on this service is downloaded in FLAC. It runs when you turn it on and again each time the app opens, so songs you added since are picked up. It is off at first, and it is this device's own choice (not synced). Without Tidal it does nothing. Songs you already have are not downloaded twice; for near matches, Settings › Your music › Copies decides.

Sign out removes the sign-in from this device. Playlists you imported as your own, and songs already downloaded, stay.

To keep playlists after you leave a service, open its library and pick Import all into my playlists."""),

        "Tidal" to Info("""Tidal is where Radon Player gets its best sound. Connecting needs a paid Tidal subscription.

Connected:
• songs from every service (Spotify, Apple Music, Deezer, YouTube Music, and Tidal itself) play in FLAC, which is lossless, and in hi-res where Tidal has it. Only where Tidal has no FLAC of a song does it fall back to a lossy version.
• Tidal's own favourites, playlists, search and radio show in the app.
• downloads come from Tidal, with full tags and covers, and Upgrade (Settings › Your music) can swap your lossy files for Tidal's FLAC.

Not connected: streaming songs play from YouTube at lower quality (about 128 to 160 kbps), and downloading in FLAC and Upgrade are not available. Your own files play as always.

Sync (the switch shown once connected, off at first): downloads every song in your Tidal favourites and playlists in FLAC. It runs when you turn it on and again each time the app opens, so songs you added since are picked up. The Sync switches of the other services also need Tidal, since their downloads come from it.

Disconnect removes the Tidal sign-in from this device. What you downloaded stays.

Stream and download quality are chosen in Settings › Your music › Streaming and downloads."""),

        "Spotify" to Info("""Connecting Spotify brings your Liked Songs, your playlists, Spotify's search and artists' albums into Radon Player. It brings the lists, not the sound: Spotify's audio is locked to its own apps, so the songs play from Tidal in FLAC where Tidal is connected and has them, and otherwise from YouTube at lower quality.

Spotify only lets an app like this in through a free "developer app" of your own, and the Spotify account that makes it needs Premium. To set it up:
• tap Make an app (Spotify's developer page opens) and sign in
• give the app any name, tick Web API, and add the Redirect URI exactly as it is shown in this row
• copy the app's Client ID, paste it into the Client ID box here and tap Connect
• sign in to Spotify on the page that opens and agree

Once connected the row shows the account's name. Sync (off at first): with Tidal connected, downloads every song in your Liked Songs and playlists in FLAC. Disconnect removes the sign-in from this device; imported playlists and downloads stay.

This is separate from importing your Spotify listening history for your stats, which is in Settings › Last.fm & your stats."""),

        "SoundCloud" to Info("""SoundCloud is a service of its own in Radon Player. Connected, you can search it and see your likes, playlists and artists under SoundCloud (☰, then the service chips). Its songs stream straight from SoundCloud, at about 160 kbps.

SoundCloud's rules for apps like this one set limits: its songs can't be downloaded or kept offline, can't go in your playlists or favourites here (like them on SoundCloud instead), and can't be mixed with other services or your own music. They play in a SoundCloud queue of their own. There is no Sync switch for the same reason.

It needs a free SoundCloud app of your own. To set it up:
• tap Make an app, sign in to SoundCloud and register an app, giving it the Redirect URI exactly as shown in this row
• paste the app's Client ID and Client secret into the boxes here and tap Connect

With that done, search already works. Tap Sign in to see your own likes and playlists as well. The Client secret is kept; you only type it again to change it.

Disconnect signs you out on this device. "Starting…" means the app is still getting SoundCloud ready, just after opening.

Every other service mixes freely: songs from Tidal, Spotify, Apple Music, Deezer and YouTube Music can all go together with your own files in the same playlists and queues, since they all play through Tidal (or YouTube) and your files. SoundCloud is the one that can't."""),

        "Widgets" to Info("""Small windows of the app's own on your desktop, like the widgets on a phone's home screen. This is on the PC only. Each switch under this row opens or closes one widget:
• Now playing + queue, and Now playing + playlists
• DJ
• Playlist shortcut (one playlist, a click away, in order or shuffled)
• Pinned, Most played, Wrapped, Lyrics, New releases
• Visualizer
• Shortcuts (the shortcuts you made with Desktop shortcuts, as buttons)

Drag a widget by its body to move it, and by its bottom corner to size it. Its ⚙ has its own options, including whether it stays above your other windows. Its ✕ closes it. Widgets remember whether they were open, where, and how big, and come back that way when the app starts. They can also be opened and closed from the tray icon's menu.

They are drawn in the colour of the cover that is playing, or in the app's look if you choose that in Settings › Personalization › Widgets.

A widget's X closes every widget (the switch under the list): on, the ✕ on any widget takes all of them off your desktop at once. They are not switched off: they come back when the app starts again, or straight away with Show widgets again, which then appears here. Off, the ✕ closes only the widget it is on.

Which widgets are open and where is kept on this PC only and is not synced to your phone.

A widget's X closes every widget: with this switch on, the X on any widget takes every widget off your desktop at once. They aren't switched off: they come back when the app starts again, or right away with Show widgets again. Off, the X closes only the widget it is on."""),

        "Widget layout" to Info("""Keeps a whole arrangement of widgets so that you can get back to it. This is on the PC only.

Save widget layout records every widget that is open now: exactly where it is, its size, which workspace it is on and what it is set to show. The places of the app's main window and the mini player are recorded too, if they are open. The row then says when it was saved and how many widgets it holds.

Put widgets back (shown once a layout is saved) restores it: the saved widgets are opened and put back exactly, and any other widget is closed.

Moving or resizing a widget afterwards does not change the saved layout. Press Save widget layout again to keep the new arrangement; it replaces the old one, and only one layout is kept.

Open this layout when the app starts (a switch that appears once a layout is saved, and is turned on by the first save): on, the app opens with the saved layout each time, rather than with the widgets as you last left them.

The layout is kept on this PC only and is not synced."""),

        "Desktop shortcuts" to Info("""Makes one-click shortcuts for things you do often, each with its own picture. This is on the PC only (Windows and Linux).

Make desktop shortcuts… opens a list to tick from:
• play or pause, next song, previous song
• start the DJ, stop the DJ, the DJ with new songs too, the DJ with only your songs
• open Most played, Pinned, Lyrics or New releases
• open Wrapped for this week, this month or all time
• each of your playlists, played in order or shuffled

Then choose where they go: in your Start menu (the app menu on Linux), on the desktop where your system shows files there, and on the Shortcuts widget, which puts them on screen as buttons.

A shortcut starts Radon Player with that command, or, when the app is already running, tells it to do it straight away.

On Windows, a shortcut is put on the taskbar by hand: Open the shortcuts folder, then right-click a shortcut and pick Pin to taskbar. On Linux desktops where the app can do it, a pin beside each shortcut puts it on the taskbar or takes it off.

Take away the ones made here removes every shortcut this made (and only those) and empties the Shortcuts widget. The shortcuts are kept on this PC only."""),

        "Folders" to Info("""The folders where your music files are kept. The app reads every song in them (and in the folders inside them) into My music, with its tags and cover. The row counts the songs: the files found in your folders, and the songs the app downloaded, which are counted apart even though they are files too.

Choose opens a browser to tick the folders you want. At its top it lists the folders chosen, each with a ✕ to take it out. Every count there is given both ways: the songs that were already in the folder, and the songs the app downloaded into it; the line at the bottom adds them up. Refresh reads the folders again now, for files you added, moved or retagged with another program. The app also reads them again by itself when it opens, when you change the list, and when downloads finish. While it is reading, the row says so.

Each folder is listed underneath with Remove, and named here under Right now. Remove only stops the app reading that folder: its songs leave My music, and the files stay exactly where they are. Nothing is ever deleted from here.

A folder is only ever read once. Choosing one you already have, or one inside it, adds nothing, and a song file is one song however it was reached.

Which folders are read is this device's own business: it is not synced and not in backups. Where new downloads are saved is set separately, in Downloads further down.""",
            phone = """On the phone, the app needs Android's permission to read your music, which it asks for in Choose. Choose lists the folders on the phone that hold music; there is no Add a folder… button. Writing lyrics into your own files needs All files access as well (see Lyrics into files).""",
            pc = """Add a folder… opens your system's own folder chooser, for a folder anywhere on this PC or on another drive."""),

        "Multiple queues" to Info("""On (as it is at first): each folder, album, artist and playlist you play from gets a queue of its own, kept where you left it. Start an album, switch to a playlist, and the album's queue is still there at the song you had reached. You can go back to any of them, rename them, reorder them or delete them: the Q button on Now playing lists them, and Now playing's queue shows them under Your queues. When one queue runs out, the app can carry on with another that still has songs to play.

Off: there is one queue, and playing something new replaces it. Songs you added yourself with Add to queue are kept and still play next.

Turn it off if you find several queues confusing, or never go back to what you were playing before. Queues you already have are not deleted by switching it off.

The choice is carried to your other device by Sync."""),

        "Lyrics" to Info("""Chooses which kind of lyrics Now playing shows when you tap the lyrics button (they take the cover's place).

Genius (as it is at first): the words as written out, with their section names (Verse, Chorus). Where Genius has notes on a song, the lines they are about are marked: tap a marked line to read the note.

Synced: lines timed to the music, each lighting up as it is sung. Tap a line to jump to that point in the song.

A song that has only one of the two kinds shows that kind, whatever is chosen here. When a song has both, the same two buttons are at the top of the lyrics themselves. Lyrics are looked for on Genius, Tidal and LRCLIB, after any that are in the song's file or that you wrote yourself.

Lyrics found once are kept in the app, so they also show offline. The choice is carried to your other device by Sync. Finding lyrics for your whole library in one go is in Settings › Scanner › Lyrics & moods, and writing them into your song files is Lyrics into files, just below."""),

        "Translate other languages" to Info("""On (as it is at first): lyrics in another language show their English under each line, smaller and slanted. For a language written in another script, how each line sounds is shown too: romaji for Japanese, pinyin for Chinese, and so on. It works for over 100 languages, Japanese, Chinese, Korean and Spanish among them.

Synced lyrics stay synced: each line's English is lit with the line as it's sung. It shows in the Lyrics tab, the PC's Lyrics widget and a song's lyrics in Moods.

The translation comes from Google Translate's free translator: no account and no key. Each song is translated once, the first time its lyrics show, and kept, so it shows again without asking. English lyrics and lyrics that already come with English under their lines are left as they are. Japanese written in English letters (romaji) is turned back into Japanese letters first, so it's translated too; English words in its lines stay as they are.

Off: lyrics show as they are, in their own language only. The choice is carried to your other device by Sync."""),
        "Lyrics into files" to Info("""On (as it is at first): once a song has finished playing, the lyrics the app found for it are written into the song file's own tags, so they travel with the file to other players and devices.

Only FLAC and MP3 files are written, and only when the file has no lyrics already: lyrics that are in a file are never replaced by this. The words are written as plain text. Streams have no file, so nothing is written for them.

Off: lyrics are kept in the app only. They still show, also offline, and your files are left exactly as they are. Turn it off if you want your files never to be changed by playing them.

The choice is carried to your other device by Sync. The Tagger can write lyrics into chosen songs whatever this switch says.""",
            phone = """On the phone, Android lets the app change the songs it downloaded itself, but your own music files only with All files access. Until that is given the row says so and shows Allow, which opens Android's page for it. Nothing is written while the phone is working as the PC's remote."""),

        "Downloads" to Info("""Where the songs you download are saved, and how much room is left there.

Downloads are saved with full tags and their cover, sorted into folders: a folder for the artist, with each album in a folder of its own inside it, and EPs and singles in the artist's EPs and Singles folders. Each file is named with its track number and title. Unless you change it, they go to Music/Artists/.

Change offers each of your music folders (from Folders, above) and A new folder in Music/, which you name. Only new downloads go to the new place: songs already downloaded stay where they are.

Under the name the row shows the free space on that drive. When it is nearly full (under 1 GB free, or under 3% of the drive) it warns that new downloads may fail: free some space or pick another folder.

The download folder is this device's own: it is not synced. The quality downloads are saved in is Download quality, above.""",
            pc = """On the PC, Change also has Another folder…, for any folder on this PC or another drive."""),

        "Copies" to Info("""What happens when you download a song you already have, as a file of your own or an earlier download.

Ask (as it is at first): shows you the copies you already have and lets you choose each time.

Keep both: downloads it anyway and keeps your copy too. You end up with the song twice.

Replace: downloads it and puts your old copy away. Your own files go to the trash (Android's trash on the phone, the Recycle Bin on the PC), so you can still get them back. Playlists and the queue are pointed at the new copy.

It also decides for downloads the app makes by itself, such as a service's Sync (Settings › Accounts): with Ask, a song you already have is simply left out there, with no question; with Keep both it is downloaded; with Replace it is downloaded and the old copy put away.

A song the app has already downloaded is never downloaded a second time, whatever this says. The choice is carried to your other device by Sync."""),

        "Upgrade" to Info("""Looks your own song files up on Tidal and swaps them for Tidal's FLAC where Tidal's is better.

What counts as better: MP3, AAC and other lossy files are replaced by lossless FLAC. Lossless files in 16-bit (FLAC, WAV and the like) are replaced only when Tidal has the song in 24-bit hi-res. 24-bit files are left alone. At the end you are told how many were kept as good already and asked whether to replace those anyway; the window that starts it also has a switch to replace every song Tidal has.

Upgrade… opens that window, for all your songs. Playlists and the queue keep working with the new files, and a song that is playing carries on in its new file. The old files go to the trash (Android's trash on the phone, the Recycle Bin on the PC), so you can get them back. The new files are saved like downloads, sorted by artist and album, in the music folder the old file was in (or your download folder, if it was in none of them). Songs Tidal does not have are left as they are; the message at the end says how many.

It only works on files of your own, not on songs the app downloaded. It needs Tidal connected (Settings › Accounts), an internet connection, and room for the new files: FLAC is several times bigger than MP3. A large library takes a long time, and you can keep listening meanwhile. While it runs the row shows how far it has got. Stop ends it once the songs in hand are done; what was upgraded so far stays.

The row is only shown when you have files of your own. To upgrade only some songs, select them in your library and pick Upgrade to FLAC… from the menu.

An upgrade is always saved as FLAC from Tidal, whatever Download quality is set to, and never from YouTube: a song Tidal has no lossless copy of is left as it is and counted as not found."""),

        "Song credits" to Info("""Looks up who wrote, produced, played on, mixed and mastered each of your songs, in the background, one song every few seconds so that it does not get in the way.

The credits come from Tidal when you are signed in, otherwise from Genius or MusicBrainz, and are kept so that they show offline. Each song is looked up once.

What it gives you: a song's Options › Credits already shows that song's credits when you open it. After this look-through, tapping a name there lists every other song of yours that person worked on.

The row shows how many of your songs have been looked up. Stop keeps everything found so far, and starting again carries on from where it stopped. A look-through that was not finished carries on by itself the next time the app starts.

It needs the internet, and nothing in your files is changed.""",
            phone = """On the phone it only works while the phone is charging, to spare the battery. Off the charger it waits, and the row says it is waiting for the phone to charge."""),

        "Similar artists" to Info("""Finds artists in your stats that look like one artist written two ways, for example "cavetown offline" and "Cavetown". Written two ways, their plays are split between two names, and neither gets the place in your top artists that it should.

Scan… lists the pairs it found. For each you choose: merge them (the plays of both, and of their songs, are added together under one name) or keep them apart (they really are two artists). Never show hides a pair that is right as it is, so the scan stops bringing it up; Settings › Scanner › Never show brings hidden ones back.

Nothing changes until you choose. Merging changes how plays are counted in Most played, Artists and Wrapped; your song files and their tags are not touched.

Your choices are carried to your other device by Sync and kept in backups."""),

        "Duplicates in Most played" to Info("""Finds songs that are counted twice in your stats. There are two kinds:
• one song under slightly different names, such as "N.P.D" and "NPD", which often happens when plays come from more than one service
• versions of one song: acoustic, live, a remix

Scan… lists them. You pick which to merge into one, with their plays added together, and which to leave alone (a live version you think of as its own song, say). Never show hides a group that is right as it is; Settings › Scanner › Never show brings hidden ones back.

Nothing changes until you choose. It only changes how plays are counted in Most played and Wrapped: no file is touched and no play is deleted.

This is about plays in your stats. For the same song existing twice as files, use Duplicates in Settings › Scanner › Your files.

Your choices are carried to your other device by Sync and kept in backups."""),

        "Hidden from stats" to Info("""The songs, albums and artists you have hidden from your stats, and the way to bring them back.

To hide something, long-press it (right-click on the PC) in a stats list (Most played and its time periods, Repeats, Skips, Unplayed and neglected) or a row in Wrapped, and pick Hide from stats. It is then no longer shown in those lists or anywhere in Wrapped, and the next one moves up into its place. Useful for sleep sounds, a child's favourite, or anything you would rather not see at the top.

Hidden things are only not shown. Their plays are still counted and nothing is deleted, so bringing one back puts it straight back where it belongs.

The row says how many are hidden. Show… lists them, with a search, and Show again on each; you can also bring them all back at once."""),

        "Joint artists" to Info("""Decides whose plays a song by two artists together counts as. A duet's plays go to its main artist, so "Quinn XCII & Jeremy Zucker" counts for Quinn XCII, and your top artists are not split into many joint names.

Usually the app can tell who the main artist is. Where it can't, the row says how many pairs are not clear, and the Choose… button stands out. Choose… lists the pairs: for each, pick whose plays they are. You can also change any pair the app decided by itself, or mark one Never show if it is right as it is.

It only changes how plays are counted in Artists, Most played and Wrapped. Your files and their tags are not touched.

Your choices are carried to your other device by Sync and kept in backups. A group or band whose name has "&" or "and" in it, and should never be split, is handled by Names that stay whole, just below."""),

        "Reset Never show" to Info("""In every scan (the Scanner's tools, and Similar artists, Duplicates in Most played and Joint artists) you can mark something Never show when it is right as it is. That scan then leaves it alone for good and stops listing it.

This row counts everything hidden that way, across all the scans. Reset brings all of it back at once, in every scan, after asking. The button only shows when something is hidden.

Reset changes nothing in your music or your stats: it only means the scans will list those things again the next time you run them, and you can decide again.

To bring back just one thing, open the scan it was hidden in and use See them… there, which lists every hidden one with Show again.

What you mark Never show is carried to your other device by Sync, so you only need to say it once."""),

        "Reset plays" to Info("""Clears every play you imported from a data file: from Spotify, Apple Music, Deezer, YouTube Music and Tidal, all of them together. It asks before doing it.

It is for when an import counted your plays twice. That happens if you used Last.fm with an app and then also imported that app's data: the same plays are then in your stats once from Last.fm and once from the file. Reset, then import only the data of apps you did not use Last.fm with.

What stays: your Last.fm scrobbles (they are kept on Last.fm and read from there) and the plays the app counted itself. Your songs, playlists and favourites are not touched.

What goes: the imported plays, from Most played, Artists and Wrapped. Things that only came with an import, such as the skips in Spotify's history, go with them. It can't be undone, except by importing the files again, which you can do straight away, or by restoring a backup made before.

It clears all imports at once; there is no way to clear only one service's."""),
    )
}
