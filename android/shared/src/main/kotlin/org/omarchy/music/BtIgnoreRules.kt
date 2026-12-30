package org.omarchy.music

/** Ignore Bluetooth devices: the plain rules behind it (no Android or PC parts, so they can be tested). Devices go by
 *  their names; the lists are kept as one line per name. */
object BtIgnoreRules {
    /** How many devices "seen before" are kept (the oldest drop off). */
    const val MAX_SEEN = 30

    /** A kept list ("one\ntwo") back into names. */
    fun parse(s: String): List<String> = s.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    /** Names into a kept list. */
    fun join(names: Collection<String>): String = names.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("\n")

    /** The devices seen before, with the ones seen now added (newest last; the oldest dropped past [max]). */
    fun remember(seen: List<String>, now: Collection<String>, max: Int = MAX_SEEN): List<String> {
        val add = now.map { it.trim() }.filter { it.isNotEmpty() && it !in seen }.distinct()
        return (seen + add).takeLast(max)
    }

    /** Where to keep the app's sound, or null to leave it where the system puts it.
     *  - [intruding]: the outputs that are taking (or could take) the sound now (the phone: its Bluetooth outputs
     *    connected; the PC: its default output).
     *  - [previous]: the output the sound was on before an ignored device came.
     *  - [available]: the outputs the app could play on now.
     *  Only when ignoring is on, an ignored device is there, and the previous output is still there (and isn't ignored). */
    fun keepOn(ignoring: Boolean, ignored: Set<String>, intruding: Collection<String>, previous: String?,
               available: Collection<String>): String? {
        if (!ignoring || ignored.isEmpty() || intruding.none { it in ignored }) return null
        if (previous.isNullOrEmpty() || previous in ignored || previous !in available) return null
        return previous
    }

    /** The output to remember as "previous": what plays now, unless an ignored device is there (then the one from
     *  before stays remembered). [natural] is where the system plays when nothing's ignored (null: nowhere to keep it). */
    fun previousAfter(ignoring: Boolean, ignored: Set<String>, intruding: Collection<String>, natural: String?,
                      previous: String?): String? =
        if (ignoring && intruding.any { it in ignored }) previous else natural?.takeIf { it !in ignored }

    /** Newest Bluetooth device wins: when outputs that [compete] are connected together, the one that connected last
     *  ([since]: when each came, by name), leaving out ignored ones (Ignore Bluetooth devices comes first). Null when
     *  fewer than two are left to choose between (nothing to decide), or the newest two came at the same moment. */
    fun newest(compete: Collection<String>, since: Map<String, Long>, ignored: Set<String>): String? {
        val left = compete.filter { it !in ignored }.distinct()
        if (left.size < 2) return null
        val by = left.sortedByDescending { since[it] ?: 0L }
        // Came together (both there when the app started): no telling which was last, so it doesn't decide
        return if ((since[by[0]] ?: 0L) == (since[by[1]] ?: 0L)) null else by[0]
    }

    /** When each output came: kept for the ones still here, now for the new ones. */
    fun arrivals(was: Map<String, Long>, here: Collection<String>, now: Long): Map<String, Long> =
        here.distinct().associateWith { was[it] ?: now }

    /** Whether Android Auto, while it's on, is the ignored car (its sound kept off, the music held on your headphones).
     *  on: Ignore Bluetooth devices; ignored: the names ignored; here: the Bluetooth devices connected now (for music or
     *  calls); isCar: a name that's a car's (learnt beside Android Auto, or plainly a car's). The ignored car counts
     *  whether its Bluetooth is still connected or not: wireless Android Auto stays up for most of a minute after the
     *  truck's Bluetooth has gone, and the music went to it then, silent in your earbuds until it ended. */
    fun autoIgnored(auto: Boolean, on: Boolean, ignored: Set<String>, here: Collection<String>, isCar: (String) -> Boolean): Boolean =
        auto && on && (AUTO in ignored || here.any { it in ignored } || ignored.any(isCar))

    /** The name Android Auto goes by in the list of devices to ignore. */
    const val AUTO = "Android Auto"

    /** The moment an ignored device comes or goes (the car connecting, Android Auto starting or ending with the car
     *  ignored): this long either side of it. Cars and earbuds send a Pause of their own then (the car as it connects
     *  or lets go, the earbuds as the car takes the sound from them), which the app can't tell from you pressing it. */
    const val STIR_MS = 6_000L

