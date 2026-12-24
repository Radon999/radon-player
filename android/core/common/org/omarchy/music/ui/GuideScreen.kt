package org.omarchy.music.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Features and Changelog (the menu), in big type as the lyrics are. Features: everything the app does (FEATURES.md,
 *  each feature in the section it belongs with). Changelog: what each update brought, the newest first, like patch notes
 *  (CHANGELOG.md); it starts with the updates after the one that added it. */
@Composable
fun GuideScreen(ui: Ui, changelog: Boolean = false) {
    val lines = remember(changelog) {
        val all = (if (changelog) CHANGELOG else FEATURE_GUIDE).lines().filter { it.isNotBlank() }
        if (changelog && all.none { it.startsWith("## ") })
            all + "Nothing new yet. When Radon Player is updated, what each update adds or fixes shows up here, the newest at the top."
        else all
    }
    // (8.4.44, the owner's: "organize the Features tab with drop-downs. Much like the website, it is a little
    // overwhelming looking through it") Features: each section folded under its name (and how many features it has),
    // tapped to open; what comes before the first section (what it works best with) stays open. (8.4.48, the owner's: "make
    // the changelog show with drop-downs so it's easier to scroll through") The changelog the same: each update folded.
    val sections = remember(changelog) { foldSections(lines) }
    val open = remember(changelog) { mutableStateListOf<Int>() }
    FullScreen(if (changelog) "Changelog" else "Features", { if (changelog) ui.changelog = false else ui.guide = false }) {
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp).navigationBarsPadding()) {
            run {
                val intro = lines.takeWhile { !it.trim().startsWith("## ") }
                items(intro.size) { i -> GuideLine(intro[i].trim()) }
                if (sections.isNotEmpty()) item {
                    val all = open.size == sections.size
                    Text(if (all) "Close all" else "Open all", style = T.body.copy(fontSize = 18.sp, color = C.accent, fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(top = 14.dp, bottom = 4.dp).clickable {
                            open.clear(); if (!all) open.addAll(sections.indices) })
                }
                for ((n, sec) in sections.withIndex()) {
                    item(key = "h$n") {
                        val on = n in open
                        Row(Modifier.fillMaxWidth().clickable { if (on) open.remove(n) else open.add(n) }.padding(top = 18.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(if (on) "▾  " else "▸  ", style = T.title.copy(fontSize = 26.sp, color = C.accent))
                            Text(rich(sec.first), style = T.title.copy(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, color = C.accent),
                                modifier = Modifier.weight(1f))
                            val count = sec.second.count { it.trim().startsWith("- ") || it.trim().startsWith("* ") }
                            if (count > 0) Text("$count", style = T.body.copy(fontSize = 18.sp, color = C.muted), modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                    if (n in open) items(sec.second.size, key = { "s$n-$it" }) { i -> GuideLine(sec.second[i].trim()) }
                }
            }
        }
    }
}

/** The Features' sections: each "## " heading and the lines under it, up to the next. */
private fun foldSections(lines: List<String>): List<Pair<String, List<String>>> {
    val out = ArrayList<Pair<String, MutableList<String>>>()
    for (l in lines) {
        val t = l.trim()
        if (t.startsWith("## ")) out += t.drop(3) to mutableListOf()
        else out.lastOrNull()?.second?.add(l)
    }
    return out
}

@Composable
private fun GuideLine(l: String) {
    when {
        l.startsWith("# ") -> Text(rich(l.drop(2)), style = T.title.copy(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
        l.startsWith("## ") -> Text(rich(l.drop(3)), style = T.title.copy(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, color = C.accent),
            modifier = Modifier.padding(top = 26.dp, bottom = 6.dp))
        l.startsWith("### ") -> Text(rich(l.drop(4)), style = T.title.copy(fontSize = 23.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
        // (8.4.48, the owner's: "add a space in between each feature so it doesn't look like a wall of text")
        l.startsWith("- ") || l.startsWith("* ") -> Text(rich("•  " + l.drop(2)), style = T.body.copy(fontSize = 20.sp, lineHeight = 28.sp),
            modifier = Modifier.padding(vertical = 13.dp))
        l == "---" -> Column(Modifier.padding(vertical = 8.dp)) {}
        else -> Text(rich(l), style = T.body.copy(fontSize = 20.sp, lineHeight = 29.sp), modifier = Modifier.padding(vertical = 6.dp))
    }
}

/** **bold** and *italic* as Markdown has them. */
private fun rich(s: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < s.length) {
        when {
            s.startsWith("**", i) && s.indexOf("**", i + 2) > 0 -> { val e = s.indexOf("**", i + 2)
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold)); append(s.substring(i + 2, e)); pop(); i = e + 2 }
            s[i] == '*' && s.indexOf('*', i + 1) > 0 -> { val e = s.indexOf('*', i + 1)
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic)); append(s.substring(i + 1, e)); pop(); i = e + 1 }
            s[i] == '`' && s.indexOf('`', i + 1) > 0 -> { val e = s.indexOf('`', i + 1); append(s.substring(i + 1, e)); i = e + 1 }
            else -> { append(s[i]); i++ }
        }
    }
}
