package com.hayalos.launcher

/** Accidental geometry edit prevention, not a substitute for profile/PIN security. */
internal object HomeLayoutLockPolicy {
    fun canEdit(locked:Boolean,explicitReset:Boolean=false)=!locked||explicitReset
    fun canToggle(profile:String)=profile=="MAIN"
}
