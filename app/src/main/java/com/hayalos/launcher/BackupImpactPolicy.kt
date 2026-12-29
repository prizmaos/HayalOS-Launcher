package com.hayalos.launcher

/** Counts only: never surface preference names or values from either backup. */
internal object BackupImpactPolicy {
    data class Counts(val added:Int,val changed:Int,val removed:Int,val same:Int)
    fun compare(current:Map<String,Any>, incoming:Map<String,Any>, excluded:(String)->Boolean):Counts{
        val before=current.filterKeys{!excluded(it)}
        val after=incoming.filterKeys{!excluded(it)}
        val shared=before.keys.intersect(after.keys)
        val same=shared.count{before[it]==after[it]}
        return Counts((after.keys-before.keys).size,shared.size-same,(before.keys-after.keys).size,same)
    }
}
