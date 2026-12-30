package org.omarchy.music

import org.omarchy.music.SettingInfo.Info

internal object SettingInfoPart3 {
    val all: Map<String, Info> = mapOf(
        // ---- Remote & sync ----
        "Folders sync leaves alone" to Info("""
A list of folders whose songs a sync never touches. Songs in them don't take tags or album covers from your other device (not through Tags match, and not the tag edits you made by hand over there), and Tags match doesn't send theirs across either.

It is meant for music only you have the right tags for, above all unreleased songs. Without it, a sync can take an unreleased song for another song of the same name and give it that song's tags and cover.

Add a folder with Choose…, or type it in. A full path leaves alone that folder and everything inside it. Just a name (such as Demos) leaves alone every folder of that name, wherever it is. Remove takes a folder off the list again.

No folder is left alone unless you list it here: a folder named Unreleased syncs like any other until you add it. The list is kept on each device, so add the folder on both.

The list is kept on this device only and is never synced, because each device has its own folders: add the folder on your other device too. The songs' moods are not held back by this list: they still follow Moods match.
"""),
        "Tags match" to Info("""
Makes the songs you have on both devices say the same thing. You pick a main device (the PC or the phone), and at each sync the other device's copy of every song is made to say exactly what the main device's copy says: title, artist, album, album artist, genre, year, track number, the lyrics and their mood, and the cover inside the file. The songs' moods follow the same main device.

What differs is replaced, and what the main device's copy hasn't got is taken off the other copy. A title or an artist is never taken off, and nothing is removed when the main device couldn't read its own file for certain.

Things worth knowing:
• Turning it on asks which device leads. Pick the one whose songs are right; the Main button changes it later.
• A song is matched by its recording code (ISRC), else its title and artist, else its file's name, and only when the two lengths agree to within two seconds. A nearly identical name is accepted only when exactly one song fits. Anything less certain is left alone, never guessed.
• Tag edits and covers you pick by hand on either device still go to both, and an edit that hasn't gone across yet wins over the main device.
• The song that is playing is skipped until the next sync.
• Covers are only changed while Sync album covers is on and Prevent album cover changes is off.
• Songs in Folders sync leaves alone are left out.

The first sync after turning it on can take a while. Covers go across in parts (about 24 MB at a time), and one Sync carries on by itself, part after part, until every cover has gone across.

Off (as it starts): a sync only carries the tag changes you make by hand.
""", phone = """
On the phone, the app can always change the songs it downloaded. To change your own files as well it needs All files access, which the Tagger asks for.
"""),
        "Permissions" to Info("""
Every permission the app can use, whether it has it now, and what needs it (the ⓘ beside each one lists the features). Allow… asks for one that's missing, or opens Android's own page for it when Android won't ask again. At launch the app also asks for each missing one, one at a time, saying why; Not now skips it until the next start.
""", pc = "The PC needs no permissions, so this only lists that."),
        "Why the moods differ" to Info("""
Shown on the device that takes the moods (Moods match), after a sync. If a mood holds a different number of songs here than on the main device, these are the songs behind it, each with the moods it has here and there: a song only on one of the two devices, one listed twice here, or one whose moods didn't come across. Copy takes the list, to send or keep. It is made again at each sync.
"""),
        "Moods match" to Info("""
Like Tags match, but only for the moods. At each sync the songs on the other device get the moods the main device has for them, and the moods are written into the files there. Nothing has to be scanned again, so a mood scan done on one device (the PC with the AI, say) doesn't need repeating on the other.

It has its own main device, so the tags can follow one device and the moods the other. Turning it on asks whose moods are kept; pick the device where you scan. The Main button changes it later.

A mood you picked yourself for a song always stays. Other moods on the receiving device are replaced by the main device's.

The main device takes the other's moods too, but only for songs that have no mood on it yet (even songs it has already listened to). Songs that have moods there keep their own.

After each sync a message says what became of the moods: how many songs were given them, or why none were (this switch off, none sent, none matched, or all have moods already). The same line shows under Sync with PC/phone, and in Settings › Problems.

A song is matched by its title and artist, its length and its album.

Off (as it starts): a sync leaves each device's moods as they are, neither sending nor taking them.

While Tags match is on, this switch is hidden: the moods then follow Tags match's main device. Undo last sync puts the moods back as they were before the sync.
""", phone = """
On the phone, moods are written into the files the app may change: the songs it downloaded, and all of yours once it has All files access.
"""),
        // ---- Last.fm & your stats ----
        "Time choice" to Info("""
How listening time is written in your statistics: Most played's Songs time, Albums time and Artists time, the time beside each mood, and the top lists you share as pictures.

Hours (as it starts): short times are in minutes ("45 min"), longer ones in hours and minutes ("3 h 20 min"), and from a hundred hours up in whole hours ("1,234 h").

Minutes: everything is in minutes, however long ("74,040 min"), the way some year-end summaries show it.

It only changes how the time is written. Nothing is counted differently.
"""),
        // ---- Your music › Streaming and downloads ----
        "Stream quality" to Info("""
The quality songs play in when they aren't on this device. It counts for every service's songs, because songs from Spotify, Apple Music, Deezer and YouTube Music are all played from Tidal when Tidal is connected.

• FLAC 24-bit (as it starts): hi-res where Tidal has the song in hi-res, otherwise 16-bit. The best sound and the most data.
• FLAC 16-bit: CD quality, lossless, and a good deal less data than hi-res.
• 320 kbps: Tidal's AAC. As good as an MP3 at 320 and by far the least data: the one for a small data plan.

It needs Tidal connected (Settings › Accounts). Without Tidal, songs stream from YouTube at YouTube's best (Opus at about 160 kbps, or AAC 256 kbps where YouTube offers it), whatever is picked here. The same happens for a song Tidal hasn't got. A song Tidal has, but not in lossless, plays as Tidal's AAC. If Tidal doesn't answer for a moment it is asked again before YouTube is used.

Songs you have as files or downloads always play from the file, and SoundCloud songs stream from SoundCloud itself: neither is affected. A change counts from the next song that is looked up.

Now playing shows what the song is really playing in. For what downloads are saved in, see Download quality just below.
""", pc = """
On the PC, if the player once fails to play a hi-res stream, streams are asked for in CD quality from then until the app is opened again.
"""),
        "Download quality" to Info("""
The quality every song you download from now on is saved in. Songs you already downloaded stay as they are.

• FLAC 24-bit (as it starts): hi-res where Tidal has it, otherwise 16-bit. The biggest files.
• FLAC 16-bit: CD quality, lossless, clearly smaller files.
• 320 kbps: the smallest files, for when space matters more than lossless sound.

Downloads come from Tidal, which needs a Tidal subscription connected (Settings › Accounts). Without Tidal, downloads come from YouTube instead, at YouTube's best (AAC 256 kbps where YouTube offers it, otherwise Opus at about 160 kbps). YouTube has no FLAC, so the choice here makes no difference then. A song Tidal hasn't got comes from YouTube too.

The row says so when Tidal isn't connected. Which version of a song is saved, clean or explicit, is the next setting. What songs stream in is Stream quality, just above.
""", phone = """
On the phone the 320 kbps choice is Tidal's own AAC, which sounds as good as an MP3 at 320 and is as small. The phone can't make MP3 files; the PC can.
""", pc = """
On the PC the 320 kbps choice is a real MP3, made from Tidal's FLAC as the song is saved.
"""),
        "Downloading from Spotify, Apple Music and others" to Info("""
This is advice, not a switch. Songs can only be downloaded here from Tidal and YouTube. Spotify, Apple Music, Amazon Music and the rest don't let an app like this one save their songs.

If downloads here don't work for you, DumpMedia is a separate app for your computer that saves songs from those services as files, FLAC included. You need your own subscription to the service (you most likely have it already), and DumpMedia itself is paid: monthly, or once for a lifetime licence. It is not part of Radon Player; the button only opens its website.

Put the files it makes in one of your music folders (Folders, above) and they play here as your own songs. A file can't sound better than what the service streams, so a FLAC made from a lossy stream is only as good as that stream.

Is it worth it? Usually not. Switching to Tidal is significantly cheaper than paying for DumpMedia on top of a subscription, and more convenient: with Tidal, songs stream and download right here, in FLAC. If you're unsure whether you like this app, a free Tidal trial is the way to try it, and it isn't recommended to pay for DumpMedia instead.

It is mentioned because it is an option that works. The person who carries this app on used it before the app could do all this, to save songs from Apple Music and play them in an offline player, not liking any of the streaming services' own apps (their shuffle above all). If you have a reason of your own to need it, it's there.
"""),
        // ---- Backup ----
        "Back up and restore" to Info("""
Back up… saves what is yours in the app into one zip file, wherever you choose: for moving to a new device, or to have after a reinstall. Before it is made, a list shows exactly what it keeps.

Kept: your playlists, their folders and pictures; favorites; plays, skips, repeats and the listening diary; imported histories (Spotify, Apple Music, Deezer, YouTube, Tidal); merges and what you hid from the stats; moods and mood lists; pins, saved queues and followed artists; lyrics you typed or timed and pictures you picked; and your settings, looks, layouts, visualizers and equalizer.

Not kept: the songs themselves (copy your music folder separately), your sign-ins (sign in again after restoring), plays not yet sent to Last.fm, and what the app finds again by itself, such as covers and lyrics found online.

Restore… puts a backup back. Your playlists, favorites, plays, settings and histories become the backup's; what was here is kept beside them, just in case. The app closes when it's done: open it again.

A phone's backup restores on the PC and the other way round. Then this device's own folders, sound output and text size stay as they are, and songs that were files on the other device are matched to the same songs here. The volume and Custom EQ you gave single songs come back only on the same kind of device, since they fit the headphones used with it.
"""),
        "Back up by itself" to Info("""
Every day or every week, as you choose, the app saves a backup by itself: the same backup that Back up… makes, so any of them restores the same way with Restore…. Off (as it starts): none are made.

The newest five are kept and older ones are deleted, so there is always a recent one to go back to. There is one a day at most.

It is made while the app is open; a backup that came due while the app was closed is made soon after you open it. The first one is made within a minute of turning this on. The row shows the date of the newest.

They are kept in the app's own folder. Save a copy… puts the newest one wherever you choose.
""", phone = """
On the phone the app's own folder is deleted when the app is uninstalled, so these backups go with it. Use Save a copy… now and then to put the newest somewhere safe, such as your Downloads folder or a cloud drive.
"""),
        // ---- General › This phone ----
        "Notifications" to Info("""
Whether Android lets the app show notifications. The player that sits in your notifications and on the lock screen, with its controls and the shuffle and repeat buttons, is a notification, so it needs this to be on. With it you can control the music without opening the app.

Switching it on makes Android ask you to allow notifications. If Android no longer asks (you answered no before, or the phone is older), its settings page for the app opens instead and you turn them on there.

Only Android's own settings can turn notifications off again, so switching it off here opens that page too.

The music still plays with notifications off; you just can't see or control it from outside the app.
"""),
        // ---- Playback › Lock screen and notification ----
        "Lock screen player" to Info("""
Shows the full Now playing screen over the lock screen whenever the screen turns on while music is playing, with the queue and the lyrics, so you can see and control everything without unlocking. Tap ⌄ to go on to the normal lock screen. Unlocking (by fingerprint, say) puts it out of the way.

It only appears while a song is actually playing: not when the music is paused, and not when the phone is already unlocked.

On Android 14 and newer the app must be allowed full-screen notifications first. The row says so when that is missing: tap Allow and turn it on in the page that opens.

Off (as it starts): the lock screen shows Android's usual small player, if Notifications are on.
"""),
        "Keep playing" to Info("""
Stops other apps from pausing your music. On (as it starts):
• An app that takes the sound for a moment (voice typing, the assistant, a spoken direction) turns the music down instead of pausing it, only while someone is being recorded or a voice is speaking. A second later it's back to full, even if that app keeps the sound. A notification's sound doesn't turn it down.
• A phone call, or a voice or video chat, pauses the music, and it plays again by itself when the call is over. A voice or video chat counts only while its sound is really going (an app using the microphone or playing call sound): an app that hung up but still tells the phone it's in a call (Slack after a huddle) is ignored, so you don't have to force-close it. After a call, the music is sent back to the car's (or headphones') music side and the car is given one quick pause and play, so its stereo turns back to the music instead of staying silent on the call.
• Another app you start playing plays alongside the music: pause the music yourself if you want only the other one.

Off: Android's own way. The music pauses whenever another app takes the sound, even an app that then plays nothing (a car connecting nearby, say).

Turn it off if you would rather the music stopped whenever you start a video or another player.
"""),
        "Always show the player notification" to Info("""
For anyone who doesn't want to open their phone just to start the music again. If you've paused for a long time and want to play it with the buttons on your headphones, this keeps that working, to make it as hands-free as possible.

On:
• The player's notification (with pause, skip and the rest) stays for as long as there's a song in the player, however long it has been paused, and also when you swipe the app away.
• Play, Next and Previous on your headphones, on a wire or Bluetooth, keep working after a long pause, with the screen off too.
• If Android closes the app meanwhile, pressing Play on your headphones starts it again where you left off. That can take a few seconds.

Off (as it starts): about 10 minutes after you pause, Android may put the player away, and your headphones' buttons do nothing until you open the app.

Leave it off if you also use your headphones' buttons for YouTube or other apps: with it on, a press while nothing else is playing can start your music here.

It uses very little battery, as nothing plays while it waits. If you force-stop the app, open it once for this to work again. After a restart of the phone, open the app once to see the notification again.
"""),
        "Pause on these devices" to Info("""
Pick the devices the music should pause for, instead of playing on, when the sound moves to them. Tap a name to pick it, tap it again to take it off. The list has this device's own speaker and every Bluetooth device that has been connected while the app was running.

• When the sound moves to a device you picked, the music pauses there. It plays on that device once you press Play.
• Between devices you didn't pick (the car and your headphones, say), the music keeps playing as it always did.
• If the sound moves on to a device you didn't pick within a minute (you switch the car off, then put your headphones on), the music goes on by itself.
• Pressing Play on a picked device plays normally until the sound moves again.

It works whether Keep playing is on or off, and each device has its own list: it doesn't sync.
""", phone = """
On the phone this starts with the phone's own speaker picked: when your headphones or the car disconnect, the music doesn't play on out of the phone without you noticing and count plays you never heard.

Many cars and some speakers press Play by themselves as they connect. For about 8 seconds after a picked Bluetooth device connects, a Play from outside the app is ignored for that reason. The app's own Play button always works.
""", pc = """
On the computer nothing is picked at first. The computer is asked every few seconds which device it plays on, so the pause can come up to about 3 seconds after the sound moves.
"""),
        "Back arrow" to Info("""
Creates a back shortcut at the top left of the screen.

With the setting off, you can always press Escape on the desktop or use the back arrow on the phone and get the same result. This is just for people who want a button instead.

Escape and the phone's back arrow still work when the back arrow button is on.
"""),
        "Keep selections after an option" to Info("""
What happens to the songs, albums, artists or playlists you selected once you use an option on them, such as Add to a playlist or Tagger.

Off: they are unselected, so you are back in the normal list. This is how it starts.

On: they stay selected, so you can use another option on the same ones. Cancel in the bar at the bottom ends the selection. Deleting what you selected always ends it.

The list of options for several songs has the same choice at its foot: change it in either place. Each device has its own.
"""),
        "Smoothest screen" to Info("""
Shown only on a phone whose screen can show more than 60 pictures a second; the number in the name is your screen's highest rate.

On: while the app is on screen it asks the phone for that highest rate, so scrolling, the covers and the visualizer move more smoothly. It uses a little more battery.

Android has the last word. Battery saver, or the phone's own motion smoothness setting on Standard, can still hold the screen at 60.

Off (as it starts): the app asks for nothing and Android picks the rate, as it always did.
"""),
        "Shuffle button in the notification" to Info("""
Android has room for only two of the app's own buttons beside previous, play and next, in the notification and on the lock screen. One is always Repeat. This chooses the other.

On (as it starts): the other one is Shuffle.

Off: while a streamed song you don't have is playing, a Download button is there instead, so you can keep the song without opening the app. For any other song (your own file, one already downloaded, one being downloaded now, or a SoundCloud song, which only streams) Shuffle stays, because a Download button would do nothing.

With it off, the row says which button is showing now, and why.
"""),
        // ---- Playback › Queue and shuffle ----
        "Shuffle" to Info("""
How Shuffle picks the order, everywhere it is used.

• Random: pure chance. Every song is as likely as the next, and every order is possible.
• Smart: favours the songs you love (the ones you play a lot) that you haven't heard in a while, so they come up sooner. A song heard in the last day is held back; the pull grows the longer it has been, up to about a month.
• Unheard and neglected: goes round your music like one long queue. The songs you have never played come first, then the ones heard longest ago, loosely shuffled rather than strictly by date. A song you have heard is left out of every shuffle, of any list, until all the other songs of that list have been heard too; then it goes round again. So a shuffled list can be shorter than the list it came from.

Smart and Unheard and neglected go by your stats (Last.fm and your imports) as well as the plays here. Unheard and neglected remembers where it is across queues and restarts, and a song you skip doesn't count as heard. When it is first used, songs heard in the three days before count as heard already.
"""),
        "Move, don't duplicate" to Info("""
What Play next and Add to queue do with a song that is already waiting further on in the queue.

Off (as it starts): the song is put in again. It plays where you put it, and once more where it already was.

On: the song is moved to where you put it, so it is in the queue only once.

Songs that have already played, and the one playing now, are never moved or removed either way.
"""),
        "Transition pairs" to Info("""
Two songs you always want played one after the other. Pick a song, then the song that must follow it. Whenever the first one plays, the second is put next in the queue, shuffled or not. The second appears in the queue as the first starts playing, not before.

Songs from one album don't need a pair to transition well, as long as Smart transitions is on (the setting next to this one; it is on to begin with). With it on, crossfade is skipped by itself between two songs of the same album. So if you play an album's intro and its second song happens to come up next, the two run straight on as the record has them. With Smart transitions off they are crossfaded like any other songs, which spoils the join.

What a pair adds is the order. Without one, hearing the intro does not bring the second song up next: you get it by chance, or by playing the album in order. Make the two a pair and the second always follows the intro. You can pair album songs like that whenever you want.

You can also make a pair without coming here: select one song anywhere (or open its options) and pick Create a transition pair. That song is the first of the pair, and you pick the one that follows it. It is offered for one song at a time, not for several selected together.

Both can be songs of yours or songs you stream. A song can lead into only one other: making a new pair for the same first song replaces the old one.

Each pair has its own choice, asked as you add it:
• No crossfade: the two run straight on. For songs that really flow into each other.
• Keep crossfade: they fade like any other two songs. For two songs you simply want to hear together every time, and the better choice if they don't flow well.

Each pair also has Vice versa, off to begin with. On, the pair works from either song: when the second one comes up first, the first is put next as well. After both have played the queue carries on, so the two never go round and round. Played that way round the songs will not flow into each other well, because they were made to run in the other order, so they are crossfaded like any other two songs. It is for two songs you just want to hear together, whichever comes up first, not for a good transition.

For songs you stream, crossfade needs Fetch the next song ahead on (below). The row shows how many pairs you have; Add… or Edit… opens the list.

Smart transitions (next) does the same for whole albums without any pairs.
"""),
        "Between songs" to Info("""
What happens as one song ends and the next begins. Four ways, one at a time:
• Normal: the next song is loaded once the song playing has ended, so there's a moment's gap between them.
• Gapless: the next song is made ready a few seconds before the end and starts the moment the last sound of the song playing is out, with no gap added. For albums that run straight on (live albums, mixes, concept albums). Many song files end with seconds of silence after the last note (and some start with a moment of it): gapless skips it, so the next song starts the moment the last sound is out, at its own first sound. Only the silence at a song's two ends is skipped: at the end, only silence that runs all the way to the end of the file. A pause in the middle of a song with sound after it (an outro, a hidden song) is never skipped, however long; the whole song is listened to once to tell. The files aren't changed.
• Crossfade: the end of the song playing fades out while the next fades in, over the length you set with Crossfade length (1 to 12 seconds). A song shorter than three times that length doesn't fade. Smart transitions (below) keeps songs of one album from fading, and each Transition pair has its own choice.
• Gapless crossfade: a crossfade timed to the music, not the file. The fade ends right at the last sound of the song playing (the silence after it is skipped, as with Gapless), so the next song is already coming in while the last notes play, and it comes in from its own first sound. Its length is Crossfade length; Smart transitions and Transition pairs work as they do with Crossfade.

Gapless, Crossfade and Gapless crossfade work with your files and downloads, and with streamed songs while Fetch the next song ahead is on (both need the whole song at hand). Neither works while bit-perfect is on (the music goes out untouched), with Repeat one, while casting, or while this device is the remote for your other one; then songs change the Normal way. With Repeat all, the last song of a list that isn't shuffled runs into the first. A song shorter than 15 seconds changes the Normal way with Gapless.

Normal to begin with. It was in the Equalizer before 8.4.13.
"""),
        "Smart transitions" to Info("""
Two songs from the same album change the Normal way, whatever Between songs is set to: no crossfade, and with Gapless or Gapless crossfade no silence cut between them, so the album's own transition is kept as it is. Songs from different albums still go the way you set.

It only matters while Between songs (just above) is set to Gapless, Crossfade or Gapless crossfade. It is on to begin with; turn it off if you want album songs treated like any others.

It goes well with Transition pairs, which are for two songs that flow together but aren't side by side on one album.
"""),
        "Swipe a song" to Info("""
Lets a sideways swipe on a song's row do something. Drag the row to the right or to the left and let go, and it does what you chose for that side:
• Add to the queue
• Play next
• Add to Listen later
• Favorite or unfavorite
• Add to a playlist…

Each side has its own choice, in the two rows underneath. Both start on Nothing, so no list behaves differently until you choose.

A short drag that doesn't reach the mark does nothing, and scrolling up and down isn't affected. This is on the phone only; on the PC the same actions are in a song's right-click menu.
"""),
        "Fetch the next song ahead" to Info("""
For songs you stream. While a song plays, the one after it in the queue is fetched whole in the background, so it starts at once, with no wait, and can't stall halfway if the connection drops.

Nothing is kept: only the last few fetched songs stay in the app's cache, and they are not downloads.

It uses the same data as playing the song would. The only extra is when you skip a song that was already fetched: that one's data was spent for nothing. Switch it off on a small data plan.

It must be on for Crossfade and Gapless (Between songs) to work with songs you stream, since both need the whole song at hand. Songs you have as files never need it.

On to begin with. It rests while this device is only being the remote for your other one.
"""),
        "Continue where you left off" to Info("""
Carries a song over between the phone and the PC. Stop the music on one and go to the other, and the app there offers to carry on with the same song at the same spot. It is an offer you tap, never automatic, and only that song comes across, not the whole queue (played from your own copy of it where you have one).

Leaving the phone with the music paused tells the PC, which shows the offer. Opening the phone while nothing plays asks the PC where it stopped, and offers the song if the PC is paused more than a few seconds into one.

It needs the phone paired with the PC (Settings › Remote & sync › Play on), both on the same home network, and the app open on both. Off to begin with.
"""),
        // ---- Playback › Timers and automatic ----
        "Wake-up timer" to Info("""
At the time you set, every day, the app starts playing the playlist you choose, or a hundred of your songs shuffled if you choose none.

Turn it on, type the time in 24-hour form (7:30, 18:05) and pick what to play. The row shows the time it is set for, or asks for a time it can read.

It is a timer inside the app, not the device's alarm clock: it goes off only while Radon Player is running. It plays at whatever volume the device is set to, through whatever output is connected. If the app wasn't running at that minute (or within the four minutes after), that day is missed.

Don't rely on it for something you can't be late for.
""", phone = """
On the phone, leave the app open (on its stand, charging). If Android has closed the app overnight, the timer doesn't go off.
""", pc = """
On the PC the app must be open, or in the tray, and the computer awake, not asleep.
"""),
        "New releases by themselves" to Info("""
On: once a day, while the app is open, it looks by itself at what the artists you follow put out in the last week. What is new goes under the bell on the New releases screen, which shows how many there are. No notification is sent, and each release is listed once.

Whose releases: the artists you follow (Utilities › Followed artists). With Follow artists by themselves on (Settings › General), those are the artists of the songs you have as files or downloads and of the songs in your Radon Player playlists. A playlist that exists only on a streaming service doesn't count, nor do the playlists the app makes itself.

With a big library the look takes a few minutes in the background; the artists you play most are looked at first. If there is no connection it tries again in an hour.

Off (as it starts): nothing is looked for until you press a look yourself on the New releases screen.
"""),
        // ---- Personalization › Presets, look, theme, layout and effects ----
        "Personalization transfer" to Info("""
Makes the other device look like this one, or this one like the other: all of Personalization is copied from the phone to the PC or the other way. It is like a sync, but only for Personalization; nothing else is touched.

What goes across: everything in Settings › Personalization. How the app looks now (look, theme, layout, effects and their colours, vibrancy, scenes, visualizers), everything you made and saved (presets, looks, themes, layouts, visualizers, colours, scenes, Wrapped styles, lyrics cards, custom playlists), the ready-made ones you edited, every menu's favourites and hidden choices, the shuffle and time of day settings, the card and clip settings, and the menus' choices.

You pick which device is the main one, the one to copy from. The other device's Personalization is replaced by it: what only the other device had there is gone from it. You are asked to confirm first, and the device that was replaced then has an Undo the last transfer button here, which puts it back as it was.

Cover colours you corrected (Scene colour correction) are the exception: those of both devices are put together, so none is lost. A song corrected on both keeps the main device's correction.

What stays each device's own: the sizes (Settings › Personalization › Size; a preset holds the phone's and the PC's apart), and what only the PC has (its see-through window and its Visualizer widget).

The phone must be paired with the PC (Settings › Remote & sync) and both on the same network, with the app open on both and up to date.
""", pc = """
Started on the PC, it waits up to five minutes for the phone: open Radon Player on the phone and it is done. Cancel stops the wait.
"""),
        "Vibrancy" to Info("""
How strong the app's own colours are: the look's background, cards and accent, the scenes, the visualizers and the effects, on lyrics cards and clips too.

0% (as it starts) is the colours as they were made. 100% is as strong as they go. The slider moves in steps of 5%, and the 0% button puts it back.

A colour keeps its hue and its brightness; only how much colour is in it grows. Soft colours get clearly richer, strong ones become pure.

Album covers and pictures are never touched. White, grey and black have no colour to strengthen, so they stay as they are: a grey look stays grey.
"""),
        "Look" to Info("""
How the app is coloured: Light, Dark, Now playing, or one of the many others, from Midnight to Bubblegum, and any look you made yourself.

The Now playing look takes its colours from the cover of the song that is playing, so every screen changes with each song, the way the Now playing screen does. Every other look keeps its own colours.

The Simple look, under Basics, puts the cover of the song playing, blurred, behind every screen, with see-through panels over it. It always follows the album cover's colours, no matter what else you pick: every song brings its own, and a song with no cover gets a quiet grey. It is how Simplistic mode looks, but your effects, visualizers and Vibrancy stay on. On Windows it asks whether you want a see-through window or a solid one when you pick it. On the phone and on Linux the window is always solid.

Scenes from the cover (under Scenes, further down) only works with the Now playing look, so picking any other look while it is on turns it off, with a note that it did.

In the menu, tap a look once to see it, with pictures of the app in it, and again to pick it. Hold one (on the PC, right-click) to make it a favourite, which puts it at the top, or to delete one you made. The line under the name describes the look in use.

Look only picks the colours. Theme decides how things are drawn and Layout where they are, and any of each goes with any other. A preset sets all three at once.

Look, Theme and Layout are three separate choices: Look picks the colours, Theme how things are drawn (corners, type, spacing) and Layout where they are. Any of each goes with any other. The Now playing look takes the colours of the song's cover; every other look keeps its own, and Now playing's song name, buttons, seek bar and lyrics are in the look's colour.
"""),
        "Theme" to Info("""
How the app is drawn, whatever its colours: how round the corners are, the type, the spacing, and how cards and lines look.

It is separate from Look (the colours) and Layout (where things are), so any theme goes with any look and any layout. It starts on the standard theme.

In the menu, tap a theme once to see it and again to pick it. Hold one (on the PC, right-click) to make it a favourite, which puts it at the top. The line under the name describes the theme in use.

The theme is kept with your other settings, so backups and Sync carry it too.
"""),
        "Layout" to Info("""
Where things are on the screen: how you get around (the ☰ menu, a bar along the bottom, a rail down the side, or tabs along the top), what the mini player is like, and how Now playing is arranged.

Every layout has every feature. Whatever isn't on a layout's bar is still in the ☰ menu.

It is separate from Look (the colours) and Theme (how things are drawn): any layout goes with any of those.

In the menu each layout has a small picture; tap one once to see it larger and again to pick it. Hold one (on the PC, right-click) to make it a favourite. The line under the name says what the layout in use is like.
"""),
        "Look's own effects" to Info("""
Some looks come with effects of their own: the galaxy looks have their stars, and a look you made keeps the effects you gave it.

On (as it starts): each look shows its own effects, and looks without any show none.

Off: the ready-made looks' own effects are not drawn. An Effects row appears underneath instead, where you pick the effects yourself, and those go with any look, theme and layout.

While Scenes from the cover is in use, the scene's effects take the place of both. Changing this, or picking an effect, turns it off so you see your own.
"""),
        "Effects" to Info("""
Shown while Look's own effects is off. The effects you pick here are drawn over the background, behind everything else, whatever ready-made look, theme and layout you use. A look you made yourself keeps its own effects.

There are dozens: stars, rain, snow, aurora, fireflies, film grain, a city skyline and many more. Pick as many as you like; they are drawn together. Tap one to see it, and again to pick it or take it off. Hold one (on the PC, right-click) to make it a favourite. The row says how many are picked.

Some effects move, and some move to the music. Many at once on an older device can make scrolling less smooth and use more battery: take a few off if so.

Each comes in its Default colour: white for many, black for the vignette, or its own. Under Colours, below, any of them can be put in the look's colour instead, or in a colour you pick. The look's colour is the one the visualizers use: with the Simple look and Now playing it is the album cover's, and changes with each song.

While Scenes from the cover is in use, the scene's effects are shown instead; picking one here turns it off, so yours show.
""", pc = """
On the PC, pointing at an effect in the menu shows it before you pick it.
"""),
        // ---- Personalization › Menus ----
        "Song options menu" to Info("""
The menu that opens for a song (⋯, a long press, a right-click), or for the songs you selected, has a lot in it. Here you make it your own.

Choose… lists every option. Untick the ones you never use and the menu gets shorter. Move the ones you use most to the top with the arrows.

Nothing is taken away for good: a tick puts an option back, and the menu itself says at its foot when some are hidden there, with a way to open this list.

It has every option there is, for one song or several, wherever you are. Some belong to one place: Remove from this playlist is only in a playlist, Remove from the queue only in the queue. Put one where you like: it shows in that spot where it applies, and isn't there elsewhere.

The row says how many options are left out, and whether they are in your own order.
"""),
        // ---- Personalization › Scenes ----
        "Scenes from the cover" to Info("""
With the Now playing look on, each song's cover picks a whole scene, not just the colours: the effects drawn behind everything and Now playing's two visualizers, all in the cover's colour. The app changes with every album.

There are 340 ready-made colour scenes: twenty for each of twelve colours, and twenty each for covers that are black-and-white, grey, misty, very dark or very pale. A red cover may get Embers, Volcano, Fire dance, Lava flow or Shrine gate; a blue one Rain, Thunderstorm, City night, Blue moon or Night harbour. One of the twenty is picked by chance, a different one from last time, and it stays for the whole album.

Change scene type, under this row, switches to energy scenes: there the scene is picked by how lively the song is and not by the cover's colour.

Nothing of yours is overwritten. The effects and visualizers you picked yourself are kept and come back when this is off or when nothing is playing.

While Personalization shuffle is on, the shuffle decides what is shown: this switch stays as you set it but does nothing, and works again by itself when the shuffle is turned off.

It only works with the Now playing look, so turning it on puts that look on by itself, and picking something that can't show while the scenes are on turns this off by itself, with a note: another look, an effect, one of Now playing's visualizers, or a colour under Colours. (A visualizer you keep with Presets leave my middle or bottom visualizer shows over the scenes, so picking that one leaves this on.) A preset turns it off too, any but Follows the cover. The row names the scene on now.

Under the switch, Preview lists every scene: tap one to see it. From its menu a scene can be taken out of the rotation, edited or made a favourite. Custom makes a scene of your own for a colour you pick. Off to begin with.

Under this row, Preview lists every scene, each section folded by colour (open Default scenes, then Red, to see the scenes for red covers). Tap one to see it. On the phone ⋯ beside a scene, on the PC a right-click, takes it out of the rotation, edits it or makes it a favourite. Custom makes a scene of your own for a colour you pick: it lists that colour's scenes, yours too, so you can pick the one yours starts from. The ready-made scenes always stay in the list: editing one makes a copy of yours that comes up in its place.
"""),
        "Change scene type" to Info("""
Goes with Scenes from the cover. There are two kinds of scene, and this picks which kind comes up.

Colour scenes (as it starts): the colour of the cover picks the scene. A red cover gets one of the red scenes, a pale one a scene for pale covers. The scene stays for the whole album.

Energy scenes: how lively the song is picks the scene, on ten steps. Energy 1 is the calmest (a quiet shore, the sun going down, still water), 5 is the middle (a coast road, mountain air) and 10 is the liveliest (a disco, a rave, a house party). There are fifty, five for each step, and one of the five is picked by chance for each song.

Either kind is drawn in the cover's own colours: its main colour and sub-colours still colour the backdrop, the effects and the visualizers. Only the choice of scene changes.

How lively a song is comes from the Mood scan (Tools › Scan moods), from its moods (Calm 1 to 4, Groovy 4 to 7, Energetic 7 to 10) and from how fast its notes and hits come, its tempo and how strong its beat is. No other scan is needed. A song the scan has not reached yet and that has no mood sits in the middle, at 5.

Preview and Custom under this row follow the type: with Energy scenes on they list the energy scenes, folded by step, and Custom asks which step from 1 to 10 your scene is for. In an energy scene of your own every colour can be set, the background too; in a colour scene of your own the effects' and visualizers' colours can be set and the background stays the cover's.

A scene can be copied from one kind to the other: its menu (⋯ on the phone, a right-click on the PC) has Copy to a colour or an energy.
"""),
        "Sub-colours in scenes" to Info("""
Goes with Scenes from the cover. A cover's main colour, the one there is most of, picks the scene. This decides what the backdrop behind everything looks like.

On (as it starts): the backdrop runs from the main colour, at the top and most of the way down, into the cover's sub-colours, the next colours there are most of. A cover that is mostly blue with some orange gives a blue backdrop ending in orange.

Off: the backdrop is the main colour alone, so the whole scene is one colour. The row then says Main colour only.

Turning it off loses nothing. The sub-colours are still read and kept, including the ones you gave a song in Scene colour correction, and come back when this is on again.
"""),
        // ---- Personalization › Colours ----
        "Every visualizer" to Info("""
The colour every visualizer is drawn in: Now playing's, its bottom one with Dual, and the Visualizer tab's. It is the same setting as the Visualizer tab's own colour, so changing it in either place changes both.

Two things go over it: a visualizer that was made with a colour of its own, and a colour you set for one visualizer in the rows below. As it comes, in those rows, puts a visualizer back to its own colour.

In the menu, tap a colour once to see it on the visualizer in use and again to pick it. Hold one (on the PC, right-click) to make it a favourite.

While Scenes from the cover is in use, the visualizers take the cover's colour instead, and the colour set here comes back when it's off.
"""),
    )
}
