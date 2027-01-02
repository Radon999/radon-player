# The owner's mood examples (for tuning the mood rules)

The owner's own labels, given in December 2026 to make the moods right. Each song lists every mood the owner says
it has. The rules (`MoodRules.kt`, the AI prompt in `Moods.kt`, `LyricsMood.kt`) are tuned and tested against
these. Lyrics are described, not copied.

## What each mood is (the owner's words, shortened)

- **Never together:** Happy and Sad. Bittersweet is never Happy or Sad. Calm and Energetic never. Groovy is never
  Calm or Energetic (it replaces both). Everything else can mix: a Happy song can also be Calm, Energetic, Dreamy,
  Focus or Romantic. A label in one mood never rules out the others.
- **Most important** (they can't merge): Happy, Sad, Energetic, Calm, Bittersweet, Groovy. The rest (Dreamy,
  Focus, Romantic) are added on top by the rules.
- **Happy:** mostly sound, lyrics matter too. Upbeat, happy sound and happy themes (feeling good, sunshine, taking
  it easy, being yourself, pushing past bad times and being fine). Lyrics that mention troubles can still be Happy
  when the song is about getting past them on an upbeat sound (No Faker, Livin Alright): not Sad, not Bittersweet.
  Happy songs are often Calm (they "thrive when calm") and often Energetic.
- **Energetic:** sound only; lyrics almost don't matter. Upbeat, loud or heavy (metal), electronic, dubstep.
- **Calm:** sound only. A calm song can be happy, sad, romantic: the words say little.
- **Romantic:** lyrics only. The sound says nothing about it. Judge the words' meaning, not keywords.
- **Dreamy:** mostly sound (floating, hazy; most Beach House). Rarely the words: poetic, metaphorical lyrics.
- **Sad:** mostly lyrics, sound plays a part. **Never Energetic**: sad words on an energetic sound are Bittersweet.
  People playing Sad want calm, slow, sad songs. Best example: Exhausted.
- **Bittersweet:** sad words on a fuller, livelier, glad-sounding song, or a song both ways at once. Best example:
  Migraine (twenty one pilots); All Alone a perfect one.
- **Groovy:** sound only. Calm and energetic in one song: calm verses and a big chorus, energetic then calm, builds
  or both at once. A song mostly one way with a short burst of the other stays in that one: **Bending Hectic (The Smile) is Calm**, not Groovy (a little energy near the end), and Backbone is Energetic (a few soft breaks).
- **Focus:** workout music: gets you up and moving, energetic, confident, uplifting, picks you up even in a bad mood,
  and words about pushing forward, feeling unstoppable. Words alone never make Focus: it must sound energetic.
  Focus songs are usually Energetic too, and that's fine.

## Happy (10)

