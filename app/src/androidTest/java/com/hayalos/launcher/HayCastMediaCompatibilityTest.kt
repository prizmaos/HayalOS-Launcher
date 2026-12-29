package com.hayalos.launcher

import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class HayCastMediaCompatibilityTest {
    @Test
    fun actualImageBoundsAndActualPdfPagesAreReportedWithoutPrivatePath() {
        val app=InstrumentationRegistry.getInstrumentation().targetContext
        val root=File(app.cacheDir,"haycast-probe-${UUID.randomUUID()}").apply{mkdirs()}
        try{
            val image=File(root,"sample.png")
            val bitmap=Bitmap.createBitmap(8,5,Bitmap.Config.ARGB_8888)
            try{image.outputStream().use{bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}}finally{bitmap.recycle()}
            val picture=HayCastMediaCompatibility.inspect(app,image,"image/png")
            assertEquals("bounds_read",picture.getString("result"))
            assertEquals(8,picture.getInt("width"));assertEquals(5,picture.getInt("height"))

            val pdf=File(root,"sample.pdf")
            val doc=PdfDocument()
            try{
                val page=doc.startPage(PdfDocument.PageInfo.Builder(100,100,1).create())
                doc.finishPage(page)
                pdf.outputStream().use{doc.writeTo(it)}
            }finally{doc.close()}
            val result=HayCastMediaCompatibility.inspect(app,pdf,"application/pdf")
            assertEquals("pages_read",result.getString("result"));assertEquals(1,result.getInt("pages"))
            assertFalse(result.toString().contains(root.absolutePath))

            val bad=File(root,"spoof.pdf").apply{writeText("not a pdf")}
            assertEquals("signature_mismatch",HayCastMediaCompatibility.inspect(app,bad,"application/pdf").getString("result"))
        }finally{root.deleteRecursively()}
    }
}
