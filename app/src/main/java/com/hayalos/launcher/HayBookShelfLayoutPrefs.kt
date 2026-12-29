package com.hayalos.launcher

/** Scoped optional geometry for actual book shelves; default = approved theme layout. */
internal data class HayBookShelfDimensions(val width:Int,val height:Int){
    fun valid()=width in HayBookShelfLayoutPrefs.SIZES&&height in HayBookShelfLayoutPrefs.SIZES
}
internal data class HayBookShelfLayoutPrefs(val width:Int=100,val height:Int=100,
    val favorites:Boolean=true,val children:Boolean=true,val heritage:Boolean=true,val suggested:Boolean=true,
    val order:List<String> = DEFAULT_ORDER,
    val dimensions:Map<String,HayBookShelfDimensions> = emptyMap(),
    val flatBooks:Boolean=false,
    val fullOrder:List<String>?=null){
    companion object{
        val DEFAULT_ORDER=listOf("favorites","suggested","children","heritage")
        val DEFAULT_FULL_ORDER=listOf("recent","short","popular","favorites","suggested","children","heritage","catalog","ready")
        val SIZES=listOf(85,100,115)
        val SECTION_LABELS=linkedMapOf(
            "recent" to "Okumaya devam et","popular" to "En çok okunan",
            "favorites" to "Favoriler","suggested" to "Öneriler",
            "children" to "Çocuk ve masal","heritage" to "Dinî ve tarihî",
            "short" to "Kısa okuma seçkisi","catalog" to "Hazır katalog / koleksiyon duvarı",
            "ready" to "İndirilen kitaplar")
        fun localSection(title:String):String=when(title){
            "Okumaya devam et","Okumaya Devam Et"->"recent"
            "En çok okudukların","En Çok Okunan"->"popular"
            "Favori kitaplar","Favoriler"->"favorites"
            "Çevrimdışı Türkçe masallar"->"children"
            "Kısa okuma seçkisi"->"short"
            "İndirilen ve hazır kitaplar","İndirilenler"->"ready"
            else->""
        }
        /** Only fixed local IDs and bounded integers; reject corrupted or unexpected data. */
        fun decodeDimensions(raw:String):Map<String,HayBookShelfDimensions>?{
            if(raw.isEmpty())return emptyMap()
            if(raw.length>256)return null
            val out=linkedMapOf<String,HayBookShelfDimensions>()
            for(row in raw.split(",")){
                val parts=row.split(":")
                if(parts.size!=3||parts[0] !in SECTION_LABELS||out.containsKey(parts[0]))return null
                val width=parts[1].toIntOrNull()?:return null
                val height=parts[2].toIntOrNull()?:return null
                val size=HayBookShelfDimensions(width,height)
                if(!size.valid()||parts[1]!=width.toString()||parts[2]!=height.toString())return null
                out[parts[0]]=size
            }
            return out
        }
    }
    fun valid()=width in SIZES&&height in SIZES&&order.size==4&&order.toSet()==DEFAULT_ORDER.toSet()&&
        dimensions.size<=SECTION_LABELS.size&&dimensions.all{(id,size)->id in SECTION_LABELS&&size.valid()}&&
        (fullOrder==null||fullOrder.size==DEFAULT_FULL_ORDER.size&&fullOrder.toSet()==DEFAULT_FULL_ORDER.toSet())
    fun move(id:String,delta:Int):HayBookShelfLayoutPrefs{
        val at=order.indexOf(id);val to=at+delta
        if(at<0||delta !in setOf(-1,1)||to !in order.indices)return this
        val next=order.toMutableList();next.removeAt(at);next.add(to,id);return copy(order=next)
    }
    fun moveFull(id:String,delta:Int):HayBookShelfLayoutPrefs{
        val rows=fullOrder?:return this
        val at=rows.indexOf(id);val to=at+delta
        if(at<0||delta !in setOf(-1,1)||to !in rows.indices)return this
        return copy(fullOrder=rows.toMutableList().apply{add(to,removeAt(at))})
    }
    fun size(id:String)=dimensions[id]?:HayBookShelfDimensions(width,height)
    fun effective(id:String):HayBookShelfLayoutPrefs{
        val size=size(id)
        return copy(width=size.width,height=size.height)
    }
    fun withSize(id:String,size:HayBookShelfDimensions?):HayBookShelfLayoutPrefs{
        if(id !in SECTION_LABELS||size?.valid()==false)return this
        return copy(dimensions=if(size==null)dimensions-id else dimensions+(id to size))
    }
    fun encodeDimensions()=SECTION_LABELS.keys.mapNotNull{id->dimensions[id]?.let{"$id:${it.width}:${it.height}"}}.joinToString(",")
    fun columns(default:Int,wide:Boolean):Int=if(!wide||width==100)default else
        (default+if(width==85)1 else -1).coerceIn(2,7)
    fun widthFactor()=width/100f
    fun heightFactor()=height/100f
}
