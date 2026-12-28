package com.hayalos.launcher

internal object HayPlayerLayoutPreviewPolicy {
    data class Layout(val position:String,val scale:Float)
    data class Preview(val baseline:Layout,val draft:Layout,val deadline:Long)
    fun normalize(position:String,scale:Float):Layout =
        Layout(position.takeIf{it in setOf("left","right","bottom")}?:"left",if(scale.isFinite())scale.coerceIn(.8f,1.2f) else 1f)
    fun begin(saved:Layout,draft:Layout,now:Long):Preview? {
        val a=normalize(saved.position,saved.scale)
        val b=normalize(draft.position,draft.scale)
        return if(a==b||now<0||now>Long.MAX_VALUE-15_000)null else Preview(a,b,now+15_000)
    }
    fun mayConfirm(preview:Preview,current:Layout,now:Long,owner:Boolean):Boolean =
        owner && now>=0 && now<preview.deadline && current==preview.baseline
}
