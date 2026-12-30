package org.omarchy.music

import org.omarchy.music.SettingInfo.Info

internal object SettingInfoPart4 {
    val all: Map<String, Info> = mapOf(
        // ---- Settings › Personalization › Size ----
        "Now playing visualizer size" to Info("""
Makes the visualizers on the Now playing screen smaller or bigger, and nothing else: the ones drawn over the album cover, the ones that go round it and the ones along the bottom. A visualizer you made with Full screen on still fills the whole screen.

The slider goes from 25% to 200% in steps of 5. 100% is the usual size, and the 100% button beside the slider puts it back.

Moving this slider (or Album cover size) away from 100% switches Size of Now playing off, because the parts are then sized one by one. That setting keeps its value and is used again once both sliders are back at 100%.

Each device keeps its own size: it is not synced between your phone and PC. A preset you save holds it as well, for the phone and the PC apart.
"""),
        "Album cover size" to Info("""
Makes the album cover on the Now playing screen smaller, and nothing else. At 100% the cover fills all the room it has, as it always did; the slider goes down to 30% in steps of 5. It cannot go above 100%, because there is no more room to fill. The 100% button beside the slider puts it back.

A visualizer that goes round the cover follows the cover's new size.

Moving this slider (or Now playing visualizer size) away from 100% switches Size of Now playing off, because the parts are then sized one by one. That setting keeps its value and is used again once both sliders are back at 100%.

Each device keeps its own size: it is not synced between your phone and PC. A preset you save holds it as well, for the phone and the PC apart.
"""),

        // ---- Settings › Personalization › Widgets ----
        "Widgets in the app's look" to Info("""
Decides what colours your widgets wear.

Off (the usual): each widget takes the colour of the cover of the song that is playing.

On: every widget wears the app's look instead: the preset's look when a preset is on, otherwise the look you picked. Only the look's colours are copied (its background, its writing and its accent colour). Effects, stars and moving backgrounds are not.

If the look in use takes its colours from the cover itself (the Now playing look, or a preset with Follows the cover), the widgets end up in the cover's colours either way. The row says which look is being copied.

Your phone and PC share this setting.
""", phone = """
On the phone these are your home screen widgets. A look with a blended background (two or more colours) is shown on them as one colour, the middle of the blend.
""", pc = """
On the PC these are the desktop widgets, and they show exactly the colours the app's window shows at that moment.
"""),
        "Visualizer widget" to Info("""
Chooses which visualizer the PC's Visualizer widget shows (the phone has no Visualizer widget).

• Same as Now playing (the usual): the widget follows Now playing's visualizer and changes as soon as you change it there. With Dual on, its bottom visualizer is drawn along the bottom of the widget too. If Now playing's visualizer is set to Off, the widget shows the Visualizer tab's instead.
• Same as the Visualizer tab: the style picked in the Visualizer tab.
• Any single style: for the widget alone, whatever Now playing and the Visualizer tab show.

If you pick a visualizer you made and later delete it, the widget goes back to following Now playing. Your phone and PC share this setting, though only the PC has the widget.
"""),
        "Visualizer widget's colour" to Info("""
The colour the Visualizer widget is drawn in.

Same as the app (the usual) uses the colour the app itself draws that visualizer in. Any other choice is a colour for the widget alone, and it wins over a colour you gave that visualizer under Colours.

With Widgets in the app's look on, "Look's colour" means the look's accent colour; otherwise it means the colour of the cover playing. Only the PC has this widget.
"""),

        // ---- Settings › Personalization › Now playing's visualizer ----
        "Around the cover" to Info("""
Puts a visualizer round the album cover on Now playing: it starts at the cover's edge and moves outward, never over the cover, so the cover stays whole. It follows the cover's shape and size as your layout gives them (square, rounded, or a circle like a record).

While it is on it takes the middle's place: visualizers that are normally drawn over the cover are not drawn. One that runs along the bottom still is.

Turning it on starts with the first of the thirty (Glow); Round the cover, which appears just below, picks another. How far it reaches follows Now playing visualizer size (Settings › Personalization › Size).

This switch is hidden while Dual visualizer is on: there, In the middle offers the round-the-cover ones in its own menu. Each device keeps its own choice.
"""),
        "Round the cover" to Info("""
Picks which visualizer goes round the album cover while Around the cover is on. There are thirty made for it (glow, bars, waves, comets, ripples, flames, sparkles and more), followed by any you made from them.

To make your own, use Make your own beside the menu: the visualizer maker opens already set to go round the cover. Ones made that way appear only in this menu, not in the other visualizer menus.

Its colour is set in Settings › Personalization › Colours, where each visualizer in use has its own row.
"""),
        "Now playing visualizer" to Info("""
What moves with the music on the Now playing screen. The choices are the slim bars (the usual), Off, or any style from the Visualizer tab, including ones you made.

Where it is drawn depends on the style. Round styles (Circle, Ring, Particles, Pulse, Starfield, Galaxy, Vinyl, Tunnel and the many like them) play in the middle, over the cover. The rest (bars, waves, glow, terrain and so on) run along the bottom. A style you made with Full screen on fills the whole screen behind everything.

It takes the colour picked in the Visualizer tab, where Look's colour means the cover's colour on this screen. A colour for one visualizer alone can be set in Settings › Personalization › Colours. How strongly it shows is Visualizer strength, below.

This picker is replaced by In the middle and Along the bottom while Dual visualizer is on. With Around the cover on, a round style picked here is not drawn. The visualizer button on Now playing opens the Visualizer tab; it does not change this. Each device keeps its own choice.
"""),
        "Dual visualizer" to Info("""
Shows two visualizers at once on Now playing: one in the middle, over the cover, and another along the bottom. With it on, the single Now playing visualizer picker is replaced by two, In the middle and Along the bottom.

When you turn it on, the style you were using stays where it belongs: a bottom style becomes the bottom one and the middle starts as Ring; a round style stays in the middle.

If Around the cover is on, the middle visualizer is the one that goes round the cover instead of one over it, and of the Dual pair only the bottom one is drawn. With Dual on you choose that in In the middle, which lists the round-the-cover ones too.

Off is the usual. Each device keeps its own choice.
"""),
        "In the middle" to Info("""
Dual visualizer's style for the middle of Now playing. The menu has two kinds:

• The round styles, drawn over the album cover.
• Under Around the cover, the ones that go round the cover from its edge outward and never over it, in the cover's own shape (the thirty made for it, and yours).

Picking one of the second kind turns Around the cover on; picking one of the first kind turns it off again. This row is only shown while Dual visualizer is on.
"""),
        "Along the bottom" to Info("""
Dual visualizer's style along the bottom of Now playing: the slim bars (the usual) or any style that stands on the bottom of the screen, such as bars, waves or glow. Round styles and full screen ones are not offered here, because they belong in the middle.

This row is only shown while Dual visualizer is on.
"""),
        "Visualizer strength" to Info("""
How strongly Now playing's visualizer shows, from faint (10%) to full (100%), in steps of 5. 50% is the usual and is how faint it has always been; the 50% button beside the slider puts it back.

Turn it up if you want the visualizer to stand out, or down if it gets in the way of the cover or the words. It only changes how see-through the visualizer is, not its size (that is Now playing visualizer size, in Settings › Personalization › Size) and not the Visualizer tab.
"""),

        // ---- Settings › Personalization › Presets, look, theme, layout and effects: the styles of what you share ----
        "Wrapped style" to Info("""
How the slides of Wrapped look. It is the same choice as Style inside Wrapped: changing it in either place changes both. It is here as well so that a preset can keep it.

The choices are Classic (the usual), Your look (the app's look in use, with its stars and effects), Neon, Minimal, Paper, Mono, a neon style for each colour, more ready-made ones, and any you made under Make your own. The menu shows what each one looks like.
"""),
        "Lyrics card style" to Info("""
How a lyrics card looks: the picture of a few lines of a song that you share from the Lyrics card box. It is the same choice as Style in that box, and the last one picked stays.

The choices are Your look (the card in the app's look), Now playing (as the Now playing screen looks, in the cover's colours, whatever look is on), 60 ready-made styles, and the ones you make in Settings › Personalization › Creation tools and sharing › Make your own › New lyrics card.

Song clips use this style too unless you give them their own under Song clip style.
"""),
        "Song clip style" to Info("""
How the card of a song clip looks. A song clip is made with Share a clip with sound in a song's Options: a short video of a card with the album cover, the song's name and a seek bar that fills up, with the song itself playing. It is saved as an ordinary video that any app can play.

Same as the lyrics card (the usual) follows whatever Lyrics card style is set to. Otherwise every lyrics card style is offered: Your look, Now playing, the 60 ready-made ones and the ones you made under Make your own › New lyrics card.

The sound comes from your own file of the song when you have one, otherwise from its stream, which needs the internet.
"""),
        // ---- Settings › Personalization › Lyrics cards and clips settings ----
        "Song clip length" to Info("""
How long a song clip is when its box first opens: 15 (the usual), 30, 45, 60 or 90 seconds, or 2 minutes.

This is only the starting length. In the clip's box, Starts and Ends set where the clip begins and stops, from 3 seconds up to the whole song.
"""),
        "Lyrics cards with sound" to Info("""
On: a lyrics card is shared as a short video with the song playing, instead of as a still picture. The sound runs from the first line you tick to where the last ticked line stops; there is no seek bar on it.

That timing needs lyrics with times. If nobody has timed lyrics for the song, it still gets its sound: you set where it starts and ends with the sliders in the Lyrics card box.

The sound comes from your own file of the song when you have one, otherwise from its stream, which needs the internet. Making a long one can take a minute or so.

Off is the usual. This is the same switch as With the song's sound in the Lyrics card box. Ticking Moving effects there turns it on too, because only a video can move.
"""),
        "Plays on cards" to Info("""
On (the usual): lyrics cards, picture cards and song clips say how often you have played the song, beside the artist's name, for example “Saint Motel · 132 plays”.

Off: only the artist's name is shown.

The number is the same play count your stats use. Turn it off if you would rather not show how much you listen to a song when you share it.
"""),

        // ---- Settings › Playback › Bluetooth and outputs ----
        "Mono" to Info("""
Mixes the left and right sides of the music together so both ears get the same sound. Use it when you have only one earbud in, or when a song puts a voice or an instrument on one side only.

It is the same switch as the headphones button on Now playing: turning either on or off changes both. Off is the usual.

Mono comes before bit-perfect. Bit-perfect passes the music on untouched, which would leave the two sides unmixed, so while mono is on bit-perfect is set aside, and it comes back when mono is turned off. The app says so when that happens.

Reset sound to defaults (Settings › Sound quality) turns Mono off.
""", phone = """
On the phone this is the app's own mono. Android's Mono audio setting (in Accessibility) is not changed and still shows off, but the music does play in mono.

The phone also measures whether the two sides are really being mixed, about once a second while music plays, and the row says what it found. “NOT WORKING right now” comes with the reason: the music is playing on another device (cast), is going straight to the USB DAC, the song has more than two channels, and so on. That is also noted in Settings › Problems. A song that has only one channel is mono already.

Auto mono, just above, can turn mono on by itself. While it has mono on, the music is in mono whatever this switch says.
""", pc = """
On the PC mono is always switched by hand: Auto mono is the phone's.
"""),
        "Auto mono" to Info("""
Turns mono on by itself (both sides of the music in each ear, for when you have only one earbud in) while the music plays on the Bluetooth earbuds you pick, and off again when it does not. This setting is on the phone only.

To set it up: turn it on, connect your earbuds, then tap their name in the list that appears below the switch.

It goes by where the music is really playing, not only by what is connected. In the car with your earbuds also connected, the music may be on the car: mono then stays off until the sound moves to the earbuds. It turns off again when the earbuds disconnect or the music moves to another output. The row says which it is right now.

Android does not tell apps whether one earbud or both are in your ears, so the app cannot go by that: mono is on whenever the music plays on those earbuds, with both in too. If you often listen with both, leave this off and use the Mono switch (or Now playing's headphones button), which still works by hand.

This is the app's own mono: Android's Mono audio setting (in Accessibility) is not changed and still shows off, but the music does play in mono. Mono comes before bit-perfect: while mono is on, bit-perfect is set aside, because it would pass the two sides on unmixed.

Off is the usual.
"""),
        "Ignore Bluetooth devices" to Info("""
When a Bluetooth device you pick here (your car, say) connects, the music stays where it was (your headphones) instead of moving to it. The device still connects for everything else. Only the app's own music is kept away from it.

To set it up: turn it on, then tap the devices to ignore in the list below. A device shows up in the list once it has been connected while the app was running; × takes it off the list. With the switch on but nothing picked, it does nothing. The Bluetooth button with an X on Now playing is the same switch.

While an ignored device is connected, the row says where the music is being kept, or why it could not be kept anywhere else.

Ignoring comes before Newest Bluetooth device wins and Car always wins: an ignored device never gets the music from them.
""", phone = """
On the phone, calls and Android Auto's maps still use the car. With Android Auto (wired or wireless) and the car picked here, the map and calls stay on the car's screen while the music and the DJ play on your headphones. With no headphones connected, the music plays from the phone's own speaker.

Hands-free and voice search don't use an ignored device's microphone either: they use your headphones', or the phone's own with none connected. After that, phone calls may go to your headphones instead of the car until the car connects again.

Phones decide how Bluetooth works, so this may not work on every phone. Many play to only one Bluetooth device at a time and put the car in front of your headphones. The app then asks Android to play on your headphones again, which needs Android 14 or later and the Nearby devices permission (the app only sees which Bluetooth devices are connected and does not look for new ones), and can take a few seconds.

Each time an ignored device connects or drops, Android moves the sound to it and back, so the music can stutter for a moment and then carries on by itself. To never have that, open Android's Bluetooth settings, tap the cog beside the device and turn off Media audio (Audio on a Samsung), leaving Calls on. The device then never plays music at all.

If you switch this off, the car gets the music: the app pauses and plays once a few seconds after the car connects so the car's sound starts. If the car still plays nothing, pause and play, and the sound comes back.
""", pc = """
On the PC the system decides its default output and the app looks every few seconds, so the ignored device may have the sound for a moment first. The music then goes back to the output it was on, as long as that output is still there.

Hearing "Hey DJ, listen" doesn't use an ignored device's microphone either. What you say after the beep on Windows is heard by Windows' own speech recognition, which always uses the microphone set as default in Windows' sound settings.
"""),
        "Is this a car?" to Info("""
Tells the app whether the Bluetooth device the music is playing on right now is your car. The row only appears on the phone, while music is playing on a Bluetooth device, and it names that device.

It is off for every device until you turn it on, and the answer is remembered for each device. The app does not guess from the device's name.

On: the device is treated as a car. It uses the car's equalizer instead of a headphone one, and it counts as your car for Car always wins.

Off: it is treated as headphones or a speaker. Turn it off if you marked earbuds or a speaker by mistake.

Android Auto is always known to be the car, so this is for the car's own Bluetooth.
"""),
        "Android Auto setup" to Info("""
Radon Player is installed from GitHub, not the Play Store, and Android Auto only lists apps like that when its Unknown sources setting is on. Without it, Radon Player isn't in the car's apps or in Android Auto's Customize launcher, and the car's music card shows Android Auto's own suggestions (news) instead of your music.

To turn it on, once, parked:
1. Open the Android Auto settings on the phone (Settings › Connected devices › Android Auto).
2. Scroll to the bottom and tap Version about 10 times, until it asks to allow developer settings, then OK.
3. Tap ⋮ (top right) › Developer settings, and tick Unknown sources.
4. Disconnect from the car and connect again. Radon Player is back in the car's apps: open it there once.

Resetting Android Auto (or the car's screen, or clearing Android Auto's storage) turns Unknown sources off again, so do it again after a reset.

If Android Auto starts while your music plays and doesn't reach Radon Player within a minute, the phone shows a notification with these steps (once each drive), and Settings › Problems notes it.

The news card itself is Android Auto's, not Radon Player's: the app can't turn it off. It fills the music card's place only when no music app is linked, so once Radon Player is listed and playing, your music shows there.
""", phone = """Phone only: the PC has no Android Auto."""),
        "Car always wins" to Info("""
On: whenever your car is connected, by its own Bluetooth or by Android Auto, the car has the music and the car's equalizer, even when headphones are connected too. It is a failsafe for an earbud left in a pocket or on the seat taking the music away from the car. This setting is on the phone only.

A phone plays to one Bluetooth device at a time, and headphones can be made that one without you asking: by connecting, or by voice typing, which listens through their microphone. The app then asks the phone for the car again, within a few seconds, once the listening is over. If the music is ever on the headphones all the same, Play asks again at once. This needs Android 14 or newer and Nearby devices allowed for Radon Player.

The app has to know which Bluetooth device is your car. Android Auto always counts. For the car's own Bluetooth, turn on Is this a car? (just below, shown while the music plays on a Bluetooth device). The row names the devices you have marked.

Order of the three settings: Ignore Bluetooth devices comes first, so a car you ignore never gets the music. Car always wins comes next, before Newest Bluetooth device wins.

Off is the usual.
"""),
        "Newest Bluetooth device wins" to Info("""
On: when two Bluetooth devices are connected at once (an earbud left on the seat and the car, say), the one that connected last has the music, and its own equalizer. The row names which one that is while it is deciding.

The other device stays connected, because apps cannot disconnect a Bluetooth device, but the music only plays on the newest.

Ignore Bluetooth devices comes first: an ignored device never gets the music, even when it is the newest. If two devices were both already connected when the app started, it cannot tell which came last and decides nothing until one of them reconnects.

Off is the usual.
""", phone = """
On the phone Android Auto counts as a device, and the car's own Bluetooth and Android Auto starting a few seconds later count as one, so Android Auto never takes the music back from itself. The DJ plays on the newest device too, while calls can still use the other. Car always wins, when on, is looked at before this.

Samsung's Dual audio (Bluetooth › Advanced) plays to both devices at once: keep it off for this to work.
""", pc = """
On the PC only Bluetooth devices that have been the PC's sound output before can be chosen between.
"""),

        // ---- Settings › Sound quality ----
        "Reset sound to defaults" to Info("""
Puts the sound back to plain in one go. It asks first. It changes:

• The equalizer of the output that is playing now: switched off and flat, with Bass, Treble and Boost at 0 and no headphone correction.
• Crossfeed, Mono and Loudness compensation: off.
• Detail: on, as it is in a new install.
• Balance and Tilt: back to the middle.

It keeps your saved Sound presets, the headphone corrections you added, and the equalizer of every other output (each output, such as your headphones, the car or the speakers, has its own).

It leaves alone bit-perfect, Clip guard, Smooth distortion on loud songs, Dither, High-quality resampling and crossfade.
"""),
        "Bit-perfect" to Info("""
Sends each song to your DAC (an external sound card) exactly as it is in the file, at the song's own sample rate, for the purest sound. Nothing changes the music on the way: no equalizer, no song volume or ReplayGain, no speed change, no crossfade.

Use it if you have a good DAC and want the file untouched. Leave it off if you want the equalizer and the other sound settings to work.

Mono comes before it: while Mono or Auto mono has mono on, bit-perfect is set aside until mono is off again. Bit-perfect by itself, just below, can switch this on and off for you as a DAC is plugged in and unplugged.

While it is on, the row says what is happening for the song playing: the format going to the DAC, or why it could not be bit-perfect.
""", phone = """
On the phone it only applies while a USB DAC is the output. On the speaker, Bluetooth or in the car the equalizer and the rest go on working even with this switch on.

It works in one of two ways. Where Android itself offers bit-perfect to USB DACs (Android 14 or later, on phones such as Pixels), the app asks Android for it. On phones whose Android mixes all sound first (most Samsungs), the app takes the DAC over and streams to it itself; allow it once when asked. Other apps are not heard through the DAC meanwhile. The DAC is held at its full level and the volume buttons turn the sound down inside the app, so it is truly bit-perfect at full volume.

While it is on, FLAC files are read by Android's own decoder, whatever Android's own FLAC decoder is set to.
""", pc = """
On the PC it uses exclusive mode: the app has the sound device to itself, so no other sound on the PC is heard while it plays. It works to any sound card or DAC. It turns itself off when you close the window, quit the app or unplug a sound device, so other apps are heard again; turn it on again here afterwards.
"""),
        "Bit-perfect by itself" to Info("""
On (the usual): bit-perfect turns itself on when the sound goes to a USB DAC, and off when it goes anywhere else (Bluetooth headphones, the speakers), so it is never left on by accident with the equalizer silently out of use. The app says so each time it switches.

Off: you switch Bit-perfect yourself, just above.

Turning this on sets bit-perfect at once to match where the sound is going right now. When the app starts, it only ever turns bit-perfect on, never off, so what you had set by hand stays.
""", pc = """
On the PC a DAC means any USB sound device. Bit-perfect to the built-in sound card is switched by hand.
"""),
        "Clip guard" to Info("""
When a song's volume, ReplayGain or the equalizer would push the loudest moments (the peaks) past the highest level the sound can have, a limiter gently holds those peaks down instead of letting them be cut off, which is heard as crackle. It only ever touches a peak that would otherwise clip; the rest of the music passes unchanged.

On is the usual, and there is little reason to turn it off. It also matters for ReplayGain (volume levelling): with Clip guard on, a quiet song can be made louder, even a little past where its loudest moment would reach the top, because the limiter catches the odd peak. With it off, a song is never made louder, only quieter.

Boost (in the Equalizer) always uses this limiter, whatever the switch says. Nothing is limited while bit-perfect is in force.
"""),
        "Smooth distortion on loud songs" to Info("""
Some songs are mastered so loud that their peaks are cut flat, which can sound grainy, and the equalizer or a song's volume makes it worse. This leaves 3 dB of room so nothing clips on top.

Everything plays a little quieter while it is on (3 dB: turn the volume up a notch).

On is the usual. It does nothing while bit-perfect is in force.
""", phone = """
On the phone it also rebuilds the cut-off peaks as smooth ones before the 3 dB of room is made, and rounds off anything still too loud gently at the end. Switching it while a song plays glides the level over a moment instead of jumping.
""", pc = """
On the PC the cut-off peaks are not rebuilt: it leaves the 3 dB of room and a limiter gently holds any peak that is left.
"""),
        "Dither" to Info("""
When music is rounded off to 16-bit (CD quality) after the equalizer or a volume change, a whisper of noise is added first, far too quiet to notice, so that very quiet passages and fades stay smooth instead of turning grainy.

On is the usual. It costs nothing you can hear; turn it off only if you want the plain rounding. It does nothing while bit-perfect is in force.
""", phone = """
On the phone, hi-res music (24-bit and above) is always dithered as it comes down to 16-bit, whatever this switch says. Only bit-perfect to a USB DAC keeps every bit.
""", pc = """
On the PC the noise is shaped, which moves it to where the ear is least sensitive.
"""),
        "High-quality resampling" to Info("""
When a song's sample rate is not the one the sound output runs at (44.1 kHz music on a 48 kHz output, the most common case), the music has to be converted. With this on, the conversion uses a longer, sharper filter than the quick standard one, which gives cleaner highs.

On is the usual.
""", phone = """
On the phone the app does the conversion itself instead of leaving it to Android's quicker one. Songs already at the phone's own rate, and music playing bit-perfect, are left untouched, so it is only used where it helps. A change takes effect from the next song.

If the phone's sound output ever refuses a song with it on, the app stops converting by itself so the song can play.
""", pc = """
On the PC it costs a little more work from the processor.
"""),
        "Android's own FLAC decoder" to Info("""
A FLAC file has to be decoded (unpacked) to be played. Your phone has two decoders for that: its maker's own and Android's. The maker's is used at first.

On some phones the maker's decoder drops a fraction of a second of a song now and then: a small skip you can hear, noted in Settings › Problems as a fault of the sound output. If you hear that, turn this on to have FLACs decoded by Android's own instead.

It takes effect from the next song. If songs sound wrong with it on, turn it off again. Only FLAC files are affected; other formats play as before.

Off is the usual. While Bit-perfect is on, Android's own decoder is used for FLACs anyway, whatever this switch says. This setting is on the phone only.
"""),
        "Loudness compensation" to Info("""
At low volume our ears lose the bass and the treble first, so music sounds thin. This lifts them back by as much as the volume is turned down, up to about 10 dB of bass and 4 dB of treble, and does nothing at all at full volume.

Turn it on if you often listen quietly. Off is the usual. It does nothing while bit-perfect is in force. Reset sound to defaults turns it off.
""", phone = """
On the phone it follows the phone's media volume (the volume buttons).
""", pc = """
On the PC it follows the app's own volume slider, not the PC's volume.
"""),
        "Detail" to Info("""
Brings forward background sounds, bass lines and small details: the stereo picture gets a touch wider, presence and air (the upper mids and the highs) are lifted a little, and the level is lowered slightly to match so nothing clips.

It is on in a new install. Turn it off if you want the music exactly as it was mixed, or if it sounds too bright on your headphones. The widening only applies to stereo songs.

It does nothing while bit-perfect is in force. Reset sound to defaults turns it off.
"""),
    )
}
