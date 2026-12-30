package org.omarchy.music

import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager

/** Signing in to the services you browse and connecting them at start. YouTube Music and
 *  Apple Music sign in on their own web pages inside the app (the desktop reads Chromium's
 *  cookies instead); the cookies those pages leave are the login. */
object Services {
    private lateinit var ctx: Ctx
    private var started = false

    private const val YTM = "https://music.youtube.com"
    private const val APPLE = "https://music.apple.com"
    private const val DEEZER = "https://www.deezer.com"

    private fun cookies(url: String): String? = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()

    /** Connect every service, each as soon as it answers; then the phone remote. */
    fun start(c: Ctx) {
        if (started) return
        started = true
        ctx = appCtx(c)
        connect("ytm")
        connect("apple")
        connect("spotify")
        connect("deezer")
        Remote.init(ctx)
    }

    private fun connect(key: String) {
        Music.bg({
            when (key) {
                "ytm" -> YouTubeMusic(cookies(YTM)?.takeIf { "__Secure-3PAPISID=" in it })
                "apple" -> AppleMusic(ctx, cookies(APPLE)?.takeIf { "media-user-token=" in it })
                "deezer" -> Deezer(arlOf(cookies(DEEZER)))
                else -> Spotify(ctx)
            } as Source
        }) { src, err -> Music.sourceReady(key, src, err) }
    }

    fun ytmCookiesReady() = cookies(YTM)?.contains("__Secure-3PAPISID=") == true
    fun appleCookiesReady() = cookies(APPLE)?.contains("media-user-token=") == true
    fun deezerCookiesReady() = arlOf(cookies(DEEZER)) != null
    private fun arlOf(c: String?): String? = c?.split(";")?.map { it.trim() }?.firstOrNull { it.startsWith("arl=") }?.removePrefix("arl=")?.takeIf { it.length > 40 }
    fun deezerSignedIn() { CookieManager.getInstance().flush(); connect("deezer"); Music.toast("Signed in to Deezer") }

    fun ytmSignedIn() { CookieManager.getInstance().flush(); connect("ytm"); Music.toast("Signed in to YouTube Music") }
    fun appleSignedIn() { CookieManager.getInstance().flush(); connect("apple"); Music.toast("Signed in to Apple Music") }

    /** Forget a service's login: its cookies go, and it goes back to search only. */
    fun signOut(key: String) {
        val urls = if (key == "ytm") listOf(YTM, "https://www.youtube.com", "https://accounts.google.com", "https://www.google.com")
            else if (key == "deezer") listOf(DEEZER, "https://account.deezer.com", "https://connect.deezer.com")
            else listOf(APPLE, "https://www.apple.com", "https://idmsa.apple.com")
        val cm = CookieManager.getInstance()
        for (url in urls) {
            val host = Uri.parse(url).host ?: continue
            val parent = "." + host.split(".").takeLast(2).joinToString(".")
            cookies(url)?.split(";")?.map { it.substringBefore("=").trim() }?.filter { it.isNotEmpty() }?.forEach { name ->
                for (domain in listOf(host, parent)) {
                    cm.setCookie(url, "$name=; Max-Age=0; Path=/; Domain=$domain")
                    cm.setCookie(url, "$name=; Max-Age=0; Path=/; Domain=$domain; Secure")
                }
                cm.setCookie(url, "$name=; Max-Age=0; Path=/")
            }
        }
        cm.flush()
        connect(key)
        Music.toast("Signed out of ${SOURCES[key]}")
    }

    /** A page in the phone's browser. */
    fun open(url: String) {
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
