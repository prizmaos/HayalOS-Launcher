package com.hayalos.launcher
internal data class HayBookSearchHit(val page:Int,val start:Int,val end:Int,val preview:String)
internal data class HayBookSearchResult(val hits:List<HayBookSearchHit>,val partial:Boolean)
/** Searches the already loaded reader text, with offsets in the original UTF-16 string. */
internal object HayBookTextSearch {
    fun find(pages:List<String>, rawQuery:String, maxMatches:Int=60, maxChars:Int=12_000_000,
             checkCancelled:()->Unit={}):HayBookSearchResult {
        val query=rawQuery.trim().take(100)
        if(query.length<2||pages.isEmpty())return HayBookSearchResult(emptyList(),false)
        require(maxMatches>0&&maxChars>0)
        val hits=ArrayList<HayBookSearchHit>()
        var remaining=maxChars
        for((page,text) in pages.withIndex()){
            checkCancelled()
            if(remaining==0&&text.isNotEmpty())return HayBookSearchResult(hits,true)
            val scannedLength=minOf(text.length,remaining)
            val scanned=if(scannedLength==text.length)text else text.substring(0,scannedLength)
            remaining-=scannedLength
            var from=0
            while(from<=scanned.length-query.length){
                checkCancelled()
                val start=scanned.indexOf(query,from,ignoreCase=true)
                if(start<0)break
                if(hits.size>=maxMatches)return HayBookSearchResult(hits,true)
                val end=start+query.length
                var left=(start-35).coerceAtLeast(0)
                var right=(end+55).coerceAtMost(text.length)
                if(left>0&&Character.isLowSurrogate(text[left]))left--
                if(right<text.length&&Character.isLowSurrogate(text[right]))right++
                val snippet=(if(left>0)"…" else "")+text.substring(left,right).replace(Regex("\\s+")," ")+(if(right<text.length)"…" else "")
                hits.add(HayBookSearchHit(page,start,end,snippet))
                from=end
            }
            if(scannedLength<text.length)return HayBookSearchResult(hits,true)
        }
        return HayBookSearchResult(hits,false)
    }
}
