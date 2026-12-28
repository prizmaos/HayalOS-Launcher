package com.hayalos.launcher

internal enum class AppBulkOperation(val label:String){FAVORITE("Favoriye ekle"),UNFAVORITE("Favoriden çıkar"),HIDE("Gizle"),SHOW("Gizliden çıkar"),FOLDER("Klasöre taşı")}
internal object AppBulkPolicy{
    const val MAX_SELECTION=100
    data class Before(val favorite:Boolean,val hidden:Boolean,val folder:String?)
    data class Plan(val packages:List<String>,val operation:AppBulkOperation,val folder:String?,val before:Map<String,Before>)
    private fun snapshot(pkgs:List<String>,favorites:Set<String>,hidden:Set<String>,folders:Map<String,String>)=
        pkgs.associateWith{Before(it in favorites,it in hidden,folders[it])}
    fun plan(selected:Set<String>,eligible:Set<String>,operation:AppBulkOperation,folder:String?,knownFolders:Set<String>,favorites:Set<String>,hidden:Set<String>,folders:Map<String,String>):Plan?{
        if(selected.isEmpty()||selected.size>MAX_SELECTION||!eligible.containsAll(selected)||selected.any{!it.matches(Regex("[A-Za-z0-9_.]{1,255}"))})return null
        if(operation==AppBulkOperation.FOLDER&&(folder.isNullOrBlank()||folder !in knownFolders))return null
        val packages=selected.sorted()
        return Plan(packages,operation,if(operation==AppBulkOperation.FOLDER)folder else null,snapshot(packages,favorites,hidden,folders))
    }
    fun canApply(plan:Plan,eligible:Set<String>,knownFolders:Set<String>,favorites:Set<String>,hidden:Set<String>,folders:Map<String,String>)=
        plan==this.plan(plan.packages.toSet(),eligible,plan.operation,plan.folder,knownFolders,favorites,hidden,folders)
}
