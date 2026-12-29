package com.hayalos.launcher

/** Explicitly chosen existing records, bounded batch of actual edits only. */
internal object HayBookBibliographicBulkPolicy {
    const val MAX_SELECTION=20
    data class Selection(val record:HayBookRecord,val before:HayBookBibliographic)
    data class Change(val record:HayBookRecord,val before:HayBookBibliographic,val after:HayBookBibliographic)
    fun preview(selected:List<Selection>,publisher:String?,series:String?,label:String?=null,removeLabel:Boolean=false):List<Change>?{
        if(selected.size !in 1..MAX_SELECTION||selected.map{it.record.id}.distinct().size!=selected.size||
            (publisher==null&&series==null&&label==null)||publisher?.isBlank()==true||series?.isBlank()==true)return null
        val changes=selected.map{item->
            val labels=if(label==null)item.before.labels else HayBookBibliographicPolicy.changeLabel(item.before.labels,label,removeLabel)?:return null
            val next=HayBookBibliographicPolicy.normalize(item.before.copy(publisher=publisher?:item.before.publisher,series=series?:item.before.series,labels=labels))?:return null
            Change(item.record,item.before,next)
        }.filter{it.before!=it.after}
        return changes.takeIf{it.isNotEmpty()}
    }
}
