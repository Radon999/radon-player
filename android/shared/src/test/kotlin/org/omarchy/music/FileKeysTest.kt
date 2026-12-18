package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** (8.4.23, the owner's) A download and the folder scan naming one file two ways are one file, not two songs. */
class FileKeysTest {
    @Test fun oneFileWrittenTwoWaysIsOneFile() {
        assertTrue(FileKeys.same("C:\\Users\\R\\Music\\Artists\\Glass Animals\\How To Be A Human Being\\Poplar St.flac",
            "C:/Users/R/Music/Artists/Glass Animals/How to Be a Human Being/Poplar St.flac"))
        assertTrue(FileKeys.same("c:\\music\\a.flac", "C:\\Music\\A.FLAC"))
        assertEquals("c:/music", FileKeys.key("C:\\Music\\"))
    }

    @Test fun otherFilesStayApart() {
        assertFalse(FileKeys.same("C:/Music/a.flac", "C:/Music/b.flac"))
        assertFalse("Linux tells capitals apart", FileKeys.same("/home/r/Music/A.flac", "/home/r/Music/a.flac"))
        assertFalse(FileKeys.same("content://media/external/audio/media/12", "content://media/external/audio/media/13"))
        assertFalse(FileKeys.same("", ""))
        assertFalse(FileKeys.same(null, "C:/a.flac"))
    }
}
