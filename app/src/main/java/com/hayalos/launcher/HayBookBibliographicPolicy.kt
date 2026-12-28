package com.hayalos.launcher

internal data class HayBookBibliographic(
    val isbn:String="",val publisher:String="",val series:String="",val volume:String="",val description:String=""
){
    fun searchFields()=listOf(isbn,publisher,series,volume,description)
}
internal object HayBookBibliographicPolicy{
    fun isbn(raw:String):String?{
        val v=raw.trim().replace(Regex("[\\s-]"),"").uppercase(java.util.Locale.ROOT)
        if(v.isEmpty())return ""
        return when{
            v.length==10&&v.take(9).all{it in '0'..'9'}&&(v.last() in '0'..'9'||v.last()=='X')&&v.any{it!='0'}->
                v.takeIf{it.mapIndexed{i,c->(10-i)*(if(c=='X')10 else c-'0')}.sum()%11==0}
            v.length==13&&(v.startsWith("978")||v.startsWith("979"))&&v.all{it in '0'..'9'}->
                v.takeIf{it.mapIndexed{i,c->(if(i%2==0)1 else 3)*(c-'0')}.sum()%10==0}
            else->null
        }
    }
    fun normalize(v:HayBookBibliographic):HayBookBibliographic?{
        val isbn=isbn(v.isbn)?:return null
        if(listOf(v.publisher,v.series,v.description,v.volume).any{it.any(Char::isISOControl)})return null
        val publisher=v.publisher.trim();val series=v.series.trim();val volume=v.volume.trim();val description=v.description.trim()
        if(publisher.length>120||series.length>120||description.length>1000)return null
        if(volume.isNotEmpty()&&(series.isEmpty()||(volume.toIntOrNull()?:0) !in 1..10000))return null
        return HayBookBibliographic(isbn,publisher,series,volume.toIntOrNull()?.toString().orEmpty(),description)
    }
}
