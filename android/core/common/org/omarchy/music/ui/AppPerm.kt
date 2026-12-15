package org.omarchy.music.ui

/** (8.4.3, the owner's) One permission a feature needs (Settings › Permissions): its name, what it's for, whether
 *  it's allowed, and which page of the phone's settings allows it ([openSystemSettings]'s kind). */
class AppPerm(val name: String, val forWhat: String, val has: Boolean, val open: String, val features: List<String> = emptyList(),
             val asks: List<String> = emptyList())   // Android's own question(s) for it; none: a page of its own
