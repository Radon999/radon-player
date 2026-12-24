package org.omarchy.music

/** (8.4.48, the owner's: "add keyboard shortcuts in general settings for specifically the PC that lists off all of
 *  those shortcuts") Every keyboard shortcut the PC's window understands (desktop Main.kt's shortcut()), in groups,
 *  for Settings › General › Keyboard shortcuts and the website. The plain keys work when you aren't typing in a box. */
object KeyShortcuts {
    class Key(val keys: String, val does: String)
    class Group(val name: String, val keys: List<Key>)

    val groups = listOf(
        Group("Playing", listOf(
            Key("Space", "Play or pause"),
            Key("→ or N", "Next song"),
            Key("← or P", "Previous song"),
            Key("R", "Repeat: all, one, off"),
            Key("+ or =", "Louder"),
            Key("-", "Quieter"),
            Key("M", "Mute, or unmute"),
            Key("F", "Favourite the song that's playing"),
            Key("L", "Like the song on its streaming service (and love it on Last.fm)"),
        )),
        Group("Going places", listOf(
            Key("Alt+1", "Now playing"),
            Key("Alt+2", "Search"),
            Key("Alt+3", "My music"),
            Key("Alt+4", "Albums"),
            Key("Alt+5", "Artists"),
            Key("Alt+6", "Playlists"),
            Key("Alt+7", "Recently played"),
            Key("Alt+8", "Most played"),
            Key("Alt+9", "The queue"),
            Key("Ctrl+F or Ctrl+L", "Search"),
            Key("/", "Search, or filter the list you're on"),
            Key("S", "Browse your own music, then each streaming service in turn"),
            Key("W", "Wrapped"),
            Key("E", "The equalizer"),
            Key("F9 or Ctrl+M", "Open or close the menu"),
            Key("Ctrl+,", "Settings"),
            Key("Esc", "Back (on Now playing: hide the window)"),
            Key("Ctrl+Q", "Quit"),
        )),
        Group("Choosing songs", listOf(
            Key("Ctrl+click or Shift+click", "Start choosing songs"),
            Key("Shift+click", "Choose every song between"),
            Key("Ctrl+A", "Choose every song in the list"),
            Key("A", "Add the songs you chose to the end of the queue"),
            Key("Shift+A", "Play the songs you chose next"),
        )),
    )

    /** The list as plain text: a group's name, then a line a key. */
    fun asText(): String = groups.joinToString("\n\n") { g -> g.name + "\n" + g.keys.joinToString("\n") { "${it.keys}:  ${it.does}" } }
}
