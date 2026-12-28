package com.hayalos.launcher

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** In-app overlay only, does not alter Android DND or notification data. */
internal object HayBookStudyQuiet {
    private var owner:Any?=null
    var active by mutableStateOf(false)
        private set
    fun update(token:Any,quiet:Boolean) {
        if(quiet){owner=token;active=true}
        else clear(token)
    }
    fun clear(token:Any) {
        if(owner===token){owner=null;active=false}
    }
}
