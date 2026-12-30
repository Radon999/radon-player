package org.omarchy.music

/** Spotify's own sign-in, the same on the phone and the PC (the other services' are in Services). */
object SpotifyLogin {
    private val spotify get() = Music.sources["spotify"] as? Spotify

    fun loginUrl(): String = spotify?.loginUrl() ?: "about:blank"

    fun setClient(id: String): Boolean {
        val sp = spotify ?: return false.also { Music.toast("Spotify isn't ready yet") }
        if (!sp.setClient(id)) { Music.toast("That isn't a Spotify Client ID: 32 letters and digits"); return false }
        return true
    }

    fun finish(redirected: String) {
        val sp = spotify ?: return
        Music.bg({ sp.finishLogin(redirected) }) { _, err ->
            if (err != null) { Music.toast("Spotify didn't connect: ${err.message?.take(80)}"); return@bg }
            Music.toast("Spotify connected" + if (sp.user.isNotEmpty()) " as ${sp.user}" else "")
            Music.sourceReady("spotify", sp, null)
        }
    }

    fun disconnect() {
        val sp = spotify ?: return
        sp.disconnect()
        Music.sourceReady("spotify", sp, null)
    }
}
