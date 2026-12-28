package com.hayalos.launcher

/** All recordings stage on internal storage, including USB/Drive targets. */
internal object HayTvRecordingBudgetPolicy{
    private const val MIB=1024L*1024
    val reserves=listOf(64,256,512,1024,2048)
    val caps=listOf(512,1024,2048)
    data class Settings(val reserveMiB:Int=64,val capMiB:Int=2048){
        val reserveBytes get()=reserveMiB.toLong()*MIB
        val capBytes get()=capMiB.toLong()*MIB
        fun valid()=reserveMiB in reserves&&capMiB in caps
    }
    fun canWrite(settings:Settings,usableBytes:Long,plannedBytes:Long):Boolean=
        settings.valid()&&plannedBytes in 0..settings.capBytes&&usableBytes>settings.reserveBytes&&plannedBytes<usableBytes-settings.reserveBytes
}
