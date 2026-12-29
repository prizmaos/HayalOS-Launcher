package com.hayalos.launcher

import android.content.Context
import org.json.JSONObject
import org.json.JSONArray
import java.security.MessageDigest

/** Owner's explicit, device-local catalog metadata. No provider lookup or file modification. */
internal object HayBookBibliographicStore {
    fun allowed(c:Context)=HayalSections.enabled(c,"book")&&AdvancedPrefs.get(c).profile==HayalProfile.MAIN
    private fun prefs(c:Context)=c.getSharedPreferences("haybook_bibliography_v1",Context.MODE_PRIVATE)
    private fun key(record:HayBookRecord)=MessageDigest.getInstance("SHA-256").digest(record.id.toByteArray(Charsets.UTF_8))
        .joinToString(""){"%02x".format(it.toInt() and 255)}
    @Synchronized fun read(c:Context,record:HayBookRecord):HayBookBibliographic?{
        if(!allowed(c)||record.id.isBlank())return null
        return runCatching{
            val raw=prefs(c).getString(key(record),null)?:return@runCatching HayBookBibliographic()
            decode(raw)
        }.getOrNull()?.takeIf{allowed(c)}
    }
    internal fun decode(raw:String):HayBookBibliographic{
        require(raw.length<=8000)
        val j=JSONObject(raw)
        val keys=j.keys().asSequence().toSet()
        val baseKeys=setOf("isbn","publisher","series","volume","description")
        require(keys.containsAll(baseKeys)&&keys.all{it in baseKeys||it=="year"||it=="labels"})
        val labels=if(j.has("labels")){
            val items=j.getJSONArray("labels")
            require(items.length() in 1..HayBookBibliographicPolicy.MAX_LABELS)
            (0 until items.length()).map{items.get(it) as String}
        }else emptyList()
        val stored=HayBookBibliographic(
            j.get("isbn") as String,j.get("publisher") as String,j.get("series") as String,
            j.get("volume") as String,j.get("description") as String,
            if(j.has("year"))j.get("year") as String else "",labels
        )
        require(HayBookBibliographicPolicy.normalize(stored)==stored)
        return stored
    }
    internal fun encode(v:HayBookBibliographic)=JSONObject().put("isbn",v.isbn).put("publisher",v.publisher).put("series",v.series)
        .put("volume",v.volume).put("description",v.description).apply{if(v.year.isNotBlank())put("year",v.year);if(v.labels.isNotEmpty())put("labels",JSONArray().apply{v.labels.forEach{put(it)}})}.toString()
    @Synchronized fun applyBatch(c:Context,changes:List<HayBookBibliographicBulkPolicy.Change>):Boolean{
        if(!allowed(c)||changes.size !in 1..HayBookBibliographicBulkPolicy.MAX_SELECTION||changes.map{it.record.id}.distinct().size!=changes.size)return false
        return runCatching{
            val currentRecords=HayBookLibrary.recordsForAudit(c).groupBy{it.id}
            if(changes.any{change->
                currentRecords[change.record.id]?.singleOrNull()!=change.record||!java.io.File(change.record.file).isFile||
                    read(c,change.record)!=change.before||HayBookBibliographicPolicy.normalize(change.after)!=change.after||
                    change.after==change.before||change.after.copy(publisher=change.before.publisher,series=change.before.series,labels=change.before.labels)!=change.before
            }||!allowed(c))return@runCatching false
            val edit=prefs(c).edit()
            changes.forEach{edit.putString(key(it.record),encode(it.after))}
            // All selected changes are submitted as one preference transaction, never per-book writes.
            allowed(c)&&edit.commit()&&changes.all{read(c,it.record)==it.after}
        }.getOrDefault(false)
    }
    @Synchronized fun save(c:Context,expected:HayBookRecord,before:HayBookBibliographic,value:HayBookBibliographic):Boolean{
        if(!allowed(c))return false
        val next=HayBookBibliographicPolicy.normalize(value)?:return false
        return runCatching{
            val current=HayBookLibrary.recordsForAudit(c).singleOrNull{it.id==expected.id}
            if(current!=expected||!java.io.File(expected.file).isFile||read(c,expected)!=before||!allowed(c))return@runCatching false
            val edit=prefs(c).edit()
            if(next==HayBookBibliographic())edit.remove(key(expected))
            else edit.putString(key(expected),encode(next))
            allowed(c)&&edit.commit()&&read(c,expected)==next
        }.getOrDefault(false)
    }
}
