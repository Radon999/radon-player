package org.omarchy.music

import org.omarchy.music.SettingInfo.Info

internal object SettingInfoPart5 {
    val all: Map<String, Info> = mapOf(
        "Dual volume" to Info("""Decides what happens when two volume changes meet: the Boost (the slider just above, which makes everything on this output louder) and a song's own volume (Volume… in a song's menu, from 12 dB quieter to 12 dB louder, for the odd song that is too quiet or too loud).

On (the way it starts): a song with its own volume plays at that volume with the Boost on top, just as every other song has the Boost. The two add up.

Off: a song with its own volume plays at just that volume, without the Boost. Every other song keeps the Boost. Use this when you have set a song's volume by ear to be exactly right, and don't want the Boost pushing it further, perhaps past the red line where the limiter starts to squash the peaks.

It only matters while the Boost is above zero and a song has a volume of its own for the output that is playing; otherwise nothing changes. The change is heard at once, in the middle of a song too. When it is off and the song playing has its own volume, the row says the Boost is being left out."""),

        "Synced downloads" to Info("""Shows what the last Sync, or Compare songs, brought over between your phone and your PC. Each one sends the other the songs it has downloaded, and the other downloads the ones it hasn't got, from the streaming service (tagged, with its cover, into My music), by itself. So a song you download on the phone ends up on the PC after the next Sync, and the other way round.

The row says how many came to this device, from which device, and when; on the phone it also says how many of the phone's went to the PC. The ⓘ lists the songs themselves. Each new Sync or Compare songs puts it back to what that one did: 0 when nothing came over. Only the most recent one is shown.

Because those songs are downloaded here, Other device's songs then counts them as songs this device has: that's why it can say nothing is missing right after a Sync."""),
        "Other device's songs" to Info("""Helps you keep the same music on your phone and your PC. At each Sync the two tell each other every song they have. Only the list crosses: no file moves until you ask. From that list this device works out which songs the other one has that it hasn't, and shows how many, as of the last Sync, with the first few named under the row.

Compare songs does just that part without a whole Sync: the two lists of songs cross, each device works out what the other has that it hasn't, and (8.4.25) each one's downloads come over to the other, as at a Sync (see Synced downloads); nothing else is touched: no settings, playlists, plays, tags or covers. On the phone it happens at once. On the PC the phone is asked, and answers within about twenty seconds while Radon Player is open on it on the same network.

Review… opens the whole list. Tick the songs you want and copy them here, or pick “I have this here (don't list it)” for the ones you already have or don't want: those aren't listed again (the list has a way to bring them back). Nothing ever comes by itself.

A song is copied as the very file on the other device, never downloaded from a streaming service: see Copy the file from your other device, just below.

The two devices' song counts (in Choose folders, say) can differ by hundreds with nothing missing. Under Right now, below, this device and the other are each counted both ways: every song listed, and the different songs among them. A song that is there twice (in an album and as a single, or in two files) is one song here, and a download on one device is the same song as a plain file on the other.

A song counts as one you have when its title and lead artist match, however each file is named or tagged; a live version or a remix is a different song from the plain one. A song you have here as a file or a download is never offered, even when the other device has it from a streaming service.

Before the lists have crossed once there is nothing to show: tap Compare songs, or Sync now (Settings › Remote & sync). The count is only as fresh as the last time, so compare again after adding music on the other device. Both devices need a version of the app that has this."""),

        "Copy the file from your other device" to Info("""This row has no switch: it tells you how Other device's songs (just above) brings a song across, and shows the progress while songs are being copied, with a Stop button.

A song always comes as the very file your other device has, copied across the connection Sync uses. It is never downloaded from Tidal or YouTube, so you get exactly the same file, in the same quality. Each file is checked when it arrives (its size and a checksum) before it is kept, and a copy that was cut off carries on from where it stopped. The file is saved in your download folder, filed by artist and album as downloads are.

Copying works like Sync: both apps must be open and able to reach each other (the same Wi-Fi, or Tailscale). If the other device can't be reached, you are told and nothing is copied.

If a song says the other device didn't say where its file is, tap Sync now and try again: the place of each file is told at a Sync.

Stop ends what is going across. Nothing half-copied is kept.""",
            phone = """On the phone, copying starts at once: the phone fetches the files from the PC. The phone must be paired with the PC first.""",
            pc = """The PC can't call the phone, so it asks instead: your phone sends the songs the next time it checks in. That is within about 20 seconds while Radon Player is on the phone's screen, and up to about 2 minutes when it is open but not on the screen. Stop also takes back what was asked."""),

        "Playlists that sync" to Info("""Chooses which playlists are kept the same on your phone and your PC. Tap Choose… for the list, each with a switch; Switch them all on does every one at once. A playlist that is switched off stays only on the device it is on. The row says how many sync now.

Flipping a switch sends nothing. The playlists cross, both ways, when you tap Sync now, or by themselves if you turn on Auto playlist sync (both in Settings › Remote & sync). Until the first Sync after a playlist is switched on, nothing of it has crossed at all.

A synced playlist's songs come together: what you add or take out on one device is added or taken out on the other. Deleting a synced playlist on one device deletes it on the other at the next Sync. Switch one off and each device keeps its copy as a normal playlist of its own.

Two synced playlists of the same name, one made on each device, become one with the songs of both, each song once. The same goes for the two Listen laters and for the two discovery playlists for an artist: a song heard to the end on either device counts as heard. A discovery playlist and its discovered one are switched together, as the pair they are.

A smart playlist's rules go across and each device fills it from its own music, so its songs can differ. Two smart playlists of the same name stay two.

New playlists start switched on unless you turn off Settings › Your files › New playlists sync. Both devices need a version of the app that has this."""),

        "Auto playlist sync" to Info("""Off (the way it starts): your synced playlists cross only when you tap Sync now.

On: your synced playlists (the ones marked ⇄, chosen in Playlists that sync) and your favorites sync by themselves, so you needn't remember Sync now. It happens the moment the phone's app finds the PC's, with both open and on the same network, and again whenever you add or take out a song on either device while both are open. That is within about 20 seconds while Radon Player is on the phone's screen, and up to about 2 minutes when the phone's app is open but not on the screen.

Only the synced playlists and your favorites go this way. Plays, settings and everything else still wait for Sync now.

It can't happen while one of the apps is closed or the two aren't on the same network; they catch up when they next meet. Pairing the two devices doesn't sync anything by itself either: only a change made after pairing does.

The switch counts on either device: turned on on the phone or on the PC, it works for both. The row says when the playlists and favorites last synced by themselves since the app was opened. Both devices need a version of the app that has this."""),

        "Send a playlist to your other device" to Info("""Copies one playlist to your other device, once. It is not a sync: afterwards the two playlists go their own ways, and changing one doesn't change the other. To keep a playlist the same on both, use Playlists that sync instead.

Tap Choose… and then Send beside a playlist. Listen later and your discovery playlists are in the list; smart playlists are not (their rules cross with Playlists that sync).

The other device adds the songs it can play: the ones that stream, and its own copy of each of your files. A song that is only a file on this device, with no copy on the other, is left out and named, so you know what is missing: the row shows how the last one went, and Show the … left out lists every song. No files are copied by this; for that see Other device's songs.

Nothing on the other device is taken out or replaced. A playlist of a name the other device already has gets only the songs it hasn't. Listen later goes onto the other device's Listen later, and a discovery playlist into its discovery playlist for that artist.

The two devices must be paired first; until they are, the row says so and there is nothing to choose.""",
            phone = """From the phone, the playlist is on the PC at once, as long as Radon Player is open on the PC and both are on the same network.""",
            pc = """From the PC it can take a little while, up to about 20 seconds, and only while Radon Player is open on the phone, on the same network. The PC can't call the phone, so it waits for the phone to ask. You are told here when it has arrived."""),

        "Presets, scenes and playlists by time of day" to Info("""Puts something on by itself for each part of the day: a bright preset for the morning and a dark one for the night, say. Off to start with.

Switch it on and four rows appear. Each has one menu holding everything a part of the day can be given: your custom playlists, every preset, every scene and every energy scene:
• Morning, 6:00 to 11:00
• Day, 11:00 to 17:00
• Evening, 17:00 to 22:00
• Night, 22:00 to 6:00

What a part was given is put on when that part of the day begins, and when the app is opened during it, once for each part each day. Picking something for the part of the day it is now puts it on straight away. A part left on No change keeps whatever is on.

A preset is put on as a preset always is. A scene or an energy scene is put on as its preview shows it: the Now playing look in the scene's own colour, with its effects and visualizers, whatever cover is playing.

A playlist is different: it is gone through for as long as that part of the day lasts. One of its presets and scenes is put on when the part begins, and then another, as often as Change every (a few rows down) says: every few minutes, or with every song. Any playlist can go with any part of the day, so a morning playlist, a night playlist, or one that has nothing to do with the hour all work. Make the playlists under Custom playlists, further down.

If you change things by hand, they stay until the next part of the day begins. Nothing is changed while you are editing a preset. The app has to be open for a change to happen; a preset due while it was closed is put on when you open it.

The whole preset is put on, apart from the visualizers you have told presets to leave alone (the two Presets leave my … visualizer switches, in Personalization › Now playing's visualizer).

This and Personalization shuffle can't both be on, as they would undo each other: turning one on turns the other off."""),

        "Personalization shuffle" to Info("""Puts something different on every few minutes, or with every song, so the app keeps changing while you listen. Off to start with. (Before 8.2 this was Personalization shuffle, and it only went through presets.)

What it goes through is up to you, in the rows under it:
• What it shuffles: presets, scenes, energy scenes, or all of them together.
• Change every: 5, 10, 15 or 30 minutes, or every song change.
• Shuffle from: your favourites (★), or the playlists you made under Custom playlists.

Turning it on puts one on straight away. The pick is random, but never the same one twice in a row. With nothing to go through it does nothing, and with only one there is nothing to shuffle between: the row tells you which is the case, or how many it is shuffling and how often. Nothing changes while the app is closed or while you are editing a preset.

A scene put on by the shuffle looks exactly as its picture in Preview does: in its own colour, whatever cover is playing, with no sub-colours.

While the shuffle is on it decides everything that is shown, and what you had set waits. Scenes from the cover keeps its switch as you set it but does nothing (its row says it is waiting), and the same goes for Sub-colours in scenes. Turn the shuffle off and what you had when you turned it on comes back by itself: your look, theme, layout, effects, visualizers, Wrapped and lyrics card styles, and Scenes from the cover if it was on. Turning the Scenes from the cover switch while the shuffle runs only changes what comes back.

This and Presets, scenes and playlists by time of day can't both be on, as they would undo each other: turning one on turns the other off."""),

        "What it shuffles" to Info("""What Personalization shuffle goes through:

• Personalization preset shuffle: presets only, as it always did.
• Scene shuffle: the scenes made for covers' colours (the ones in Preview under Scenes).
• Energy scene shuffle: the energy scenes.
• Shuffle all: presets, scenes and energy scenes together.

Whichever you pick, it takes them from Shuffle from: your favourites of that kind, or the ones of that kind in the playlists you chose. A playlist can hold all three kinds; only the ones of the kind picked here are used.

A scene is put on as its preview shows it, in its own colour, not the cover's."""),

        "Change every" to Info("""How often Personalization shuffle puts the next one on: every 5, 10, 15 or 30 minutes, or Every song change. It starts at 15 minutes.

With minutes, the time is counted from the last change, so picking a shorter time can bring the next one at once, and the wait carries on across closing and opening the app.

With Every song change, a new one is put on each time another song starts playing, and the clock is not looked at. The song already playing when the app opens doesn't count."""),

        "Shuffle from" to Info("""Where Personalization shuffle takes its presets and scenes from.

Favourites (★): your favourite presets (starred in Personalization presets) and your favourite scenes and energy scenes (starred in Preview, under Scenes). This is how it starts.

Or tick one or more of your playlists (made under Custom playlists, below): then it goes through what is in those, and your favourites are left out of it. Tick Favourites again to go back.

What it shuffles, above, still decides the kind: with Scene shuffle, only the scenes in the playlists are used."""),

        "Custom playlists" to Info("""Playlists of presets, scenes and energy scenes that you put together, for Personalization shuffle to go through (pick them under Shuffle from). One playlist can hold any mix of the three.

New… makes one. To put things in it:
• a preset: in Personalization presets, right-click it (on the phone, tap its ⋯), then Add to a playlist…
• a scene or an energy scene: in Preview (under Scenes), the same way
• several at once: Select several in either menu, tick them, then Add to a playlist…

Looks, themes and layouts can't be put in one by themselves; save them as a preset first.

Tap a playlist here to see what is in it. Put on puts that one on now; ✕ takes it out of the playlist (the preset or scene itself stays). Rename and Delete are beside its name; deleting a playlist deletes nothing that is in it.

A scene put on from a playlist looks exactly as its preview does, in its own colour whatever the cover, and Scenes from the cover is turned off while it is on. Playlists are kept in backups and go across with Sync."""),

        "Leave out of the shuffle" to Info("""A preset holds several kinds of choice. Here you can stop Personalization shuffle from changing some of them, so they stay as you set them while the shuffle changes the others. Shuffle the visualizers and effects but keep your own layout, for example.

Tap a kind to leave it out (it gets a ✕); tap it again to let the shuffle change it. The kinds are: Look, Theme, Layout, Effects, Now playing visual (the look Now playing has while nothing is playing), Visualizer (both of Now playing's), Visualizer colour, Wrapped style, Lyrics card and Size. Vibrancy goes with Look, how strongly the visualizers show goes with Visualizer, and the song clip's style with Lyrics card. To start with nothing is left out. With every kind left out the shuffle changes nothing.

This goes for the presets the shuffle puts on. A scene it puts on always brings its own effects, visualizers and colour. Picking a preset yourself still puts on all of it, and so does a preset put on by the time of day (a playlist gone through by the time of day follows this row, as the shuffle does).

This row is only shown while Personalization shuffle is on. The line under its name lists what is being left as you set it."""),

        "Presets leave my middle visualizer" to Info("""Off (the way it starts): putting on a preset also puts on the preset's visualizers.

On: a preset no longer changes the visualizer in the middle of Now playing, the one round the cover. It stays as you set it, or stays off if you have none. Everything else in the preset still changes.

This goes for every way a preset is put on: one you pick, Personalization shuffle, by the time of day, and the scenes of Follows the cover.

With only this switch on, you get a preset's bottom visualizer, and no middle one but your own. With Presets leave my bottom visualizer (the next switch) on as well, presets change no visualizer at all: they bring just the look, theme, effects and the rest, and the row says so."""),

        "Presets leave my bottom visualizer" to Info("""Off (the way it starts): putting on a preset also puts on the preset's visualizers.

On: a preset no longer changes the visualizer along the bottom of Now playing. It stays as you set it, or stays off if you have none. Everything else in the preset still changes.

This goes for every way a preset is put on: one you pick, Personalization shuffle, by the time of day, and the scenes of Follows the cover.

With only this switch on, you get a preset's middle visualizer over your own bottom one. With Presets leave my middle visualizer (the switch above) on as well, presets change no visualizer at all: they bring just the look, theme, effects and the rest."""),

        "Personalization presets" to Info("""A preset is everything on the Personalization tab at once, saved under a name: the look, theme, layout, effects and each one's colour, Vibrancy, Now playing's visualizer and Dual (a second one at the bottom), the visualizers' colours (each one's own too) and how strongly they show, the styles of Wrapped, the lyrics card and the song clip, and the sizes. Pick one to put all of it back in one go. There are ready-made ones, and you can save your own. The line under the buttons says what a preset saved right now would hold.

In the menu, tap a preset to see its pictures (Now playing, Wrapped and its lyrics card: swipe through them), and tap it again to put it on. If what is on now matches a preset, the menu shows its name; otherwise it says Pick one.

Save as a preset keeps what is on now under a name you give. The effects you picked, and their colours, are saved with it, unless Look's own effects is on: then the preset uses its look's own, and putting it on leaves the effects you picked as they are. Save edits to… saves what is on now over one of your own presets, keeping its name; the one put on last is offered first.

The sizes (Size of everything, Size of Now playing, Now playing visualizer size and Album cover size) are held for the phone and for the PC apart: a preset saved on the phone holds the phone's and leaves the PC's as they are, until you save it on the PC too (Save edits to…). A preset you share by code goes without them.

A preset you saved before it could hold the sizes leaves them as they are until you save it again, and so do the ready-made ones. A preset you saved in version 9.1.12 or before doesn't hold Vibrancy, how strongly the visualizers show, a visualizer's own colour or the clip style: it leaves yours as they are until you save it again (put it on, set those as you want them, then Save edits to…). The ready-made ones leave them as they are too.

Hold a preset or tap its ⋯ to edit, favourite or delete it. While you edit one, change anything on the tab, then Save changes, Save as new, or Cancel. Favourites (★) come first in the menu and are the ones Personalization shuffle goes through.

A ready-made preset can be edited too: its effects and Now playing's visualizers. The presets that follow the cover take theirs from each song's cover and leave your layout alone.""",
            pc = """On the PC, right-clicking a preset opens the same menu as holding it."""),

        "Menu entries" to Info("""Takes the screens you never use out of the ☰ menu, so it is shorter. Tap Choose… for every entry of the menu, grouped as the menu is, each with a switch: off, it isn't in the menu. To start with all are shown, and the row says how many are hidden.

A hidden entry isn't gone. The screen still works, it can still be a button on your layout's bar, and switching it back on here returns it to the menu.

Now playing always stays: its switch can't be turned off.

To change the order of the entries instead, use Change order at the foot of the ☰ menu."""),

        "Concert dates" to Info("""Puts a Concerts section on every artist's page: their coming shows from Ticketmaster's listings, the soonest first, each with a link to tickets. Without a key there is no Concerts section at all.

Ticketmaster asks for a key, which is free. Tap Get a key…, make an account at developer.ticketmaster.com, copy the Consumer Key of the app it makes for you, and paste it into the box here yourself. The key is sent nowhere but to Ticketmaster, with each question.

Add your city to see only shows there; leave it empty for all of them.

Only shows Ticketmaster sells are listed, so a show sold elsewhere won't appear, and only shows the artist is billed in: tribute acts and festivals that merely mention them are left out. An artist's answer is kept for six hours, so a newly announced show can take that long to appear.

If Ticketmaster doesn't accept the key, or says it has been used too much for now, the artist's page says so."""),

        "Setlists" to Info("""Fills the Setlists section of every artist's page: the songs they played at their recent shows, from setlist.fm, and what they have been playing lately on their current tour. Open one to play it or to make it a playlist.

Each song is taken from your own music first (your file or your download); a song you haven't got is found on Tidal, or on YouTube Music if you aren't signed in to Tidal. A song nothing matches is left out.

setlist.fm asks for a key, which is free. Tap Get a key…, make an account at setlist.fm, open its API page, ask for a key for personal use, and paste it into the box here yourself. The key is sent nowhere but to setlist.fm, with each question. Without a key, the Setlists section of an artist's page only says how to get one.

An artist's answer is kept for twelve hours, so a show from last night can take a while to appear. Some shows have only a date on setlist.fm, with no songs listed yet."""),
        "A visualizer's own colour" to Info("""
One row for each visualizer you are using right now: the one on Now playing (its middle and bottom ones separately when there are two), the one on the Visualizer tab, and the one Around the cover. Each can have a colour of its own here, without making the visualizer again or changing it.

As it comes means the colour that visualizer was made with. A ready-made visualizer has no colour of its own, so for those As it comes is whatever is picked under Every visualizer above.

Tap a colour once to see it on that visualizer, and again to pick it. A colour picked here goes over the one the visualizer was made with, which stays its default, so As it comes always puts it back.

While Scenes from the cover is on, the visualizers take the cover's colour instead. The colours set here come back when it is off.
"""),
        "Songs excluded from Auto mono" to Info("""
A list of songs that play in stereo even while Auto mono has mono on. Every other song is still mixed to mono automatically; when a song on this list starts, mono turns off by itself for that song, even with your Auto mono earbuds connected, and it turns back on for the next song.

This is for songs like Pre-Occupied by Jon Bellion. Some songs have very quiet audio in the background because they are meant to be heard in stereo, outside of mono. When the two sides are mixed, that part can be all but silenced. It is very rare for a song to sound worse in mono with only one earbud in, but in these cases it does. Excluding the song lets you hear it how it is intended to be heard.

Add… (or Edit…) opens the list. Add a song… finds a song as you type, among your songs, your playlists, the queue and the streaming service the search bar uses. Add the song playing puts in whatever is playing now. Remove takes a song off the list.

A song is known by its name and lead artist, so every copy of it counts: your file, the stream, or the same song on another album.

This only changes Auto mono. If you turn Mono on by hand (the Mono switch above, or the headphones button on Now playing), every song is mixed, the ones on this list included.

All songs you put in this list are synced between your devices and are backed up if you back up your data.
""",
            pc = """Auto mono is the phone's (it goes by the Bluetooth earbuds connected to the phone), so the list acts on the phone. You can still see and edit it here, and Sync carries it across."""),
        "Scan streamed songs on mobile data" to Info("""
Streamed songs in your library (your favorites, the songs in your playlists, and songs you put in with Add to My Library) get moods too. A song on this device is heard from its file; a streamed song is heard from its stream, so the mood scan has to fetch it, about as much data as playing the song once.

Off (the default): Scan moods only does streamed songs while the phone is on Wi-Fi. On mobile data it leaves them for later and says how many are waiting; your files and downloads are scanned as usual.

On: streamed songs are scanned on mobile data too.

The PC is never on mobile data, so it scans them whenever you scan.
"""),
        "Turn on Simplistic mode" to Info("""
One plain look for the whole app, for when you don't want effects. The cover of the song playing is blurred behind every screen, in its own colours, and everything else sits over it on see-through panels with white writing. When the song changes, the background changes with it.

While it is on, these are not shown: your look, its effects, the scenes from the cover, the presets that change by time of day or shuffle, and the visualizers and shapes round the cover on Now playing. Nothing of yours is changed or lost. Turn Simplistic mode off and everything is back as it was.

Theme and Layout still work. How rows and buttons are drawn, and where things are on the screen, stay what you picked, and you can change them at any time.

The Visualizer tab still works when you open it yourself.

To have the same blurred cover with your effects and visualizers, leave this off and pick Simple in the Look menu instead, under Basics.

Lyrics cards, song clips and Wrapped have a style called Simplistic too, under Basics in their menus. You can use it with this mode off. With the mode on, the styles Your look and Now playing look like it as well.

This is set for each device on its own: a sync doesn't turn it on or off on the other one.
""",
            pc = """On Windows the window can also be see-through, so your desktop shows faintly behind the app: see See-through window, just below. On Linux the window stays solid, with the blurred cover behind everything."""),
        "See-through window" to Info("""
Simplistic mode, and the Simple look, on Windows (and macOS): the app's window is partly see-through, so your desktop, or whatever is behind the app, shows faintly through the blurred cover.

Windows can't show its own title bar on a see-through window, so the app draws one. Drag it to move the window. Click it twice, or click its square, to fill the screen, and again to go back. Drag any edge to make the window bigger or smaller. Dragging the window to the edge of the screen to snap it there doesn't work while this is on.

Off: the window is solid, with Windows' own title bar, and only the blurred cover is behind the app.

Turning this on or off closes the window and opens it again in the same place. The music goes on.

Simplistic mode and the Simple look each have their own switch, so one can be see-through and the other solid. The look asks you which you want when you pick it, and its switch is under Look while it is on.
"""),
        "How see-through" to Info("""
How much of what is behind the window shows through it in Simplistic mode and with the Simple look, from 5% to 80%. It is one setting for both. 35% is where it starts.

Higher shows more of your desktop, but over a bright desktop the white writing gets harder to read, so turn it down if it does. It changes as you move the slider.
"""),
    )
}
