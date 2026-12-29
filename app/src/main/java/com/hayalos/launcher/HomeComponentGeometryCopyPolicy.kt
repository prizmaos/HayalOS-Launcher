package com.hayalos.launcher

/** Actual shared home regions are copied only, never topology-specific widget/card IDs. */
internal object HomeComponentGeometryCopyPolicy{
    data class Field(val key:String,val label:String,val before:String,val after:String)
    private fun family(id:String)=when(id){
        "midnight","skin-nature","skin-islamic","skin-space"->"classic"
        "skin-aurora-glass","skin-obsidian-cinema","skin-solar-luxe"->"showcase"
        "skin-aurora-tv","skin-gold-vista"->"scenic"
        else->id
    }
    private fun sizeCompatible(key:String,source:String,target:String)=
        key in HomeShelfGeometryPolicy.shelves||family(source)==family(target)
    private fun visibilityCompatible(key:String,source:String,target:String)=
        key in HomeShelfGeometryPolicy.shelves||key=="widgets"||family(source)==family(target)
    fun fields(source:HayCastLayoutProposalPolicy.Snapshot,target:HayCastLayoutProposalPolicy.Snapshot):List<Field>{
        if(source.themeId==target.themeId)return emptyList()
        val rows=mutableListOf<Field>()
        for((key,value) in source.visible.toSortedMap()){
            val before=target.visible[key]?:continue
            if(before!=value&&visibilityCompatible(key,source.themeId,target.themeId))rows+=Field("visible:$key",key,if(before)"Açık"else"Kapalı",if(value)"Açık"else"Kapalı")
        }
        for((key,value) in source.size.toSortedMap()){
            val before=target.size[key]?:continue
            if(before!=value&&value in 80..120&&value%10==0&&sizeCompatible(key,source.themeId,target.themeId))rows+=Field("size:$key",key,"%$before","%$value")
        }
        if(source.order.size==target.order.size&&source.order.toSet()==target.order.toSet()&&source.order!=target.order)
            rows+=Field("order","Raf sırası",target.order.joinToString(" → "),source.order.joinToString(" → "))
        return rows
    }
    fun patch(source:HayCastLayoutProposalPolicy.Snapshot,target:HayCastLayoutProposalPolicy.Snapshot,selected:Set<String>):HayCastLayoutProposalPolicy.Patch?{
        val allowed=fields(source,target).map{it.key}.toSet()
        if(selected.isEmpty()||!allowed.containsAll(selected))return null
        return HayCastLayoutProposalPolicy.Patch(target.themeId,
            source.visible.filterKeys{"visible:$it" in selected},
            source.size.filterKeys{"size:$it" in selected},source.order.takeIf{"order" in selected})
    }
}
