package org.omarchy.music

/** (8.4, the owner's) The ⓘ texts on the Moods tab (what puts a song in each mood) and the DJ tab (everything the DJ
 *  looks at and what puts a song in each set), in plain words. Kept here, next to the rules they describe
 *  ([MoodRules], [LyricsMood], the DJ's sets), so a change to one is seen beside the other. */
object MoodGuideRules {
    /** (8.4.3, the owner's) Each mood in a few words, under its name in the Moods tab's list. */
    val SHORT: Map<String, String> = mapOf(
        "Happy" to "Upbeat, feel-good songs with happy words",
        // (8.4.4, the owner's) by the sound or the words, and a sad song too energetic to be Sad
        "Bittersweet" to "Happy and sad at once, in the sound or the words. A sad song too energetic to be Sad is Bittersweet",
        "Energetic" to "Loud, lively, heavy or electronic",
        "Calm" to "Quiet, slow and relaxing",
        "Groovy" to "Calm and energetic in one song",
        "Dreamy" to "Hazy, floating, euphoric sound",
        "Focus" to "Workout music and confidence boosters",
        "Romantic" to "Love songs, by their words",
        "Friendship" to "Songs about friends and the people who have your back",
        "Sad" to "Sad words on a calm or groovy sound, never an energetic one",
    )

    /** Each mood and what puts a song in it, in [MoodRules.ALL]'s order. */
    val MOODS: List<Pair<String, String>> = listOf(
        "Happy" to "An upbeat, happy sound and happy words together (feeling good, sunshine, taking it easy, being " +
            "yourself, getting past bad times and being fine), like Sunday Best by Surfaces. A happy song can be calm " +
            "(The Porch Song) or energetic (Shine On Top). Never with Sad or Bittersweet.",
        "Bittersweet" to "A song that's happy and sad at once, through its sound or its words: plainly sad words on music " +
            "that sounds glad (bright and lively), like Migraine by twenty one pilots; a sad song that's too energetic to be " +
            "Sad, however sad its words (a Sad song is never Energetic); " +
            "or sad words alongside hopeful, kind ones. A song overwhelmingly happy goes to Happy, overwhelmingly sad to " +
            "Sad. A Last.fm tag of bittersweet (or nostalgic) counts too. Never in Happy or Sad.",
        "Energetic" to "Goes by the sound, not the words: bright (cymbals, distorted guitars, synths), loud and busy; " +
            "upbeat, heavy (metal) or electronic (dubstep). It can have calm parts: a song that's mostly energetic, " +
            "about 75% or more, goes here (Ghost Story by Coldplay). Never with Calm, Groovy or Sad.",
        "Calm" to "Goes by the sound, not the words: darker, softer and less busy. It can have energetic bursts: a song " +
            "that's mostly calm, about 75% or more, goes here (Bubbles by Hippo Campus). The tempo doesn't decide it, " +
            "nor how loud the record is made. A calm song can be happy, sad or romantic. Never with Energetic or Groovy.",
        "Groovy" to "Calm and energetic in one song: about half and half, or neither reaching 75%. Either both at once " +
            "(calming but it makes you move, like On Melancholy Hill by Gorillaz or Infotain Me by Ochre), or in turn: " +
            "calm verses and a big chorus, an energetic start that settles, or a song that builds until it bursts " +
            "(Separator by Radiohead). It goes by the sound. Never with Calm or Energetic.",
        "Dreamy" to "Mostly the sound: hazy, floating, euphoric (most of Beach House). Sometimes the words: poetic, " +
            "metaphorical lyrics (Black Mambo by Glass Animals). Also a dreamy genre (dream pop, shoegaze, ambient) or " +
            "Last.fm tags like dreamy or ethereal.",
        "Focus" to "Workout music and confidence boosters: energetic songs that get you up and moving, with words about " +
            "pushing forward, feeling unstoppable and confident (Believer, Whatever It Takes by Imagine Dragons). Words " +
            "alone never make Focus: the song has to be energetic. Most Focus songs are Energetic too. Last.fm tags like " +
            "workout or motivation count.",
        "Romantic" to "Goes by the words: love, wanting someone, holding on to them (Sanctuary by Joji, Basic by " +
            "Sigrid). The sound says nothing about it. A romantic song can also be happy, sad, calm or groovy. A song " +
            "about a friend or family isn't Romantic: it's Friendship.",
        "Friendship" to "Goes by the words: friends, a brother or sister, the people who stand by you and have your back, " +
            "going through things together, not a romantic relationship (My Blood by twenty one pilots). A Last.fm tag of " +
            "friendship counts too. It can also be happy, sad, calm, groovy or energetic. The app never gives a song both " +
            "Friendship and Romantic (whichever the words say more stands), but you can tick both on a song that fits both.",
        "Sad" to "Mostly the words (loss, heartbreak, loneliness, hurting), and the sound plays a part: sad songs are " +
            "calm, slow ones, like Exhausted by chloe moriondo, or groovy ones (calm and energetic in one song). A song with " +
            "sad words that's energetic all through is Bittersweet " +
            "instead; one about pushing past hard times and being fine is Happy. Sad goes with Calm, Groovy, Dreamy, " +
            "Romantic and Friendship. Never with Happy, Bittersweet or Energetic.",
    )

