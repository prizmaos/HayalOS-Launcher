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

    /** Accept only numeric PID+UID pairs that belong to the visible installed package. */
    fun verifiedProcessSnapshot(raw: String, packageUid: (String) -> Int?): Map<String, Set<Int>>? {
        if (!raw.startsWith("PID UID NAME\n")) return null
        return raw.lineSequence().drop(1).take(4096).mapNotNull { line ->
            val fields = line.trim().split(Regex("\\s+"), limit = 3)
            val pid = fields.getOrNull(0)?.toIntOrNull()
            val uid = fields.getOrNull(1)?.toIntOrNull()
            val name = fields.getOrNull(2)
            if (pid == null || pid <= 0 || uid == null || uid < 0 || name == null ||
                !ShizukuCommandPolicy.acceptsPackageName(name) || packageUid(name) != uid) null
            else name to pid
        }.groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() }
    }
}
