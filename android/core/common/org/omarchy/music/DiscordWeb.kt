package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File

/** (9.1.11) Signed in to Discord, if you want it: the song then goes straight to Discord ([DiscordWebClient]) and shows
 *  with the Discord app closed too. Not signed in, everything is as before, through the Discord app.
 *  The sign-in is this device's own: it isn't in a backup and doesn't sync. */
object DiscordWeb {
    /** In a test: Discord's answers (null in the app). */
    @Volatile internal var standIn: ((DiscordWebClient.Ask) -> DiscordWebClient.Answer)? = null
    val client: DiscordWebClient by lazy {
        DiscordWebClient(File(Music.ctx.filesDir, DiscordWebClient.FILE), { q -> (standIn ?: DiscordWebClient::overTheWeb)(q) })
    }

    /** What Settings shows of a sign-in going on. */
    sealed interface Step {
        data object None : Step
        data object Asking : Step
        data class Show(val code: DiscordWebClient.Code) : Step
        data class Problem(val why: String) : Step
    }
    var step by mutableStateOf<Step>(Step.None)
        private set
    /** Whose Discord, for Settings ("" with none, or not known). Read with [version]: the sign-in is kept in the client. */
    var version by mutableStateOf(0)
        private set
    /** Why signed out, or why the Discord app's way is used just now ("" when all is well). */
    var note by mutableStateOf("")
        private set

    @Volatile private var turn = 0
    @Volatile private var restUntil = 0L
    /** Whether songs go this way now: signed in, and Discord hasn't just closed it to us. */
    val ready: Boolean get() = client.signedIn && System.currentTimeMillis() >= restUntil

    /** Discord said no to this way itself: the Discord app's for an hour, then this one again. */
    internal fun away(why: String) {
        if (client.signedIn) restUntil = System.currentTimeMillis() + DiscordWebClient.REST_MS
        note = if (client.signedIn) "Discord didn't take it straight from here ($why). It goes through the Discord app for now, and this is tried again in an hour" else why
        version++
    }
    /** It shows: nothing to say. */
    internal fun well() { if (note.isNotEmpty()) note = "" }
    /** Refresh, or a new sign-in: tried again now. */
    fun again() { restUntil = 0 }

    /** Asks for a code and waits for it to be approved on Discord's page (up to a few minutes, or until [cancel]). */
    fun signIn() {
        val mine = ++turn
        step = Step.Asking
        val app = Discord.appId
        Thread({
            try {
                val c = client.code(app)
                if (turn != mine) return@Thread
                step = Step.Show(c)
                var every = c.every
                while (turn == mine) {
                    Thread.sleep(every)
                    if (turn != mine) return@Thread
                    when (val l = client.look(app, c)) {
                        is DiscordWebClient.Look.Later -> every = l.every
                        is DiscordWebClient.Look.No -> { if (turn == mine) step = Step.Problem(l.why); return@Thread }
                        DiscordWebClient.Look.Yes -> {
                            if (turn != mine) { client.signOut(); return@Thread }   // (closed at the last moment: not signed in)
                            again(); note = ""; step = Step.None; version++
                            Discord.wake()
                            Music.toast("Signed in to Discord: your songs show with the Discord app closed too")
                            return@Thread
                        }
                    }
                }
            } catch (e: Exception) { if (turn == mine) step = Step.Problem(e.message ?: "Discord can't be reached") }
        }, "discord-sign-in").apply { isDaemon = true; start() }
    }
    fun cancel() { turn++; step = Step.None }

    fun signOut() {
        turn++; step = Step.None; note = ""
        Thread({ client.signOut(); again(); version++; Discord.wake() }, "discord-sign-out").apply { isDaemon = true; start() }
    }
}
