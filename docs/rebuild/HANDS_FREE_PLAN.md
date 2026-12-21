# Hands-free: "Hey DJ" and "Hey Radon" (plan, 21 Dec 2026)

The owner's idea: saying "Hey DJ" or "Hey Radon" anywhere in the app (My Music, a playlist, any queue,
the DJ) makes it listen for a command, so the app can be used while driving without touching the phone. Same on the
phone and the PC. Nothing here is built yet: this is the plan to agree on first.

## How it works

1. **Settings (DJ tab):** a switch, **Hey DJ / Hey Radon** (off until you turn it on). The owner's choice: two
   wake words, both always heard: **"Hey DJ"** and **"Hey Radon"**. Whatever the DJ says back is in the voice chosen in
   the DJ tab.
2. While music plays, the app listens for just those two. It understands no other words, sends nothing anywhere,
   and keeps nothing.
3. It hears the name: the music turns down, a beep, then about 8 seconds to say the command. Those few seconds are
   heard as the DJ's answers are now: on the phone by its own speech recognition, on Windows by Windows', on Linux by
   the listening model.
4. It does the command and the music comes back up.

Hearing the name uses a small model from the speech library the app already has (sherpa-onnx's keyword spotter).
It is downloaded once (about 15 MB) when you turn the switch on.

## The rules

- **In the DJ:** a set you ask for comes **after the song that's on finishes**, never cutting it off. That also gives
  it time to load, so nothing buffers. The DJ says what's coming.
- **Anywhere else (My Music, playlists, albums, any queue):** everything is **added to the queue you already have**,
  never replacing it, so the music never stops after one song and you never lose your queue.
  - A set, an album, an artist or a playlist goes **right after the song that's on**, and the rest of your queue
    follows it.
  - "**Play** <song> by <artist>" adds it next and skips to it.
  - "**Add** <song> by <artist> next" adds it after the song that's on.
  - Here the DJ doesn't talk. A short sound says it worked, and another says it didn't catch that.
- **No repeats:** any set, in the DJ or not, leaves out the songs played in your last 300, as the DJ does now. So a
  second Focus set brings other Focus songs.
- **The ⓘ in the DJ tab** lists every command and every set. It stresses that outside the DJ everything is always
  **added** to your queue.

## The commands (each can be said several ways)

Each command works anywhere unless it's under **Only in the DJ**.

`<song>`, `<artist>`, `<album>` and `<playlist>` are names you say.

### Playing and skipping
- Pause: "pause", "stop", "stop the music", "hold on"
- Play: "play", "resume", "keep going", "unpause"
- Next song: "skip", "next", "next song", "skip this"
- Back: "go back", "previous", "last song", "play that again"
- From the start: "restart", "start this song over", "from the top"
- Move in the song: "skip ahead 30 seconds", "go back 10 seconds"
- Volume: "louder", "turn it up", "volume up", "quieter", "turn it down", "volume 50"
- Sleep timer: "stop in 30 minutes", "sleep timer 20 minutes", "cancel the sleep timer"

### Songs, albums, artists, playlists
- Play a song now: "play <song> by <artist>"
- After the song that's on: "add <song> by <artist> next", "play <song> by <artist> next", "queue <song> by <artist>"
- At the end of the queue: "add <song> by <artist> to the end", "add <song> by <artist> to the queue later"
- An album: "play the album <album> by <artist>", "play <album> by <artist>, the album", "put on the album <album>"
- An artist: "play <artist>", "play songs by <artist>", "put on some <artist>"
- A playlist: "play my <playlist> playlist", "shuffle my <playlist> playlist", "play the playlist <playlist>"
- Your favorites: "play my favorites", "play my liked songs"; Listen later: "play my listen later"
- Songs like this one: "more like this", "play songs like this", "start a radio from this song"

### Sets (the DJ's kinds; in the DJ, after the song that's on; elsewhere, added next)
- A mood (Happy, Sad, Bittersweet, Romantic, Friendship, Dreamy, Focus, Calm, Groovy, Energetic): "give me a focus
  set", "play something happy", "I want something calm", "put on some energetic music", "something to work out to"
  (Focus), "something to relax to" (Calm), "something romantic"
- Your most played by an artist: "give me a set of my most played songs by <artist>", "my top <artist> songs",
  "play my most played <artist>", "my favorite songs by <artist>"
- Your most replayed (on repeat) by an artist: "my most replayed songs by <artist>", "the <artist> songs I put on
  repeat", "my most repeated <artist>"
- Your most played overall: "my most played songs", "play my top songs", "my all-time favorites"
- **What you've been listening to lately** (the owner's): "give me a set based on what I've been listening to
  recently", "play what I've been into lately", "my recent favorites", "what I've been playing this week"
