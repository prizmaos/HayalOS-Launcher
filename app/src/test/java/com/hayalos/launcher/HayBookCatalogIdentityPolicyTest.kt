package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class HayBookCatalogIdentityPolicyTest{
    @Test fun validatesTitleAuthor(){
        assertEquals(HayBookCatalogIdentityPolicy.Identity("Türkçe başlık","Yazar"),HayBookCatalogIdentityPolicy.normalize(" Türkçe başlık "," Yazar "))
        assertNull(HayBookCatalogIdentityPolicy.normalize(" ","Yazar"))
        assertNull(HayBookCatalogIdentityPolicy.normalize("Başlık\n2","Yazar"))
        assertNull(HayBookCatalogIdentityPolicy.normalize("x".repeat(161),"Yazar"))
        assertEquals("",HayBookCatalogIdentityPolicy.normalize("Başlık","")?.author)
    }
    @Test fun suggestsOnlyUnambiguousFilenamePattern(){
        val actual=HayBookCatalogIdentityPolicy.suggest("Yazar - Kitap (1999).epub")
        assertEquals("Yazar",actual?.identity?.author)
        assertEquals("Kitap",actual?.identity?.title)
        assertEquals("1999",actual?.year)
        assertNull(HayBookCatalogIdentityPolicy.suggest("Kitap.epub"))
        assertNull(HayBookCatalogIdentityPolicy.suggest("Yazar - Kitap - Bölüm.epub"))
        assertNull(HayBookCatalogIdentityPolicy.suggest("Yazar - Kitap.exe"))
    }
    @Test fun sourceNameDoesNotStorePathsOrControls(){
        assertEquals("Yazar - Kitap.pdf",HayBookCatalogIdentityPolicy.sourceName("/local/Yazar - Kitap.pdf"))
        assertEquals("Kitap.pdf",HayBookCatalogIdentityPolicy.sourceName("C:\\Users\\Kitap.pdf"))
        assertNull(HayBookCatalogIdentityPolicy.sourceName("a\n.pdf"))
        assertNull(HayBookCatalogIdentityPolicy.sourceName("x".repeat(260)+".pdf"))
    }
}
