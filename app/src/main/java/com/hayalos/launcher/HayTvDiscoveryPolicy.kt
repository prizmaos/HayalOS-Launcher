package com.hayalos.launcher

import java.text.Normalizer
import java.util.Locale

/** Explicit local discovery rules; no fuzzy identity merge or speculative provider requests. */
internal object HayTvDiscoveryPolicy{
    const val MAX_RULES=12
    const val PAGE_SIZE=8
    data class Rule(val title:String,val kind:String,val term:String,val group:String,val source:String){
        fun valid()=safe(title,48,false)&&kind in setOf("all","live","radio","movie","series")&&
            safe(term,80,true)&&safe(group,80,true)&&(source.isEmpty()||source.matches(Regex("[0-9a-f]{64}")))
    }
    private fun safe(value:String,max:Int,empty:Boolean)=value==value.trim()&&value.length<=max&&
        (empty||value.isNotBlank())&&value.none(Char::isISOControl)&&!value.contains("://")&&!value.contains('@')
    fun normalize(value:String)=Normalizer.normalize(value.lowercase(Locale.ROOT).replace('ı','i'),Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"),"").trim()
    fun matches(rule:Rule,kind:String,title:String,group:String,source:String):Boolean=rule.valid()&&
        kind in setOf("live","radio","movie","series")&&(rule.kind=="all"||rule.kind==kind)&&
        (rule.source.isEmpty()||rule.source==source)&&normalize(title).contains(normalize(rule.term))&&normalize(group).contains(normalize(rule.group))
    fun pageSize(lowRam:Boolean)=if(lowRam)24 else 60
    /** Only integer positions survive the background scan; never retain a second entry list. */
    class CatalogIndex internal constructor(private val positions:IntArray){
        val size:Int get()=positions.size
        fun page(number:Int,length:Int):List<Int>{
            if(number<0||length !in 1..pageSize(false))return emptyList()
            val start=number.toLong()*length
            if(start>=size)return emptyList()
            val end=minOf(size.toLong(),start+length)
            return List((end-start).toInt()){positions[start.toInt()+it]}
        }
    }
    fun <T> catalogIndex(entries:List<T>,eligible:(T)->Boolean,
        identity:(T)->Pair<String,String>,checkpoint:()->Unit={}):CatalogIndex{
        val seen=HashSet<Pair<String,String>>()
        var positions=IntArray(minOf(256,entries.size))
        var count=0
        entries.forEachIndexed{position,entry->
            if(position%256==0)checkpoint()
            if(eligible(entry)&&seen.add(identity(entry))){
                if(count==positions.size){
                    val next=minOf(entries.size.toLong(),maxOf(1L,positions.size.toLong()*2)).toInt()
                    positions=positions.copyOf(next)
                }
                positions[count++]=position
            }
        }
        checkpoint()
        return CatalogIndex(positions.copyOf(count))
    }

}
