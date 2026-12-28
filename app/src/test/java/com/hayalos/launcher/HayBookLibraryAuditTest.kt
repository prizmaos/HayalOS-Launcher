package com.hayalos.launcher

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

class HayBookLibraryAuditTest {
    @Test fun reportsMissingEmptyMetadataCoverAndExactDuplicatesWithoutDeletingFiles() = runBlocking {
        val root = Files.createTempDirectory("book-audit").toFile()
        try {
            fun book(id:String, name:String, contents:String? = null, author:String="Writer", cover:String=""):HayBookRecord {
                val f=File(root,id+".txt")
                if(contents!=null)f.writeText(contents)
                return HayBookRecord(id,name,author,"txt",f.path,cover)
            }
            val a=book("a","A","same")
            val b=book("b","B","same")
            val notSame=book("c","C","else")
            val missing=book("missing","Missing")
            val empty=book("empty","Empty","")
            val metadata=book("meta","Meta","metadata",author="",cover=File(root,"missing.jpg").path)
            val external=HayBookRecord("outside","Outside","Writer","txt",File(root.parentFile,"not-owned.txt").path)
            val report=HayBookLibraryAudit.scan(listOf(a,b,notSame,missing,empty,metadata,external),root)
            assertEquals(7,report.checked)
            assertEquals(3,report.hashChecked)
            assertEquals(1,report.findings.count { it.kind==HayBookAuditKind.DUPLICATE })
            assertTrue(report.findings.any { it.kind==HayBookAuditKind.MISSING })
            assertTrue(report.findings.any { it.kind==HayBookAuditKind.EMPTY })
            assertTrue(report.findings.any { it.kind==HayBookAuditKind.COVER })
            assertTrue(report.findings.any { it.kind==HayBookAuditKind.METADATA })
            assertTrue(report.findings.any { it.kind==HayBookAuditKind.OUTSIDE })
            assertEquals("same",File(a.file).readText())
            assertEquals("same",File(b.file).readText())
            assertFalse(File(missing.file).exists())
        } finally { root.deleteRecursively() }
    }

    @Test fun insufficientHashBudgetIsNotReportedAsVerifiedEquality() = runBlocking {
        val root=Files.createTempDirectory("book-audit-budget").toFile()
        try {
            val a=File(root,"a").apply{writeText("same")}
            val b=File(root,"b").apply{writeText("same")}
            val report=HayBookLibraryAudit.scan(listOf(HayBookRecord("a","A","Writer","txt",a.path),
                HayBookRecord("b","B","Writer","txt",b.path)),root,budget=4)
            assertEquals(1,report.hashChecked)
            assertEquals(1,report.hashSkipped)
            assertFalse(report.findings.any { it.kind==HayBookAuditKind.DUPLICATE })
        } finally { root.deleteRecursively() }
    }
}
