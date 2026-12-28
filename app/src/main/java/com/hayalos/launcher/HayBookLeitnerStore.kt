package com.hayalos.launcher

import android.content.Context
import org.json.JSONObject

/** Profile-scoped persistence for HayBookLeitnerPolicy spaced-repetition cards. */
internal object HayBookLeitnerStore {
    private const val MAX_CARDS = 2_000

    private fun prefName(profile: String): String? = when (profile) {
        "MAIN" -> "haybook_leitner_v1"
        "CHILD" -> "haybook_leitner_child_v1"
        else -> null // Guest sessions never persist spaced-repetition history.
    }

    private fun prefs(ctx: Context, profile: String) =
        prefName(profile)?.let { ctx.getSharedPreferences(it, Context.MODE_PRIVATE) }

    fun loadAll(ctx: Context, profile: String): Map<String, HayBookLeitnerPolicy.CardState> {
        val p = prefs(ctx, profile) ?: return emptyMap()
        val raw = p.getString("cards", null) ?: return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val result = LinkedHashMap<String, HayBookLeitnerPolicy.CardState>()
            val keys = root.keys()
            while (keys.hasNext() && result.size < MAX_CARDS) {
                val id = keys.next()
                val obj = root.optJSONObject(id) ?: continue
                result[id] = HayBookLeitnerPolicy.CardState(
                    cardId = id,
                    box = obj.optInt("box", HayBookLeitnerPolicy.MIN_BOX).coerceIn(HayBookLeitnerPolicy.MIN_BOX, HayBookLeitnerPolicy.MAX_BOX),
                    nextDueMs = obj.optLong("due", 0L).coerceAtLeast(0L),
                    reviews = obj.optInt("rev", 0).coerceAtLeast(0)
                )
            }
            result
        }.getOrDefault(emptyMap())
    }

    fun recordResults(
        ctx: Context,
        profile: String,
        results: List<Pair<String, Boolean>>,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val p = prefs(ctx, profile) ?: return false
        if (results.isEmpty()) return false
        val updated = LinkedHashMap(loadAll(ctx, profile))
        for ((cardId, correct) in results) {
            if (cardId.isBlank() || cardId.length > 160) continue
            val current = updated[cardId] ?: HayBookLeitnerPolicy.CardState(cardId)
            updated[cardId] = HayBookLeitnerPolicy.review(current, correct, nowMs)
        }
        val trimmed = if (updated.size > MAX_CARDS) {
            updated.values.sortedByDescending { it.nextDueMs }.take(MAX_CARDS).associateBy { it.cardId }
        } else updated
        val root = JSONObject()
        for ((id, card) in trimmed) {
            root.put(
                id,
                JSONObject()
                    .put("box", card.box)
                    .put("due", card.nextDueMs)
                    .put("rev", card.reviews)
            )
        }
        return p.edit().putString("cards", root.toString()).commit()
    }

    fun dueQuestions(
        ctx: Context,
        profile: String,
        available: List<HayExamQuestion>,
        nowMs: Long = System.currentTimeMillis(),
        limit: Int = 20
    ): List<HayExamQuestion> {
        val cards = loadAll(ctx, profile)
        if (cards.isEmpty() || available.isEmpty()) return emptyList()
        val byId = available.associateBy { it.id }
        val relevantCards = cards.values.filter { it.cardId in byId }
        return HayBookLeitnerPolicy.dueCards(relevantCards, nowMs, limit).mapNotNull { byId[it.cardId] }
    }
}
