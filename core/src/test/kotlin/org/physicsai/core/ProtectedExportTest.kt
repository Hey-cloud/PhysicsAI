package org.physicsai.core

import java.util.Base64
import kotlin.test.*

class ProtectedExportTest {
    private fun phrase() = "Synthetic é sample".toCharArray()
    private val record = Record("Synthetic experiment","Private notes",1,track=Track(
        listOf(Observation(7,Point(12.0,25.0),.95)),100,100,"Synthetic",null,"Stopped",null,
        frames=listOf(GrayFrame.from(0,2,1,byteArrayOf(4,9)))))

    @Test fun portableAndRedacted() {
        val password = phrase()
        val a = ProtectedExport.seal(record,password)
        assertTrue(password.all { it.code==0 })
        val b = ProtectedExport.seal(record,phrase())
        assertFalse(a.contentEquals(b))
        assertFalse(record.title in a.decodeToString())
        val preview = ProtectedExport.open(a.inputStream(),phrase())
        assertEquals(record.encode(),preview.json)
        assertEquals(record.title,preview.title)
        assertTrue(Record.read(preview.json).track!!.frames.isEmpty())
        assertTrue(record.track!!.frames.isNotEmpty())
    }

    @Test fun independentSyntheticVector() {
        // Node crypto PBKDF2 and AES-GCM. Fixed fixture-only salt and IV bytes 0..27.
        val file = Base64.getDecoder().decode("UEFJWAEAAQIDBAUGBwgJCgsMDQ4PEBESExQVFhcYGRobIxwP7NaVDOO625GiWlh8FD3Hi8S4Fshzb3zTbHxZS1v4Ogxae1I8jAOZ+DCY0q4vtP8EnMrQs46cv0HUqlMRz0YVyEjjCXNDufRQzUHU")
        val preview = ProtectedExport.open(file.inputStream(),phrase())
        assertEquals("Fixture",preview.title)
        assertEquals("Offline",preview.notes)
        assertEquals(7,preview.createdMs)
    }

    @Test fun failClosedOnDamageWrongPasswordAndCancellation() {
        val bytes = ProtectedExport.seal(record,phrase())
        val wrong = "Another synthetic phrase".toCharArray()
        assertFails { ProtectedExport.open(bytes.inputStream(),wrong) }
        assertTrue(wrong.all { it.code==0 })
        for (i in listOf(4,6,27,34,bytes.lastIndex)) {
            val edited = bytes.copyOf()
            edited[i] = (edited[i].toInt() xor 1).toByte()
            assertFails { ProtectedExport.open(edited.inputStream(),phrase()) }
        }
        assertFails { ProtectedExport.open(bytes.copyOf(35).inputStream(),phrase()) }
        assertFails { ProtectedExport.open(bytes.copyOf(ProtectedExport.LIMIT+1).inputStream(),phrase()) }
        val cancelled = phrase()
        assertFails { ProtectedExport.open(bytes.inputStream(),cancelled) { error("cancel") } }
        assertTrue(cancelled.all { it.code==0 })
    }

    @Test fun rejectUnsuitablePassphrases() {
        for (s in listOf("short"," ".repeat(14),"A".repeat(129),"synthetic\u0000text")) {
            assertFalse(ProtectedExport.valid(s))
            assertFails { ProtectedExport.seal(record,s.toCharArray()) }
        }
    }
}
