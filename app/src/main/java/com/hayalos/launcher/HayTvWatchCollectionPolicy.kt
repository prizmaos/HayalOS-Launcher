package com.hayalos.launcher

import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale
import java.util.UUID

internal object HayTvWatchCollectionPolicy {
    const val MAX_COLLECTIONS = 8
    const val MAX_ITEMS = 128
    const val MAX_NAME = 40
    const val MAX_CATALOG = 20_000
    private val hex = Regex("[0-9a-f]{64}")
    private val hexDigits = "0123456789abcdef"
    data class Collection(val id: String, val name: String, val items: List<String>)

    private fun fold(value: String) = Normalizer.normalize(value.lowercase(Locale.ROOT).replace('ı','i'), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
    fun matches(title: String, query: String) = fold(title).contains(fold(query.trim()))

    fun contentKey(sourceId: String, sourceType: String, address: String, user: String, kind: String, itemId: String): String? {
        val fields = listOf(sourceId, sourceType, address, user, kind, itemId)
        if (sourceId.isBlank() || itemId.isBlank() || address.isBlank() || kind !in setOf("movie", "series", "episode") ||
            fields.any { it.length > 4096 }) return null
        val material = fields.joinToString("") { "${it.length}:$it" }
        return MessageDigest.getInstance("SHA-256").digest(material.toByteArray(Charsets.UTF_8)).let { bytes ->
            buildString(64) { bytes.forEach { byte -> val n = byte.toInt() and 255; append(hexDigits[n shr 4]); append(hexDigits[n and 15]) } }
        }
    }
    fun valid(collections: List<Collection>): Boolean =
        collections.size <= MAX_COLLECTIONS && collections.map { it.id }.distinct().size == collections.size &&
            collections.map { fold(it.name) }.distinct().size == collections.size &&
            collections.all {
                runCatching { UUID.fromString(it.id).toString() == it.id }.getOrDefault(false) &&
                    it.name == it.name.trim() && it.name.length in 1..MAX_NAME && it.name.none(Char::isISOControl) &&
                    it.items.size <= MAX_ITEMS && it.items.distinct().size == it.items.size && it.items.all(hex::matches)
            }
    fun add(c: Collection, key: String): Collection? =
        c.copy(items = c.items + key).takeIf { valid(listOf(it)) }
    fun remove(c: Collection, key: String): Collection? =
        if (key !in c.items) null else c.copy(items = c.items.filterNot { it == key })
    fun rename(c: Collection, name: String): Collection? =
        c.copy(name = name.trim()).takeIf { valid(listOf(it)) }

    fun move(c: Collection, key: String, delta: Int): Collection? {
        if (delta != -1 && delta != 1 || !valid(listOf(c))) return null
        val index = c.items.indexOf(key)
        if (index < 0 || index + delta !in c.items.indices) return null
        val reordered = c.items.toMutableList()
        reordered.add(index + delta, reordered.removeAt(index))
        return c.copy(items = reordered.toList()).takeIf { valid(listOf(it)) }
    }
}
