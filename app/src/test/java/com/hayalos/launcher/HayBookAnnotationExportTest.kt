package com.hayalos.launcher

import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test

class HayBookAnnotationExportTest {
    private val snapshot=HayBookAnnotationExportSnapshot(
        "Kitap <başlık>","Yazar","epub",false,4,
        listOf(HayBookPosition(1,12),HayBookPosition(7,2)),
        listOf(HayBookNote(2,15,"Not \"tırnak\"\n![x](https://örnek.invalid)"))
    )
    @Test fun jsonContainsExactUserNotesAndLocatorsWithoutPrivateFileMetadata() {
        val parsed=JsonParser.parseString(HayBookAnnotationExport.encode(snapshot,"json")).asJsonObject
        assertEquals(1,parsed["schemaVersion"].asInt)
        val book=parsed["book"].asJsonObject
        assertEquals(snapshot.title,book["title"].asString)
        assertFalse(book.has("file"));assertFalse(book.has("id"));assertFalse(book.has("origin"))
        val markers=parsed["bookmarks"].asJsonArray
        assertEquals(1,markers[0].asJsonObject["pageIndex"].asInt)
        assertEquals(12,markers[0].asJsonObject["offset"].asInt)
        assertTrue(markers[0].asJsonObject["validInCurrentEdition"].asBoolean)
        assertFalse(markers[1].asJsonObject["validInCurrentEdition"].asBoolean)
        assertEquals(snapshot.notes[0].text,parsed["notes"].asJsonArray[0].asJsonObject["text"].asString)
    }
    @Test fun markdownEscapesActiveMarkupAndCarriesReadingPositions() {
        val md=HayBookAnnotationExport.encode(snapshot,"md")
        assertTrue(md.contains("Sayfa 2"));assertTrue(md.contains("Karakter 12"))
        assertTrue(md.contains("Sayfa 3"));assertTrue(md.contains("Karakter 15"))
        assertTrue(md.contains("&lt;başlık&gt;"));assertFalse(md.contains("![x]("))
        assertTrue(md.contains("geçersiz"))
    }
    @Test fun audioAndInvalidLegacyNotesAreRepresentedHonestly() {
        val audio=snapshot.copy(audio=true,total=0,bookmarks=listOf(HayBookPosition(audio=62000)))
        val p=JsonParser.parseString(HayBookAnnotationExport.encode(audio,"json")).asJsonObject
        val marker=p["bookmarks"].asJsonArray[0].asJsonObject
        assertEquals(62000L,marker["audioMs"].asLong)
        assertFalse(marker.has("pageIndex"))
        assertFalse(p["notes"].asJsonArray[0].asJsonObject["validInCurrentEdition"].asBoolean)
        assertTrue(HayBookAnnotationExport.encode(audio,"md").contains("01:02"))
    }
}