| Song | Artist | Moods / notes |
|---|---|---|
| Shine On Top | Surfaces | Happy, Energetic. Upbeat, dance-worthy, uplifting words (cruising, keep your shine). The owner's favourite Happy song. |
| Sunday Best | Surfaces | Happy. Classic feel-good song. |
| Good Day | Surfaces | Happy. Lazy sunny day outside, love. |
| The Porch Song | Surfaces | Happy, **Calm**: one of the owner's calmest songs. Living at your own pace. The app measured it as loud (-8.7 dB, a modern master) and fast (157 bpm, likely the tempo counted double, ~78), so it came out Energetic: Calm must not lean on loudness and a doubled tempo. |
| Livin Alright | Surfaces (& Kota the Friend) | Happy. Lists troubles, yet still living all right. |
| It Comes Back to You | Imagine Dragons | Happy, Calm. Relaxing beat, humming chorus; a touch bittersweet in a verse but Happy overall. |
| No Faker | mxmtoon | Happy, upbeat. Sounds sad on paper (people who don't care) but it's about moving past them: never Sad or Bittersweet. |
| You Can Be You | Saint Motel | Happy, upbeat. Hold on to hope, be anything. |
| GOOD TIME | Niko Moon | Happy. Campfire, problems disappear. |
| Find My Way | khai dreams (& Atwood) | Happy. Hope, faith, reinvented, sunsets. |

Cut by the owner: Bon Iver (mxmtoon) is more Bittersweet than Happy.

How the rules did (PC data, December rules before 8.4.3): Happy on 8 of 10. Missed: It Comes Back to You (Sad),
Find My Way (only Focus). Wrongly added: Focus on 5 (Shine On Top, Sunday Best, Livin Alright, You Can Be You,
Find My Way), Energetic on The Porch Song (should be Calm).

## Energetic (10)

Most energetic first; 6 to 10 are less wild but still Energetic.

| Song | Artist | Notes |
|---|---|---|
| Backbone | DROELOE (& Nevve) | Energetic **and Focus**: grow a backbone, respect yourself; a confidence-boosting electronic song with few words. |
| Turbo Killer | Carpenter Brut | Nearly all Carpenter Brut is Energetic. |
| Wake Up the President | Carpenter Brut | |
| Leather Temple | Carpenter Brut | |
| Alone | Marshmello | |
| Next Semester | twenty one pilots | Energetic, **Bittersweet** in words and sound: about wanting to end it, then starting fresh and keeping going. |
| Bleed It Out | half•alive | |
| Self-Serving Human Being | Last Dinosaurs | Energetic, **Bittersweet**: sad themes (the world used to seem better), but the sound makes it hard to be sad. |
| Patience | Bad Suns | |
| Move | Castlecomer | **Not Groovy**: sounds calm in places but is energetic throughout. |

How the rules did: Energetic on 9 of 10. Missed: Backbone (only Focus). Sad next to Energetic on Next Semester and
Self-Serving Human Being, which the owner's rule forbids (Sad is never Energetic: such songs are Bittersweet).

**Tempo counted double (to do in 8.4.3):** every song's tempo is checked at scan time: when half the counted tempo
fits the beat nearly as well, the slower one is taken (The Porch Song: 157 → ~78). Calm and Energetic never hang on
the tempo alone, nor on how loud the file is mastered.

**Merged moods:** Groovy only when calm and energetic really share the song; a song overwhelmingly calm or
energetic goes there (Move). The same for Bittersweet: a song overwhelmingly happy or sad goes to Happy or Sad.

**Mood list (to do in 8.4.3):** a short line under each mood's name saying what puts a song there, e.g.
Bittersweet "happy and sad at once", Groovy "calm and energetic in one song", Focus "workout music and confidence
boosters".

## Calm (10)

| Song | Artist | Notes |
|---|---|---|
| Decks Dark | Radiohead | Calm and **Sad** (that part was right), very relaxing; sad words. Louder near the end but not Groovy. One of the owner's favourites. |
| Real Love (iTunes Session) | Beach House | Calm, very relaxing. |
| Low | Surfaces | Calm, Sad. Nearly Groovy (a bit energetic at times) but just Calm. |
| Lavaicerink | Cavetown | Calm. |
| bon iver (acoustic) | mxmtoon | Calm: the perfect example; around 2:10 it slows right down. The original (Bon Iver) leans Groovy. Acoustic songs are often Calm, not always. |
| Alone | Surfaces | Calm. |
| The Way | Surfaces | Calm. |
| Be Alright | Surfaces | Calm. |
| warm glow | Hippo Campus | Calm. |
| Drive | Imagine Dragons | Calm: the owner's favourite. Picks up very slightly in places, but calm and slow throughout. |

How the rules did: **Calm on 0 of 10.** Decks Dark came out Energetic and Sad; Drive came out Focus; the rest
Romantic, Dreamy, Sad or Bittersweet without Calm.

**What tells Calm from Energetic in the measurements** (the 10 Calm + The Porch Song against the 10 Energetic):
- Brightness: Calm 788 to 1,666; Energetic 1,853 to 3,262. No overlap: the clearest clue.
- Loudness: Calm -8.6 to -12 dB; Energetic -4.5 to -7.5 (Backbone -10.2 the one exception).
- Onsets (how busy): Calm mostly 3.1 to 4.7; Energetic 4.4 to 6.4.
- Tempo and beat strength: no help at all (Calm songs from 75 to 157 BPM, beats 0.13 to 0.65).
So Calm and Energetic lean on brightness, then loudness and busyness, and hardly on tempo.

## Groovy (10)

| Song | Artist | Notes |
|---|---|---|
| Ride or Die | Hippo Campus | Builds: calm, then drums, then mostly energetic by the end. |
| Separator | Radiohead | Builds: keeps adding sounds, louder and livelier until it bursts at the end. Songs that build like this are often Groovy (not always). |
| On the Sea | Beach House | Builds and explodes, then calm again. Also Dreamy. |
| Daisies | Guardin | Both at once, perfectly half and half all the way through: chill with a bump. |
| Cough Syrup | Young the Giant | Both at once: very calming and very energetic throughout. |
| On Melancholy Hill | Gorillaz | Both at once: extremely calming, makes you want to move. One of the best examples. |
| Infotain Me | Ochre | Both at once, instrumental electronic: the best example of all. |
| Stay | Surfaces | Both at once: bumping bass, but calm, like a beach. |
| Summer | Imagine Dragons | Both at once: lots of movement, still calming. |
| Danny's Den | Castlecomer | Both at once: very calming and very energetic. A top-10 favourite. |

How the rules did: no Groovy mood yet. They gave Romantic, Energetic, Focus, Sad, Bittersweet, Dreamy.

**What the measurements show** (8 of these have sound data in the PC file; Daisies and Danny's Den don't):
Groovy songs are **quiet like Calm** (-8.1 to -11.5 dB) **but move like Energetic**: bright like an energetic song
(Ride or Die 2,010, On Melancholy Hill 2,181, Cough Syrup 1,835, Summer 1,857, Stay 1,712) or busy like one
(Infotain Me 6.2 hits a second, Separator 5.4). No Calm example has either (brightness at most 1,666, busyness at most
4.7). The builders (On the Sea, Separator, Ride or Die) show it over time, which the 8.4 part-by-part hearing measures.
A first rule: quiet like Calm, and bright or busy like Energetic, or calm parts and energetic parts in one song.
The one Energetic example it would catch wrongly is Backbone (quiet for an energetic song, -10.2 dB).

**Mixed mood lists (to do in 8.4.3):** under the moods, after a line, six lists that only put moods' songs together
(not new moods): Happy + Bittersweet, Sad + Bittersweet, Happy + Bittersweet + Sad, Energetic + Groovy,
Calm + Groovy, Calm + Energetic + Groovy.

## Mostly one way, with a burst of the other (not Groovy)

| Song | Artist | Mood | Share |
|---|---|---|---|
| Bending Hectic | The Smile | Calm | Calm about 80%, a little energy near the end. |
| Backbone | DROELOE | Energetic | A few soft breaks. |
| Ghost Story | Coldplay | Energetic | About 80% energetic: calm parts that burst. |
| Let Down | Radiohead | Calm | About 75% calm; energetic near the end, then slows again. |
| Breakfast | half•alive | Calm | About 90% calm; builds from about 2:20, not enough to be Energetic. |
| Champion of the World | Coldplay | Calm (and Bittersweet, from earlier) | About 75% calm; livelier from about 2:46. |
| Bubbles | Hippo Campus | Calm | One of the calmest; a 20-second burst at about 1:23, then calm again. |

**The line:** a song that is about 75% or more one way goes to that one; Groovy only when the two really share the
song (a build that ends mostly energetic, like Ride or Die and Separator), or both at once all the way through.

## Romantic (10)

| Song | Artist | Notes |
|---|---|---|
| Ride or Die | Hippo Campus | Romantic (and Groovy). Sad themes, too energetic for Sad. |
| Golden | Hippo Campus | Romantic: wanting to change for someone. The app's lyrics have "Naomi" for "why is it I want to"; the owner leaves it. |
| Violet | Bad Suns | Romantic: memories of kissing by the shore, "all I want is you". |
| Basic | Sigrid | Romantic: one of the owner's favourite love songs; nervous, long-distance love. |
| Sanctuary | Joji | Romantic: "you're the one", sincerity. One of the best lines. |
| All I Need | Radiohead | Romantic, **Sad, Calm, Dreamy**: about 75% calm, energetic only at the very end, so Calm (and so Sad is allowed). |
| Weird Fishes/Arpeggi | Radiohead | Romantic: crazy not to follow where you lead. |
| Budapest | George Ezra | Romantic: I'd leave it all for you. |
| Army of One | Coldplay | Romantic: around the world looking for you, fight for you. **Not Focus.** |
| Stay | Surfaces | Romantic (and Groovy): asking someone not to leave. |

How the rules did: **Romantic on 10 of 10.** Other moods to check later: All I Need also got Sad, Energetic and
Dreamy; Army of One got Focus (wrong, from the old readings).

**Mood guide (to do in 8.4.3):** in the moods' ⓘ text: Energetic still holds songs about 75% energetic and 25% calm
(calm parts, but mostly energetic); Calm still holds songs with energetic bursts if they're mostly calm (about 75%);
Groovy takes songs about half and half, or that don't reach 75% either way.

## Dreamy (11)

Mostly Beach House, the most Dreamy artist.

| Song | Artist | Notes |
|---|---|---|
| On the Sea | Beach House | Dreamy (and Groovy): euphoric and dreamy towards the end. |
| Lemon Glow | Beach House | Dreamy. |
| Holy Dances | Beach House | Dreamy. |
| Finale | Beach House | Dreamy. |
| Wishes | Beach House | Dreamy. |
| Bubbles | Hippo Campus | Dreamy (and Calm). |
| On Melancholy Hill | Gorillaz | Dreamy (and Groovy). |
| Die For You | Joji | Dreamy. |
| SLOW DANCING IN THE DARK | Joji | Dreamy. |
| So Good | Forrest (feat. Khai Dreams) | Dreamy. |
| dream of you | mxmtoon | Dreamy. |

How the rules did: **Dreamy on 4 of 11** (On the Sea, Lemon Glow, Die For You, dream of you). Missed Finale,
Bubbles (came out Energetic), Wishes (came out Happy only), Holy Dances (Sad), On Melancholy Hill, SLOW DANCING IN THE
DARK. On Finale, Wishes, Holy Dances and On Melancholy Hill the lyric reading's top score already *was* Dreamy
(0.7 to 0.8), but the Dreamy gate (8.4.1) threw it out because the songs weren't quiet enough. Dreamy's haze (echo,
washed-out sound) isn't something the sound measurements capture yet, so the reading's Dreamy, when it's the top
score, should be trusted.

## Sad (10)

What the words are about, in short (the owner gave lines from each).

| Song | Artist | Notes |
|---|---|---|
| SLOW DANCING IN THE DARK | Joji | Sad: can't compete, she should be with him. More calm than energetic (livelier near the end). |
| Die For You | Joji | Sad, Romantic, Dreamy: can't sleep without her, she's happy without me, I'd die for you. |
| YEAH RIGHT | Joji | Sad: partying, she doesn't care if I die, never gonna be together. Some bump, under 75% energetic; maybe Groovy. |
| XNXX | Joji | Sad: can't hear her voice, won't be around her, alone. Maybe Groovy. |
| Afterthought | Joji (& BENEE) | Sad, more Calm: wishing I'd been different, a year apart, you don't want me. |
| On the Sea | Beach House | Sad (and Dreamy, Groovy): bodies stopped, spirit leaving, only a moment left. |
| Sparks | Coldplay | Sad, words a little bittersweet: I was wrong, I won't let you down, I cry. |
| Sharpener | Cavetown | Sad: the most devastating in words and sound (self-harm, shame, pills, being called selfish). |
| Slipping Lately | Cavetown | Sad, probably Groovy: slipping, condition critical, "attention seeking". (The file is named "Sliipping Lately", a typo.) |
| Dear | Cavetown | Sad: everyone has a thing that brings tears; screaming inside, but I don't want to die. |

Out of the list: **Become** (Beach House) is Romantic and Dreamy (the rules got that right). **Hug All Ur Friends**
(Cavetown) is **Bittersweet**, not Sad: sad words alongside good ones (be kinder, spend time with your friends),
on a sound that is sad. So Bittersweet also covers sad-sounding songs with hopeful, kind words, not only sad words
on glad music.

**Sad and Groovy may go together** (the owner is fine with it); Sad is only never Energetic.

How the rules did: **Sad on 4 of 10 listed in the file** (SLOW DANCING IN THE DARK, On the Sea, Sharpener, Dear).
Afterthought, XNXX and YEAH RIGHT came out Energetic; Die For You Romantic/Dreamy without Sad; Sparks Romantic/Energetic.

Why the Joji songs failed: they're mastered extremely loud (XNXX -2.7 dB, YEAH RIGHT -5.5, Afterthought -5.7, louder
than Turbo Killer at -4.5 in two cases) yet very dark (brightness 838 to 1,183, darker than every Energetic example).
The rules read the loudness as energy, so Sad was blocked. Brightness again tells the truth; loudness must count for
little.

