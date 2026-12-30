package org.omarchy.music.desktop

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import org.omarchy.music.JSON
import java.io.File

/** Where your music is at the very first start, before you have chosen folders. */
object FirstFolders {
    private val home = File(System.getProperty("user.home"))
    /** The settings of the Python app (up to 2.x), whose music folders are taken over. */
    private val pythonState = File(home, ".local/state/omarchy-music.json")

    /** RADON_MUSIC's folders (separated by ;), else the Python app's, else your Music folder. */
    fun find(): List<File> {
        System.getenv("RADON_MUSIC")?.let { env -> return env.split(';').filter { it.isNotBlank() }.map(::File).filter { it.isDirectory } }
        val theirs = runCatching {
            (JSON.parseToJsonElement(pythonState.readText()) as JsonObject)["folders"]!!.jsonArray.map { File(it.jsonPrimitive.content) }
        }.getOrDefault(emptyList()).filter { it.isDirectory }
        return theirs.ifEmpty { listOf(File(home, "Music")).filter { it.isDirectory } }
    }
}
