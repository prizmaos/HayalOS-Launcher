package com.hayalos.launcher

internal object FocusCuePolicy {
    fun canEmit(optedIn:Boolean,foreground:Boolean,newFocus:Boolean,now:Long,last:Long):Boolean =
        optedIn&&foreground&&newFocus&&now>=0&&last>=0&&now>=last&&now-last>=150L
}
