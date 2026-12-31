package org.omarchy.music

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

// Small things the shared code needs that Android and the PC have in different places.

/** Base64, as the services want it: plain, or URL-safe with no padding. */
fun b64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)
fun b64url(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
/** (signing in to Tidal, Spotify, SoundCloud) A secret of our own, and what of it goes with the page to sign in on. */
fun loginSecret(bytes: Int): String = b64url(ByteArray(bytes).also { SecureRandom().nextBytes(it) })
fun loginChallenge(secret: String): String = b64url(MessageDigest.getInstance("SHA-256").digest(secret.toByteArray()))
/** Base64 read back, line breaks and all. */
fun unb64(s: String): ByteArray = Base64.getMimeDecoder().decode(s)

/** An address's query parameter (?code=…), decoded; null if it has none. */
fun queryParam(url: String, name: String): String? =
    url.substringAfter('?', "").substringBefore('#').split('&').firstOrNull { it.substringBefore('=') == name }
        ?.substringAfter('=', "")?.let { java.net.URLDecoder.decode(it, "UTF-8") }
