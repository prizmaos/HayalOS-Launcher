package com.hayalos.launcher

/** Input metadata and actual supported track sizes, not a claim about HDR output or conversion. */
internal object HayTvVideoRangePolicy {
    enum class Transfer { SDR, PQ, HLG, UNKNOWN }
    enum class Range(val label:String){ SDR("SDR"), PQ("HDR / PQ"), HLG("HLG"), DOLBY("Dolby Vision"), UNKNOWN("Bilinmiyor") }
    data class Size(val width:Int,val height:Int){
        fun valid()=width in 1..8192&&height in 1..8192
    }
    fun range(dolby:Boolean,transfer:Transfer)=if(dolby)Range.DOLBY else when(transfer){
        Transfer.SDR->Range.SDR;Transfer.PQ->Range.PQ;Transfer.HLG->Range.HLG;Transfer.UNKNOWN->Range.UNKNOWN
    }
    fun fits(input:Size,limit:Size)=input.valid()&&limit.valid()&&input.width<=limit.width&&input.height<=limit.height
    /** A meaningful cap has both a real compatible option and a real larger option. */
    fun canLimit(limit:Size,supported:Iterable<Size>):Boolean{
        if(!limit.valid())return false
        val known=supported.filter{it.valid()}
        return known.any{fits(it,limit)}&&known.any{!fits(it,limit)}
    }
    fun advertised(range:Range,hdrLabels:Set<String>):Boolean?=when(range){
        Range.SDR->true
        Range.PQ->"HDR10" in hdrLabels||"HDR10+" in hdrLabels
        Range.HLG->"HLG" in hdrLabels
        Range.DOLBY->"Dolby Vision" in hdrLabels
        Range.UNKNOWN->null
    }
}
