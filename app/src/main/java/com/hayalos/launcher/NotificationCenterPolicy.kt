package com.hayalos.launcher

/** Local presentation policy. Does not alter Android notification state or transmit content. */
internal object NotificationCenterPolicy {
    enum class ReadFilter { ALL, UNREAD, READ }

    fun <T> filter(
        rows: List<T>,
        selectedPackage: String?,
        readFilter: ReadFilter,
        packageOf: (T) -> String,
        keyOf: (T) -> String,
        isRead: (String) -> Boolean
    ): List<T> = rows.filter { row ->
        (selectedPackage == null || packageOf(row) == selectedPackage) &&
            when (readFilter) {
                ReadFilter.ALL -> true
                ReadFilter.UNREAD -> !isRead(keyOf(row))
                ReadFilter.READ -> isRead(keyOf(row))
            }
    }

    enum class TimeFilter(val label: String, val hours: Long?) {
        ALL("Tüm zamanlar", null), LAST_HOUR("Son 1 saat", 1), LAST_DAY("Son 24 saat", 24), LAST_WEEK("Son 7 gün", 168)
    }

    fun inTimeWindow(timestamp: Long, now: Long, hours: Long?): Boolean {
        if (timestamp <= 0 || now <= 0 || timestamp > now) return false
        return hours == null || (hours > 0 && now - timestamp <= hours * 3_600_000L)
    }

    fun cacheHours(raw: Int): Int = if (raw in setOf(0, 24, 168)) raw else 0

    fun <T> groupBySource(rows: List<T>, packageOf: (T) -> String): List<T> =
        rows.groupBy(packageOf).values.flatten()

    /** Deduplicate by notification key, retaining the latest snapshot in arrival order.
     * A dismissed, superseded, read or muted notice must never reappear from the queue.
     */
    fun <T> reconcileQueue(
        pending: List<T>,
        arrived: List<T>,
        keyOf: (T) -> String,
        isCurrent: (T) -> Boolean
    ): List<T> = (pending + arrived).asReversed()
        .distinctBy(keyOf).asReversed().filter(isCurrent).takeLast(20)

    data class BurstGroup<T>(val id: String, val head: T, val items: List<T>) {
        val count: Int get() = items.size
    }

    /** Collapses consecutive alerts sharing package and category into readable bursts (NB08). */
    fun <T> groupConsecutive(
        rows: List<T>,
        packageOf: (T) -> String,
        categoryOf: (T) -> String,
        keyOf: (T) -> String
    ): List<BurstGroup<T>> {
        if (rows.isEmpty()) return emptyList()
        val result = ArrayList<BurstGroup<T>>()
        var current = mutableListOf(rows.first())
        for (i in 1 until rows.size) {
            val prev = current.last()
            val next = rows[i]
            if (packageOf(prev) == packageOf(next) && categoryOf(prev) == categoryOf(next)) {
                current.add(next)
            } else {
                val head = current.first()
                result.add(BurstGroup("${packageOf(head)}:${categoryOf(head)}:${keyOf(head)}", head, current.toList()))
                current = mutableListOf(next)
            }
        }
        val head = current.first()
        result.add(BurstGroup("${packageOf(head)}:${categoryOf(head)}:${keyOf(head)}", head, current.toList()))
        return result
    }
}
