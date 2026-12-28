package com.hayalos.launcher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Local owner-owned relationship metadata only. Missing members remain associated until explicit unlink. */
internal object HayBookEditionStore {
    fun allowed(c:Context)=HayBookBibliographicStore.allowed(c)
    private fun prefs(c:Context)=c.getSharedPreferences("haybook_editions_v1",Context.MODE_PRIVATE)
    private const val KEY="groups"
    fun member(record:HayBookRecord)=HayBookEditionPolicy.Member(record.id,record.format)
    @Synchronized fun read(c:Context):List<HayBookEditionPolicy.Group>? {
        if(!allowed(c))return null
        return runCatching{
            val raw=prefs(c).getString(KEY,"[]")?:error("Invalid edition storage")
            require(raw.length<=128000)
            val a=JSONArray(raw)
            require(a.length()<=HayBookEditionPolicy.MAX_GROUPS)
            (0 until a.length()).map{i->
                val g=a.getJSONObject(i)
                require(g.keys().asSequence().toSet()==setOf("id","members"))
                val m=g.getJSONArray("members")
                require(m.length() in 2..HayBookEditionPolicy.MAX_MEMBERS)
                HayBookEditionPolicy.Group(g.get("id") as String,(0 until m.length()).map{j->
                    val item=m.getJSONObject(j)
                    require(item.keys().asSequence().toSet()==setOf("id","format"))
                    HayBookEditionPolicy.Member(item.get("id") as String,item.get("format") as String)
                })
            }.also{require(HayBookEditionPolicy.valid(it))}
        }.getOrNull()?.takeIf{allowed(c)}
    }
    private fun write(c:Context,next:List<HayBookEditionPolicy.Group>):Boolean {
        val raw=JSONArray().apply { next.forEach{g->
            put(JSONObject().put("id",g.id).put("members",JSONArray().apply{g.members.forEach{m->put(JSONObject().put("id",m.id).put("format",m.format))}}))
        }}.toString()
        return raw.length<=128000&&allowed(c)&&prefs(c).edit().putString(KEY,raw).commit()&&read(c)==next
    }
    @Synchronized fun update(c:Context,anchor:HayBookRecord,expected:HayBookEditionPolicy.Group?,add:List<HayBookRecord>):Boolean {
        if(!allowed(c)||add.isEmpty()||add.size>=HayBookEditionPolicy.MAX_MEMBERS)return false
        return runCatching{
            val groups=read(c)?:return@runCatching false
            val current=HayBookLibrary.recordsForAudit(c).groupBy{it.id}
            if((add+anchor).any{current[it.id]?.singleOrNull()!=it||!File(it.file).isFile})return@runCatching false
            if(groups.singleOrNull{g->g.members.any{it.id==anchor.id}}!=expected)return@runCatching false
            if(expected!=null&&member(anchor) !in expected.members)return@runCatching false
            val existing=expected?.members?:listOf(member(anchor))
            val nextGroup=HayBookEditionPolicy.Group(expected?.id?:UUID.randomUUID().toString(),existing+add.map(::member))
            val next=HayBookEditionPolicy.replace(groups,expected,nextGroup)?:return@runCatching false
            write(c,next)
        }.getOrDefault(false)
    }
    @Synchronized fun unlink(c:Context,anchor:HayBookRecord,expected:HayBookEditionPolicy.Group):Boolean {
        if(!allowed(c)||member(anchor) !in expected.members)return false
        return runCatching{
            if(HayBookLibrary.recordsForAudit(c).singleOrNull{it.id==anchor.id}!=anchor||!File(anchor.file).isFile)return@runCatching false
            val next=HayBookEditionPolicy.unlink(read(c)?:return@runCatching false,expected)?:return@runCatching false
            write(c,next)
        }.getOrDefault(false)
    }
    @Synchronized fun openable(c:Context,anchor:HayBookRecord,expected:HayBookEditionPolicy.Group,version:HayBookRecord):Boolean {
        if(!allowed(c)||member(anchor) !in expected.members||member(version) !in expected.members)return false
        return runCatching{
            val current=HayBookLibrary.recordsForAudit(c).groupBy{it.id}
            read(c)?.singleOrNull{it.id==expected.id}==expected&&
                current[anchor.id]?.singleOrNull()==anchor&&File(anchor.file).isFile&&
                current[version.id]?.singleOrNull()==version&&File(version.file).isFile&&allowed(c)
        }.getOrDefault(false)
    }
}