- On repeat: "what I have on repeat", "my repeat songs this month"
- Throwbacks: "throwbacks", "play some old favorites", "songs I haven't heard in a while", "rediscover"
- A year ago: "what was I listening to a year ago", "a year ago today"
- Something new: "something new", "discover new music", "new songs like mine", "new releases"
- A decade or year: "play the 80s", "songs from 2015", "2000s music"
- A genre: "play some indie", "give me a rock set", "hip hop"
- Deep cuts: "deep cuts", "songs I rarely play"
- An artist spotlight: "spotlight <artist>"
- Never skipped: "songs I never skip"
- One-hit wonders, second chances, unreleased, streaks, night drive, tempo matched, songs about <thing>: each by its
  name, e.g. "night drive", "songs about summer"
- Mood journeys: "take me from calm to energetic", "build it up", "wind it down"
- The same mood as this: "more of this mood", "same mood, other artists"; the opposite: "the opposite of this"

### Only in the DJ (the ⓘ lists these apart from the rest)
- **Skip the set** (the owner's): "skip set", "skip this set", "next set", "new set". The rest of this set is left out
  and the next one starts now (the hands-free way to do what pausing and then pressing Next does).
- "switch it up", "something else" (a new kind of set now)
- "what set is this"
- "be quiet", "skip the talk"
- "stop the DJ" (the song that's on keeps playing)

### Anywhere
Everything else in this list works in the DJ and in any other queue (My Music, playlists, albums), each in the way
"The rules" above say: in the DJ, sets come after the song that's on; anywhere else, everything is added to your queue.
- "start the DJ", "DJ, take over" (the DJ starts after the song that's on)

### Asking about the music (spoken answer; in the DJ by the DJ, elsewhere in a short voice line, as you'll only use
these while listening)
- "what's playing", "what song is this", "who sings this"
- "what's next", "what's coming up"
- "what is this song about"
- "how many times have I played this"

### This song (the one playing: what its Options and Select offer that makes sense without looking)
Never deleting, and nothing that needs the screen (the tagger, the EQ, sharing, copying names).
- A playlist: "add this song to a playlist", "add this to a playlist". The DJ asks "Which playlist?", beeps, and you
  say its name. Or say it at once: "add this to my <playlist> playlist", "put this song in <playlist>".
- Favorites: "like this song", "add this to my favorites", "favorite this"; "unfavorite this", "remove this from my
  favorites"
- Listen later: "save this for later", "add this to listen later"
- My Library (a streamed song): "add this to my library", "keep this one"
- Download it (a streamed song): "download this song"
- The artist's new releases: "follow this artist", "follow <artist>"
- More or less like it: "more like this" (autoplay and the DJ bring songs like it more), "less like this"
- Not for autoplay, radios or the DJ: "never play this again", "don't play this in the DJ", "I don't like this"
  (and it's skipped)
- Its moods:
  - "the mood is right", "that mood is right"
  - "the mood is wrong", "wrong mood" (queued as a mood edit)
  - "this isn't a happy song", "not happy" (Not this mood, for any of the ten moods)
- The correction queues:
  - "queue a mood edit", "add this to the mood queue", "fix this song's mood later"
  - "queue a lyrics edit", "the lyrics are wrong", "fix the lyrics later"
  - "queue a clean version", "I want the clean version", "swap this for the explicit version", "queue an
    explicit/clean change"
  - "queue a cut", "this song needs cutting", "there's a hidden track in this"
  - "queue a colour correction", "the colours are wrong on this"
- Soundtracks: "mark this as a soundtrack", "this is a soundtrack"; "this isn't a soundtrack"
- Its album: "play this album" (after the song that's on, as with any album)
- Song radio: "start a radio from this song", "play songs like this"

### The queue
- Shuffle: "shuffle on", "turn shuffle on", "shuffle off", "turn shuffle off"
- **Reshuffle** (the owner's): "reshuffle", "shuffle again", "mix it up". The songs still to come are shuffled again,
  with the ones that already played put back in among them, so a song you liked earlier can come round again later.
  The song that's on keeps playing.
- Repeat: "set repeat", "repeat on", "repeat all" (the whole queue); "set repeat one", "repeat this song", "repeat
  one"; "turn repeat off", "repeat off", "stop repeating"
- "clear what's coming up" is left out on purpose: it would lose your queue.

## What it can't do, plainly

- **The microphone stays on** while it listens for the name. On the phone, Android shows its microphone dot and a
  quiet notification while it does, and it uses a little more battery. It stops during a call or when another app
  uses the microphone (Google Assistant, Maps voice), and listens again after.
- **Loud music in the car** can drown out your voice. Speak up when you say the name. Once it hears the name, the
  music turns down for the command.
- **"Hey DJ" is short:** two-syllable wake words are heard a little less surely than longer ones, so if "Hey DJ"
  is sometimes missed, "Hey Radon" is the surer one.
- **Linux** hears the command with the listening model (about 100 MB, the one auto-sync uses), as the DJ's answers
  do now.

## How it would be built

1. The commands: one shared part that turns what you said into what to do, with tests for every way of saying each
   command. Same on phone and PC.
2. The rules above for the DJ and for other queues (added to the queue, after the song that's on, no repeats from
   the last 300).
3. Listening for the name (phone and PC), the DJ tab's switch and name box, and the ⓘ with every command.
4. Tested at each step; then a candidate build to try in the car before any release.

## Built (8.4.33)

- Parser: `shared/VoiceCommandRules.kt` (tests: `VoiceCommandRulesTest`); replies: `shared/VoiceReplyRules.kt`.
- Doing it: `core/common/VoiceCommands.kt`; the DJ side (`DjDirector.djSetAfter`, `voiceSay`, `voiceAsk`, `voiceListen`,
  `djStart(afterSong = true)`), the two artist sets in `Dj.kt` (`mostplayedby:`, `loopsby:`).
- Wake words: `shared/WakeRules.kt` (the phrases in the model's word pieces), `core/common/WakeWord.kt`, and each
  platform's `WakeListen.kt` (the microphone). Model: sherpa-onnx KWS zipformer gigaspeech 3.3M (about 18 MB, fetched once).
- Tested with clips of two natural voices (Piper lessac and ryan): 7 of 8 wake phrases heard and none of 12 look-alikes;
  with noise 10 dB under the voice, 5 of 8 (threshold 0.08, score 2.5), still none of the look-alikes.

What's not the same as asked, and why:
- **Wait for the beep.** The wake word and the command can't be said in one breath: the command is heard by the
  phone's (or Windows', or Linux's offline) speech recognition, which starts after the beep. The ⓘ says so.
- **Loud music near the microphone** makes the wake words heard less often (above).
- **"Radon"** is a word the small model hardly knows; it's listened for by the spellings it actually hears for it
  ("why raid on"), which worked in tests but may need trying.
