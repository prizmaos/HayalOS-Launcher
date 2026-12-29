package com.hayalos.components.pdf

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSInteger
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSString
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionURI
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageXYZDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PdfOutlineReaderInstrumentationTest {
    @Before fun initialize(){PDFBoxResourceLoader.init(InstrumentationRegistry.getInstrumentation().targetContext)}
    @Test fun realPageObjectsAndNamedLocalDestinationsOnly() {
        PDDocument().use{doc->
            val a=PDPage();val b=PDPage();val c=PDPage()
            doc.addPage(a);doc.addPage(b);doc.addPage(c)
            val outline=PDDocumentOutline();doc.documentCatalog.documentOutline=outline
            val first=PDOutlineItem().apply{title="First";setDestination(a)}
            val child=PDOutlineItem().apply{title="Nested";setDestination(c)}
            outline.addLast(first);first.addLast(child)
            val xyz=PDPageXYZDestination().apply{setPage(b)}
            doc.documentCatalog.cosObject.setItem(COSName.DESTS,COSDictionary().apply{setItem(COSName.getPDFName("named-b"),xyz.cosObject)})
            val named=PDOutlineItem().apply{title="Named";cosObject.setItem(COSName.DEST,COSString("named-b"))}
            outline.addLast(named)
            outline.addLast(PDOutlineItem().apply{title="External";action=PDActionURI().apply{setURI("https://example.invalid")}})
            outline.addLast(PDOutlineItem().apply{
                title="Remote numeric"
                cosObject.setItem(COSName.DEST,COSArray().apply{add(COSInteger.get(1L));add(COSName.getPDFName("Fit"))})
            })
            val result=JSONObject(PdfOutlineReader.read(doc));val rows=result.getJSONArray("entries")
            assertEquals(3,rows.length())
            assertEquals(0,rows.getJSONObject(0).getInt("page"))
            assertEquals(2,rows.getJSONObject(1).getInt("page"))
            assertEquals(1,rows.getJSONObject(1).getInt("depth"))
            assertEquals(1,rows.getJSONObject(2).getInt("page"))
            assertEquals(2,result.getInt("skipped"))
            assertFalse(result.toString().contains("example.invalid"))
        }
    }
    @Test fun malformedPageCountCannotProduceWrongPageIndex() {
        PDDocument().use{doc->
            val page=PDPage();doc.addPage(page)
            val outline=PDDocumentOutline();doc.documentCatalog.documentOutline=outline
            outline.addLast(PDOutlineItem().apply{title="Heading";setDestination(page)})
            doc.pages.cosObject.setInt(COSName.COUNT,5)
            val result=JSONObject(PdfOutlineReader.read(doc))
            assertTrue(result.getBoolean("partial"));assertEquals(0,result.getJSONArray("entries").length())
        }
    }
}
