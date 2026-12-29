package com.hayalos.launcher

import java.net.URI
import java.util.Locale

/** Exact approved media-session grant; never serialized or derived from a phone-provided value. */
internal class HayCastWatchGrant

/** Only owner review can dispatch a submitted link into the existing TV cast path. */
internal class HayCastWatchQueue(private val now:()->Long,private val nextId:()->String){
    enum class Status{PENDING,SELECTED,REJECTED,EXPIRED,DENIED,INVALID,RATE_LIMIT}
    data class OwnerRow(val id:String,val title:String,val host:String,val scheme:String,val grant:HayCastWatchGrant)
    private data class Record(val id:String,val grant:HayCastWatchGrant,val url:String,val title:String,val host:String,val scheme:String,val created:Long,var status:Status)
    private val records=linkedMapOf<String,Record>()
    private val order=mutableListOf<String>()
    private val last=linkedMapOf<HayCastWatchGrant,Long>()
    private fun fresh(row:Record):Boolean=now()>=row.created&&now()-row.created<TTL_MS
    private fun purge(){
        val expired=records.values.filterNot(::fresh).map{it.id}
        expired.forEach{records.remove(it);order.remove(it)}
        last.entries.removeAll{now()<it.value||now()-it.value>=TTL_MS}
    }
    @Synchronized fun revoke(grant:HayCastWatchGrant){
        records.values.filter{it.grant===grant}.map{it.id}.forEach{records.remove(it);order.remove(it)}
        last.remove(grant)
    }
    @Synchronized fun clear(){records.clear();order.clear();last.clear()}
    @Synchronized fun propose(grant:HayCastWatchGrant,raw:String,label:String,authorized:()->Boolean):Pair<Status,String?>{
        if(!authorized()){revoke(grant);return Status.DENIED to null}
        purge();val stamp=now()
        if(stamp<0||last[grant]?.let{stamp-it<3000L}==true||grant !in last&&last.size>=32)return Status.RATE_LIMIT to null
        if(order.size>=20||records.values.count{it.grant===grant&&it.status==Status.PENDING}>=4)return Status.RATE_LIMIT to null
        val uri=validEndpoint(raw)?:return Status.INVALID to null
        val title=label.trim().ifBlank{"Medya bağlantısı"}
        if(title.length>80||title.any{it.isISOControl()})return Status.INVALID to null
        if(records.size>=40){
            val old=records.values.firstOrNull{it.status!=Status.PENDING}?:return Status.RATE_LIMIT to null
            records.remove(old.id)
        }
        val id=nextId();if(!id.matches(Regex("[a-f0-9-]{36}"))||id in records||!authorized())return Status.DENIED to null
        last[grant]=stamp
        records[id]=Record(id,grant,uri.toASCIIString(),title,uri.host,uri.scheme.lowercase(Locale.ROOT),stamp,Status.PENDING)
        order.add(id)
        return Status.PENDING to id
    }
    @Synchronized fun status(grant:HayCastWatchGrant,id:String,authorized:()->Boolean):Status{
        if(!authorized()){revoke(grant);return Status.DENIED}
        val row=records[id]?:return Status.DENIED
        if(row.grant!==grant)return Status.DENIED
        if(!fresh(row)){records.remove(id);order.remove(id);return Status.EXPIRED}
        return row.status
    }
    @Synchronized fun ownerPending(owner:()->Boolean,authorized:(HayCastWatchGrant)->Boolean):List<OwnerRow>{
        if(!owner())return emptyList()
        purge()
        records.values.filter{!authorized(it.grant)}.map{it.grant}.toSet().forEach(::revoke)
        return order.mapNotNull{id->records[id]?.takeIf{it.status==Status.PENDING}?.let{OwnerRow(it.id,it.title,it.host,it.scheme,it.grant)}}
    }
    @Synchronized fun move(id:String,by:Int,owner:()->Boolean,authorized:(HayCastWatchGrant)->Boolean):Boolean{
        if(by !in setOf(-1,1)||!owner())return false
        ownerPending(owner,authorized)
        val index=order.indexOf(id);val other=index+by
        if(index<0||other !in order.indices)return false
        order[index]=order[other].also{order[other]=id}
        return true
    }
    @Synchronized fun reject(id:String,owner:()->Boolean,authorized:(HayCastWatchGrant)->Boolean):Boolean{
        val row=records[id]?:return false
        if(!owner()||row.status!=Status.PENDING||!fresh(row)||!authorized(row.grant))return false
        row.status=Status.REJECTED;order.remove(id);return true
    }
    @Synchronized fun select(id:String,owner:()->Boolean,authorized:(HayCastWatchGrant)->Boolean,dispatch:(String)->Boolean):Boolean{
        val row=records[id]?:return false
        if(!owner()||row.status!=Status.PENDING||!fresh(row)||!authorized(row.grant))return false
        if(!runCatching{dispatch(row.url)}.getOrDefault(false))return false
        row.status=Status.SELECTED;order.remove(id)
        return true
    }
    companion object{
        const val TTL_MS=15L*60_000
        /** No DNS/network request here. Existing Player/resolver is used only after physical owner review. */
        fun validEndpoint(raw:String):URI?=runCatching{
            if(raw.isBlank()||raw.length>2048||raw.any{it.isWhitespace()||it.isISOControl()||it=='\\'})return null
            val uri=URI(raw)
            val scheme=uri.scheme?.lowercase(Locale.ROOT)
            val host=uri.host?.lowercase(Locale.ROOT)?.trim('[',']')?:return null
            if(scheme !in setOf("http","https")||uri.userInfo!=null||uri.port !in -1..65535||uri.port==0||host.isBlank()||
                host in setOf("localhost","::1","::","0.0.0.0")||host.startsWith("127.")||host.startsWith("169.254.")||
                uri.toASCIIString().length>2048)return null
            uri
        }.getOrNull()
    }
}
