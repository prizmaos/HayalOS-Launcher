package com.hayalos.launcher

/** All recordings stage on internal storage, including USB/Drive targets. */
internal object HayTvRecordingBudgetPolicy{
    private const val MIB=1024L*1024
    const val FINALIZATION_BYTES=2L*MIB
    val reserves=listOf(64,256,512,1024,2048)
    val caps=listOf(512,1024,2048)
    data class Settings(val reserveMiB:Int=64,val capMiB:Int=2048,val quality:HayTvRecordingQualityPolicy.Quality=HayTvRecordingQualityPolicy.Quality.BEST){
        val reserveBytes get()=reserveMiB.toLong()*MIB
        val capBytes get()=capMiB.toLong()*MIB
        fun valid()=reserveMiB in reserves&&capMiB in caps
    }
    fun canWrite(settings:Settings,usableBytes:Long,plannedBytes:Long):Boolean=
        settings.valid()&&plannedBytes in 0..settings.capBytes&&usableBytes>settings.reserveBytes&&plannedBytes<usableBytes-settings.reserveBytes

    fun canWriteMedia(settings:Settings,usableBytes:Long,plannedBytes:Long)=
        usableBytes>FINALIZATION_BYTES&&canWrite(settings,usableBytes-FINALIZATION_BYTES,plannedBytes)
    fun safeMediaBytes(settings:Settings,usableBytes:Long)=
        safeRecordableBytes(settings,if(usableBytes>FINALIZATION_BYTES)usableBytes-FINALIZATION_BYTES else 0L)

    /** Bytes available for a single new recording after reserving system space and capping at capMiB. */
    fun safeRecordableBytes(settings:Settings,usableBytes:Long):Long{
        if(!settings.valid()||usableBytes<=settings.reserveBytes)return 0L
        return minOf(settings.capBytes,usableBytes-settings.reserveBytes)
    }

    /** Warns before disk hits reserve threshold (remaining budget <= 20% of cap or <= 256 MiB). */
    fun isLowHeadroom(settings:Settings,usableBytes:Long):Boolean{
        val available=safeRecordableBytes(settings,usableBytes)
        return available>0L && (available<=256L*MIB || available*5L<=settings.capBytes)
    }

    /** Honest rough estimate based purely on nominal stream bitrate (Mbps). */
    fun estimatedMinutes(recordableBytes:Long,bitrateMbps:Int):Int{
        if(recordableBytes<=0L||bitrateMbps<=0)return 0
        val bytesPerMinute=(bitrateMbps.toLong()*1_000_000L/8L)*60L
        return (recordableBytes/bytesPerMinute).coerceIn(0L,Int.MAX_VALUE.toLong()).toInt()
    }
}
