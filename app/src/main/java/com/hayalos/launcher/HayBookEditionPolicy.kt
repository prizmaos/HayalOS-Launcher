package com.hayalos.launcher

/** Explicit format associations; never infer identity from a title or overwrite independent reading state. */
internal object HayBookEditionPolicy {
    const val MAX_GROUPS=64
    const val MAX_MEMBERS=8
    private val formats=setOf("pdf","epub","txt","fb2","cbz","html","htm","xhtml","md","markdown","docx","mp3","m4a","aac","ogg","opus","wav","flac")
    data class Member(val id:String,val format:String)
    data class Group(val id:String,val members:List<Member>)
    private fun safeId(id:String)=id.isNotBlank()&&id.length<=128&&id.none{it.isISOControl()}
    fun valid(groups:List<Group>):Boolean {
        val members=groups.flatMap{it.members}
        return groups.size<=MAX_GROUPS&&groups.map{it.id}.distinct().size==groups.size&&members.map{it.id}.distinct().size==members.size&&
            groups.all{g->safeId(g.id)&&g.members.size in 2..MAX_MEMBERS&&g.members.all{safeId(it.id)&&it.format in formats}&&g.members.map{it.format}.distinct().size>=2}
    }
    fun replace(groups:List<Group>,expected:Group?,next:Group):List<Group>? {
        if(!valid(groups))return null
        val groupId=next.id
        if(expected==null&&groups.any{it.id==groupId})return null
        if(expected!=null&&(expected.id!=groupId||groups.singleOrNull{it.id==groupId}!=expected))return null
        val result=if(expected==null)groups+next else groups.map{if(it.id==groupId)next else it}
        return result.takeIf{valid(it)}
    }
    fun unlink(groups:List<Group>,expected:Group):List<Group>? {
        if(!valid(groups)||groups.singleOrNull{it.id==expected.id}!=expected)return null
        return groups.filterNot{it.id==expected.id}
    }
}
