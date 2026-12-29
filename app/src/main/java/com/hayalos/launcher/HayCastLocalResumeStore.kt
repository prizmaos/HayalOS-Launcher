package com.hayalos.launcher

import android.content.Context
import org.json.JSONObject
import java.util.UUID

/** Private bounded local state. TV bookmark and explicitly submitted phone proposal are separate. */
internal class HayCastLocalResumeStore(context:Context){
    data class Proposal(val id:String,val position:HayCastLocalResumePolicy.Position,val receivedAt:Long)
    data class Record(val revision:String=HayCastLocalResumePolicy.EMPTY_REVISION,
        val tv:HayCastLocalResumePolicy.Position?=null,val proposal:Proposal?=null,val changedAt:Long=0)
    private val app=context.applicationContext
    private val prefs=app.getSharedPreferences("haycast_local_resume_v1",Context.MODE_PRIVATE)
    fun allowed()=AdvancedPrefs.get(app).profile==HayalProfile.MAIN&&HayalSections.enabled(app,"player")&&HayalSections.enabled(app,"cast")
    fun enabled()=allowed()&&runCatching{prefs.getBoolean("enabled",false)}.getOrDefault(false)
    fun changeEnabled(next:Boolean):Boolean=synchronized(lock){
        if(!allowed())return@synchronized false
        val edit=prefs.edit()
        if(!next)edit.clear()
        allowed()&&edit.putBoolean("enabled",next).commit()
    }
    private fun validKey(key:String)=key.matches(Regex("[a-f0-9]{64}"))
    private fun uuid(value:String)=runCatching{UUID.fromString(value).toString()==value}.getOrDefault(false)
    private fun decode(raw:String,now:Long):Record?=runCatching{
        require(raw.length<=2048)
        val json=JSONObject(raw)
        require(json.keys().asSequence().toSet()==setOf("revision","time","tv","proposal"))
        val revision=json.getString("revision");require(uuid(revision))
        val time=json.getLong("time");require(time>0&&time<=now&&now-time<=HayCastLocalResumePolicy.MAX_AGE)
        fun pos(obj:JSONObject):HayCastLocalResumePolicy.Position{
            return HayCastLocalResumePolicy.position(obj.getLong("position"),obj.getLong("duration"))?:error("position")
        }
        val tv=json.optJSONObject("tv")?.let(::pos)
        val proposal=json.optJSONObject("proposal")?.let{
            val id=it.getString("id");val received=it.getLong("received");require(uuid(id)&&received in 1..time)
            Proposal(id,pos(it),received)
        }
        Record(revision,tv,proposal,time)
    }.getOrNull()
    private fun encode(row:Record)=JSONObject().put("revision",row.revision).put("time",row.changedAt)
        .put("tv",row.tv?.let{JSONObject().put("position",it.positionMs).put("duration",it.durationMs)}?:JSONObject.NULL)
        .put("proposal",row.proposal?.let{JSONObject().put("id",it.id).put("received",it.receivedAt).put("position",it.position.positionMs).put("duration",it.position.durationMs)}?:JSONObject.NULL).toString()
    fun read(key:String,now:Long=System.currentTimeMillis()):Record?=synchronized(lock){
        if(!enabled()||!validKey(key))return@synchronized null
        val raw=runCatching{prefs.getString(key,null)}.getOrNull()?:return@synchronized Record()
        decode(raw,now)?:if(runCatching{val time=JSONObject(raw).getLong("time");time>0&&time<=now&&now-time>HayCastLocalResumePolicy.MAX_AGE}.getOrDefault(false))Record()else null
    }
    private fun replace(key:String,expected:Record,next:Record,now:Long,authorized:()->Boolean):Boolean{
        if(!enabled()||!validKey(key)||read(key,now)!=expected||!authorized())return false
        val other=prefs.all.entries.asSequence().filter{it.key!=key&&validKey(it.key)}.mapNotNull{(k,v)->
            decode(v as? String?:return@mapNotNull null,now)?.let{k to it}
        }.sortedByDescending{it.second.changedAt}.take(HayCastLocalResumePolicy.MAX_RECORDS-1).toList()
        if(!enabled()||!authorized())return false
        val edit=prefs.edit().clear().putBoolean("enabled",true)
        other.forEach{(k,v)->edit.putString(k,encode(v))}
        return edit.putString(key,encode(next)).commit()&&read(key,now)==next
    }
    /** Routine TV progress keeps any pending phone proposal untouched. */
    fun recordTv(key:String,position:HayCastLocalResumePolicy.Position,authorized:()->Boolean):Boolean=synchronized(lock){
        val now=System.currentTimeMillis()
        val old=read(key,now)?:return@synchronized false
        if(HayCastLocalResumePolicy.position(position.positionMs,position.durationMs)!=position||old.tv==position)return@synchronized false
        // Phone proposal is independent; TV playback never silently applies or erases it.
        replace(key,old,old.copy(revision=UUID.randomUUID().toString(),tv=position,changedAt=now),now,authorized)
    }
    fun submitPhone(key:String,expectedRevision:String,position:HayCastLocalResumePolicy.Position,authorized:()->Boolean):Boolean=synchronized(lock){
        val now=System.currentTimeMillis();val old=read(key,now)?:return@synchronized false
        if(!HayCastLocalResumePolicy.acceptRevision(expectedRevision,old.revision)||
            HayCastLocalResumePolicy.position(position.positionMs,position.durationMs)!=position||
            old.tv?.let{!HayCastLocalResumePolicy.compatibleDuration(it.durationMs,position.durationMs)}==true)return@synchronized false
        val next=old.copy(revision=UUID.randomUUID().toString(),proposal=Proposal(UUID.randomUUID().toString(),position,now),changedAt=now)
        replace(key,old,next,now,authorized)
    }
    fun dismiss(key:String,id:String,authorized:()->Boolean):Boolean=synchronized(lock){
        val now=System.currentTimeMillis();val old=read(key,now)?:return@synchronized false
        if(old.proposal?.id!=id)return@synchronized false
        replace(key,old,old.copy(revision=UUID.randomUUID().toString(),proposal=null,changedAt=now),now,authorized)
    }
    /** Explicit local seek dispatch; the TV bookmark itself is updated only by actual Player progress. */
    fun accept(key:String,id:String,currentDuration:Long,authorized:()->Boolean,seek:(Long)->Boolean):Boolean=synchronized(lock){
        val now=System.currentTimeMillis();val old=read(key,now)?:return@synchronized false
        val proposal=old.proposal?.takeIf{it.id==id}?:return@synchronized false
        if(!HayCastLocalResumePolicy.compatibleDuration(proposal.position.durationMs,currentDuration)||
            proposal.position.positionMs>currentDuration||!authorized())return@synchronized false
        if(!seek(proposal.position.positionMs))return@synchronized false
        val next=old.copy(revision=UUID.randomUUID().toString(),proposal=null,changedAt=now)
        replace(key,old,next,now,authorized)
    }
    companion object{private val lock=Any()}
}
