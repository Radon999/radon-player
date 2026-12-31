package org.omarchy.music

import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.performClick
import java.io.File
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.ui.C
import org.omarchy.music.ui.DiscordSignIn

/** Signing in to Discord from Settings, and the song going straight there. Discord is made up: nothing goes online. */
class DiscordWebTest {
    private fun answer(code: Int, json: String = "{}") = DiscordWebClient.Answer(code, JSON.parseToJsonElement(json) as JsonObject)
    private val asked = java.util.concurrent.CopyOnWriteArrayList<DiscordWebClient.Ask>()
    @Volatile private var approved = false

    private fun discord(q: DiscordWebClient.Ask): DiscordWebClient.Answer {
        asked += q
        return when {
            q.url.endsWith("/device/authorize") -> answer(200, """{"device_code":"d","user_code":"ABCD-EFGH","verification_uri":"https://discord.com/activate","interval":2,"expires_in":300}""")
            q.url.endsWith("/oauth2/token") -> if (approved) answer(200, """{"access_token":"a","refresh_token":"r","expires_in":604800}""") else answer(400, """{"error":"authorization_pending"}""")
            q.url.endsWith("/oauth2/@me") -> answer(200, """{"application":{"name":"Radon Player"},"user":{"username":"listener"}}""")
            q.url.endsWith("/headless-sessions") -> answer(200, """{"token":"s1","activities":[{"type":2}]}""")
            else -> answer(204)
        }
    }

    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    @Test fun signingInFromSettingsShowsTheSongWithoutTheDiscordApp() {
        Harness.ctx
        val was = Harness.ui { Discord.on }; val kind = Discord.kind
        val out = File(System.getProperty("user.dir"), "build").apply { mkdirs() }
        DiscordWeb.standIn = ::discord
        try {
            Harness.ui { Discord.setOn(true); Discord.setKind(Discord.LISTEN) }
            androidx.compose.ui.test.runComposeUiTest {
                setContent { androidx.compose.material3.Surface(color = C.bg) { DiscordSignIn() } }
                fun has(s: String) = onAllNodes(androidx.compose.ui.test.hasText(s, substring = true)).fetchSemanticsNodes().isNotEmpty()
                fun tap(s: String) = onAllNodes(androidx.compose.ui.test.hasText(s))[0].performClick()
                fun picture(name: String) = onAllNodes(androidx.compose.ui.test.isRoot()).fetchSemanticsNodes().indices.last().let { i ->
                    javax.imageio.ImageIO.write(onAllNodes(androidx.compose.ui.test.isRoot())[i].captureToImage().toAwtImage(), "png", File(out, name)) }
                assertTrue("it says no sign-in is needed", has("You don't need to sign in"))
                picture("shown-discord-row.png")
                tap("Sign in to Discord")
                waitUntil("what it is for", 5000) { has("Only needed if you want") }
                picture("shown-discord-about.png")
                assertTrue("nothing asked of Discord before you say so", asked.isEmpty())
                tap("Get a code")
                waitUntil("the code", 8000) { has("ABCD-EFGH") }
                picture("shown-discord-code.png")
                assertFalse(DiscordWeb.client.signedIn)
                approved = true
                waitUntil("signed in, by itself", 15000) { has("Signed in as listener") }
                assertFalse("its window is gone", has("ABCD-EFGH"))
                waitForIdle(); Thread.sleep(500); waitForIdle()   // (its window has faded away)
                picture("shown-discord-signed.png")
            }
            assertTrue(DiscordWeb.ready)
            assertTrue("not in a sync", DiscordWebClient.FILE in SyncRules.NOT_FILES)
            assertFalse("not in a backup", DiscordWebClient.FILE in Backup.HELD)
        } finally {
            Harness.ui { DiscordWeb.signOut() }
            Harness.until("signed out") { asked.any { it.url.endsWith("/revoke") } }
            assertFalse(DiscordWeb.client.signedIn)
            DiscordWeb.standIn = null
            Harness.ui { Discord.setOn(was); Discord.setKind(kind) }
        }
    }

    /** Closed to us for now: the Discord app's way, still signed in, and Refresh tries again at once. */
    @Test fun aNoFromDiscordGoesBackToTheDiscordApp() {
        Harness.ctx
        DiscordWeb.standIn = ::discord; approved = true
        try {
            Harness.ui { DiscordWeb.signIn() }
            Harness.until("signed in") { DiscordWeb.client.signedIn && DiscordWeb.ready && DiscordWeb.step == DiscordWeb.Step.None }   // (all of the sign-in done)
            Harness.ui { DiscordWeb.away("403") }
            assertFalse(DiscordWeb.ready); assertTrue(DiscordWeb.client.signedIn); assertTrue(DiscordWeb.note.contains("through the Discord app"))
            Harness.ui { Discord.refresh() }
            assertEquals(true, DiscordWeb.ready)
        } finally {
            asked.clear(); Harness.ui { DiscordWeb.signOut() }
            Harness.until("signed out") { asked.any { it.url.endsWith("/revoke") } }
            DiscordWeb.standIn = null
        }
    }
}