    /** What goes into every mood, before the moods themselves. */
    const val HOW = "Each song gets up to four moods, the strongest first. The app hears the song (how bright, loud and " +
        "busy it is, its tempo and key, and, heard whole, how much of it is calm or lively) and reads what " +
        "its words mean (or Claude reads them, with your own key). Last.fm's tags for the song and its artist help " +
        "a little; a mood the song's own Last.fm tags plainly name is always one of its moods, even a fifth one (never Happy " +
        "with Sad or Bittersweet, nor Calm with Energetic). Every song that's been heard is one of Calm, Groovy and Energetic. " +
        "Moods you set yourself always win (no scan or rescan ever changes them, nor your mood examples), and songs that sound like one you fixed " +
        "learn from it. A song's Why these moods? in the Tagger shows how much of each mood came from the sound, the " +
        "words and the tags."

    /** The whole Moods tab ⓘ text. */
    fun moods(): String = HOW + "\n\n" + StreamLibraryRules.INFO + "\n\n" + MOODS.joinToString("\n\n") { (m, text) -> "$m: $text" } +
        "\n\nEnergy (1 to 10, in Why these moods?): one number per song from how bright, loud and busy it sounds (from its " +
        "moods when it hasn't been heard yet). The same number is used everywhere: the cover's energy colours and the DJ."

