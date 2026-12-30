package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.DropdownMenu
import kotlinx.coroutines.launch
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.omarchy.music.Dj
import org.omarchy.music.Music
import org.omarchy.music.Track

// The DJ's screen, and what its switches' ⓘ say.

/** The DJ: what it said last, Start or Switch it up, a box to ask it for something, and its songs to come. */

internal fun androidx.compose.foundation.lazy.LazyListScope.djView(ui: Ui, ask: String, setAsk: (String) -> Unit) {
    val d = Music.shownDj()
    item(key = "dj") {
        val focus = LocalFocusManager.current
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("DJ" + (Dj.kindName(d.kind)?.let { " · ${it.uppercase()}" } ?: ""), style = T.section)
            RescanNotice(inset = false)   // (8.4.3, the owner's) a full mood rescan recommended, in red
            Text(d.line.ifEmpty {
                "Your own DJ, made from everything you've played: Last.fm, your Spotify, Apple Music, Deezer, YouTube Music " +
                    "and Tidal imports, and the plays here. Sets of a few songs at a time: what you've had on repeat, what " +
                    "you play at this hour, the mood you've been in, throwbacks, favourites, songs you haven't heard in a while, deep cuts, artists " +
                    "like yours and new songs from Tidal and YouTube Music. Skips are only counted, never used to leave songs out. Switch " +
                    "it up for something else, or ask for an artist, a mood, a genre, a decade or a vibe."
            }, style = if (d.line.isNotEmpty()) T.title else T.body)
            // What the DJ knows: every source and stat it uses (Wrapped.DJ_KNOWS), folded away till asked for
            var knows by remember { mutableStateOf(false) }
            Text((if (knows) "▾  " else "▸  ") + "What the DJ knows", style = T.sub.copy(color = C.accent),
                modifier = Modifier.clickable { knows = !knows }.padding(vertical = 2.dp))
            if (knows) Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                org.omarchy.music.Wrapped.DJ_KNOWS.forEach { (head, what) ->
                    Text(head, style = T.title, modifier = Modifier.padding(top = 6.dp))
                    Text(what, style = T.sub)
                }
            }
            if (d.fact.isNotEmpty()) Text(d.fact, style = T.sub.copy(color = C.accent))
            if (d.busy.isNotEmpty()) Text(d.busy, style = T.sub)
            // The DJ always plays from your whole library: your files, downloads and saved songs, and your playlists' songs
            Text("From your library", style = T.sub)
            Box {
                var menu by remember { mutableStateOf(false) }
                Pill((if (Music.djNew) "Include new songs" else "Only my library") + "  ▾", quiet = true) { menu = true }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    listOf(false to "Only my library", true to "Include new songs").forEach { (on, label) ->
                        DropdownMenuItem(text = { Text((if (Music.djNew == on) "✓  " else "     ") + label, style = T.body) },
                            onClick = { menu = false; Music.chooseDjNew(on) })
                    }
                }
            }
            if (org.omarchy.music.Voice.canSpeak) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip(if (Music.djVoice) "Voice on: the DJ talks between sets" else "Voice off: the DJ's lines show only", Music.djVoice) {
                    Music.chooseDjVoice(!Music.djVoice) }
                if (Music.djTalking) Chip("Skip the talk", false) { Music.djHush(); Music.togglePause() }
            }
            // (8.4, the owner's) after a question, a beep and a few seconds to answer out loud, the app staying where it is
            if (org.omarchy.music.Voice.canSpeak && Music.djVoice) {
                var answer by remember { mutableStateOf(org.omarchy.music.DjDirector.djAnswer) }
                // (the phone: the microphone kept ready while the DJ plays, started now, while the app is on screen)
                LaunchedEffect(d.on, answer) {
                    org.omarchy.music.DjDirector.djMicSync()
                    if (answer) runCatching { org.omarchy.music.Voice.prepareListening() }   // Linux: the listening model, fetched ahead
                }
                var sayAbout by remember { mutableStateOf(false) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Chip(if (answer) "Answer by voice: on (a beep after a question, then just talk)" else "Answer by voice: off", answer) {
                        answer = !answer; org.omarchy.music.DjDirector.chooseDjAnswer(answer) }
                    // (8.4.32, the owner's) everything you can say after the beep
                    InfoDot(false, "What you can say to the DJ") { sayAbout = true }
                }
                if (sayAbout) InfoDialog("What you can say to the DJ", org.omarchy.music.DjCommandRules.HELP, "") { sayAbout = false }
                // (8.4.32, the owner's) how often it asks what you'd like next
                if (answer) {
                    var every by remember { mutableStateOf(org.omarchy.music.Prefs.text(org.omarchy.music.DjCommandRules.EVERY_KEY).toIntOrNull()?.coerceIn(1, 3) ?: 1) }
                    var open by remember { mutableStateOf(false) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Asks what you'd like next: ", style = T.sub)
                        Box {
                            Chip(org.omarchy.music.DjCommandRules.everyName(every) + "  ▾", false) { open = true }
                            androidx.compose.material3.DropdownMenu(open, { open = false }, containerColor = C.light) {
                                for (n in org.omarchy.music.DjCommandRules.EVERY) androidx.compose.material3.DropdownMenuItem(
                                    text = { Text((if (n == every) "✓ " else "") + org.omarchy.music.DjCommandRules.everyName(n), style = T.body) },
                                    onClick = { every = n; open = false; org.omarchy.music.Prefs.setText(org.omarchy.music.DjCommandRules.EVERY_KEY, n.toString()) })
                            }
                        }
                    }
                }
            }
            // (8.4.35, the owner's) Command behavior: what you ask for by voice, next in the queue or played now
            Row(verticalAlignment = Alignment.CenterVertically) {
                var how by remember { mutableStateOf(org.omarchy.music.Prefs.text(org.omarchy.music.DjCommandRules.BEHAVIOR_KEY).ifBlank { "next" }) }
                var open by remember { mutableStateOf(false) }
                var about by remember { mutableStateOf(false) }
                Text("Command behaviors: ", style = T.sub)
                Box {
                    Chip(org.omarchy.music.DjCommandRules.behaviorName(how) + "  ▾", false) { open = true }
                    androidx.compose.material3.DropdownMenu(open, { open = false }, containerColor = C.light) {
                        for (b in org.omarchy.music.DjCommandRules.BEHAVIORS) androidx.compose.material3.DropdownMenuItem(
                            text = { Text((if (b == how) "✓ " else "") + org.omarchy.music.DjCommandRules.behaviorName(b), style = T.body) },
                            onClick = { how = b; open = false; org.omarchy.music.Prefs.setText(org.omarchy.music.DjCommandRules.BEHAVIOR_KEY, b) })
                    }
                }
                InfoDot(false, "Command behaviors") { about = true }
                if (about) InfoDialog("Command behaviors", COMMAND_BEHAVIOR_INFO, "") { about = false }
            }
            // (8.4.54, the owner's) All commands: every command and every way to say it, word for word (the long list; the
            // Hands-free ⓘ below keeps the short one)
            Row(verticalAlignment = Alignment.CenterVertically) {
                var allAbout by remember { mutableStateOf(false) }
                Text("All commands", style = T.sub)
                InfoDot(false, "All commands") { allAbout = true }
                if (allAbout) InfoDialog("All commands: every way to say them", org.omarchy.music.VoiceCommandRules.ALL_HELP, "") { allAbout = false }
            }
            // (8.4.33, the owner's) Hands-free: "Hey DJ" / "Hey Radon" anywhere in the app, with its ⓘ (every command)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                var free by remember { mutableStateOf(org.omarchy.music.WakeWord.on) }
                var about by remember { mutableStateOf(false) }
                val askMic = rememberPermission { ok -> if (ok) { free = true; org.omarchy.music.WakeWord.choose(true) } }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Chip(if (free) "✓ Hands-free: say “Hey DJ, listen”" else "Hands-free: off", free) {
                        if (!free && !hasPermission(Perm.MIC)) askMic.launch(Perm.MIC)
                        else { free = !free; org.omarchy.music.WakeWord.choose(free) }
                    }
                    InfoDot(false, "Hands-free: everything you can say") { about = true }
                }
                if (free && org.omarchy.music.WakeWord.status.isNotEmpty()) Text(org.omarchy.music.WakeWord.status, style = T.sub)
                // (9.0, the owner's: "deactivate wake word listening… to save battery") Hands-free by the buttons only
                if (free) {
                    var only by remember { mutableStateOf(org.omarchy.music.WakeWord.buttonsOnly) }
                    var aboutOnly by remember { mutableStateOf(false) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Chip(if (only) "Wake word listening: off (buttons only, saves battery)" else "✓ Wake word listening: on", !only) {
                            only = !only; org.omarchy.music.WakeWord.chooseButtonsOnly(only) }
                        InfoDot(false, "Wake word listening") { aboutOnly = true }
                    }
                    if (aboutOnly) InfoDialog("Wake word listening", WAKE_LISTENING_INFO, "") { aboutOnly = false }
                }
                // (8.4.34, the owner's: "Is it possible to make it to where it doesn't make things a call?") the phone only:
                // Android lends an app a Bluetooth microphone only over the call link, so this chooses between them
                if (onPhone) {
                    var headset by remember { mutableStateOf(org.omarchy.music.Prefs.on(org.omarchy.music.WakeRules.HEADSET_MIC, true)) }
                    var aboutMic by remember { mutableStateOf(false) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Chip(if (headset) "✓ Hear me through the headphones' or car's mic" else "Hear me through the phone's mic", headset) {
                            headset = !headset; org.omarchy.music.Prefs.set(org.omarchy.music.WakeRules.HEADSET_MIC, headset) }
                        InfoDot(false, "Which microphone") { aboutMic = true }
                    }
                    if (aboutMic) InfoDialog("Which microphone", HEADSET_MIC_INFO, "") { aboutMic = false }
                }
                if (about) InfoDialog("Hands-free: everything you can say", org.omarchy.music.VoiceCommandRules.HELP, "") { about = false }
            }
            // (8.4.5, the owner's) Mood sets: a tick to leave them out of the DJ (moods are in beta), with its ⓘ
            Row(verticalAlignment = Alignment.CenterVertically) {
                var moodSets by remember { mutableStateOf(org.omarchy.music.Dj.moodSetsOn) }
                var about by remember { mutableStateOf(false) }
                Chip(if (moodSets) "✓ Mood sets: on" else "Mood sets: off", moodSets) {
                    moodSets = !moodSets; org.omarchy.music.Prefs.set(org.omarchy.music.Dj.MOOD_SETS_KEY, moodSets) }
                InfoDot(false, "Mood sets") { about = true }
                if (about) InfoDialog("Mood sets", MOOD_SETS_INFO, "") { about = false }
            }
            // (8.4.42, the owner's) What songs are about: a switch to have the DJ stop telling you, with its ⓘ
            Row(verticalAlignment = Alignment.CenterVertically) {
                var songAbout by remember { mutableStateOf(org.omarchy.music.Dj.songAboutOn) }
                var about by remember { mutableStateOf(false) }
                Chip(if (songAbout) "✓ What songs are about: on" else "What songs are about: off", songAbout) {
                    songAbout = !songAbout; org.omarchy.music.Prefs.set(org.omarchy.music.Dj.SONG_ABOUT_KEY, songAbout) }
                InfoDot(false, "What songs are about") { about = true }
                if (about) InfoDialog("What songs are about", SONG_ABOUT_INFO, "") { about = false }
            }
            // The DJ's voice (ui/DjVoice.kt)
            DjVoiceLines(ui)
            // (8.4, the owner's) everything the DJ looks at, and what puts a song in each set
            InfoRow("What the DJ looks at", org.omarchy.music.MoodGuideRules.dj())
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (d.on) {
                    Pill("↻  Switch it up") { Music.djSwitch() }
                    Pill("Stop the DJ", quiet = true) { Music.djStop() }
                } else Pill("▶  Start the DJ") { Music.djStart() }
            }
            // (8.4, the owner's) the hidden button: few would ever find it otherwise
            // (8.4.34, the owner's) Pause then Next is "Hey DJ"
            Text("Tip: no need to say \"Hey DJ, listen\". Pause the music (with your headphones, the car's buttons, the lock screen or " +
                "the keyboard's media keys), then press Next" + (if (onPhone) " (or, playing, press Next then Previous within 2 seconds on your headphones or the steering wheel: nothing is skipped)" else "") + ": a beep, and the DJ listens, through your headphones' microphone if " +
                "they have one. Say \"skip set\", \"give me a happy set\" or anything else. While playing, Next skips one song as usual. " +
                "Add \"and keep listening\" to go on to another command, or say \"multi-queue\" and name as many songs as you like, then \"stop listening\".",
                style = T.sub)
            Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).border(1.dp, C.line).background(C.fg.copy(alpha = 0.04f)).padding(horizontal = 10.dp, vertical = 10.dp)) {
                if (ask.isEmpty()) Text("Ask the DJ: something chill, 2010s, house, Daft Punk…", style = T.body.copy(color = C.muted), maxLines = 1)
                BasicTextField(ask, setAsk, singleLine = true, textStyle = T.body, cursorBrush = SolidColor(C.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        if (ask.isNotBlank()) { focus.clearFocus(); Music.djAskBox(ask); setAsk("") }
                    }),
                    modifier = Modifier.fillMaxWidth().typing())
            }
            MicButton { said -> focus.clearFocus(); Music.djAskBox(said); setAsk("") }   // ask out loud, like Spotify's DJ
            }
        }
    }
    if (!d.on) return
    val q = Music.shownQueue()
    val coming = (maxOf(0, Music.shownIndex()) until q.size).filter { q[it].dj > 0 }
    if (coming.isEmpty()) return
    item { Section("FROM THE DJ") }
    items(coming.size, key = { "dj${coming[it]}" }) { j ->
        val i = coming[j]
        TrackRow(q[i], RowPlace(q, i, "queue", queueIndex = i), ui, Dj.kindName(d.kinds[q[i].dj.toString()]) ?: "") { Music.playIndex(i) }
    }
}

