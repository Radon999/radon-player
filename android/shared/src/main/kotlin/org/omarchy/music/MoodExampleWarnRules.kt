package org.omarchy.music

/** (9.1.6, the owner's) A warning when more than [MOST] of your songs aren't a mood example yet, for whoever makes an
 *  example of every song they have: new ones never pile up again. Off until it's turned on (Moods tab). */
object MoodExampleWarnRules {
    /** The switch: goes to your other device with a sync, and into backups. */
    const val PREF = "mood_example_warning"
    /** The day it last warned on this device ("" not since the songs were last at [MOST] or fewer). This device's own
     *  ("notif…" isn't synced). */
    const val DAY = "notif_mood_examples_day"
    const val MOST = 50

    const val NAME = "Warn me about songs without an example"

    /** Whether to warn now: more than [MOST] without one, and not said today yet. While there are too many it is said
     *  again, once a day at most. */
    fun due(on: Boolean, without: Int, lastDay: String, today: String): Boolean = on && without > MOST && lastDay != today

    /** The day to keep after a look: gone once there are [MOST] or fewer, so going over again is said at once. */
    fun dayAfter(without: Int, lastDay: String, warned: Boolean, today: String): String = when {
        without <= MOST -> ""
        warned -> today
        else -> lastDay
    }

    /** The notification: its title and its words. */
    fun note(without: Int): Pair<String, String> = "%,d songs without a mood example".format(without) to
        "That's more than $MOST. Open the Moods tab and tap Show them to give them examples before more pile up."

    /** What the row says under its name. */
    fun line(on: Boolean, without: Int?): String = when {
        !on -> "Off. On, you get a notification when more than $MOST songs aren't a mood example yet"
        without == null -> "On. Counting…"
        without == 0 -> "On. Every song of yours is a mood example"
        else -> "On. %,d %s a mood example yet".format(without, if (without == 1) "song isn't" else "songs aren't") +
            (if (without > MOST) ", more than $MOST" else "")
    }

    /** The ⓘ. */
    const val ABOUT = "This is for people who want to make a mood example of every song in their library, in case the scan " +
        "isn't correct enough for them.\n\n" +
        "The scan will never be 100% correct. The aim is about 80 to 90%. An example you make yourself is always right: " +
        "the song keeps exactly the moods you gave it.\n\n" +
        "Once every song you have is an example, turn this on. When you get new songs and more than $MOST of them have no " +
        "example yet, the app sends you a notification, and again once a day for as long as there are more than $MOST. " +
        "That way you never have to go through a huge number of songs again, and your library stays up to date.\n\n" +
        "If the scan is correct enough for you, leave this off: with it on you would get this warning almost all the time.\n\n" +
        "The songs counted are the ones in My music, streamed songs in your library too. A song counts as having an example " +
        "when it shows the mood face, also when the example came with the app. To see the ones without, tap Show them, or " +
        "pick Show › Not a mood example yet in My music.\n\n" +
        "The app has to be running to notice: it looks a minute or two after your songs or examples change. The switch " +
        "goes to your other device with a sync, and each device counts and warns for the songs it has."
}
