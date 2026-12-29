package com.hayalos.launcher

import android.content.Context
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Opt-in exact category growth reservation for cooperating local writers.
 * Only count app-owned local roots. Unknown/partial measurements fail closed when a cap is enabled.
 * Producers MUST reserve before opening/writing, call written() only after written bytes are visible in the measured file size; otherwise retain the full reservation,
 * and close() in finally after the output is closed; configured bytes are never reclaimed automatically.
 */
internal object StorageCategoryQuotaPolicy {
    val supported=setOf("books","recordings","transfers","captures","catalogs","capture_wav","package_staging","transfer_payloads","book_payloads")
    val limits=listOf(0,1,2,5,10,20,50)
    private val bookName=Regex("[a-fA-F0-9-]{36}\\.(pdf|epub|txt|fb2|cbz|html|htm|xhtml|md|markdown|docx|mp3|m4a|m4b|aac|ogg|opus|wav|flac)")
    fun bookPayload(name:String)=bookName.matches(name)
    fun permits(cap:Long,measured:Long?,reserved:Long,next:Long):Boolean =
        next>=0&&(cap==0L||cap>0&&measured!=null&&measured>=0&&reserved>=0&&measured<=cap&&reserved<=cap-measured&&next<=cap-measured-reserved)
}
internal object StorageCategoryQuota {
    private val mutex=Mutex()
    private data class Held(val category:String,val remaining:Long)
    private val held=mutableMapOf<Long,Held>()
    private var nextToken=1L
    /** Add a category here only after every relevant local producer has the reservation hook. */
    val integratedCategories:Set<String> = setOf("catalogs","capture_wav","package_staging","transfer_payloads","recordings","book_payloads")
    private fun prefs(c:Context)=c.getSharedPreferences("hayal_storage_quota_v1",Context.MODE_PRIVATE)
    fun limit(c:Context,id:String):Int=
        if(id !in StorageCategoryQuotaPolicy.supported||id=="catalogs")0 else prefs(c).getInt(id,0).takeIf{it in StorageCategoryQuotaPolicy.limits}?:0
    suspend fun configure(c:Context,id:String,gib:Int):Boolean = mutex.withLock{
        val previous=limit(c,id)
        val safeChange=held.values.none{it.category==id}||gib==0||(previous>0&&gib>=previous)
        StorageOverview.allowed(c)&&id in integratedCategories&&id!="catalogs"&&gib in StorageCategoryQuotaPolicy.limits&&safeChange&&prefs(c).edit().putInt(id,gib).commit()
    }
    suspend fun configureCatalogQuota(c:Context,mb:Int):Boolean = mutex.withLock{
        StorageOverview.allowed(c)&&held.values.none{it.category=="catalogs"}&&CatalogMaintenance.persistQuota(c,mb)
    }
    private fun cap(c:Context,id:String)=if(id=="catalogs")CatalogMaintenance.quota(c)else limit(c,id)*1024L*1024L*1024L
    class Reservation internal constructor(private val token:Long,private val c:Context,private val id:String){
        suspend fun reserveMore(bytes:Long):Boolean=StorageCategoryQuota.extend(c,id,token,bytes)
        suspend fun written(bytes:Long):Boolean=StorageCategoryQuota.consume(token,bytes)
        suspend fun close(){kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable){StorageCategoryQuota.release(token)}}
    }
    suspend fun tryReserveGrowth(context:Context,categoryId:String,bytes:Long):Reservation?=mutex.withLock{
        if(categoryId !in StorageCategoryQuotaPolicy.supported||bytes<0)return@withLock null
        val c=context.applicationContext
        val capacity=cap(c,categoryId)
        val measured=if(capacity>0)StorageOverview.categoryMeasurement(c,categoryId,requireOwner=false)?.takeIf{!it.partial}?.bytes else null
        val outstanding=held.values.filter{it.category==categoryId}.fold(0L){sum,h->StorageOverviewPolicy.safeAdd(sum,h.remaining)}
        if(!StorageCategoryQuotaPolicy.permits(capacity,measured,outstanding,bytes))return@withLock null
        if(nextToken==Long.MAX_VALUE)return@withLock null
        val token=nextToken++
        held[token]=Held(categoryId,bytes)
        Reservation(token,c,categoryId)
    }
    private suspend fun extend(c:Context,id:String,token:Long,bytes:Long):Boolean=mutex.withLock{
        val prior=held[token]?:return@withLock false
        if(prior.category!=id||bytes<0||prior.remaining>Long.MAX_VALUE-bytes)return@withLock false
        val capacity=cap(c,id)
        val measured=if(capacity>0)StorageOverview.categoryMeasurement(c,id,requireOwner=false)?.takeIf{!it.partial}?.bytes else null
        val total=held.values.filter{it.category==id}.fold(0L){sum,h->StorageOverviewPolicy.safeAdd(sum,h.remaining)}
        if(!StorageCategoryQuotaPolicy.permits(capacity,measured,total,bytes))return@withLock false
        held[token]=prior.copy(remaining=prior.remaining+bytes);true
    }
    private suspend fun consume(token:Long,bytes:Long):Boolean=mutex.withLock{
        val prior=held[token]?:return@withLock false
        if(bytes<0||bytes>prior.remaining)return@withLock false
        held[token]=prior.copy(remaining=prior.remaining-bytes);true
    }
    private suspend fun release(token:Long){mutex.withLock{held.remove(token)}}
}
