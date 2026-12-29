package com.hayalos.launcher

/** Draft is in-memory only until the exact current owner/session confirms it. */
internal object HayTvControlPreviewPolicy{
    const val WINDOW_MS=15_000L
    data class Scope(val theme:String,val mode:String,val entry:String,val profile:String)
    sealed interface Draft{
        data class Panel(val kind:String,val expected:HayTvPanelStudioPolicy.Placement,val next:HayTvPanelStudioPolicy.Placement):Draft
        data class Quick(val expected:List<String>,val next:List<String>):Draft
    }
    data class Preview(val scope:Scope,val draft:Draft,val deadline:Long)
    fun begin(scope:Scope,draft:Draft,now:Long):Preview?{
        if(scope.profile!="MAIN"||scope.entry.isBlank()||scope.theme.isBlank()||scope.mode !in setOf("live","movie","series","radio")||now<0L||now>Long.MAX_VALUE-WINDOW_MS)return null
        val valid=when(draft){
            is Draft.Panel->HayTvPanelStudioPolicy.themeKey(scope.theme,draft.kind)!=null&&draft.expected.valid()&&draft.next.valid()&&draft.expected!=draft.next&&(draft.kind!="epg"||scope.mode=="live")
            is Draft.Quick->HayTvQuickControlPolicy.key(scope.theme,scope.mode)!=null&&HayTvQuickControlPolicy.valid(draft.expected)&&HayTvQuickControlPolicy.valid(draft.next)&&draft.expected!=draft.next
        }
        if(!valid)return null
        val safe=when(draft){is Draft.Quick->draft.copy(expected=draft.expected.toList(),next=draft.next.toList());is Draft.Panel->draft}
        return Preview(scope,safe,now+WINDOW_MS)
    }
    fun valid(preview:Preview,current:Scope,now:Long,owner:Boolean,baseline:Boolean)=owner&&baseline&&preview.scope==current&&now>=preview.deadline-WINDOW_MS&&now<preview.deadline
}
