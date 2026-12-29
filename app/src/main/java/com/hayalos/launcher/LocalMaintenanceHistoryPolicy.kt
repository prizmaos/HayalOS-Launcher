package com.hayalos.launcher

/** Bounded local metadata, not file paths or content. */
internal object LocalMaintenanceHistoryPolicy {
    const val LIMIT=14
    val categoryIds=setOf("books","recordings","transfers","captures","wallpapers","images","updates","components","catalogs","package_staging")
    data class Measurement(val bytes:Long,val partial:Boolean)
    data class Sample(val at:Long,val free:Long?,val total:Long?,val images:Long?,val partial:Boolean,
        val catalogAt:Long,val completed:Boolean,val categories:Map<String,Measurement>){
        fun valid(now:Long):Boolean=
            at in 1L..now && catalogAt in 0L..at &&
                (free==null||free>=0L)&&(total==null||total>0L)&&(images==null||images>=0L)&&
                (free==null||total==null||free<=total) && categories.keys.all{it in categoryIds} &&
                categories.values.all{it.bytes>=0L} &&
                (completed||categories.isEmpty()&&free==null&&total==null&&images==null)
    }
    fun append(existing:List<Sample>,fresh:Sample,now:Long):List<Sample>{
        require(fresh.valid(now))
        return (listOf(fresh)+existing.filter{it.valid(now)}).distinctBy{it.at}
            .sortedByDescending{it.at}.take(LIMIT)
    }
    fun categoryDelta(newer:Sample,older:Sample,id:String):Long?{
        if(!newer.completed||!older.completed||newer.at<=older.at)return null
        val a=newer.categories[id]?:return null
        val b=older.categories[id]?:return null
        if(a.partial||b.partial)return null
        return a.bytes-b.bytes // non-negative Long operands cannot overflow the signed difference.
    }
    fun freeDelta(newer:Sample,older:Sample):Long?{
        if(!newer.completed||!older.completed||newer.at<=older.at||
            newer.total==null||newer.total!=older.total)return null
        val a=newer.free?:return null;val b=older.free?:return null
        return a-b
    }
}
