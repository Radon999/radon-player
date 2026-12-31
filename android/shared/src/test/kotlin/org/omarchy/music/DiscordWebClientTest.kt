package org.omarchy.music

import java.io.File
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.DiscordWebClient.Answer
import org.omarchy.music.DiscordWebClient.Ask
import org.omarchy.music.DiscordWebClient.Look
import org.omarchy.music.DiscordWebClient.Said

/** Showing the song with the Discord app closed: signing in with a code, sending, renewing, taking away. Discord is made
 *  up here: what it answers is what other apps using this were seen to be answered. */
class DiscordWebClientTest {
    private class Web {
        val file = File.createTempFile("discord", ".json").also { it.delete() }
        var time = 1_000_000_000L
        val asked = ArrayList<Ask>()
        val answers = ArrayDeque<Answer>()
        val client = client()
        fun client() = DiscordWebClient(file, { q -> asked += q; answers.removeFirstOrNull() ?: error("nothing to answer ${q.url}") }, { time })
        fun say(code: Int, json: String = "{}") = apply { answers += Answer(code, JSON.parseToJsonElement(json) as JsonObject) }
        fun signIn() = apply {
            say(200, CODE); val c = client.code(APP)
            say(200, """{"access_token":"a1","refresh_token":"r1","expires_in":604800}""").say(200, """{"application":{"name":"Radon Player"},"user":{"username":"someone","global_name":"Some One"}}""")
            assertEquals(Look.Yes, client.look(APP, c)); asked.clear()
        }
    }
    private val song = buildJsonObject { put("type", 2); put("details", "Halo"); putJsonObject("timestamps") { put("start", 5L); put("end", 9L) } }

    @Test fun signingInWithACode() {
        val w = Web()
        w.say(200, CODE)
        val c = w.client.code(APP)
        assertEquals("ABCD-EFGH", c.user); assertEquals("https://discord.com/activate?user_code=ABCD-EFGH", c.page)
        assertTrue("client_id" to APP in w.asked[0].form!!); assertFalse(w.client.signedIn)
        w.say(400, """{"error":"authorization_pending"}"""); assertEquals(Look.Later(5000), w.client.look(APP, c))
        w.say(400, """{"error":"slow_down"}"""); assertEquals(Look.Later(10_000), w.client.look(APP, c))
        w.say(0); assertEquals("no internet for a moment: still waiting", Look.Later(10_000), w.client.look(APP, c))
        w.say(200, """{"access_token":"a1","refresh_token":"r1","expires_in":604800}""").say(200, """{"application":{"name":"My Player"},"user":{"username":"someone"}}""")
        assertEquals(Look.Yes, w.client.look(APP, c))
        assertTrue(w.client.signedIn); assertEquals("someone", w.client.saved.user); assertEquals("My Player", w.client.saved.name)
        assertEquals("kept for the next start: only once", w.client.saved, w.client().saved)
    }

    @Test fun aNoOrAnOldCodeSignsNothingIn() {
        val w = Web(); w.say(200, CODE); val c = w.client.code(APP)
        w.say(400, """{"error":"access_denied"}"""); assertTrue((w.client.look(APP, c) as Look.No).why.startsWith("You said no"))
        w.time += 301_000; assertTrue((w.client.look(APP, c) as Look.No).why.startsWith("The code ran out"))
        assertFalse(w.client.signedIn)
    }

    @Test fun anApplicationNotSetUpSaysWhatToDo() {
        val w = Web().say(401, """{"error":"invalid_client"}""")
        assertEquals(DiscordWebClient.NOT_SET_UP, runCatching { w.client.code(APP) }.exceptionOrNull()?.message)
    }

    @Test fun onlyAPageOfDiscordsIsOpened() {
        for (bad in listOf("https://discord.com.evil.example/activate", "http://discord.com/activate", "https://evildiscord.com/x")) {
            val w = Web().say(200, """{"device_code":"d","user_code":"U","verification_uri_complete":"$bad","verification_uri":"$bad"}""")
            assertEquals("https://discord.com/activate", w.client.code(APP).page)
        }
    }

    @Test fun theSongGoesStraightToDiscordAndTheNextOneTakesItsPlace() {
        val w = Web().signIn()
        w.say(200, """{"token":"s1","activities":[{"type":2}]}""")
        assertEquals(Said.Shown(2), w.client.show(song, "android"))
        val sent = w.asked[0]
        assertEquals(DiscordWebClient.SESSIONS, sent.url); assertEquals("a1", sent.token); assertEquals(null, sent.json!!["token"])
        val a = sent.json!!["activities"][0]
        assertEquals(APP, a["application_id"].str); assertEquals("Radon Player", a["name"].str); assertEquals("android", a["platform"].str)
        assertEquals("Halo", a["details"].str); assertEquals("\"5\"", a.path("timestamps", "start").toString())
        w.say(200, """{"token":"s2","activities":[{"type":2}]}""")
        w.client.show(song, "android")
        assertEquals("the same session, not a second one", "s1", w.asked[1].json!!["token"].str); assertEquals("s2", w.client.saved.session)
    }

