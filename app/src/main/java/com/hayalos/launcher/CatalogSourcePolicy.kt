package com.hayalos.launcher

import android.content.Context

/** Public, owner-authorized GitHub mirror only. A private source checkout is not an anonymous raw endpoint. */
internal object CatalogSourcePolicy {
    private val repository=Regex("[A-Za-z0-9](?:[A-Za-z0-9-]{0,38})/[A-Za-z0-9][A-Za-z0-9_.-]{0,99}")
    fun normalize(value:String):String?=value.trim().takeIf{it.length<=140&&repository.matches(it)&&it.substringAfter("/") !in setOf(".","..")}
    fun base(repo:String):String?=normalize(repo)?.let{"https://raw.githubusercontent.com/"+it+"/main/content/"}
    private fun prefs(c:Context)=c.getSharedPreferences("hayalos_catalog_source",Context.MODE_PRIVATE)
    fun source(c:Context):String?=runCatching{prefs(c).getString("public_mirror",null)?.let(::normalize)}.getOrNull()
    internal data class Selection(val repo:String,val key:CatalogTrustPolicy.Key?)
    fun signingEnabled(c:Context):Boolean=prefs(c).contains("public_signing_key")
    fun signingKey(c:Context):CatalogTrustPolicy.Key?=runCatching{prefs(c).getString("public_signing_key",null)?.let(CatalogTrustPolicy::publicKey)}.getOrNull()
    fun selection(c:Context):Selection?=runCatching{
        val p=prefs(c);val all=p.all
        val repo=(all["public_mirror"] as? String)?.let(::normalize)?:return@runCatching null
        val key=if(all.containsKey("public_signing_key")) {
            (all["public_signing_key"] as? String)?.let(CatalogTrustPolicy::publicKey)?:return@runCatching null
        }else null
        Selection(repo,key)
    }.getOrNull()
    private fun commitSelection(c:Context,editor:android.content.SharedPreferences.Editor):Boolean {
        val p=prefs(c)
        val old=p.all.filterKeys{it in setOf("public_mirror","public_signing_key")}
        if(editor.commit())return true
        // SharedPreferences may update memory despite disk failure; restore previous authorization.
        val rollback=p.edit()
        for(key in listOf("public_mirror","public_signing_key")){
            if(key !in old)rollback.remove(key)
            else rollback.putString(key,old[key] as? String ?: "INVALID")
        }
        rollback.commit()
        return false
    }
    @Synchronized fun configureSigningKey(c:Context,input:String):Boolean {
        if(AdvancedPrefs.get(c).profile!=HayalProfile.MAIN||source(c)==null)return false
        val editor=prefs(c).edit()
        if(input.isBlank())editor.remove("public_signing_key")
        else editor.putString("public_signing_key",CatalogTrustPolicy.publicKey(input)?.encoded?:return false)
        return commitSelection(c,editor)
    }
    @Synchronized fun configure(c:Context,value:String):Boolean {
        if(AdvancedPrefs.get(c).profile!=HayalProfile.MAIN)return false
        val text=value.trim()
        val e=prefs(c).edit()
        if(text.isEmpty())e.remove("public_mirror").remove("public_signing_key")
        else {
            val valid=normalize(text)?:return false
            if(valid!=source(c))e.remove("public_signing_key")
            e.putString("public_mirror",valid)
        }
        return commitSelection(c,e)
    }
}
