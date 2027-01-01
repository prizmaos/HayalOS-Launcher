package com.hayalos.launcher

import java.text.Normalizer
import java.util.Locale

/** Evidence and targets are separate from UI actions; no inferred task/window state. */
internal object RecentAppPolicy {
    enum class Sort(val label: String) { LAST_USED("Son kullanım"), NAME("Ad A–Z"), USAGE("7 gün süre") }
    fun canManage(isMainProfile: Boolean, guestMode: Boolean): Boolean = isMainProfile && !guestMode

    private fun fold(text: String) = Normalizer.normalize(text.lowercase(Locale.ROOT).replace('ı', 'i'), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
    fun matches(label: String, pkg: String, query: String): Boolean {
        val q = fold(query.trim())
        return q.isEmpty() || fold(label).contains(q) || fold(pkg).contains(q)
    }

    fun canStopSingle(evidence: AppRuntimeEvidence): Boolean = evidence == AppRuntimeEvidence.PROCESS_ACTIVE ||
        evidence == AppRuntimeEvidence.NOTIFICATION_OR_MEDIA || evidence == AppRuntimeEvidence.NOT_STOPPED_UNCONFIRMED


    /** Keep evidence labels separate: a protected installed process is still
     * visible evidence, but can never become a launcher-managed stop target. */
    fun isVisibleProcess(evidence: AppRuntimeEvidence, observed: Boolean,
                         stopped: Boolean?, enabled: Boolean?): Boolean =
        observed && stopped == false && enabled == true &&
            (evidence == AppRuntimeEvidence.PROCESS_ACTIVE || evidence == AppRuntimeEvidence.PROTECTED)

    /** Standard Android visibility is limited. The first useful view is
     * actual observed processes, then separately labeled history, then apps. */
    fun initialTab(observedCount: Int, recentCount: Int): String = when {
        observedCount > 0 -> "running"
        recentCount > 0 -> "recent"
        else -> "all"
    }

    fun canAutoStop(evidence: AppRuntimeEvidence, bridgeGranted: Boolean,
                    verifiedSnapshot: Map<String, Set<Int>>?, pkg: String): Boolean =
        evidence == AppRuntimeEvidence.PROCESS_ACTIVE && bridgeGranted &&
            observedTarget(verifiedSnapshot, pkg) == Observation.OBSERVED

    /** Snapshot only confirmed processes; filter again immediately before executing. */
    fun batchTargets(candidateIds: List<String>, evidence: Map<String, AppRuntimeEvidence>, selected: Set<String> = emptySet()): List<String> =
        candidateIds.distinct().filter { (selected.isEmpty() || it in selected) && evidence[it] == AppRuntimeEvidence.PROCESS_ACTIVE }.take(100)

    enum class Observation { OBSERVED, NOT_OBSERVED, UNVERIFIED }
    fun observedTarget(snapshot:Map<String,Set<Int>>?,pkg:String):Observation = when{
        snapshot==null->Observation.UNVERIFIED
        snapshot[pkg].orEmpty().none{it>0}->Observation.NOT_OBSERVED
        else->Observation.OBSERVED
    }

    private const val MAX_ROWS=4096
    private const val MAX_SNAPSHOT_CHARS=100000
    private const val MAX_ROW_CHARS=1024

    /** Normalize only a complete bounded ps snapshot. A partial result must
     * not silently hide actual processes or authorize a stop from truncated evidence. */
    fun normalizeProcessSnapshot(reader:java.io.BufferedReader):String? {
        val header=reader.readLine()?.trim().orEmpty()
        if(header.split(Regex("\\s+"))!=listOf("PID","UID","NAME"))return null
        val out=StringBuilder("PID UID NAME\n")
        var numericRows=0
        repeat(MAX_ROWS){
            val line=reader.readLine()?:return if(numericRows>0)out.toString() else null
            if(line.length>MAX_ROW_CHARS)return null
            val fields=line.trim().split(Regex("\\s+"),limit=3)
            if(fields.size==3&&fields[0].toIntOrNull()?.let{it>0}==true&&fields[1].toIntOrNull()?.let{it>=0}==true){
                numericRows++
                val name=fields[2].substringBefore(':')
                if(ShizukuCommandPolicy.acceptsPackageName(name)){
                    val row=fields[0]+" "+fields[1]+" "+name+"\n"
                    if(out.length+row.length>MAX_SNAPSHOT_CHARS)return null
                    out.append(row)
                }
            }
        }
        // Distinguish exactly MAX_ROWS from a truncated snapshot.
        return if(reader.readLine()==null&&numericRows>0)out.toString() else null
    }

    /** Accept only numeric PID+UID pairs that belong to the visible installed package. */
    fun verifiedProcessSnapshot(raw: String, packageUid: (String) -> Int?): Map<String, Set<Int>>? {
        if(raw.length>MAX_SNAPSHOT_CHARS||!raw.startsWith("PID UID NAME\n"))return null
        val lines=raw.lineSequence().drop(1).filter{it.isNotBlank()}.take(MAX_ROWS+1).toList()
        if(lines.size>MAX_ROWS||lines.any{it.length>MAX_ROW_CHARS})return null
        val owners=HashMap<Int,String>()
        val pairs=ArrayList<Pair<String,Int>>()
        for(line in lines){
            val fields = line.trim().split(Regex("\\s+"), limit = 3)
            val pid = fields.getOrNull(0)?.toIntOrNull()
            val uid = fields.getOrNull(1)?.toIntOrNull()
            val name = fields.getOrNull(2)
            if(pid==null||pid<=0||uid==null||uid<0||name==null||
                !ShizukuCommandPolicy.acceptsPackageName(name)||packageUid(name)!=uid)continue
            val previous=owners.put(pid,name)
            if(previous!=null&&previous!=name)return null
            pairs.add(name to pid)
        }
        return pairs.groupBy({it.first},{it.second}).mapValues{it.value.toSet()}
    }
}
