package com.hayalos.launcher

/** Presentation only: never changes Android priority, DND or app-notification settings. */
internal object NotificationPresentationPolicy {
    fun <T> order(rows:List<T>,preferAttention:Boolean,category:(T)->NotificationCategoryPolicy.Group):List<T> =
        if(!preferAttention)rows else rows.sortedBy{
            when(category(it)){
                NotificationCategoryPolicy.Group.CALL->0
                NotificationCategoryPolicy.Group.REMINDER->1
                NotificationCategoryPolicy.Group.SYSTEM->2
                else->3
            }
        }
    fun vibration(enabled:Boolean,owner:Boolean,allowedRinger:Boolean,allInterruptions:Boolean)=
        enabled&&owner&&allowedRinger&&allInterruptions
    fun feedback(enabled:Boolean,owner:Boolean,normalRinger:Boolean,allInterruptions:Boolean)=
        enabled&&owner&&normalRinger&&allInterruptions
}