    @Test fun aPauseTakesItAway() {
        val w = Web().signIn().say(200, """{"token":"s1"}"""); w.client.show(song, "desktop")
        w.say(204); assertEquals(Said.Shown(null), w.client.clear())
        assertEquals("${DiscordWebClient.SESSIONS}/delete", w.asked.last().url); assertEquals("s1", w.asked.last().json!!["token"].str)
        assertFalse(w.client.showing)
        val n = w.asked.size; w.client.clear(); assertEquals("nothing shown: nothing asked", n, w.asked.size)
    }

    /** The app closed with a song on: the next start knows it, and takes it away. */
    @Test fun whatWasLeftShowingIsKnownAtTheNextStart() {
        val w = Web().signIn().say(200, """{"token":"s1"}"""); w.client.show(song, "desktop")
        val next = w.client(); assertTrue(next.showing)
        w.say(204); next.clear(); assertFalse(next.showing)
    }

    @Test fun theSignInIsRenewedByItself() {
        val w = Web().signIn(); w.time += 604_800_000L
        w.say(200, """{"access_token":"a2","refresh_token":"r2","expires_in":604800}""").say(200, """{"token":"s1"}""")
        assertEquals(Said.Shown(null), w.client.show(song, "android"))
        assertTrue("refresh_token" to "r1" in w.asked[0].form!!); assertEquals("a2", w.asked[1].token)
        assertEquals("r2", w.client().saved.refresh)
    }

    @Test fun aKeyTakenBackIsRenewedOnce() {
        val w = Web().signIn()
        w.say(401).say(200, """{"access_token":"a2","refresh_token":"r2"}""").say(200, """{"token":"s1"}""")
        assertEquals(Said.Shown(null), w.client.show(song, "android"))
        w.say(401).say(200, """{"access_token":"a3","refresh_token":"r3"}""").say(401)
        assertTrue("not for ever", w.client.show(song, "android") is Said.Away)
    }

    @Test fun aSignInDiscordEndedIsSignedOut() {
        val w = Web().signIn(); w.time += 604_800_000L
        w.say(400, """{"error":"invalid_grant"}""")
        assertEquals(Said.Away(DiscordWebClient.ENDED), w.client.show(song, "android"))
        assertFalse(w.client.signedIn); assertFalse(w.file.exists())
    }

    /** No internet isn't a sign-out: it waits, longer each time, and goes on. */
    @Test fun noInternetWaitsAndKeepsTheSignIn() {
        val w = Web().signIn(); w.time += 604_800_000L
        val waits = List(5) { w.say(0); (w.client.show(song, "android") as Said.Wait).ms }
        assertEquals(listOf(15_000L, 30_000L, 60_000L, 120_000L, 120_000L), waits)
        assertTrue(w.client.signedIn)
        w.say(200, """{"access_token":"a2","refresh_token":"r2"}""").say(200, """{"token":"s1"}"""); w.client.show(song, "android")
        w.say(503); assertEquals("short again once it has answered", 15_000L, (w.client.show(song, "android") as Said.Wait).ms)
    }

    @Test fun askedToWaitItWaits() {
        val w = Web().signIn()
        w.say(202, """{"retry_after":4000}"""); assertEquals("(thousandths)", 4000L, (w.client.show(song, "android") as Said.Wait).ms)
        w.say(429, """{"retry_after":2.5}"""); assertEquals("(seconds)", 2500L, (w.client.show(song, "android") as Said.Wait).ms)
    }

    @Test fun aSessionThatRanOutIsMadeAnew() {
        val w = Web().signIn().say(200, """{"token":"s1"}"""); w.client.show(song, "android")
        w.say(404).say(200, """{"token":"s2"}""")
        assertEquals(Said.Shown(null), w.client.show(song, "android"))
        assertEquals(null, w.asked.last().json!!["token"]); assertEquals("s2", w.client.saved.session)
    }

    @Test fun aRefusedSongAndAClosedDoorAreToldApart() {
        val w = Web().signIn()
        w.say(400, """{"message":"Invalid Form Body"}"""); assertTrue(w.client.show(song, "android") is Said.Refused)
        w.say(403, """{"message":"Missing Access"}"""); assertEquals(Said.Away("Discord said no (403: Missing Access)"), w.client.show(song, "android"))
        assertTrue("still signed in: tried again later", w.client.signedIn)
    }

    @Test fun signingOutTakesItAwayAndForgets() {
        val w = Web().signIn().say(200, """{"token":"s1"}"""); w.client.show(song, "android"); w.asked.clear()
        w.say(204).say(200); w.client.signOut()
        assertEquals(listOf("${DiscordWebClient.SESSIONS}/delete", "${DiscordWebClient.API}/oauth2/token/revoke"), w.asked.map { it.url })
        assertFalse(w.client.signedIn); assertFalse(w.file.exists())
        w.asked.clear(); assertTrue(w.client.show(song, "android") is Said.Away); assertTrue(w.asked.isEmpty())
    }

    private companion object {
        const val APP = "123456789012345678"
        const val CODE = """{"device_code":"d1","user_code":"ABCD-EFGH","verification_uri":"https://discord.com/activate","verification_uri_complete":"https://discord.com/activate?user_code=ABCD-EFGH","expires_in":300,"interval":5}"""
    }
}
