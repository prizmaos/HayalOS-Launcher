package com.hayalos.launcher

/**
 * Pure summary policy for StorageOverview (A04).
 * Never estimates unmeasured external files; reports only scanned app-owned categories
 * and counts only verified non-partial image cache bytes as safely reclaimable.
 */
internal object StorageOverviewPolicy {
    private val warningCategories=setOf("books","recordings","transfers","captures")
    val warningLimits=listOf(0,1,2,5,10,20,50)
    enum class WarningStatus { OFF, BELOW_LIMIT, LIMIT_REACHED, PARTIAL_UNKNOWN }
    fun warningCategory(id:String)=id in warningCategories
    fun validWarning(value:Int)=value in warningLimits
    fun warningStatus(bytes:Long,partial:Boolean,gib:Int):WarningStatus {
        if(gib<=0||!validWarning(gib))return WarningStatus.OFF
        // A partial scan is a lower bound. It may prove that the threshold
        // is reached, but never prove that the actual size is below it.
        if(bytes.coerceAtLeast(0)>=gib.toLong()*1024L*1024L*1024L)return WarningStatus.LIMIT_REACHED
        return if(partial)WarningStatus.PARTIAL_UNKNOWN else WarningStatus.BELOW_LIMIT
    }

    data class Summary(
        val totalMeasuredBytes: Long,
        val anyPartial: Boolean,
        val largestCategoryTitle: String?,
        val largestCategoryBytes: Long,
        val reclaimableCacheBytes: Long,
        val reclaimableExact: Boolean,
        val freeDiskRatioPercent: Int?
    )

    fun safeAdd(a: Long, b: Long): Long {
        val x = a.coerceAtLeast(0L)
        val y = b.coerceAtLeast(0L)
        return if (x > Long.MAX_VALUE - y) Long.MAX_VALUE else x + y
    }

    fun summarize(report: StorageOverview.Report): Summary {
        var total = 0L
        var anyPartial = false
        for (row in report.rows) {
            total = safeAdd(total, row.bytes)
            if (row.partial) anyPartial = true
        }
        val largest = report.rows.filter { it.bytes > 0L }.maxByOrNull { it.bytes }
        val imageRow = report.rows.firstOrNull { it.id == "images" }
        val reclaimable = if (imageRow != null && !imageRow.partial) imageRow.bytes.coerceAtLeast(0L) else 0L
        val freePercent = if (report.internalTotal != null && report.internalTotal > 0L && report.internalFree != null) {
            ((report.internalFree.coerceIn(0L, report.internalTotal).toDouble() / report.internalTotal.toDouble()) * 100.0)
                .toInt().coerceIn(0, 100)
        } else null
        return Summary(
            totalMeasuredBytes = total,
            anyPartial = anyPartial,
            largestCategoryTitle = largest?.title,
            largestCategoryBytes = largest?.bytes ?: 0L,
            reclaimableCacheBytes = reclaimable,
            reclaimableExact = imageRow != null && !imageRow.partial,
            freeDiskRatioPercent = freePercent
        )
    }

    fun sharePercent(categoryBytes: Long, totalBytes: Long): Int {
        if (categoryBytes <= 0L || totalBytes <= 0L) return 0
        return ((categoryBytes.toDouble() / totalBytes.toDouble()) * 100.0).toInt().coerceIn(0, 100)
    }
}