    /** Each DJ set and what puts a song in it. */
    val SETS: List<Pair<String, String>> = listOf(
        "On repeat" to "Your most played songs of the last weeks.",
        "This time of day" to "What you usually play around this hour (morning, afternoon, evening, night).",
        "Most played" to "Your all-time most played (Last.fm, Spotify and Apple imports added up), from well down the " +
            "top 150 too, so it isn't always the same few.",
        "Throwback" to "One year you played something to death: that year's most played that you haven't heard in two months.",
        "Rediscover" to "Songs you played a lot, all told, but not in three months.",
        "Mood sets" to "One of the nine moods each time, taking turns: your songs in that mood (from the mood scan or " +
            "the file's MOOD tag), the ones not played this week first, and with new songs on a couple you don't know " +
            "in the same mood (radios of the known ones, artists like yours whose Last.fm tags say that mood).",
        "Your genre" to "Your most played genre lately (the files' genre), or, from Last.fm, a style of the artists you " +
            "play most.",
        "New for you" to "Radios of two songs you love, only songs you've never played, the ones that fit your taste best first.",
        "More like this" to "A radio of what's playing (or a song you love), only songs you've never played.",
        "Deep cuts" to "An artist you play a lot: their songs you haven't played yet.",
        "Artists for you" to "Two artists you don't play yet that several of your favourites point to: a few of each " +
            "one's best known songs.",
        "Artist spotlight" to "One artist you love: a few of their songs you play most and a few you hardly do.",
        "Album moment" to "Three in a row, in order, from an album of yours you play a lot.",
        "On this day" to "What you were playing around today's date one, two or five years ago.",
        "Decade trip" to "Your songs from one decade (the files' year), a different decade each time.",
        "One-hit wonders" to "Artists you only have a song or two from.",
        "Not skipped this month" to "Songs played this month and heard to the end every time. Only the last month's skips count, not your skips from all time: songs grow on people and opinions change, so a song isn't kept out of (or stuck in) this set for good because of skips from long ago.",
        "Second chances" to "Songs you've skipped a lot this month, in case the mood is right this time: the point is to give them another go, and maybe they'll grow on you. Only the last month's skips count, not your skips from all time: songs grow on people and opinions change, so a song isn't kept out of (or stuck in) this set for good because of skips from long ago.",
        "Unreleased corner" to "Songs from your Unreleased folders.",
        "Searched & asked for" to "The songs you search for most, or ask for by name with hands-free (a song at a time, or multi-queue; not albums or sets): twice or more each.",
        "Streaks" to "Songs you've played on most days this past week.",
        "Can't let go" to "The songs you've let play again (Repeat one) most, ever.",
        "This month's obsessions" to "What you've had on Repeat one in the last 30 days.",
        "Old obsessions" to "What you had on Repeat one about a year ago.",
        "Like your repeats" to "Songs close to the ones you repeat most that you haven't played yet.",
        "Mood journey" to "Songs that move from one mood to another over the set (calm to lively, sad to happy, a " +
            "wind-down from lively to calm), each half in order of energy; late at night the wind-downs come first.",
        "Night drive" to "Evenings and nights only: songs with a steady beat at a cruising pace (about 85 to 130 BPM) and " +
            "energy in the middle (4 to 7), in a mood for the dark.",
        "Same mood, new artist" to "The mood of what's playing, from artists of yours you hardly play.",
        "Opposite day" to "The mood across from the one you've played most lately (sad lately: happy songs; calm: energetic).",
        "Tempo matched" to "Songs within about 4% of the tempo of what's playing (or half or double it), slowest first, so " +
            "each runs into the next.",
        "Songs about" to "Songs whose words share a theme (night, summer, heartbreak…), from the words reading.",
        "Your mood a year ago" to "The mood you played most around this week a year ago, and songs in it.",
        "You asked" to "What you asked for: an artist, a genre, a decade, a mood or words like workout, chill, sad or " +
            "party; or how you feel (\"I'm stressed\", \"pump me up\", \"sad but I don't want to wallow\"), which becomes a journey.",
    )

    /** What the DJ looks at for every set. */
    const val LOOKS_AT = "What the DJ looks at: your plays (Last.fm, your Spotify and Apple imports, and plays here), " +
        "when you play things (hour, day, date), what you skip and hear to the end, your favourites, More like this " +
        "and Less like this, what you put on Repeat one, the songs' moods, energy, genre and year, Last.fm's tags " +
        "for artists, and radios from the streaming services for new songs.\n\n" +
        "For every set: no song comes back until 300 others have played, every kind of set plays before one comes " +
        "back, no artist twice in a row, and each set is put in an order that flows (by mood and by what you usually " +
        "play after what), and by each song's energy: it builds up from a calm start (a song that builds up is the peak) " +
        "or eases down from a lively one, then lands near the middle so the next set doesn't jump. A mood set never " +
        "follows a jump away (no Calm straight after a loud song), and the moods that suit the time of day come first " +
        "(a wake-up in the morning, calm late at night, a party on Friday night). Skipping songs never changes the set: " +
        "it plays on until you skip the set, switch it up or ask for something. Three songs of one mood running and it may ask if you'd " +
        "like a change; with Answer by voice on, a beep follows and you just say yes, no or what you want. With Only my library, sets use just your library (your files and downloads, and streamed songs in your favorites, playlists or added with Add to My Library); with new songs too, new music is checked " +
        "against your taste first, and what you said no to, songs you skip early and artists whose new songs you keep " +
        "skipping are left out."

    /** (8.4, the owner's) Switching it up from your headphones: nowhere else said. */
    const val SWITCH = "Talk to the DJ from your headphones (8.4.34): pause the music with your headphones (or the car's " +
        "buttons, the lock screen or the keyboard's media keys), then press Next. That's the same as saying \"Hey DJ, listen\": a " +
        "beep, then say what you want (\"skip set\", \"switch it up\", \"give me a happy set\"). While the music is playing, " +
        "Next skips one song as usual."

    /** The whole DJ tab ⓘ text. */
    fun dj(): String = LOOKS_AT + "\n\n" + StreamLibraryRules.INFO + "\n\n" + SWITCH + "\n\nThe sets:\n\n" + SETS.joinToString("\n\n") { (n, text) -> "$n: $text" }
}