## Groovy, second list (10)

| Song | Artist | Rules gave | Measured (whole song) |
|---|---|---|---|
| Bambi | Hippo Campus | Energetic, Sad | loud like Energetic (-6.1), dark like Calm (1,644) |
| Graveyard Whistling | Nothing But Thieves | Focus | calm-like, changes a lot (6.0) |
| Dust In Your Pocket | Glass Animals | Dreamy, Sad | calm-like, changes a lot (6.6) |
| Clocks | Coldplay | Energetic, Sad | calm-like brightness, strong driving beat (0.66) |
| you get so alone sometimes | HOAX | Sad | not heard yet |
| Shade | Dirty Heads | Energetic, Happy, Romantic | **like an Energetic song** (-6.9, 2,116, 5.3) |
| Your New Favorite Song | Wallows | Romantic, Sad | loud like Energetic (-6.2), dark like Calm (1,544) |
| Under the Water | Dirty Heads | Romantic, Energetic, Happy | **like an Energetic song** (-6.8, 2,283) |
| LOW KEY | Forrest Frank | Happy, Energetic | quiet-ish (-8.1), bright and busy (1,803, 5.1) |
| It's Ok | Imagine Dragons | **Happy**, Energetic (the owner: "a very happy song, not sad") | (to check) |

**What Groovy is in the measurements:** the calm signs and the energetic signs disagree, at once or across the song:
quiet but bright or busy (first list, LOW KEY); loud but dark (Bambi, Your New Favorite Song); a driving beat on a
calm sound (Clocks); or a lot of change (builds: Separator, Graveyard Whistling, Dust In Your Pocket). Shade and Under
the Water measure exactly like Energetic songs over the whole song: only the part-by-part hearing (8.4) and the
"relaxed" feel can tell them; the AI reading of the song (it knows many songs) may help there.