/** In the DJ's queue only (the DJ on and its song playing): what it said last, the set's category (this song's) and the
 *  stat it gave, as on the DJ tab. Nothing in any other queue. */
internal fun djQueueOn(): Boolean {
    val d = Music.shownDj()
    val q = Music.shownQueue(); val idx = Music.shownIndex()
    return d.on && idx in q.indices && q[idx].dj > 0
}

/** The category of a DJ song in the queue (Throwbacks, On repeat…), or "" for a song the DJ didn't pick. */
internal fun djKindOf(t: Track): String = if (t.dj > 0) Dj.kindName(Music.shownDj().kinds[t.dj.toString()]) ?: "" else ""

@Composable
internal fun DjQueueNote(text: Color = C.fg, soft: Color = C.muted, accent: Color = C.accent, modifier: Modifier = Modifier) {
    if (!djQueueOn()) return
    val d = Music.shownDj()
    val q = Music.shownQueue(); val idx = Music.shownIndex()
    val kind = djKindOf(q[idx]).ifEmpty { Dj.kindName(d.kind) ?: "" }
    Column(modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("DJ" + (if (kind.isNotEmpty()) " · ${kind.uppercase()}" else ""), style = T.section.copy(color = accent))
        if (d.line.isNotEmpty()) Text(d.line, style = T.title.copy(color = text))
        if (d.fact.isNotEmpty()) Text(d.fact, style = T.sub.copy(color = accent))
    }
}

