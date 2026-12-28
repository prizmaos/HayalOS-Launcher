package com.hayalos.launcher

/** Folder preview never reads hidden or unavailable app records; caller supplies profile-filtered apps. */
internal object AppGroupPreviewPolicy {
    fun <T> members(available:List<T>,key:(T)->String,assignments:Map<String,String>,name:String,hidden:Set<String>):List<T>{
        if(name.isBlank())return emptyList()
        return available.filter{val id=key(it);id.isNotBlank()&&id !in hidden&&assignments[id]==name}.distinctBy(key)
    }
}