## Your own picks (done in 8.4.3)

The PC shows "You picked these in the Tagger" on songs the owner never touched (e.g. Sliipping Lately: Calm, Happy,
Sad, Dreamy, which even breaks Happy-with-Sad). They came from Tags match before 8.4.2, which marked file moods as
yours. A pick is never changed by a scan, so these would freeze wrong moods through the rescan.

- On updating to 8.4.3, every pick so far stops being permanent (one time, both devices): the scan may change all of them.
- From then on, wherever you choose moods yourself (Tagger, Not this mood, Mood quiz, Check these), the app asks
  whether to keep that choice for good (the scan never changes it) or let the scan change it later.
- Done: picks not kept for good stay until a rescan, a reset or Moods match (`MoodEntry.soft`); kept for good is
  `picked`. The choice is "Keep it for good?" beside each place (Not this mood asks right after).

## A seek bar on every preview (done in 8.4.3)

Wherever a song can be previewed with a play button (Check these, the Mood quiz, Discovery and every other place),
a seek bar under it while it plays, to skip through the song (to tell Groovy: calm and energetic parts) without
hearing all of it. The previews play through the main player, so one shared seek bar fits them all. Phone and PC.
Done (`PreviewSeek`): Check these, the Mood quiz, the Tagger, the queued edits (moods, lyrics, cuts, colours, clean/
explicit: your copy), Duplicates. The clean/explicit queue's "Found version" plays in a player of its own: no bar there.
Discovery has no song previews of its own (its songs play in the main player, with the Now playing seek bar).

## Earlier labels (December 2026)

- **Bittersweet:** Back to Zero, Good Things Fall Apart, She Calls Me Back, Stung, High Five, Conversations (+Energetic),
  Worry, Only Friend, Migraine, Adam's Song, Addict With A Pen, The Run and Go, Vanilla Twilight, Shirtsleeves, Mess,
  All Alone, The World's Not Out To Get Me, Ghost Adventure Spirit Orb, Black Star, Miracle Man; from the Sad
  review: Zero, Morph, Leave Me Alone (+Energetic), Slipping Away, Lucid Dreams; from the Focus review: Living In
  Another World, Blood On The Hospital Floor (+Energetic), Champion of the World, Higher Ground, Yellow Brick Road (+Calm).
