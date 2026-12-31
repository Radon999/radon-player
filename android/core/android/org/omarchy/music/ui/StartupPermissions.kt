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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import org.omarchy.music.IgnoreBt
import org.omarchy.music.Music

/** Everything the app needs Android's leave for, asked for as the app starts, at every start until it is allowed.
 *  (8.4.3, the owner's) One permission at a time, each saying exactly which features need it, then Allow: Android's own
 *  question for it, or its page in Android's settings (All files access, full-screen notifications, installing
 *  updates, and any you refused twice, which Android no longer asks about). Not now goes on to the next one; the ones
 *  allowed already are never shown. Asked again at the next start for the ones still not allowed. */
@Composable
fun StartupPermissions() {
    val ctx = LocalContext.current
    fun has(p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED
    val resumed = Music.resumed   // back from Android's settings: looked at again
    var skipped by remember { mutableStateOf(setOf<String>()) }   // Not now, until the next start
    var refused by remember { mutableStateOf(setOf<String>()) }   // Android didn't ask (refused twice): its page instead
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { got ->
        val audio = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
        if (got[audio] == true) Music.rescan()
        if (got[Perm.NEARBY] == true || got[Perm.NEARBY_SCAN] == true) runCatching { IgnoreBt.apply() }
        Music.resumed++   // what waited for a permission (the visualizer) looks again
    }
    var asking by remember { mutableStateOf("") }   // the one whose question Android was just asked
    val left = remember(resumed, skipped, refused, asking) {
        runCatching { appPermissions().filter { !it.has && it.name !in skipped } }.getOrDefault(emptyList()) }
    // Android answered without asking (refused for good): its page is offered instead
    LaunchedEffect(resumed) { if (asking.isNotEmpty() && left.any { it.name == asking }) refused = refused + asking; asking = "" }
    val p = left.firstOrNull() ?: return
    val n = left.size
    AlertDialog(onDismissRequest = { skipped = skipped + p.name }, containerColor = C.light,
        title = { Text("Allow ${p.name}?", style = T.head) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(p.forWhat + ".", style = T.body, modifier = Modifier.padding(bottom = 6.dp))
                Text("What needs it:", style = T.sub)
                p.features.forEach { Text("•  $it", style = T.sub, modifier = Modifier.padding(vertical = 2.dp)) }
                Text((if (n > 1) "${n - 1} more after this one. " else "") + "Your music plays without it; you'll be asked again " +
                    "next time the app starts. Settings › Permissions lists them all.", style = T.sub, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton({
            val ask = p.asks.filter { !has(it) }
            if (ask.isNotEmpty() && p.name !in refused) { asking = p.name; launcher.launch(ask.toTypedArray()) }
            else if (ask.isNotEmpty()) runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            else openSystemSettings(p.open)
        }) { Text(if (p.asks.isEmpty() || p.name in refused) "Allow (opens settings)" else "Allow", color = C.accent) } },
        dismissButton = { TextButton({ skipped = skipped + p.name }) { Text("Not now", color = C.muted) } })
}
