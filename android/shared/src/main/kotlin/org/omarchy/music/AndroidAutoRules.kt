package org.omarchy.music

/** (8.4.24, the owner's: after resetting the car's screen, Android Auto showed news and no Radon Player at all) Radon
 *  Player is installed from GitHub, not the Play Store, and Android Auto only lists such apps with its Unknown sources
 *  setting on, which a reset of Android Auto turns off again. The steps, said in the app, and when to say them. */
object AndroidAutoRules {
    /** How long after Android Auto starts it may take to reach the app (it reaches the playing app within seconds). */
    const val WAIT_MS = 45_000L

    /** The steps, as one text (the notification and Settings' ⓘ). */
    const val STEPS = "1. Open the Android Auto settings on the phone (Settings › Connected devices › Android Auto).\n" +
        "2. Scroll to the bottom and tap Version about 10 times, until it asks to allow developer settings, then OK.\n" +
        "3. Tap ⋮ (top right) › Developer settings, and tick Unknown sources.\n" +
        "4. Disconnect from the car and connect again: Radon Player is back in the car's apps (open it there once)."

    /** Whether to tell you: Android Auto is on, the music is playing, and Android Auto never reached the app (it
     *  doesn't list it); said once each time Android Auto starts. */
    fun shouldTell(projecting: Boolean, playing: Boolean, reached: Boolean, toldThisTime: Boolean): Boolean =
        projecting && playing && !reached && !toldThisTime
}
