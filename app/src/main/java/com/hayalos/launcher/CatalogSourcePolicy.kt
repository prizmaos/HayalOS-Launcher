package com.hayalos.launcher

import android.content.Context

/** Public, owner-authorized GitHub mirror only. A private source checkout is not an anonymous raw endpoint. */
internal object CatalogSourcePolicy {
    private val repository=Regex("[A-Za-z0-9](?:[A-Za-z0-9-]{0,38})/[A-Za-z0-9][A-Za-z0-9_.-]{0,99}")
    fun normalize(value:String):String?=value.trim().takeIf{it.length<=140&&repository.matches(it)&&it.substringAfter("/") !in setOf(".","..")}
    fun base(repo:String):String?=normalize(repo)?.let{"https://raw.githubusercontent.com/"+it+"/main/content/"}
    private fun prefs(c:Context)=c.getSharedPreferences("hayalos_catalog_source",Context.MODE_PRIVATE)
    fun source(c:Context):String?=prefs(c).getString("public_mirror",null)?.let(::normalize)
    fun configure(c:Context,value:String):Boolean {
        if(AdvancedPrefs.get(c).profile!=HayalProfile.MAIN)return false
        val text=value.trim()
        val e=prefs(c).edit()
        if(text.isEmpty())e.remove("public_mirror")
        else e.putString("public_mirror",normalize(text)?:return false)
        return e.commit()
    }
}