- **Sad:** Exhausted (best), I Need a Doctor, Feel Alone, Growing Sideways (+Calm), Taking Care of Things (+Calm),
  It's U (+Calm), The Karate Kid (+Calm; friendship, not Romantic).
- **Focus:** Don't Forget Where You Came From, Eyes Closed, Kings, Whatever It Takes, #1, Wake Up (Imagine Dragons),
  Believer, Power (Ren), Can't Sleep (K.Flay), Still Feel (half•alive), Do You Feel Me (Oliver Tree; the sound
  matters), I'm Gonna Be (Post Malone), Lone Wolf Hysteria ($uicideboy$; the sound matters).
- **Not Focus:** The Outside (more Happy), Nothing Left To Say / Rocks (Sad / Happy medley), Number One (Romantic,
  Happy, Energetic), and the Bittersweet ones above.
- **Calm:** Beautifully Human (+Romantic), 1, 2 acoustic (+Dreamy, Romantic; the other version is Energetic instead).
- **Dreamy:** Gooey, Some Things Last a Long Time (+Calm, Sad, Romantic), 1, 2, Black Mambo (sound and poetic words).
  Not Dreamy: Your Needs My Needs, Netflix Trip, The Karate Kid.
- **Groovy (candidates):** Death and All His Friends, Gooey, Black Mambo, Your Needs My
  Needs, Monoco (+Happy), Funk Odyssey (+Happy), A Fifth of Beethoven (+Happy), Daydream - Wetdream - Nightmare,
  Netflix Trip.

# 8.4.4 review of the 8.4.3 scan (15 December 2026, the owner)

Read from the PC's scan in progress. Dreamy, Focus, soundtracks and the Cavetown Bittersweet ones are done in 8.4.4.
**Still to do:** Sad, Calm, Groovy, Energetic and Happy need the new whole-song sound measurements: tune them on the
PC's moods.json (`%APPDATA%\Radon Player\moods.json`; it holds file paths, never commit it) against these lists.
Soundtracks: only Happy, Sad, Bittersweet, Calm, Groovy or Energetic (never Focus, Dreamy, Romantic); a calm one labelled Sad is acceptable.
Silly Girl: right in Calm and in Sad (loud, still right).

### Groovy (owner, 15 Dec, from the 8.4.3 scan in progress)
- Right: Beautiful Day (Surfaces), Listerine (Hippo Campus), 5 (HOAX)
- Wrong, Energetic: Backdrifts (Radiohead), All Alone (fun.), Girl (Jukebox the Ghost), Thunder (Imagine Dragons), Bullet in a Gun (Imagine Dragons), 777 (Joji), Broken Machine
- Wrong, Calm: Afterthought (Joji)
### Sad (owner)
- Right: SAD! (XXXTentacion), Silly Girl (loud, still right), They Don't Know You Like I Do, Meta Commentary 2023, Black Car, Wellness
- Wrong (sad words, lively/upbeat sound): Mama's Gun (Glass Animals), 2Young (Stop Light Observations, very upbeat), Nitrous (Joji), A Thousand Bad Times (Post Malone), 10 Feet (Juice WRLD), Alien Boy (Oliver Tree, upbeat sound and words)
- Soundtracks (Rayman, Christophe Héral) never Sad
### Dreamy, Focus: done in 8.4.4 (see CHANGELOG)
### Calm (owner, 15 Dec)
- Right: World Map / Sea of Serendipity, The Gallery / Fiesta de los Muertos, The Amazing Maze / Stealth (Rayman, soundtracks: Calm is right), Ban All the Music 2 (Nothing But Thieves), Sail to the Moon, Become, Call Me Back (The Strokes), Right Down the Line (Gerry Rafferty), Silly Girl (Chloe Moriondo), Bleach (HOAX), Call It Fate, Call It Karma (The Strokes), 23 (Noah Kahan), Astronaut (Beach House), Back and Forth (Juice WRLD & Lil Yachty: borderline, still Calm)
- Wrong, Energetic: Blood, Sweat, Tears V2 (Juice WRLD), A Fifth of Beethoven, Just Like You (Jarren Benton), 2Young (Stop Light Observations)
- Wrong, Groovy: Blue (Jon Bellion), Burn (Juice WRLD)
### Energetic (owner, 15 Dec: "overall not so bad, a lot correct")
- Right: Beast and the Harlot (Avenged Sevenfold), Click Click Boom (Saliva), Breaking the Habit (Linkin Park), Can't Stop (Red Hot Chili Peppers), Money Bag (Jarren Benton), Wish Me Well (Juice WRLD)
- Wrong, Groovy: Borrowed Time (Guardin), Be Yourself (Audioslave)
### Bittersweet (owner, 15 Dec; 441 songs in it so far)
- Right: Clouds (Imagine Dragons), Another Round (K.Flay), Daisies (Guardin), All Alright (fun.), First (mxmtoon), Backbone (Droeloe), Cigarette Daydreams (Cage the Elephant), Don't Forget Where You Came From (Bittersweet AND Focus)
- Wrong, Sad: Better (Cavetown), Banana Bread (Cavetown)
### Happy (owner, 15 Dec)
- Right: Cinematic, Cloud Nine, Dreams and Disasters, Adam, Check Please (great example, sound and words) (Owl City), Dance No More (Harry Styles), Shotgun (George Ezra), Bubbly (Colbie Caillat, great example), Big White Bed (AJR), 24/7/365 (Surfaces), AA (Juice WRLD), The Lotto (great example), World Map (Rémi Gazel: a SOUNDTRACK that belongs in Happy: lively, colourful sound)
- Wrong, Bittersweet: All 4 Nothing (I'm So In Love) (Lauv: Bittersweet + Romantic), Anxiety (Juice WRLD), Black & Blue (Miike Snow), Be Yourself (Audioslave), Church (Coldplay), Fog (Radiohead: not happy, but very energetic -> Bittersweet), Archipelago (Miike Snow)

# The shipped examples (8.4.4 on)

`docs/mood-examples.tsv` is the list of the owner's examples that comes with the app (a copy is in
`MoodExamplesShipped.kt`; a test checks they match) and that the app fetches daily from the `radon-player` branch.
The AI reads them with every words reading. Only the owner's examples go in: when the owner sends a "Copy for
Claude" export (or the PC's `mood-examples.json`), add its lines here and regenerate the Kotlin copy. Other users'
examples stay in their own app. **Keep each example's `at` (the moment it was made) exactly as in the export:** the
app moves the owner's own examples from "Your mood examples" to "Base app mood examples" by matching song + `at`.
The owner can also move them by hand: the red ⓘ › For the creator… (a password the owner chose; only its SHA-256 is in the app, `MoodExampleRules.CREATOR`). Moved ones still go out with Copy for Claude until they are in the shipped file.

