package com.hayalos.launcher

import java.util.Locale

/** Redacted layout reference: never import as a URL/source backup. */
internal object HayTvSourceLayoutPolicy{
    const val LIMIT=128
    data class Entry(val title:String,val group:String,val hidden:Boolean,val pinned:Boolean,val favorite:Boolean,val favoriteRank:Int?)
    private val types=setOf("m3u","url","hls","dash","rtsp","txt","archive","enigma2","tvheadend","xtream","stremio","stalker","json","file","nexus","radio-browser","open-films")
    private val modes=setOf("live","radio","movie","series")
    fun safeLabel(raw:String):String?{
        if(raw.length>512)return null
        val s=raw.trim().replace(Regex("\\s+")," ")
        if(!s.matches(Regex("[\\p{L}\\p{N} ._()'–+&-]{1,80}")))return null
        if(Regex("(?i)[\\p{L}\\p{N}-]+\\.[\\p{L}]{2,}").containsMatchIn(s)||
            Regex("\\d{8,}|[A-Za-z0-9_-]{24,}").containsMatchIn(s))return null
        return s
    }
    private fun quoted(raw:String,include:Boolean)=if(include)safeLabel(raw)?.let{"\"$it\""}?:"null" else "null"
    fun report(sourceType:String,mode:String,timeout:Int,entries:List<Entry>,includeLabels:Boolean):String{
        val groups=entries.groupBy{it.group.trim().lowercase(Locale.ROOT)}.values.toList()
        val favorites=entries.filter{it.favorite}.sortedWith(compareBy<Entry>{it.favoriteRank?:Int.MAX_VALUE}.thenBy{it.title.lowercase(Locale.forLanguageTag("tr-TR"))})
        return buildString{
            append("{\n  \"schema\":1,\n  \"type\":\"source_layout_reference\",\n  \"source_type\":\"${sourceType.lowercase(Locale.ROOT).takeIf{it in types}?:"other"}\",\n  \"mode\":\"${mode.takeIf{it in modes}?:"other"}\",\n")
            append("  \"source_timeout_seconds\":${timeout.coerceIn(5,60)},\n  \"labels_included\":$includeLabels,\n  \"catalog_item_count\":${entries.size},\n  \"group_count\":${groups.size},\n  \"favorite_count\":${favorites.size},\n  \"truncated\":${groups.size>LIMIT||favorites.size>LIMIT},\n  \"groups\":[")
            groups.take(LIMIT).forEachIndexed{i,group->
                if(i>0)append(",")
                append("{\"order\":${i+1},\"label\":${quoted(group.first().group,includeLabels)},\"count\":${group.size},\"hidden\":${group.all{it.hidden}},\"pinned\":${group.any{it.pinned}}}")
            }
            append("],\n  \"favorites\":[")
            favorites.take(LIMIT).forEachIndexed{i,item->
                if(i>0)append(",")
                append("{\"order\":${i+1},\"label\":${quoted(item.title,includeLabels)},\"group\":${quoted(item.group,includeLabels)}}")
            }
            append("]\n}\n")
        }
    }
}
