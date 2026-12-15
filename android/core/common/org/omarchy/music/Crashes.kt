package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** What went wrong, kept so it can be fixed: a crash's details (the app closed) go to a file before
 *  the process ends, and errors the app caught and lived through are noted too. Settings shows the
 *  last ones with a Copy button. */
object Crashes {
    private lateinit var dir: File
    /** The report shown in Settings ("" when nothing went wrong). */
    var last by mutableStateOf("")
        private set

    fun init(c: Ctx) {
        if (::dir.isInitialized) return
        dir = c.filesDir
        last = runCatching { File(dir, "problems.txt").readText() }.getOrDefault("")
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching { write("The app closed (${t.name})", e) }
            before?.uncaughtException(t, e)
        }
        runCatching { watchForFreezes() }
    }

    /** (8.4.7) The app standing still: a thread asks the screen's thread to answer every quarter of a second, and when
     *  it hasn't for over a second, what it was busy with is noted here (Settings › Problems, Copy), so a freeze (at a
     *  skip, say) can be found and fixed. Startup's first half minute is left out, and only a few are noted a run. */
    private fun watchForFreezes() {
        Thread({
            runCatching { Thread.sleep(30_000) }
            var main: Thread? = null
            var noted = 0; var notedAt = 0L
            while (noted < 5) {
                val answered = java.util.concurrent.atomic.AtomicBoolean(false)
                runCatching { Music.scope.launch { main = Thread.currentThread(); answered.set(true) } }.onFailure { return@Thread }
                val asked = System.nanoTime() / 1_000_000   // (not the clock: a phone asleep isn't the app standing still)
                val samples = ArrayList<Array<StackTraceElement>>()
                while (!answered.get()) {
                    runCatching { Thread.sleep(100) }
                    val waited = System.nanoTime() / 1_000_000 - asked
                    if (waited > 600 && samples.size < 60) main?.let { m -> samples += m.stackTrace }
                    if (waited > 20_000) break
                }
                val stood = System.nanoTime() / 1_000_000 - asked
                if (stood >= 1_000 && samples.isNotEmpty() && System.currentTimeMillis() - notedAt > 120_000) {
                    // what it was doing most of the time: the app's own line most often on top
                    val ours = { st: Array<StackTraceElement> -> st.firstOrNull { it.className.startsWith("org.omarchy") }?.toString() ?: st.firstOrNull()?.toString() ?: "" }
                    val top = samples.groupingBy(ours).eachCount().maxByOrNull { it.value }?.key
                    val pick = samples.firstOrNull { ours(it) == top } ?: samples.last()
                    // (waiting for work with nothing to do is no freeze: the phone woke and the answer was on its way)
                    val idle = pick.take(3).any { "nativePollOnce" in it.methodName || "getNextEvent" in it.methodName }
                    if (!idle) {
                        noted++; notedAt = System.currentTimeMillis()
                        val e = Exception("The app stood still for ${"%.1f".format(stood / 1000.0)} s").apply { stackTrace = pick }
                        runCatching { write("The app stood still for ${"%.1f".format(stood / 1000.0)} s (a freeze: please copy this to Claude)", e) }
                    }
                }
                runCatching { Thread.sleep(250) }
            }
        }, "freeze-watch").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }.start()
    }

    /** An error the app caught (it kept going). */
    fun caught(e: Throwable, what: String = "An error the app lived through") {
        logWarn(what, e)
        runCatching { write(what, e) }
    }

    fun note(what: String) = caught(Exception(what), what)

    @Synchronized
    private fun write(what: String, e: Throwable) {
        if (!::dir.isInitialized) return
        val f = File(dir, "problems.txt")
        val stamp = SimpleDateFormat("d MMM yyyy, HH:mm:ss", Locale.US).format(Date())
        val entry = "$stamp · ${appVersion} · $what\n${e.stackTraceToString().take(4000)}\n"
        // The newest first, and only the last few.
        val old = runCatching { f.readText() }.getOrDefault("")
        val text = (entry + "\n" + old).take(16000)
        f.writeText(text)
        last = text
    }

    fun clear() {
        if (::dir.isInitialized) File(dir, "problems.txt").delete()
        last = ""
    }
}
