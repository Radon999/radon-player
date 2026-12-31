package org.omarchy.music

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.util.concurrent.Semaphore
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.ui.C
import org.omarchy.music.ui.UpdateRow

/** (The owner's: an update has a bar and goes on in the background) The PC's Update, from a server of the test's own that sends the
 *  file as it is let to: how far it is in Settings and by the tray icon, done with no window of the app's in front, stopped, and failed.
 *  Settings' row as it looks: build/shown-update-bar.png. */
class UpdateInBackgroundTest {
    private val data = ByteArray(4_000_000) { (it * 7).toByte() }
    private val go = Semaphore(0)
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 4).apply {
        createContext("/app") { x -> x.sendResponseHeaders(200, data.size.toLong())
            runCatching { x.responseBody.use { o -> for (i in 0 until 4) { go.acquire(); o.write(data, i * 1_000_000, 1_000_000); o.flush() } } } }
        createContext("/gone") { x -> x.sendResponseHeaders(404, -1); x.close() }
        executor = java.util.concurrent.Executors.newCachedThreadPool { r -> Thread(r).apply { isDaemon = true } }
        start()
    }
    private val to = File.createTempFile("radon-update", ".msi")
    private fun url(p: String) = "http://127.0.0.1:${server.address.port}/$p"
    private var installed: File? = null
    private fun begin(p: String) = Harness.ui { SongNotes.take(); Updater.tryOut("99.0.0", url(p), to) { installed = it } }
    @After fun end() { go.release(9); server.stop(0); to.delete() }

    private fun shot(rows: String) = Harness.ui {
        val s = ImageComposeScene(900, 300, Density(2f)) { Box(Modifier.width(450.dp).background(C.bg)) { Column(Modifier.padding(16.dp)) { UpdateRow("99.0.0", null) } } }
        try { for (i in 0L..5L) s.render(i * 50_000_000)
            File(System.getProperty("user.dir"), "build").apply { mkdirs() }.resolve("shown-update-$rows.png").writeBytes(s.render(400_000_000).encodeToData()!!.bytes)
        } finally { s.close() }
    }

    @Test fun itSaysHowFarItIsAndWaitsForYouWhenAnotherAppIsInFront() {
        Harness.ctx; begin("app")
        go.release(2)
        Harness.until("half of it") { Updater.words == "50% (2 of 4 MB)" }
        assertEquals("working", Updater.state); assertEquals(0.5f, Updater.part!!, 0.001f)
        assertEquals("the tray icon says it", "Downloading Radon Player 99.0.0: 50% (2 of 4 MB)", Updater.line)
        assertFalse("not there under its name before it's whole", to.exists())
        shot("bar")
        go.release(2)
        Harness.until("downloaded") { Updater.state == "confirm" }   // (the tests have no window: another program is in front)
        assertNull("the app isn't closed under you", installed); assertNull(Updater.line)
        assertTrue("said by the clock", Harness.ui { SongNotes.take() }.any { it.first == "Radon Player 99.0.0 is downloaded" })
        shot("ready")
        Harness.ui { Updater.askAgain(null) }
        assertEquals(to, installed); assertArrayEquals(data, to.readBytes())
    }

    @Test fun cancelStopsIt() {
        Harness.ctx; begin("app"); go.release(1)
        Harness.until("a quarter of it") { (Updater.part ?: 0f) >= 0.25f }
        Harness.ui { Updater.cancel() }; go.release(1)
        Harness.until("stopped") { Updater.state == "" }
        assertFalse(to.exists() || File(to.path + ".part").exists()); assertNull(installed); assertNull(Updater.line)
    }

    @Test fun whatWentWrongIsSaid() {
        Harness.ctx; begin("gone")
        Harness.until("said") { Updater.state.startsWith("Couldn't update") }
        assertTrue(Harness.ui { SongNotes.take() }.any { it.first == "Radon Player wasn't updated" })
        shot("failed"); assertNull(installed)
    }
}
