package com.hayalos.launcher

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Provider rights evidence is deliberately narrow, not worldwide legal clearance. */
internal object HayBookCatalogRights {
    // Turkish Wikisource's current API exposes the expanded category name,
    // not only the old template shorthand. Ambiguous or missing rights still fail closed.
    private val wikiCategories=setOf("Kategori:KM-Türkiye","Kategori:KM-Türkiye-isimsiz","Kategori:KM-eski","Kategori:KM-serbest","Kategori:Türkiye'de yayımlanan kamu malı eserler")
    private val uncertainWikiCategories=setOf("Kategori:Lisans şablonu olmayan çeviriler","Kategori:Telif bilgisi bulunmayan maddeler","Kategori:Kaynaksız metinler")
    fun gutenbergAllowed(id:Int,actualId:Int,copyright:Any?,languages:Set<String>,language:String,mimes:Set<String>):Boolean =
        id>0&&id==actualId&&copyright==false&&language in languages&&mimes.any{it=="text/plain"||it.startsWith("text/plain;")}
    fun wikiAllowed(requested:String,title:String,namespace:Int,categories:Set<String>,missing:Boolean):Boolean =
        !missing&&namespace==0&&requested.replace('_',' ').trim()==title&&categories.any{it in wikiCategories}&&
            categories.none{it in uncertainWikiCategories}
    private fun json(address:String):JSONObject {
        val connection=URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout=10000;connection.readTimeout=12000;connection.instanceFollowRedirects=false
        connection.setRequestProperty("User-Agent","HayalOS HayBook/1.0 (copyright metadata)")
        try{
            require(connection.responseCode==200){"Kaynak lisans bilgisi şu anda doğrulanamadı."}
            val bytes=connection.inputStream.use{input->
                val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192)
                while(true){val n=input.read(buffer);if(n<0)break;require(out.size()+n<=512_000);out.write(buffer,0,n)}
                out.toByteArray()
            }
            return JSONObject(bytes.toString(Charsets.UTF_8))
        }finally{connection.disconnect()}
    }
    fun requireGutenberg(book:HayBookCatalog){
        require(book.id>0&&book.language.matches(Regex("[a-z]{2,3}"))){"Katalog kimliği geçersiz."}
        val data=json("https://gutendex.com/books/"+book.id)
        val languages=data.optJSONArray("languages")
        val mimes=data.optJSONObject("formats")?.keys()?.asSequence()?.toSet().orEmpty()
        val codes=if(languages==null)emptySet()else (0 until languages.length()).map{languages.optString(it)}.toSet()
        require(gutenbergAllowed(book.id,data.optInt("id",-1),data.opt("copyright"),codes,book.language,mimes)){
            "Bu baskı için Gutenberg'in ABD kamu malı ve metin kaydı doğrulanamadı. Kaynaktan hakları inceleyin."
        }
    }
    fun requireWiki(book:HayBookCatalog){
        val page=book.wikiPage
        require(page.isNotBlank()&&page.length<=240&&!page.contains(':')&&!page.any(Char::isISOControl)){"Kaynak sayfa kimliği geçersiz."}
        val url="https://tr.wikisource.org/w/api.php?action=query&prop=categories&cllimit=500&format=json&formatversion=2&titles="+URLEncoder.encode(page,"UTF-8")
        val data=json(url)
        val p=data.getJSONObject("query").getJSONArray("pages")
        require(p.length()==1&&!data.has("continue")){"Kaynak künye bilgisi eksik."}
        val entry=p.getJSONObject(0);val cats=entry.optJSONArray("categories")
        val names=if(cats==null)emptySet()else (0 until cats.length()).map{cats.getJSONObject(it).optString("title")}.toSet()
        require(wikiAllowed(page,entry.optString("title"),entry.optInt("ns",-1),names,entry.optBoolean("missing",false))){
            "Vikikaynak eserinde açık kamu malı bildirimi doğrulanamadı. Kaynağın lisansını inceleyin."
        }
    }
}
