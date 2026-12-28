package com.hayalos.launcher

internal object AppAutoGroupPolicy {
    val groupNames = setOf("Akıllı Medya", "Akıllı Oyun", "Akıllı Müzik", "Akıllı İletişim",
        "Akıllı Fotoğraf", "Akıllı Haber", "Akıllı Harita", "Akıllı Araçlar")
    private val packagePattern = Regex("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+")
    data class Candidate(val pkg: String, val group: String?, val system: Boolean, val hidden: Boolean)
    fun proposals(candidates: List<Candidate>, grouped: Map<String, String>, folders: Map<String, String>): Map<String, String> =
        candidates.asSequence().filter { !it.system && !it.hidden && it.group in groupNames &&
            packagePattern.matches(it.pkg) && it.pkg !in grouped && it.pkg !in folders }
            .distinctBy { it.pkg }.take(256).associate { it.pkg to it.group!! }
    fun canApply(proposals: Map<String, String>, grouped: Map<String, String>, folders: Map<String, String>, hidden: Set<String>) =
        proposals.isNotEmpty() && proposals.size <= 256 && proposals.all { (pkg, group) ->
            packagePattern.matches(pkg) && group in groupNames && pkg !in grouped && pkg !in folders && pkg !in hidden
        }
}