    /** Whether the connected devices changing is such a moment. all: every Bluetooth device connected (for music or
     *  calls), and Android Auto; ignored: the ignored ones of them (Android Auto when the car is ignored). Any
     *  change that brings or takes an ignored one, or any change at all while one is there (the earbuds dropping
     *  out as the car takes over). */
    fun stirs(wasAll: Set<String>, nowAll: Set<String>, wasIgnored: Set<String>, nowIgnored: Set<String>): Boolean =
        wasIgnored != nowIgnored || (wasAll != nowAll && (wasIgnored.isNotEmpty() || nowIgnored.isNotEmpty()))

    /** Whether two moments (a Pause from outside the app, the devices stirring) are close enough to be one. */
    fun near(a: Long, b: Long): Boolean = a > 0 && b > 0 && kotlin.math.abs(a - b) < STIR_MS

    /** After Android's "headphones unplugged" pause, how long it keeps looking for somewhere to play on (headphones,
     *  the car) when the devices just stirred: earbuds the car pushed off take several seconds to come back. Any other
     *  time it looks for about four seconds, as before. */
    const val NOISY_STIRRED_MS = 20_000L

    /** Whether a car the music goes to is here: Android Auto (unless the car is ignored), or a Bluetooth output that's a
     *  car's and isn't one you ignore. */
    fun carPlays(auto: Boolean, autoIgnored: Boolean, ignoring: Boolean, ignored: Set<String>, bluetooth: Collection<String>, isCar: (String) -> Boolean): Boolean =
        (auto && !autoIgnored) || bluetooth.any { isCar(it) && !(ignoring && it in ignored) }

    /** Whether the car needs its pause and play now: it just arrived, or Android Auto just started on it (the sound
     *  then goes another way to the same car, which waits to see the music start again). */
    fun carArrived(plays: Boolean, played: Boolean, auto: Boolean, autoWas: Boolean): Boolean = plays && (!played || (auto && !autoWas))

    /** How long after an ignored device comes or goes a Play from outside the app is taken for that device's own (a
     *  car tells the phone to play each time it connects). */
    const val PLAY_STIRRED_MS = 12_000L

    /** Whether a Play from outside the app (the car, earbuds, the lock screen) is left alone: Ignore Bluetooth devices
     *  is on, the music isn't playing, an ignored device just came or went, and there is nowhere to play but the
     *  phone's own speaker or a device you ignore. That Play is the car's, sent as it connects: obeyed, with the car
     *  ignored and no headphones, it started your music out of the phone's speaker in your pocket, again each time you
     *  walked out of the car's range and back. The app's own Play button always plays. */
    fun carsOwnPlay(ignoring: Boolean, playing: Boolean, stirredLately: Boolean, somewhereToPlay: Boolean): Boolean =
        ignoring && !playing && stirredLately && !somewhereToPlay

    /** Whether a connected output is somewhere the music may play by itself (go on after a pause that wasn't yours):
     *  not a Bluetooth device you ignore (the car, when Android Auto is the one ignored, too). */
    fun mayPlayOn(name: String?, bluetooth: Boolean, ignoring: Boolean, ignored: Set<String>, isCar: (String) -> Boolean): Boolean {
        if (!ignoring || !bluetooth) return true
        val n = name ?: return true
        return n !in ignored && !(AUTO in ignored && isCar(n))
    }

    /** (9.1.10, the owner's: the car connected, and the music played on with no sound anywhere) What to do with the music
     *  when an ignored device has pushed the headphones off the outputs. */
    enum class Aside {
        /** Android was just asked to give the headphones the music back: left where Android puts it until it has. */
        WAIT,
        /** No headphones to be had: the phone's own speaker. */
        SPEAKER,
        /** Left where Android puts it: it can't be moved, or can't be told yet. */
        LEAVE }

    /** asked: Android was asked for the headphones; others: some are connected, but it wasn't (asked enough for now);
     *  known: which devices are connected can be told; auto: Android Auto is on and the car is ignored (the music is kept
     *  from it, so there it's never left to the car). With Android Auto the headphones weren't asked for at all: the
     *  music went to the phone's speaker, often turned right down, and pausing and playing changed nothing. */
    fun pushedAside(asked: Boolean, others: Boolean, known: Boolean, auto: Boolean): Aside = when {
        asked -> Aside.WAIT
        auto -> Aside.SPEAKER
        others -> Aside.LEAVE
        known -> Aside.SPEAKER
        else -> Aside.LEAVE
    }