/** (8.4.5, the owner's) The ⓘ beside the DJ's Mood sets switch. */
// (8.4.35, the owner's) the two command behaviors
internal const val COMMAND_BEHAVIOR_INFO = "What happens when you ask for something by voice (\"Hey DJ, listen\", or the buttons): a song, an album, " +
    "a playlist, a set, more by an artist.\n\n" +
    "Add next in the queue: it plays after the song that's on. Nothing is cut off.\n\n" +
    "Play now: it plays straight away. You stay in the queue you were in: once what you asked for is over, the queue " +
    "goes on where it was. In the DJ, once the set you asked for is over, the DJ's own list carries on.\n\n" +
    "Either way, \"add <song> next\" and \"add <song> to the end\" do just that, and \"skip set\" skips the DJ's set."
// (8.4.34, the owner's) why the headphones' or car's microphone is a call, and what the other choice is
internal const val WAKE_LISTENING_INFO = "On: the microphone is listened to all the time for \"Hey DJ, listen\".\n\n" +
    "Why it uses battery: playing music is light work for a device, and with the screen off it can mostly rest between " +
    "songs. Hearing for the wake words is not: a small speech model on the device has to go through the microphone's " +
    "sound every tenth of a second, for as long as Hands-free is on, screen off or not, music playing or not. That keeps " +
    "the processor working the whole time.\n\n" +
    "How big the difference is: this listening is the largest steady use of battery the app has with the screen off. " +
    "Over a day of music it can use several times what playing the music itself does, so switching it off is the single " +
    "biggest saving there is. (How much exactly depends on the device. While it's on, the app already skips the work " +
    "whenever the microphone hears silence, so it costs most with music or talk in the room.)\n\n" +
    "Off: nothing is listened to until you press a button. Hands-free stays on and works the same from there: a beep, " +
    "the DJ listens, and everything you can say is the same. Instead of saying \"Hey DJ, listen\":\n\n" +
    "• Pause, then press Next: in the app, on headphones, in the car, on a speaker or the lock screen (with " +
    "Hands-free on).\n" +
    "• Next, then Previous within two seconds: on headphones, in the car or on a speaker (not in the app, where you may " +
    "just be going forward and back through songs)."
