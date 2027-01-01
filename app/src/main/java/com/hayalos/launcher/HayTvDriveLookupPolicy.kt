package com.hayalos.launcher

/** Exact-name Drive listings can span empty pages and names are not unique.
 * An incomplete or ambiguous lookup is never proof that a new file is safe to create. */
internal object HayTvDriveLookupPolicy {
    const val MAX_PAGES = 8
    const val PAGE_SIZE = 100
    const val FOLDER_MIME = "application/vnd.google-apps.folder"
    data class Entry(val id:String,val mime:String?,val size:Long?,val md5:String?)
    data class Page(val entries:List<Entry>,val nextToken:String?,val incomplete:Boolean = false)
    class DestinationException(val userMessage:String):IllegalStateException(userMessage)
    private fun guarded(value:Boolean,message:String) {
        if(!value)throw DestinationException(message)
    }
    fun validId(id:String):Boolean = id.isNotBlank()&&id.length<=512&&id.none{it.isWhitespace()||it.isISOControl()}
    fun collect(fetch:(String?)->Page):List<Entry> {
        val rows=ArrayList<Entry>()
        val ids=HashSet<String>()
        val seenTokens=HashSet<String>()
        var token:String?=null
        repeat(MAX_PAGES){
            val page=fetch(token)
            guarded(!page.incomplete,"Drive araması eksik sonuç döndürdü; hedef doğrulanamadı.")
            guarded(page.entries.size<=PAGE_SIZE,"Drive hedef listesi geçersiz.")
            page.entries.forEach { entry ->
                guarded(validId(entry.id)&&ids.add(entry.id),"Drive hedef kimlikleri belirsiz.")
                rows.add(entry)
            }
            val next=page.nextToken
            if(next==null)return rows
            guarded(next.isNotBlank()&&next.length<=4096&&next.none{it.isISOControl()}&&seenTokens.add(next),
                "Drive hedef sayfalaması doğrulanamadı.")
            token=next
        }
        throw DestinationException("Drive hedefi çok fazla eşleşme içeriyor; doğrulanamadı.")
    }
    fun existingFolder(entries:List<Entry>):String? {
        if(entries.isEmpty())return null
        val entry=entries.singleOrNull()
        guarded(entry!=null&&entry.mime==FOLDER_MIME,"Drive hedefinde aynı adlı veya klasör olmayan kayıt var. Hedefi düzenle.")
        return requireNotNull(entry).id
    }
    fun alreadyUploaded(entries:List<Entry>,size:Long,md5:String):Boolean {
        if(entries.isEmpty())return false
        val entry=entries.singleOrNull()
        guarded(entry!=null&&!entry.mime.isNullOrBlank()&&entry.mime!=FOLDER_MIME&&entry.size==size&&entry.md5.equals(md5,true),
            "Drive hedefinde aynı adlı farklı veya birden fazla dosya var. Üzerine yazılmadı.")
        return true
    }
}
