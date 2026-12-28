package com.hayalos.launcher

/** A bounded, display-only index of files already measured by the owner storage scan.
 * No path, contents, identifier or destructive operation is returned. */
internal object StorageLargestFilesPolicy {
    const val LIMIT=10
    data class Item(val label:String,val bytes:Long)
    private fun label(raw:String):String=raw.substringAfterLast('/').substringAfterLast('\\')
        .filterNot{it.isISOControl()||Character.getType(it)==Character.FORMAT.toInt()}
        .trim().take(120).ifBlank{"Adsız dosya"}
    fun offer(items:List<Item>,name:String,bytes:Long):List<Item>{
        if(bytes<0)return items
        if(items.size>=LIMIT&&bytes<items.last().bytes)return items
        return (items+Item(label(name),bytes)).sortedWith(compareByDescending<Item>{it.bytes}.thenBy{it.label}).take(LIMIT)
    }
}
