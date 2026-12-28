package com.hayalos.launcher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Explicit owner-only local bookmarks to filter rules, never book IDs or a cloud export. */
internal object HayBookSavedCollections {
    private const val MAX_RULES = 8
    private const val KEY = "rules"
    data class Rule(
        val name:String,val format:String?,val status:HayBookSmartCollections.Status,
        val genre:String?,val language:String?,val favoriteOnly:Boolean,val age:String?,
        val query:String,val sort:HayBookSmartCollections.Sort
    ){
        fun valid():Boolean = name==name.trim() && name.length in 1..40 &&
            !name.any(Char::isISOControl) && query.length<=100 && !query.any(Char::isISOControl) &&
            listOf(format,genre,language,age).all { it==null || (it.length in 1..100 && !it.any(Char::isISOControl)) }
        fun toJson()=JSONObject().put("name",name).put("format",format?:JSONObject.NULL)
            .put("status",status.name).put("genre",genre?:JSONObject.NULL).put("language",language?:JSONObject.NULL)
            .put("favoriteOnly",favoriteOnly).put("age",age?:JSONObject.NULL).put("query",query).put("sort",sort.name)
    }
    fun allowed(c:Context)=HayalSections.enabled(c,"book") && AdvancedPrefs.get(c).profile == HayalProfile.MAIN
    private fun prefs(c:Context)=c.getSharedPreferences("haybook_saved_collections_v1",Context.MODE_PRIVATE)
    private fun parse(j:JSONObject):Rule{
        fun optional(k:String):String?=if(j.isNull(k))null else j.get(k) as String
        require(j.keys().asSequence().toSet()==setOf("name","format","status","genre","language","favoriteOnly","age","query","sort"))
        return Rule(j.get("name") as String,optional("format"),HayBookSmartCollections.Status.valueOf(j.get("status") as String),
            optional("genre"),optional("language"),j.get("favoriteOnly") as Boolean,optional("age"),
            j.get("query") as String,HayBookSmartCollections.Sort.valueOf(j.get("sort") as String)).also{require(it.valid())}
    }
    /** Null means disallowed or corrupt: never overwrite invalid saved data. */
    @Synchronized fun read(c:Context):List<Rule>?{
        if(!allowed(c))return null
        return runCatching{
            val raw=prefs(c).getString(KEY,"[]") ?: "[]"
            require(raw.length<=16000)
            val array=JSONArray(raw)
            require(array.length()<=MAX_RULES)
            val rules=(0 until array.length()).map{parse(array.getJSONObject(it))}
            require(rules.indices.all{i->rules.take(i).none{it.name.equals(rules[i].name,true)}})
            rules
        }.getOrNull()
    }
    @Synchronized fun save(c:Context,rule:Rule):Boolean{
        if(!rule.valid())return false
        val rules=read(c) ?: return false
        if(rules.size>=MAX_RULES || rules.any{it.name.equals(rule.name,true)} || !allowed(c))return false
        return write(c,rules+rule)
    }
    /** Exact snapshot replacement; no delete-and-recreate or silent overwrite. */
    internal fun replaceRule(rules:List<Rule>,expected:Rule,next:Rule):List<Rule>? {
        if(rules.size !in 1..MAX_RULES||!next.valid()||!expected.valid()||next==expected||
            rules.any{!it.valid()}||rules.indices.any{i->rules.take(i).any{it.name.equals(rules[i].name,true)}}||
            rules.count{it==expected}!=1||rules.any{it!=expected&&it.name.equals(next.name,true)})return null
        return rules.map{if(it==expected)next else it}
    }
    @Synchronized fun replace(c:Context,expected:Rule,next:Rule):Boolean{
        val rules=read(c)?:return false
        val updated=replaceRule(rules,expected,next)?:return false
        return allowed(c)&&write(c,updated)&&read(c)==updated
    }

    @Synchronized fun remove(c:Context,expected:Rule):Boolean{
        val rules=read(c) ?: return false
        if(rules.none{it==expected} || !allowed(c))return false
        return write(c,rules.filterNot{it==expected})
    }
    private fun write(c:Context,rules:List<Rule>):Boolean{
        if(!allowed(c))return false
        val array=JSONArray().apply{rules.forEach{put(it.toJson())}}
        return runCatching{prefs(c).edit().putString(KEY,array.toString()).commit()}.getOrDefault(false)
    }
}
