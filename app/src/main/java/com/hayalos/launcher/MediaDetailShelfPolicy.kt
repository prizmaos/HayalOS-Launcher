package com.hayalos.launcher

/** Shelf navigation uses the current ordered shelf, not a global catalog or stale index. */
internal object MediaDetailShelfPolicy {
    data class Identity(val id:String,val kind:String,val source:String,val item:String)

    fun neighbor(
        shelf:List<Identity>, current:Identity, direction:Int,
        eligible:(Identity)->Boolean
    ):Identity? {
        if(direction !in listOf(-1,1) || current.id.isBlank())return null
        val counts=shelf.groupingBy{it.id}.eachCount()
        if(counts[current.id]!=1)return null
        val start=shelf.indexOf(current)
        if(start<0)return null
        var i=start+direction
        while(i in shelf.indices){
            val candidate=shelf[i]
            if(candidate.id.isNotBlank()&&candidate.kind==current.kind&&counts[candidate.id]==1&&eligible(candidate))return candidate
            i+=direction
        }
        return null
    }
}
