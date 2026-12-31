package org.omarchy.music

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** (9.1.11, the owner's: "take a look at the security of those sign-ins") No sign-in is in Android's own backup. */
class SignInsStayHereTest {
    @Test fun androidsBackupLeavesEverySignInOut() {
        val app = listOf(File("src/main"), File("app/src/main")).first { File(it, "AndroidManifest.xml").isFile }
        val new = File(app, "res/xml/backup_rules.xml").readText().substringAfter("<cloud-backup>").substringBefore("</cloud-backup>")
        val old = File(app, "res/xml/backup_rules_old.xml").readText()
        for (f in SignInFiles.ALL) for (r in listOf(new, old)) assertTrue("$f is left out", "<exclude domain=\"file\" path=\"$f\" />" in r)
        for (r in listOf(new, old)) assertTrue("the AI key too", "<exclude domain=\"sharedpref\" path=\"${SignInFiles.PREFS}.xml\" />" in r)
        for (r in listOf(new, old)) assertTrue("the pages' cookies too", "path=\"app_webview\"" in r)
        val manifest = File(app, "AndroidManifest.xml").readText()
        assertTrue("@xml/backup_rules\"" in manifest && "@xml/backup_rules_old\"" in manifest)
    }
}
