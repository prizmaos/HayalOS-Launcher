package com.hayalos.launcher

/** Actual HLS master variant selection, never transcoding or guessing missing metadata. */
internal object HayTvRecordingQualityPolicy {
    enum class Quality(val label:String){
        BEST("En iyi kaynak kalitesi"), FULL_HD("1080p tercih"), HD("720p tercih"), ECONOMY("En düşük bildirilen bit hızı")
    }
    data class Variant(val index:Int,val height:Int,val bandwidth:Long)
    fun select(quality:Quality,variants:List<Variant>):Variant?{
        val actual=variants.filter{it.index>=0&&it.height in 0..8192&&it.bandwidth>=0}
        val best=compareBy<Variant>{it.height}.thenBy{it.bandwidth}.thenByDescending{it.index}
        return when(quality){
            Quality.BEST->actual.filter{it.height in 0..2160}.ifEmpty{actual}.maxWithOrNull(best)
            Quality.FULL_HD,Quality.HD->actual.filter{it.height in 1..(if(quality==Quality.FULL_HD)1080 else 720)}.maxWithOrNull(best)
            Quality.ECONOMY->actual.filter{it.bandwidth>0}.minWithOrNull(compareBy<Variant>{it.bandwidth}.thenBy{it.height}.thenBy{it.index})
        }
    }
    fun label(variant:Variant)="HLS • "+listOfNotNull(variant.height.takeIf{it>0}?.let{"${it}p"},variant.bandwidth.takeIf{it>0}?.let{"${it/1000} kbps"}).joinToString(" / ").ifBlank{"kalite bildirilmiyor"}
}