## Putting the owner's examples in the app (a session on the owner's PC)

1. Read `%APPDATA%\Radon Player\mood-examples.json` (the app saves it after every Mood is right / wrong, and each
   time the Moods tab opens). It holds the owner's examples not yet in the shipped list, each with `at` and what the
   app measured (`measured`: sound, the words' reading, tags; no file paths).
   (9.1.8) Go by its `examples` only: `own`, `moved` and `base_app` beside it are the lines a restore reads (all the
   owner made, and the base app's: in the shipped list already).
2. Add each as a line to `docs/mood-examples.tsv` (title, artist, had, right|wrong, should, at), keeping `at` as it is.
   (9.0.4) One with `"made_on": true` was made on one album's copy: add three more columns, words (or empty), `album` and
   `length`, so another song of the same name isn't given its moods. Without `made_on`, `album` is only for information.
   Regenerate `android/shared/src/main/kotlin/org/omarchy/music/MoodExamplesShipped.kt` from it (the test checks
   they match).
3. Use the `measured` data to tune `MoodRules` against the examples.
4. Release: everyone's "Base app mood examples" goes up by that many; the owner's "Your mood examples" goes to 0 by
   itself (matched by song + `at`).

## The plan once every song has an example (the owner's new order, 30 Dec 2026; replaces the order in the two sections below)

The owner makes an example for every song first, and waits with any test of the new scan until then. When they say they are done:

1. **Find the best way of deciding** (the section "Tuning the scan on the owner's examples"): as many ways as there are of hearing a
   song and reading its words, each tried on songs whose example it isn't given, every mood. The best one is settled with the owner.
2. **Then a test build** (`ci/CANDIDATE`, never a release) with that way in it, in which mood examples aren't acknowledged at all: not
   the song's own, not the base app's, not shown to the AI, no nudges from fixes, nothing read back from the files' own mood tags.
   It must not write to their files or touch the real app's moods. The owner scans with it themselves, with their own AI key.
   What was learnt in 1 comes from these same examples, so a song must be judged by a copy that wasn't taught it (ten copies, each
   taught on nine tenths), or the score flatters the scan. The build says the cost first.
3. **The owner sends the test build's moods; compare them with the examples in the real app:** each mood, exact / close / wrong, and the
   songs it got wrong.
4. **Show everyone how much better it got** (the owner's, 2 Jan 2027): the ⓘ of How the moods get better (`ExampleScore` in
   `MoodVerdict.kt`) already shows how much the app had right before each song was marked. Once 3 is done, put its result beside that
   ratio, before and after: the same songs in both, counted the same way (`MoodExampleRules.score`: right only when every mood is),
   the after from the copies that weren't taught the song. The numbers go in with a release (everyone sees them), with the day of the test.
   **Latest test results** (9.2.14, the owner's), in the same ⓘ, shows every mood's score and the one before it: after every test
   of a scan that goes into the app (never a trial's that isn't in it), put its songs in `shared/src/main/resources/mood-test.tsv` (title, artist,
   album, right moods, what the scan said, what the scan before said of it; only songs among the base app's examples, which are public already)
   and its day and the two other numbers in `MoodTestRules`; every percentage is worked out from the songs.

Still no reminders about making examples.

## Plan for testing the AI against the owner's examples (21 Dec 2026, waiting on the owner)

1. The owner makes an example for every song in their library (days of work).
2. Then, only when the owner asks: a blind test (the owner's idea, corrected 21 Dec: NOT removing the base examples,
   which would leave the scan nothing to learn from). Hold out a share of the examples (e.g. 1 in 5) as test songs;
   everything the scan uses (the AI's 160 examples, Songs most like this one, and the app's own learning from examples
   for Calm/Energetic/Groovy) comes only from the rest. Each test song is scanned as if it had no example and its result
   compared with the owner's moods (exact / close / wrong, per mood). Nothing is changed or written. Never in a release
   unless the owner asks; never permanent.
3. The owner reads the score and the songs it got wrong.
Do not remind the owner about this.
(26 Dec 2026) The owner asked to have this kept ready: they expect to finish their examples within a week or so. When
they say they're done (or ask for the blind test / the test of the scan), run step 2 at once, without asking again.
How it runs (agreed 26 Dec): a test build (ci/CANDIDATE, not a release) with a Blind test button; the owner runs it
on their PC with their own key (never used by Claude). Only the held-out test songs are scanned (about a fifth of the
library, so about a fifth of a full scan's cost, shown before it starts). Two runs on the SAME test songs: Cheapest
model, then free (no AI), so the two scores compare fairly. Nothing written; back to the release afterwards.
Once both runs are done (the owner asked, 26 Dec): a comparison of the two, side by side: each score (exact / close /
wrong, overall and per mood), and the songs where they differ: the ones only the AI got right, the ones only the free
scan got right, and the ones both got wrong. Kept in the test build, so the first run's results wait for the second.

## Tuning the scan on the owner's examples (asked for on 29 Dec 2026; again when every song has an example)

The owner wants the scan's own guess (no example given to it) right for 85-90% of their songs or more: Calm / Groovy /
Energetic first (the weakest), then the words (Bittersweet most of all). Any measurement may be used, not only
loudness, brightness and speed. **Nothing goes into the app until they say so.** They asked to be reminded of this, and
to have it done again on the whole library, once their examples are finished.

1. The songs are heard whole, on the owner's PC: `python3 android/tools/listen/build.py "Radon Player listening.cmd"`
   makes one file they double-click. It only reads their music, and leaves `radon-listen-N.zip` files on the Desktop
   (measurements, the words in the files, `moods.json`, `mood-examples.json`), which they send. Never commit those.
   `.github/workflows/listen-tool.yml` tries it on Windows.
2. Every way of deciding is tested with each song's answer hidden from it (10 parts, each guessed from the other nine),
   and shown separately for songs the scan had right when they were marked and songs the owner put right: the first
   kind flatters whatever the scan did at the time.
3. Examples made before 20 Dec 2026 name only some of a song's moods: use them for the mood they name, not the rest.
4. The same song marked twice agrees on Calm / Groovy / Energetic about 3 times in 4 (13 of 17), so 100% can't be had.
5. Where it stood on 29 Dec 2026 (814 songs heard as 30-second clips, plus what the scan had measured of them whole;
   nothing in the app changed). Calm / Groovy / Energetic right: today's rule 74% (Groovy 40%); onsets + BPM + beat
   alone about 55%; about 140 new measurements (bands, drum-likeness, how each band jumps, timbre, change from part to
   part) with three ways of deciding voting (boosted trees, random trees, an SVM) 78-79% (Groovy 62-66%), and Calm
   swapped with Energetic 2 times, not 16. A ready-made music neural network (musicnn) added nothing, nor did the
   artist's other songs. Past about 500 examples, more of them stopped helping on clips. Feelings (Happy /
   Bittersweet / Sad / none), from the readings the scan already has: 71% to 75%, Bittersweet found 28% to 53%.
   Still to try: the songs whole, and their lyrics read again.
6. **The goal is every mood** (the owner, 29 Dec 2026): about 90% for each, or as high as it goes; then a release with
   the new scan, and the same again once every song has an example. Every mood on 29 Dec, on 1,097 examples (clips for
   some of them): of the owner's songs, how many were found / when the scan says it, how often it's right:

   | Mood | Today's scan | Best then |
   |---|---|---|
   | Happy | 87% / 59% | 80% / 73% |
   | Sad | 83% / 75% | 81% / 78% |
   | Bittersweet | 28% / 77% | 71% / 50% |
   | Romantic | 76% / 82% | 87% / 80% |
   | Focus | 88% / 88% | 94% / 84% |
   | Dreamy | 70% / 82% | 71% / 80% |
   | Friendship | 82% / 82% | 78% / 78% (keep today's) |
   | Calm | 88% / 65% | 78% / 78% |
   | Groovy | 41% / 84% | 79% / 59% |
   | Energetic | 94% / 77% | 87% / 79% |
7. **Every scan hears the whole song** (the owner, 29 Dec 2026: "It needs to listen to the full song no matter what scan
   is used"). Scan moods already did; Check moods against the sound heard only a minute from the middle of a song not
   scanned yet, and now hears it whole. The one-minute code is gone. For the notes of the next release.

### On the full songs (29 Dec 2026)

The owner's PC sent 1,407 whole songs' measurements and lyrics (radon-listen-1 to 3); 1,280 have an example, 1,203 a
complete one. Each song guessed by a scan that wasn't given its answer. One score per mood (found and right together, F):

| | Happy | Bittersweet | Sad | Romantic | Focus | Dreamy | Friendship | Calm | Groovy | Energetic | All ten |
|---|---|---|---|---|---|---|---|---|---|---|---|
| The app when they were marked | 72 | 39 | 79 | 81 | 87 | 74 | 80 | 72 | 52 | 82 | 72 |
| Best recipe, whole songs | 79 | 64 | 81 | 83 | 87 | 76 | 75 | 77 | 70 | 83 | 78 |

- The best recipe: today's sound numbers + the 138 new ones from the whole song, the words' reading, tags, simple counts in
  the lyrics, and the owner's marks on the same album; two kinds of trees voting (`fin.py`). Friendship: keep today's.
- Calm / Groovy / Energetic right in 77 of 100 songs (the app: 70), calm taken for energetic or back: 2 songs (35 before).
- Half the examples give 76 for all ten, all of them 78: more examples help a little.
- A strong AI that studied 420 examples and read the lyrics of 160 other songs scored 79, the measurements 79 on the same
  songs, both together 79. A small, cheap one 54. Two unlike ways stopping at the same place: about the limit for guessing.
- Where both are sure and agree (3 in 4 answers) 97 in 100 match the owner's mark. So: say how sure the scan is, and put
  the unsure songs first in Check these.
- Tried with no gain: parts of a song as a distribution, 16 other questions about the words (better only for Romantic and
  Friendship), deciding all ten together, the artist's other songs.
- Not built: the owner decides.

### Every other way that could be thought of (30 Dec 2026)

The owner's goal: at least 85% on every mood, Bittersweet too (80% "wouldn't be too bad"). Same 1,203 songs, each guessed
without its own answer. **Not reachable by guessing**, on these examples or by the look of it on many more:

- Tried on top of the best recipe: four more trained listeners (YAMNet's 521 sounds and its inner numbers, VGGish, two
  MusiCNN music taggers; on 30-second previews, 871 songs), chords and key and how often major turns to minor, the
  meaning of the lyrics by a sentence model, the words' feeling line by line (how it moves, how mixed it is). How well
  each mood's songs are put in order (1 = perfect, 0.5 = by chance), all ten: 0.914 before, 0.912 to 0.916 with any of
  them. Bittersweet 0.83 to 0.85 whatever is added; 85% would need about 0.97.
- Seven ways of learning (two kinds of boosted trees, random trees, support vectors, logistic, neighbours, a small neural
  net), alone, voted together, and with the vote itself learnt: 66 to 77 for all ten; none past the 78 above.
- A strong AI judging 160 songs with the words, the measurements and the owner's marks on the most alike songs in front of
  it: 76 for all ten (Bittersweet 57), no better than the measurements alone on the same songs (79, Bittersweet 61).
- More examples (one kind of learner): Bittersweet 48, 57, 60, 61 at 125, 250, 501, 1,002 examples; Groovy 64, 67, 67, 69.
  Each doubling adds 1 or 2 now. Friendship is the one that still grows fast (18, 30, 51 from 250 to 1,002).
- Bittersweet's misses are at the borders: taken for or from Sad, Happy and no feeling at all, about a third each.
- **Asking gets there.** The scan knows which songs it is unsure of. With the owner answering the least sure ones (an
  answer gives all of a song's moods): about a third of the songs without an example for 80% or more on every mood, just
  under half (45%) for 85% or more. Asking 1 in 10: Bittersweet 68, Groovy 73, the others 78 to 89.
- Built on 30 Dec 2026, when the owner said to (next section).

### Built: the new scan (30 Dec 2026)

`SongEar.kt` measures 138 numbers of the whole song (kept as 186 letters in `SoundFeatures.ear`, so they are in moods.json,
backups, syncs and Copy for Claude), `MoodModel.kt` says how likely each mood is and settles the song's moods, and
`mood-model.bin` holds what was learnt. Songs without the new numbers, and soundtracks, go by `MoodRules`; so does Friendship.
A song whose words the AI hasn't read takes only Calm, Groovy or Energetic from the model.

The app's own code on songs held back from the teaching (1,194 songs, 4 parts):

| | Happy | Bittersweet | Energetic | Calm | Groovy | Dreamy | Focus | Romantic | Friendship | Sad | All ten | Exactly right |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Rules before | 71 | 33 | 80 | 71 | 48 | 75 | 86 | 80 | 76 | 75 | 70 | 38% |
| New scan | 79 | 62 | 83 | 73 | 69 | 74 | 87 | 82 | 76 | 79 | 76 | 47% |
| and the least sure 20% set right | 85 | 76 | 86 | 83 | 75 | 85 | 90 | 89 | 90 | 89 | 85 | 62% |
| and the least sure third | 89 | 84 | 89 | 87 | 81 | 90 | 92 | 92 | 95 | 92 | 89 | 71% |

Fixes nudging songs that sound alike (`MoodLearn`) made it slightly worse at full strength; half is about even, so half, and
none for Calm, Groovy and Energetic. Other tests are above.

**Teaching it again** (when the owner says their examples are done; needs no listening tool any more):
1. The owner's exported examples (Copy for Claude, or mood-examples.json) hold each song's entry with `sound.ear`, its words'
   reading, genre and artist tags. The first 1,203 songs' numbers are only on the owner's PC until those songs are heard by
   the new scan (songs with an example are skipped by it): keep the radon-listen files until then.
2. Make rows.json (`id`, `truth`, `sound`) and table.csv (`id`, then `MoodModel.inputs(...)` from the app's own code, a small
   Kotlin main over the shared jar). Neither is ever committed.
3. `python3 android/tools/moodmodel/teach.py rows.json table.csv android/shared/src/main/resources/mood-model.bin check.csv`:
   about half a minute; prints how right it is on songs not given. Compare check.csv with `MoodModel.likely`.
4. Set `MoodModel.UNSURE` so about a third is asked, and raise `RULES` in Moods.kt. No song needs hearing again.