internal const val HEADSET_MIC_INFO = "On: with Bluetooth headphones or a car connected, what you say after the beep (and voice search) " +
    "is heard through their microphone, which hears you best. Android lets an app use a Bluetooth microphone only as a call " +
    "(the same goes for Google's voice typing), so the car or headphones switch to a call for those few seconds and back. " +
    "The music is paused meanwhile, and paused and played once more after, so it never comes back silent.\n\n" +
    "With Ignore Bluetooth devices on, the ignored device's microphone is never used. Your headphones' is, while the car " +
    "stays connected for its maps: the app asks Android for theirs, which needs Nearby devices allowed (Settings › " +
    "Playback, under Ignore Bluetooth devices) and can take a few seconds longer before the beep. Phone calls may then go to " +
    "the headphones too, until the car connects again. With no headphones connected, or if they won't open theirs, the " +
    "phone's own microphone listens.\n\n" +
    "Off: the phone's own microphone, no call. Fine when the phone is near you (in a holder, in your hand).\n\n" +
    "\"Hey DJ, listen\" is always heard by the phone's own microphone. In a loud car, pause and press Next " +
    "instead: the music stops, so you're heard easily."
internal const val SONG_ABOUT_INFO = "Between songs, the DJ sometimes tells you what a song is about (\"This one's about " +
    "pushing through…\"), from the reading of its words.\n\nWant just the music? Turn this off and it stops. Everything " +
    "else the DJ says stays the same, and asked by voice (\"what's this song about?\") it still tells you. Turn it on again " +
    "whenever you like it."
internal const val MOOD_SETS_INFO = "Moods are in beta. Want their sets in the DJ? If not, turn this off.\n\n" +
    "Off, the DJ leaves out its mood sets (Happy songs, Calm songs…), the sets made from a song's mood (more of the same mood, " +
    "the opposite mood, a journey from one mood to another, the mood you played a year ago), and its mood turns (asking if you'd like a change). " +
    "It also says nothing about moods: not that a song is bittersweet, not how calm or lively it is, not which moods you play most. Ask it by voice what a song's mood is, and it still tells you. " +
    "Every other set plays as before. Turn it on again whenever the moods suit you."
