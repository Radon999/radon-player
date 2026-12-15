package org.omarchy.music

/** (8.4, the owner's) The ⓘ texts on the Moods tab (what puts a song in each mood) and the DJ tab (everything the DJ
 *  looks at and what puts a song in each set), in plain words. Kept here, next to the rules they describe
 *  ([MoodRules], [LyricsMood], the DJ's sets), so a change to one is seen beside the other. */
object MoodGuideRules {
    /** Each mood and what puts a song in it, in [MoodRules.ALL]'s order. */
    val MOODS: List<Pair<String, String>> = listOf(
        "Happy" to "Goes by the sound first: a major key, a quicker pace, a bright sound and a clear beat. The words " +
            "count too (glad, hopeful, celebrating words), most of all when the sound is in between. Never with Sad or " +
            "Bittersweet.",
        "Bittersweet" to "Plainly sad words on music that sounds glad (bright, quick, upbeat), like Migraine by twenty one pilots; " +
            "or glad words on plainly slow, quiet music. The same sad words on music that doesn't sound glad are Sad instead. Words that go a bit both ways aren't enough. A Last.fm " +
            "tag of bittersweet (or nostalgic) counts too. A Bittersweet song is never in Happy or Sad.",
        "Energetic" to "Goes by the sound: loud for most of the song, fast, busy (many notes and hits, played loud) and " +
            "a strong beat, or a danceable pace (about 100 to 135 BPM). Party and Hype are part of it. Many soft " +
            "instruments don't make a song energetic. Never with Calm.",
        "Calm" to "Goes by the sound, and it has to be plain: quiet for most of the song, slow, not busy. Heard " +
            "whole, the app checks it every 20 seconds: most of it has to be calm and hardly any of it lively, so a " +
            "calm song with one loud part is still Calm, and a mid-tempo song with a steady beat isn't. Chill is " +
            "part of it. Last.fm tags like calm or relaxing count too. Never with Energetic.",
        "Dreamy" to "Needs more than a soft sound (a soft ballad isn't dreamy): a dreamy genre (dream pop, shoegaze, " +
            "ambient, synthwave, psychedelic), Last.fm tags like dreamy or ethereal, dreamy words (stars, floating, " +
            "lost in a dream) on a song that isn't lively, or a plainly floating sound with no steady beat at all.",
        "Focus" to "Inspirational workout music, the kind that pushes you on (Believer by Imagine Dragons). The words " +
            "have to plainly be about pushing on (never give up, rise up, whatever it takes, you got this), more than " +
            "about anything else, on a song with some drive; or Last.fm tags like workout, gym, motivation, study or " +
            "focus. Everyday phrases (let's go, get up, I won't let go) don't count, and the sound alone never puts a " +
            "song here. Soundtracks aren't put here unless tagged. Most are Energetic as well.",
        "Romantic" to "The words lead: love, together, holding you, kisses. The sound helps: slower, neither loud nor " +
            "quiet, a major key, not busy. A romantic song can also be Happy or Sad.",
        "Sad" to "Needs two things that agree: sad words (loss, heartbreak, loneliness) on a sound that isn't glad, " +
            "or a plainly slow, quiet, dark sound whose words aren't glad. The key (major or minor) alone never makes a " +
            "song sad, and a song about getting through hard times, more pushing on than sad, isn't Sad. Last.fm tags " +
            "like sad or melancholic count too. Dark and Intense are part of it. A plainly sad song is Sad alone " +
            "(Romantic aside). Never with Happy or Bittersweet.",
    )

    /** What goes into every mood, before the moods themselves. */
    const val HOW = "Each song gets up to four moods, the strongest first. The app hears the song (how loud, how fast, " +
        "how bright, the key, how steady the beat, and, heard whole, how much of it is calm or lively) and reads what " +
        "its words mean (or Claude reads them, with your own key). Last.fm's tags for the song and its artist help " +
        "a little; a mood the song's own Last.fm tags plainly name is always one of its moods, even a fifth one (never Happy " +
        "with Sad or Bittersweet, nor Calm with Energetic). Your own picks in the Tagger always win, and songs that sound like one you fixed " +
        "learn from it. A song's Why these moods? in the Tagger shows how much of each mood came from the sound, the " +
        "words and the tags."

    /** The whole Moods tab ⓘ text. */
    fun moods(): String = HOW + "\n\n" + MOODS.joinToString("\n\n") { (m, text) -> "$m: $text" } +
        "\n\nEnergy (1 to 10, in Why these moods?): one number per song from how loud, fast and busy it sounds (from its " +
        "moods when it hasn't been heard yet). The same number is used everywhere: the cover's energy colours and the DJ."

    /** Each DJ set and what puts a song in it. */
    val SETS: List<Pair<String, String>> = listOf(
        "On repeat" to "Your most played songs of the last weeks.",
        "This time of day" to "What you usually play around this hour (morning, afternoon, evening, night).",
        "Most played" to "Your all-time most played (Last.fm, Spotify and Apple imports added up), from well down the " +
            "top 150 too, so it isn't always the same few.",
        "Throwback" to "One year you played something to death: that year's most played that you haven't heard in two months.",
        "Rediscover" to "Songs you played a lot, all told, but not in three months.",
        "Mood sets" to "One of the eight moods each time, taking turns: your songs in that mood (from the mood scan or " +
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
        "Not skipped this month" to "Songs played this month and heard to the end every time.",
        "Second chances" to "Songs you skip a lot, in case the mood is right this time.",
        "Unreleased corner" to "Songs from your Unreleased folders.",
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
        "(a wake-up in the morning, calm late at night, a party on Friday night). Skip two calm songs in a row and the DJ " +
        "lifts it (two loud ones: it calms down), and says so. Three songs of one mood running and it may ask if you'd " +
        "like a change; with Answer by voice on, a beep follows and you just say yes, no or what you want. With Only my songs, sets use just your songs; with new songs too, new music is checked " +
        "against your taste first, and what you said no to, songs you skip early and artists whose new songs you keep " +
        "skipping are left out."

    /** (8.4, the owner's) Switching it up from your headphones: nowhere else said. */
    const val SWITCH = "Switch it up from your headphones: pause the music with your headphones (or the car's buttons, the " +
        "lock screen or the keyboard's media keys), then press Next. A new kind of set starts at once. While the music is " +
        "playing, Next skips one song as usual."

    /** The whole DJ tab ⓘ text. */
    fun dj(): String = LOOKS_AT + "\n\n" + SWITCH + "\n\nThe sets:\n\n" + SETS.joinToString("\n\n") { (n, text) -> "$n: $text" }
}
