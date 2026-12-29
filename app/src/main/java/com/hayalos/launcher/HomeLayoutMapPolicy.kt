package com.hayalos.launcher

internal object HomeLayoutMapPolicy{
    val labels=linkedMapOf("top_nav" to "Üst gezinme","top_status" to "Bilgi şeridi","side_nav" to "Yan gezinme","scenic_nav" to "Sahne gezinme",
        "hero" to "Büyük poster","continue" to "İzlemeye devam et","dock" to "Dock","radio" to "Radyo rafı",
        "movies" to "Film rafı","series" to "Dizi rafı","channels" to "TV rafı","favorite_tv" to "Favori TV","favorite_radio" to "Favori radyo","widgets" to "Widgetler")
    data class Bounds(val left:Float,val top:Float,val right:Float,val bottom:Float){
        val width get()=right-left
        val height get()=bottom-top
        fun valid()=listOf(left,top,right,bottom).all(Float::isFinite)&&width>0&&height>0
    }
    data class Snapshot(val viewport:Bounds?,val regions:Map<String,Bounds>)
    fun visible(viewport:Bounds,raw:Bounds):Bounds?{
        if(!viewport.valid()||!raw.valid())return null
        return Bounds(maxOf(viewport.left,raw.left),maxOf(viewport.top,raw.top),minOf(viewport.right,raw.right),minOf(viewport.bottom,raw.bottom)).takeIf{it.valid()}
    }
    fun overlaps(snapshot:Snapshot):List<Pair<String,String>>{
        val viewport=snapshot.viewport?.takeIf{it.valid()}?:return emptyList()
        val rows=snapshot.regions.entries.mapNotNull{(key,b)->visible(viewport,b)?.let{key to it}}
        return buildList{
            for(i in rows.indices)for(j in i+1 until rows.size){
                val(a,r)=rows[i];val(b,s)=rows[j]
                val w=minOf(r.right,s.right)-maxOf(r.left,s.left);val h=minOf(r.bottom,s.bottom)-maxOf(r.top,s.top)
                if(w>=4f&&h>=4f&&w*h>=minOf(r.width*r.height,s.width*s.height)*.04f)add(a to b)
            }
        }
    }
}
