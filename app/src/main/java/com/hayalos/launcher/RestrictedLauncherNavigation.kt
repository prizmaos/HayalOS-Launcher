package com.hayalos.launcher

internal object RestrictedLauncherNavigation {
    fun page(profile:HayalProfile,page:String,expired:Boolean,childBooks:Boolean):String {
        if(profile==HayalProfile.MAIN)return page
        if(expired)return "guest_expired"
        return when(page){
            "home"->"restricted_home"
            "apps","search","recent"->"apps"
            "settings","control","advanced","theme_settings"->"settings"
            "haybook"->if(profile==HayalProfile.CHILD&&childBooks)"haybook"else "restricted_home"
            else->"restricted_home"
        }
    }
}
