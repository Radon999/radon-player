package org.omarchy.music.ui

import kotlin.reflect.KProperty

/** A value that is set for the length of a drawing and read by what is drawn, each thread its own. A card's video is drawn on a
 *  thread of its own while the app goes on drawing its screen (9.2.2, the owner's: a lyrics card's corners were "bugging out": in
 *  some pictures the Neon frame had the phone's round corners, set at that moment for the screen).
 *      internal var fxCorners: FloatArray? by PerThread(null) */
class PerThread<T>(first: T) {
    private class Held<T>(var it: T)
    private val held = object : ThreadLocal<Held<T>>() { override fun initialValue() = Held(first) }
    operator fun getValue(of: Any?, p: KProperty<*>): T = held.get()!!.it
    operator fun setValue(of: Any?, p: KProperty<*>, value: T) { held.get()!!.it = value }
}
