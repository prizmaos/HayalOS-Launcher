package com.hayalos.launcher

/** Data-only local owner geometry; excludes private titles, apps, media, source IDs and session identity. */
internal object OwnerPortableLayoutPolicy {
    const val MAX_BYTES=16_384
    private const val SECTION_HEADER="HAYALOS_OWNER_SECTION_LAYOUT_V1"
    private const val WIDGET_HEADER="HAYALOS_OWNER_WIDGET_LAYOUT_V1"
    private const val PROPOSAL_HEADER="HAYALOS_LAYOUT_PROPOSAL_V1"
    data class Field(val key:String,val label:String,val before:String,val after:String)
    data class WidgetSnapshot(val themeId:String,val order:List<String>,val visible:Set<String>,val widths:Map<String,Int>,
        val heights:Map<String,Int>,val alignments:Map<String,Int>,internal val revisionStamp:String="")
    data class WidgetReview(val before:WidgetSnapshot,val after:WidgetSnapshot)
    fun encodeSections(s:HayCastLayoutProposalPolicy.Snapshot,known:Set<String>,shelves:Set<String>):ByteArray?{
        val bytes=buildString{
            append(SECTION_HEADER).append('\n').append("THEME=").append(s.themeId)
            s.visible.toSortedMap().forEach{(k,v)->append('\n').append("VISIBLE.").append(k).append('=').append(if(v)1 else 0)}
            s.size.toSortedMap().forEach{(k,v)->append('\n').append("SIZE.").append(k).append('=').append(v)}
            append('\n').append("ORDER=").append(s.order.joinToString(","))
        }.toByteArray(Charsets.US_ASCII)
        return bytes.takeIf{decodeSections(it,known,shelves)!=null}
    }
    fun decodeSections(bytes:ByteArray,known:Set<String>,shelves:Set<String>):HayCastLayoutProposalPolicy.Snapshot?{
        val text=ascii(bytes)?:return null
        if(!text.startsWith(SECTION_HEADER+"\n"))return null
        val payload=(PROPOSAL_HEADER+text.removePrefix(SECTION_HEADER)).toByteArray(Charsets.US_ASCII)
        val decoded=HayCastLayoutProposalPolicy.decode(payload,known,shelves)?:return null
        if(decoded.visible.keys!=HayCastLayoutProposalPolicy.visibleKeys||decoded.size.keys!=HayCastLayoutProposalPolicy.sizeKeys||decoded.order==null)return null
        return HayCastLayoutProposalPolicy.Snapshot(decoded.themeId,decoded.visible,decoded.size,decoded.order)
    }
    fun sectionFields(source:HayCastLayoutProposalPolicy.Snapshot,target:HayCastLayoutProposalPolicy.Snapshot):List<Field>{
        if(source.themeId!=target.themeId)return HomeComponentGeometryCopyPolicy.fields(source,target).map{Field(it.key,it.label,it.before,it.after)}
        val rows=mutableListOf<Field>()
        source.visible.toSortedMap().forEach{(key,value)->target.visible[key]?.takeIf{it!=value}?.let{before->rows+=Field("visible:"+key,key,enabled(before),enabled(value))}}
        source.size.toSortedMap().forEach{(key,value)->target.size[key]?.takeIf{it!=value}?.let{before->rows+=Field("size:"+key,key,"%"+before,"%"+value)}}
        if(source.order!=target.order&&source.order.toSet()==target.order.toSet()&&source.order.size==target.order.size)
            rows+=Field("order","Raf sırası",target.order.joinToString(" → "),source.order.joinToString(" → "))
        return rows
    }
    fun sectionReview(source:HayCastLayoutProposalPolicy.Snapshot,target:HayCastLayoutProposalPolicy.Snapshot,selected:Set<String>,known:Set<String>,shelves:Set<String>):HayCastLayoutProposalPolicy.Review?{
        if(selected.isEmpty()||!sectionFields(source,target).map{it.key}.containsAll(selected))return null
        val patch=HayCastLayoutProposalPolicy.Patch(target.themeId,source.visible.filterKeys{"visible:"+it in selected},
            source.size.filterKeys{"size:"+it in selected},source.order.takeIf{"order" in selected})
        return HayCastLayoutProposalPolicy.review(patch,target,known,shelves)
    }
    private fun ascii(bytes:ByteArray):String?{
        if(bytes.isEmpty()||bytes.size>MAX_BYTES||bytes.any{it.toInt()!=10&&it.toInt() !in 32..126})return null
        return bytes.toString(Charsets.US_ASCII)
    }
    private fun theme(id:String,known:Set<String>)=id in known&&id.matches(Regex("[A-Za-z0-9_-]{1,80}"))
    private fun enabled(value:Boolean)=if(value)"Açık"else "Kapalı"
    fun validWidgets(s:WidgetSnapshot,known:Set<String>,keys:Set<String>):Boolean =
        theme(s.themeId,known)&&keys.isNotEmpty()&&keys.size<=32&&keys.all{it.matches(Regex("[a-z_]{1,30}"))}&&
            s.order.size==keys.size&&s.order.toSet()==keys&&s.visible.all{it in keys}&&
            s.widths.keys==keys&&s.widths.values.all{it in 120..640}&&
            s.heights.keys==keys&&s.heights.values.all{it in 72..360}&&
            s.alignments.keys==keys&&s.alignments.values.all{it in 0..2}
    fun encodeWidgets(s:WidgetSnapshot,known:Set<String>,keys:Set<String>):ByteArray?{
        if(!validWidgets(s,known,keys))return null
        val bytes=buildString{
            append(WIDGET_HEADER).append('\n').append("THEME=").append(s.themeId)
            append('\n').append("ORDER=").append(s.order.joinToString(","))
            append('\n').append("VISIBLE=").append(s.visible.sorted().joinToString(","))
            s.widths.toSortedMap().forEach{(k,v)->append('\n').append("WIDTH.").append(k).append('=').append(v)}
            s.heights.toSortedMap().forEach{(k,v)->append('\n').append("HEIGHT.").append(k).append('=').append(v)}
            s.alignments.toSortedMap().forEach{(k,v)->append('\n').append("ALIGN.").append(k).append('=').append(v)}
        }.toByteArray(Charsets.US_ASCII)
        return bytes.takeIf{decodeWidgets(it,known,keys)!=null}
    }
    fun decodeWidgets(bytes:ByteArray,known:Set<String>,keys:Set<String>):WidgetSnapshot?{
        val text=ascii(bytes)?:return null
        val lines=text.split('\n')
        if(lines.size!=4+keys.size*3||lines.first()!=WIDGET_HEADER||!lines[1].startsWith("THEME=")||
            !lines[2].startsWith("ORDER=")||!lines[3].startsWith("VISIBLE="))return null
        val order=lines[2].removePrefix("ORDER=").split(',')
        val rawVisible=lines[3].removePrefix("VISIBLE=")
        val visible=if(rawVisible.isEmpty())emptyList()else rawVisible.split(',')
        if(visible.distinct().size!=visible.size)return null
        val w=linkedMapOf<String,Int>();val h=linkedMapOf<String,Int>();val a=linkedMapOf<String,Int>()
        for(line in lines.drop(4)){
            val at=line.indexOf('=')
            if(at<=0||at!=line.lastIndexOf('='))return null
            val prefix=line.substring(0,at).substringBefore('.')
            val key=line.substring(0,at).substringAfter('.',"")
            val raw=line.substring(at+1);val n=raw.toIntOrNull()?:return null
            if(n.toString()!=raw||key !in keys)return null
            val map=when(prefix){"WIDTH"->w;"HEIGHT"->h;"ALIGN"->a;else->return null}
            if(map.containsKey(key))return null
            map[key]=n
        }
        return WidgetSnapshot(lines[1].removePrefix("THEME="),order,visible.toSet(),w,h,a).takeIf{validWidgets(it,known,keys)}
    }
    fun widgetFields(source:WidgetSnapshot,target:WidgetSnapshot,known:Set<String>,keys:Set<String>):List<Field>{
        if(!validWidgets(source,known,keys)||!validWidgets(target,known,keys))return emptyList()
        val rows=mutableListOf<Field>()
        if(source.order!=target.order)rows+=Field("order","Widget sırası",target.order.joinToString(" → "),source.order.joinToString(" → "))
        for(key in keys.sorted()){
            if((key in source.visible)!=(key in target.visible))rows+=Field("visible:"+key,key,enabled(key in target.visible),enabled(key in source.visible))
            if(source.widths[key]!=target.widths[key])rows+=Field("width:"+key,key,target.widths.getValue(key).toString()+" dp",source.widths.getValue(key).toString()+" dp")
            if(source.heights[key]!=target.heights[key])rows+=Field("height:"+key,key,target.heights.getValue(key).toString()+" dp",source.heights.getValue(key).toString()+" dp")
            if(source.alignments[key]!=target.alignments[key]){
                val labels=listOf("Sol","Orta","Sağ")
                rows+=Field("align:"+key,key,labels[target.alignments.getValue(key)],labels[source.alignments.getValue(key)])
            }
        }
        return rows
    }
    fun widgetReview(source:WidgetSnapshot,target:WidgetSnapshot,selected:Set<String>,known:Set<String>,keys:Set<String>):WidgetReview?{
        if(selected.isEmpty()||!widgetFields(source,target,known,keys).map{it.key}.containsAll(selected))return null
        val visible=target.visible.toMutableSet()
        keys.filter{"visible:"+it in selected}.forEach{if(it in source.visible)visible.add(it)else visible.remove(it)}
        return WidgetReview(target,target.copy(
            order=if("order" in selected)source.order else target.order,
            visible=visible.toSet(),widths=target.widths+source.widths.filterKeys{"width:"+it in selected},
            heights=target.heights+source.heights.filterKeys{"height:"+it in selected},
            alignments=target.alignments+source.alignments.filterKeys{"align:"+it in selected}
        ))
    }
}
