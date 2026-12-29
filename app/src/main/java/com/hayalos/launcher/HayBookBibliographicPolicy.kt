package com.hayalos.launcher

internal data class HayBookBibliographic(
    val isbn:String="",val publisher:String="",val series:String="",val volume:String="",val description:String="",val year:String="",val labels:List<String> = emptyList()
){
    fun searchFields()=listOf(isbn,publisher,series,volume,description,year)+labels
}
internal object HayBookBibliographicPolicy{
    const val MAX_LABELS=8
    fun labelKey(value:String)=java.text.Normalizer.normalize(value.lowercase(java.util.Locale.ROOT).replace('ı','i'),java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"),"")
    fun labels(raw:List<String>):List<String>?{
        if(raw.size>MAX_LABELS||raw.any{it.any(Char::isISOControl)})return null
        val clean=raw.map{it.trim()}
        if(clean.any{it.length !in 1..24||it.any(Char::isISOControl)||it.contains(',')||labelKey(it).isBlank()})return null
        if(clean.map(::labelKey).distinct().size!=clean.size)return null
        return clean
    }
    fun parseLabels(raw:String):List<String>?=if(raw.any(Char::isISOControl))null else if(raw.isBlank())emptyList() else labels(raw.split(','))
    fun changeLabel(current:List<String>,label:String,remove:Boolean):List<String>?{
        val valid=labels(listOf(label))?.singleOrNull()?:return null
        val old=labels(current)?:return null
        val key=labelKey(valid)
        if(remove)return old.filterNot{labelKey(it)==key}
        if(old.any{labelKey(it)==key})return old
        return labels(old+valid)
    }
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
    fun year(raw:String):String?{
        val v=raw.trim()
        if(v.isEmpty())return ""
        if(v.length!=4||v.any{it !in '0'..'9'})return null
        val n=v.toIntOrNull()?:return null
        return v.takeIf{n in 1450..2100}
    }
    fun normalize(v:HayBookBibliographic):HayBookBibliographic?{
        val isbn=isbn(v.isbn)?:return null
        val year=year(v.year)?:return null
        val labels=labels(v.labels)?:return null
        if(listOf(v.publisher,v.series,v.description,v.volume,v.year).any{it.any(Char::isISOControl)})return null
        val publisher=v.publisher.trim();val series=v.series.trim();val volume=v.volume.trim();val description=v.description.trim()
        if(publisher.length>120||series.length>120||description.length>1000)return null
        if(volume.isNotEmpty()&&(series.isEmpty()||(volume.toIntOrNull()?:0) !in 1..10000))return null
        return HayBookBibliographic(isbn,publisher,series,volume.toIntOrNull()?.toString().orEmpty(),description,year,labels)
    }
}