    /** (9.2.5, the owner's: voice typing with the car on and the headphones on the dashboard, and the music went to the
     *  headphones and stayed, with Car always wins on) The car to ask Android for: one of yours ([cars]) that's connected
     *  but not among the outputs, as a phone plays to one Bluetooth device at a time and the headphones have been made that
     *  one. Null: the car is there to play on already, isn't connected, or is one you ignore. */
    fun carToBring(cars: Set<String>, ignored: Set<String>, outputs: Collection<String>, connected: Collection<String>): String? =
        if (outputs.any { it in cars && it !in ignored }) null else connected.firstOrNull { it in cars && it !in ignored }

    /** (9.2.5) Which Bluetooth output (its place in [outputs], -1: none) the music is asked onto when an app left the phone set
     *  for a call: not one you ignore; the car when Car always wins; and with Android Auto on, never headphones (it has the
     *  music, and headphones asked for by name take it away from the car). */
    fun musicSide(outputs: List<String?>, ignored: Set<String>, carFirst: Boolean, auto: Boolean, isCar: (String) -> Boolean): Int {
        val may = outputs.indices.filter { outputs[it]?.let { n -> n !in ignored } ?: true }
        val car = may.firstOrNull { i -> outputs[i]?.let(isCar) == true }
        return (if (auto) car else if (carFirst) car ?: may.firstOrNull() else may.firstOrNull()) ?: -1
    }

    /** (9.1.10) A Bluetooth device's own name, from the one Android's list of outputs gives it: that is the name you gave
     *  it on the phone ("my WF-1000XM6"), and everywhere else it goes by its own ("WF-1000XM6"), so the headphones to
     *  ask for and the devices you ignore weren't recognized there. paired: (own name, name given) of each paired device. */
    fun ownName(shown: String, paired: List<Pair<String, String>>): String {
        val n = shown.trim()
        if (paired.any { it.first == n }) return n
        return paired.firstOrNull { it.second == n && it.first.isNotEmpty() }?.first ?: n
    }

    /** (9.1.10, the owner's) Why the music is on the phone's own speaker, said as it goes there and at each Play (it's
     *  often turned right down: the song plays on with no sound to be heard). others: headphones connected all the same. */
    fun speakerText(ignored: String, others: String): String =
        (if (others.isEmpty()) "No headphones are connected" else "The phone won't play on $others") +
            " and $ignored is ignored, so the music is on the phone's own speaker. To hear it in the car, turn Ignore Bluetooth devices off."
}

/** (9.1.10) How often Android is asked to give your headphones the music back: a few seconds apart, three times a minute
 *  at most (a car that takes it back each time isn't fought over), and again a minute later, for some minutes. It was
 *  three times and never again, and the music stayed on a car that wasn't playing it. Your own Play starts it afresh:
 *  pausing and playing is what one does when there's no sound. */
class HandBackAsks {
    companion object {
        const val EVERY_MS = 4_000L
        const val MINUTE_MS = 60_000L
        const val MOST = 3
        /** In all, until something changes (the headphones got the music, a device came or went, you pressed Play). */
        const val MOST_ALL = 12
        const val FRESH_MS = 15_000L
        const val ASK = 0L
        const val BUSY = -1L
        const val ENOUGH = -2L
    }
    private val asks = ArrayList<Long>()
    private var all = 0
    private var freshAt = Long.MIN_VALUE

    /** [ASK]: ask now (counted); [BUSY]: asked a moment ago, Android is at it; [ENOUGH]: no more; else how long until
     *  it may be asked again (ms). */
    fun next(now: Long): Long {
        asks.removeAll { now - it > MINUTE_MS }
        if (asks.isNotEmpty() && now - asks.last() < EVERY_MS) return BUSY
        if (all >= MOST_ALL) return ENOUGH
        if (asks.size >= MOST) return MINUTE_MS - (now - asks.first()) + 200
        asks += now; all++
        return ASK
    }

    /** Something changed: it may go on asking (still three times a minute at most). */
    fun goOn() { all = 0 }

    /** You pressed Play: asked again at once. At most every [FRESH_MS] (the app presses Play itself as devices move). */
    fun fresh(now: Long) {
        all = 0
        if (freshAt != Long.MIN_VALUE && now - freshAt < FRESH_MS) return
        freshAt = now; asks.clear()
    }
}
