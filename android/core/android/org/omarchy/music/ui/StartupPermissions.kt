package org.omarchy.music.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import org.omarchy.music.Music

/** Everything the app needs Android's leave for, asked for as the app starts, at every start until it is allowed, so
 *  each thing works the first time it is used (the visualizer on Now playing among them: Android gives an app the
 *  sound to draw only with the microphone permission).
 *
 *  First Android's own questions, one after another, for what it still asks about: your music, the microphone (the
 *  visualizer), notifications, Nearby devices (Ignore Bluetooth devices, Android 14 on). Then, for what is left (All files access, which Android only gives on its own page; or
 *  one you refused twice, which Android no longer asks about), a box that says what is missing and why, and opens the
 *  page to turn it on. "Not now" closes the box until the next start. */
@Composable
fun StartupPermissions() {
    val ctx = LocalContext.current
    val audio = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    fun has(p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED
    // What Android asks about itself: (the permission, what it is for)
    fun missing(): List<Pair<String, String>> = buildList {
        if (!has(audio)) add(audio to "Music and audio: to see the songs on this phone")
        if (!has(Manifest.permission.RECORD_AUDIO)) add(Manifest.permission.RECORD_AUDIO to
            "Microphone: for the visualizer (Android lets an app draw the sound playing only with this; nothing is recorded), for speaking a search, " +
            "and so you can answer the DJ out loud, even with another app in front like a map (only for a few seconds after it asks you something, with a beep first)")
        if (Build.VERSION.SDK_INT >= 33 && !has(Perm.NOTIFY)) add(Perm.NOTIFY to "Notifications: the player in your notifications and on the lock screen")
        // Nearby devices (Android 14 on, where it's of use): two permissions, one question
        if (org.omarchy.music.BtActive.there) listOf(Perm.NEARBY, Perm.NEARBY_SCAN).filter { !has(it) }.forEach { add(it to
            "Nearby devices: for Ignore Bluetooth devices to give your headphones the music back when your car takes it (the app sees which Bluetooth devices are connected, nothing else)") }
    }
    var asked by remember { mutableStateOf(false) }   // Android's own questions have been put (or there were none to put)
    var later by remember { mutableStateOf(false) }   // Not now: until the next start
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { got ->
        asked = true
        if (got[audio] == true) Music.rescan()
        if (got[Perm.NEARBY] == true || got[Perm.NEARBY_SCAN] == true) runCatching { org.omarchy.music.IgnoreBt.apply() }
        Music.resumed++   // what waited for a permission (the visualizer) looks again
    }
    LaunchedEffect(Unit) {
        val m = missing().map { it.first }
        if (m.isNotEmpty()) launcher.launch(m.toTypedArray()) else asked = true
    }
    val resumed = Music.resumed   // back from Android's settings: looked at again
    val left = remember(resumed, asked) { missing() }
    // (8.4.3, the owner's) The ones Android puts on a page of its own (no question it can ask): All files access, and
    // the lock screen player's full-screen notifications and installing updates, asked here too: every permission the
    // app needs, at the start, whatever it is
    val pages = remember(resumed, asked) {
        runCatching { appPermissions().filter { !it.has && it.open in setOf("allfiles", "fullscreen", "install") } }.getOrDefault(emptyList()) }
    if (!asked || later || (left.isEmpty() && pages.isEmpty())) return
    AlertDialog(onDismissRequest = { later = true }, containerColor = C.light,
        title = { Text("Radon Player still needs your leave", style = T.head) },
        text = {
            Column {
                Text("So that everything works from the start, turn these on:", style = T.body, modifier = Modifier.padding(bottom = 6.dp))
                left.map { it.second }.distinct().forEach { why -> Text("• $why", style = T.sub, modifier = Modifier.padding(vertical = 2.dp)) }
                if (left.isNotEmpty()) TextButton({ runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }) {
                    Text("Allow these (open Permissions)", color = C.accent) }
                for (p in pages) {
                    Text("• ${p.name}: ${p.forWhat.replaceFirstChar { it.lowercase() }}", style = T.sub, modifier = Modifier.padding(top = 6.dp))
                    TextButton({ openSystemSettings(p.open) }) { Text("Allow ${p.name}", color = C.accent) }
                }
                Text("Settings › Permissions says what each one is for. Your music plays without them; you'll be asked again " +
                    "next time the app starts.", style = T.sub, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton({ later = true }) { Text("Done", color = C.accent) } },
        dismissButton = { TextButton({ later = true }) { Text("Not now", color = C.muted) } })
}
