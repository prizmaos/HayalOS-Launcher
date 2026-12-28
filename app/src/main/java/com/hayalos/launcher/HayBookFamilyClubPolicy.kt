package com.hayalos.launcher

/** Local shared reading plan contains only existing approved story fingerprints. */
internal object HayBookFamilyClubPolicy{
    const val MAX_STORIES=20
    val goals=setOf(1,3,5,10)
    data class Plan(val goal:Int=3,val stories:Set<String> = emptySet(),val marked:Set<String> = emptySet())
    private fun key(v:String)=v.matches(Regex("[a-f0-9]{64}"))
    fun valid(p:Plan)=p.goal in goals&&p.stories.size<=MAX_STORIES&&p.stories.all(::key)&&p.marked.all{it in p.stories}
    fun toggle(p:Plan,id:String,approved:Boolean):Plan?{
        if(!valid(p)||!key(id))return null
        val next=if(id in p.stories)p.copy(stories=p.stories-id,marked=p.marked-id)
            else if(approved&&p.stories.size<MAX_STORIES)p.copy(stories=p.stories+id) else return null
        return next.takeIf(::valid)
    }
    fun mark(p:Plan,id:String,approved:Boolean,finished:Boolean):Plan?{
        if(!valid(p)||!approved||!finished||id !in p.stories)return null
        return p.copy(marked=p.marked+id)
    }
    fun progress(p:Plan,eligible:Set<String>):Int=if(valid(p))p.marked.count{it in eligible} else 0
}
