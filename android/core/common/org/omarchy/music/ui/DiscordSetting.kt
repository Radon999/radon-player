package org.omarchy.music.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import org.omarchy.music.Discord
import org.omarchy.music.DiscordWeb
import org.omarchy.music.Music

/** Under Discord in Settings (the PC): the name Discord shows. Discord shows the name of the application on its developer
 *  portal whose ID the app uses, so making one called "Radon Player" and pasting its ID here makes it say "Listening to
 *  Radon Player". Empty: the built-in one. */
@Composable
fun DiscordAppId() {
    if (!Discord.supported) return
    var open by remember { mutableStateOf(false) }
    var id by remember { mutableStateOf(if (Discord.ownAppId) Discord.appId else "") }
    val links = LocalUriHandler.current
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.End) {
        Pill(if (open) "Close" else "Change the name", quiet = true) { open = !open }
    }
    if (!open) return
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Field(id, "Application ID (a long number)") { id = it.filter { c -> c.isDigit() } }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.End) {
            Pill("Open Discord's site", quiet = true) { runCatching { links.openUri("https://discord.com/developers/applications") } }
            Spacer(Modifier.width(6.dp))
            if (Discord.ownAppId) {
                Pill("Use the built-in one", quiet = true) { Discord.setAppId(""); id = ""; open = false; Music.toast("Using the built-in Discord name") }
                Spacer(Modifier.width(6.dp))
            }
            Pill("Save") {
                if (Discord.setAppId(id)) { open = false; Music.toast(if (id.isEmpty()) "Using the built-in Discord name" else "Saved: Discord shows your application's name") }
                else Music.toast("That isn't an Application ID: it's a number of 17 to 20 digits")
            }
        }
    }
}

/** (9.1.11, the owner's: "make sure to let people know that it works without signing in. Signing in is only if you want
 *  it to always show, even when Discord app isn't open") Under Discord in Settings: signing in, for who wants it. */
@Composable
fun DiscordSignIn() {
    DiscordWeb.version
    val me = DiscordWeb.client
    val signed = me.signedIn
    var ask by remember { mutableStateOf(false) }
    var out by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp)) {
        Text("Always show (optional)", style = T.sub, color = C.fg)
        Text(if (signed) "Signed in${me.saved.user.ifEmpty { null }?.let { " as $it" } ?: ""}: your songs show even when the Discord app is closed. Pausing takes them away."
            else DISCORD_NO_SIGN_IN, style = T.sub)
        if (signed && me.saved.app != Discord.appId) Text("You signed in before changing the name. Sign out and in again to have the new one show.", style = T.sub, modifier = Modifier.padding(top = 4.dp))
        DiscordWeb.note.takeIf { it.isNotEmpty() }?.let { Text(it, style = T.sub, modifier = Modifier.padding(top = 4.dp)) }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.End) {
            if (signed) Pill("Sign out", quiet = true) { out = true } else Pill("Sign in to Discord", quiet = true) { ask = true }
        }
    }
    if (out) AlertDialog(onDismissRequest = { out = false }, containerColor = C.light,
        title = { Text("Sign out of Discord?", style = T.title) },
        text = { Text("Your songs still show on Discord, through the Discord app, while it's open.", style = T.sub) },
        confirmButton = { TextButton({ out = false; DiscordWeb.signOut(); Music.toast("Signed out: songs go through the Discord app again") }) { Text("Sign out", color = C.accent) } },
        dismissButton = { TextButton({ out = false }) { Text("Cancel", color = C.muted) } })
    if (ask && signed) ask = false   // (approved: done)
    if (ask) DiscordSignInDialog { ask = false; DiscordWeb.cancel() }
}

@Composable
private fun DiscordSignInDialog(close: () -> Unit) {
    val links = LocalUriHandler.current
    val clip = LocalClipboardManager.current
    val step = DiscordWeb.step
    val code = (step as? DiscordWeb.Step.Show)?.code
    AlertDialog(onDismissRequest = {}, containerColor = C.light,   // (a tap beside it, coming back from Discord's page, mustn't end it)
        title = { Text("Sign in to Discord", style = T.title) },
        text = {
            Column {
                when {
                    code != null -> {
                        Text("On Discord's page, check that this is the code, then approve it:", style = T.sub)
                        Text(code.user, style = T.title, color = C.accent, modifier = Modifier.padding(vertical = 10.dp))
                        Text("Then come back here. This closes by itself once you've approved it.\n\nNever approve a code someone else sends you, and only type your password on a page whose address is discord.com.", style = T.sub)
                        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.End) {
                            Pill("Copy the code", quiet = true) { clip.setText(AnnotatedString(code.user)); Music.toast("Code copied") }
                        }
                    }
                    step is DiscordWeb.Step.Asking -> Text("Asking Discord for a code…", style = T.sub)
                    else -> {
                        if (step is DiscordWeb.Step.Problem) Text(step.why, style = T.sub, color = C.fg, modifier = Modifier.padding(bottom = 10.dp))
                        Text(DISCORD_SIGN_IN_ABOUT, style = T.sub)
                    }
                }
            }
        },
        confirmButton = {
            if (code != null) TextButton({ runCatching { links.openUri(code.page) } }) { Text("Open Discord's page", color = C.accent) }
            else if (step !is DiscordWeb.Step.Asking) TextButton({ DiscordWeb.signIn() }) { Text(if (step is DiscordWeb.Step.Problem) "Try again" else "Get a code", color = C.accent) }
        },
        dismissButton = { TextButton(close) { Text("Cancel", color = C.muted) } })
}

internal const val DISCORD_NO_SIGN_IN = "You don't need to sign in: your songs show while the Discord app is running. Sign in only if you want them to always show, even with the Discord app closed."
internal const val DISCORD_SIGN_IN_ABOUT = "Only needed if you want your songs to show with the Discord app closed. Without it, they show while the Discord app is running, as before.\n\n" +
    "You sign in once, on Discord's own page: Radon Player never sees your password.\n\n" +
    "Discord's page will also mention your friends list. Discord has no smaller permission for this. Radon Player only sends the song you're playing and reads your name, never your friends or messages.\n\n" +
    "You can sign out here at any time."
