package com.hayalos.launcher

/** Works on the existing local note list; positions and unselected rows are never rewritten. */
internal object HayBookNoteStudioPolicy{
    enum class Order(val label:String){NEWEST("Kayıt sırası (ters)"),READING("Sayfa sırası"),OLDEST("Kayıt sırası")}
    const val MAX_TEXT=2000
    fun project(notes:List<HayBookNote>,query:String,order:Order,page:Int?,total:Int,
        checkCancelled:()->Unit={}):List<IndexedValue<HayBookNote>>{
        val matching=HayBookCollectionIndex.filterNotes(notes,query,checkCancelled).filter{entry->
            checkCancelled()
            page==null||(page in 0 until total&&entry.value.page==page)
        }
        return when(order){
            Order.NEWEST->matching.asReversed()
            Order.OLDEST->matching
            Order.READING->matching.sortedWith{a,b->
                checkCancelled()
                compareValuesBy(a,b,{if(it.value.page in 0 until total)0 else 1},{it.value.page},{it.value.offset},{it.index})
            }
        }
    }
    /** Exact list + row recheck is performed in the store as well as the UI. */
    fun change(notes:List<HayBookNote>,index:Int,expected:HayBookNote,text:String?):List<HayBookNote>?{
        if(notes.getOrNull(index)!=expected)return null
        if(text==null)return notes.filterIndexed{i,_->i!=index}
        if(text.length>MAX_TEXT)return null
        val trimmed=text.trim()
        if(trimmed.isEmpty())return null
        if(expected.text==trimmed)return notes
        val replacement=expected.copy(text=trimmed)
        if(notes.withIndex().any{it.index!=index&&it.value==replacement})return null
        return notes.toMutableList().apply{set(index,replacement)}.toList()
    }
}
