package com.hayalos.launcher

import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject

/** A single deliberately selected book, without file paths, account IDs or source URLs. */
internal data class HayBookAnnotationExportSnapshot(
    val title:String,val author:String,val format:String,val audio:Boolean,val total:Int,
    val bookmarks:List<HayBookPosition>,val notes:List<HayBookNote>
)

internal object HayBookAnnotationExport {
    private fun escape(value:String):String=buildString {
        for(c in value.replace("\r\n","\n").replace('\r','\n')){
            when(c){
                '&'->append("&amp;")
                '<'->append("&lt;")
                '>'->append("&gt;")
                '\\','`','*','_','{','}','[',']','(',')','#','+','-','.','!','|','~'->{append('\\');append(c)}
                else->if(c=='\n'||c=='\t'||!c.isISOControl())append(c)
            }
        }
    }
    private fun heading(value:String)=escape(value.replace('\n',' ').replace('\r',' '))
    private fun textLocation(page:Int,offset:Int)="Sayfa ${page.toLong()+1} • Karakter $offset"

    fun encode(snapshot:HayBookAnnotationExportSnapshot,format:String):String{
        require(snapshot.bookmarks.size<=10_000&&snapshot.notes.size<=10_000&&snapshot.notes.sumOf{it.text.length.toLong()}<=1_000_000L){
            "Not arşivi dışa aktarma boyut sınırını aşıyor."
        }
        return when(format){"json"->json(snapshot);"md"->markdown(snapshot);else->error("Desteklenmeyen dışa aktarma biçimi")}
    }

    private fun json(s:HayBookAnnotationExportSnapshot):String {
        val book=JsonObject().apply{
            addProperty("title",s.title);addProperty("author",s.author);addProperty("format",s.format)
            addProperty("audio",s.audio);addProperty("textPageCount",s.total)
        }
        val bookmarks=JsonArray()
        s.bookmarks.forEach{m->
            bookmarks.add(JsonObject().apply{
                if(s.audio)addProperty("audioMs",m.audio)else{addProperty("pageIndex",m.page);addProperty("offset",m.offset)}
                addProperty("validInCurrentEdition",HayBookBookmarkTimeline.valid(m,s.audio,s.total))
            })
        }
        val notes=JsonArray()
        s.notes.forEach{n->
            notes.add(JsonObject().apply{
                addProperty("pageIndex",n.page);addProperty("offset",n.offset);addProperty("text",n.text)
                addProperty("validInCurrentEdition",!s.audio&&HayBookBookmarkTimeline.valid(HayBookPosition(n.page,n.offset),false,s.total))
            })
        }
        return GsonBuilder().setPrettyPrinting().create().toJson(JsonObject().apply{
            addProperty("schemaVersion",1);add("book",book);add("bookmarks",bookmarks);add("notes",notes)
        })+"\n"
    }

    private fun markdown(s:HayBookAnnotationExportSnapshot)=buildString {
        appendLine("# "+heading(s.title));appendLine()
        appendLine("Yazar: "+heading(s.author));appendLine("Biçim: "+heading(s.format));appendLine()
        appendLine("## Yer işaretleri");appendLine()
        if(s.bookmarks.isEmpty())appendLine("Yer işareti yok.")
        s.bookmarks.forEach{m->
            val valid=HayBookBookmarkTimeline.valid(m,s.audio,s.total)
            val position=if(s.audio){if(m.audio>=0)HayBookBookmarkTimeline.audioLabel(m.audio)else "Zaman konumu ${m.audio} ms"}else textLocation(m.page,m.offset)
            appendLine("- "+position+if(valid)"" else " (bu baskıda geçersiz)")
        }
        appendLine();appendLine("## Kişisel notlar");appendLine()
        if(s.notes.isEmpty())appendLine("Not yok.")
        s.notes.forEach{n->
            val valid=!s.audio&&HayBookBookmarkTimeline.valid(HayBookPosition(n.page,n.offset),false,s.total)
            appendLine("### "+textLocation(n.page,n.offset)+if(valid)"" else " (bu baskıda geçersiz)")
            escape(n.text).lineSequence().forEach{appendLine("> "+it)}
            appendLine()
        }
    }
}
