package com.hayalos.launcher

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class HayBookLibraryAuditInstrumentationTest {
    @Test fun addingAndRemovingAnotherBookDoesNotEraseMissingRecords() {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val prefs=ctx.getSharedPreferences("haybook_library_v1",Context.MODE_PRIVATE)
        val previous=prefs.getString("books",null)
        val missing="missing-"+UUID.randomUUID()
        val other="other-"+UUID.randomUUID()
        try {
            val record=JSONObject().put("id",missing).put("title","Missing book").put("author","Writer")
                .put("format","txt").put("file",File(ctx.filesDir,"haybook/$missing.txt").path).put("cover","").put("origin","fixture")
            prefs.edit().putString("books",JSONArray().put(record).toString()).commit()
            assertTrue(HayBookLibrary.books(ctx).isEmpty())
            assertEquals(missing,HayBookLibrary.recordsForAudit(ctx).single().id)
            HayBookLibrary.writeRecordChange(ctx,other,HayBookRecord(other,"Other","Writer","txt",File(ctx.filesDir,"haybook/$other.txt").path))
            assertEquals(setOf(missing,other),HayBookLibrary.recordsForAudit(ctx).map{it.id}.toSet())
            HayBookLibrary.writeRecordChange(ctx,other,null)
            assertEquals(missing,HayBookLibrary.recordsForAudit(ctx).single().id)
        } finally {
            val editor=prefs.edit()
            if(previous==null)editor.remove("books")else editor.putString("books",previous)
            editor.commit()
        }
    }
}
