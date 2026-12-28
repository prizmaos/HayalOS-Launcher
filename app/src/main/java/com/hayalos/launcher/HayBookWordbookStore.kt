package com.hayalos.launcher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import com.hayalos.launcher.HayBookWordbookPolicy.Card
import com.hayalos.launcher.HayBookWordbookPolicy.Grade

/** Owner-only local data; no page text, book identity, provider credentials or cloud export. */
internal object HayBookWordbookStore {
    private const val KEY = "cards"
    private fun prefs(c: Context) = c.getSharedPreferences("haybook_wordbook_local_v1", Context.MODE_PRIVATE)
    fun allowed(c: Context) = HayalSections.enabled(c, "book") && AdvancedPrefs.get(c).profile == HayalProfile.MAIN

    private fun parse(o: JSONObject): Card {
        require(o.keys().asSequence().toSet() == setOf("id","term","meaning","stage","due","reviews","last"))
        fun number(field: String): Long = when(val n = o.get(field)) {
            is Int -> n.toLong()
            is Long -> n
            else -> error("Invalid number")
        }
        val stage = number("stage")
        val reviews = number("reviews")
        require(stage in 0L..5L && reviews in 0L..HayBookWordbookPolicy.MAX_REVIEW_COUNT.toLong())
        return Card(o.get("id") as String, o.get("term") as String, o.get("meaning") as String,
            stage.toInt(), number("due"), reviews.toInt(), number("last")).also { require(it.valid()) }
    }

    /** Null means inaccessible or invalid; never overwrite that data. */
    @Synchronized fun read(c: Context): List<Card>? {
        if (!allowed(c)) return null
        return runCatching {
            val raw = prefs(c).getString(KEY, "[]") ?: "[]"
            require(raw.length <= 400_000)
            val array = JSONArray(raw)
            require(array.length() <= HayBookWordbookPolicy.MAX_CARDS)
            val cards = (0 until array.length()).map { parse(array.getJSONObject(it)) }
            require(cards.indices.all { i -> HayBookWordbookPolicy.canAdd(cards.take(i), cards[i]) })
            cards
        }.getOrNull()
    }

    @Synchronized fun save(c: Context, expected: Card?, term: String, meaning: String, now: Long): Boolean {
        val cards = read(c) ?: return false
        if (expected != null && expected !in cards) return false
        val next = HayBookWordbookPolicy.create(expected?.id ?: UUID.randomUUID().toString(), term, meaning, now) ?: return false
        if (expected != null && expected.term == next.term && expected.meaning == next.meaning) return allowed(c)
        val others = cards.filterNot { it == expected }
        if (!HayBookWordbookPolicy.canAdd(others, next)) return false
        return write(c, others + next)
    }

    @Synchronized fun grade(c: Context, expected: Card, grade: Grade, now: Long): Boolean {
        val cards = read(c) ?: return false
        if (!(expected in cards)) return false
        val next = HayBookWordbookPolicy.review(expected, grade, now) ?: return false
        return write(c, cards.map { if (it == expected) next else it })
    }

    @Synchronized fun remove(c: Context, expected: Card): Boolean {
        val cards = read(c) ?: return false
        if (!(expected in cards)) return false
        return write(c, cards.filterNot { it == expected })
    }

    private fun write(c: Context, cards: List<Card>): Boolean {
        if (!allowed(c)) return false
        val array = JSONArray().apply {
            cards.forEach { card ->
                put(JSONObject().put("id", card.id).put("term", card.term).put("meaning",card.meaning)
                    .put("stage",card.stage).put("due",card.dueAt).put("reviews",card.reviews).put("last",card.lastReviewedAt))
            }
        }
        return runCatching { prefs(c).edit().putString(KEY, array.toString()).commit() }.getOrDefault(false)
    }
}
