package com.hayalos.launcher

/** Integer horizontal stops preserve focus geometry and never overlap neighbouring row regions. */
internal object HomeShelfGeometryPolicy{
    val shelves=setOf("movies","series","channels","radio","favorite_tv","favorite_radio")
    enum class Anchor(val label:String){START("Sol"),CENTER("Orta"),END("Sağ")}
    data class Placement(val widthPercent:Int=100,val anchor:Anchor=Anchor.CENTER){
        fun valid()=widthPercent in 70..100&&widthPercent%5==0
    }
    fun canonical(id:String)=when(id){"movie"->"movies";"live"->"channels";else->id}.takeIf{it in shelves}
    fun renderFraction(placement:Placement,availableDp:Float):Float=
        if(!placement.valid()||!availableDp.isFinite()||availableDp<420f)1f
        else (placement.widthPercent/100f).coerceAtLeast(420f/availableDp).coerceAtMost(1f)
    fun encode(value:Placement)=if(value.valid())"${value.widthPercent}|${value.anchor.name}"else null
    fun decode(raw:String):Placement?{
        val chunks=raw.split('|');if(chunks.size!=2)return null
        val percent=chunks[0].toIntOrNull()?:return null
        if(percent.toString()!=chunks[0])return null
        val anchor=Anchor.entries.firstOrNull{it.name==chunks[1]}?:return null
        return Placement(percent,anchor).takeIf(Placement::valid)
    }
}
