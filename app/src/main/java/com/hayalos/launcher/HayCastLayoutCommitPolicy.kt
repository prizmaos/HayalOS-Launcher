package com.hayalos.launcher

/** Plans only a compare-and-set against a native, private exact state stamp. */
internal object HayCastLayoutCommitPolicy {
    fun plan(expected:HayCastLayoutProposalPolicy.Review,actual:HayCastLayoutProposalPolicy.Snapshot,
        raw:Map<String,*>,shelves:Set<String>):Map<String,Any>? {
        val before=expected.before
        val after=expected.after
        if(before!=actual || before.revisionStamp.isBlank() || after.revisionStamp!=before.revisionStamp ||
            before.themeId!=after.themeId || before==after ||
            before.visible.keys!=HayCastLayoutProposalPolicy.visibleKeys || after.visible.keys!=before.visible.keys ||
            before.size.keys!=HayCastLayoutProposalPolicy.sizeKeys || after.size.keys!=before.size.keys ||
            before.order.size!=shelves.size || before.order.toSet()!=shelves ||
            after.order.size!=shelves.size || after.order.toSet()!=shelves) return null
        if(after.size.any{(key,value)->value !in 80..120 || before.size[key]!=value && value%10!=0})return null
        val prefix=before.themeId+"."
        val writes=linkedMapOf<String,Any>()
        for((key,value) in after.visible) if(before.visible[key]!=value) writes[prefix+key]=value
        for((key,value) in after.size) if(before.size[key]!=value) writes[prefix+"size."+key]=value
        if(before.order!=after.order) writes[prefix+"shelfOrder"]=after.order.joinToString(",")
        // radio_bar inherits radio when the former has no explicit value. Do not silently freeze
        // inheritance or make an unreviewed second change: require an explicit reviewed bar change.
        if(before.visible["radio"]!=after.visible["radio"] && !raw.containsKey(prefix+"radio_bar") &&
            before.visible["radio_bar"]==after.visible["radio_bar"] && after.visible["radio"]!=after.visible["radio_bar"]) return null
        return writes.takeIf { it.isNotEmpty() }
    }
}
