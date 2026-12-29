package com.hayalos.launcher

/** Fixed public UI control identifiers only. Never return key/section/content ID or node text. */
internal object HayCastPublicFocusPolicy {
    private val navigationSections=setOf("top_nav","nova_navigation","scenic_navigation","premium_shortcuts")
    private val nav=mapOf(
        "home" to "nav_home","nav_ana" to "nav_home","nav_home" to "nav_home",
        "tv" to "nav_player","live" to "nav_player","haytv" to "nav_player","nav_hayplayer" to "nav_player",
        "haybook" to "nav_book","nav_haybook" to "nav_book","haycast" to "nav_cast","nav_haycast" to "nav_cast",
        "apps" to "nav_apps","nav_uygulamalar" to "nav_apps","nav_hayapps" to "nav_apps",
        "recent" to "nav_recent","nav_a_klar" to "nav_recent","search" to "nav_search","nav_ara" to "nav_search",
        "settings" to "nav_settings","nav_ayarlar" to "nav_settings","nav_settings" to "nav_settings",
        "movies" to "shelf_movies","series" to "shelf_series","channels" to "shelf_channels","radio" to "shelf_radio",
        "home_header_toggle" to "home_layout"
    )
    private val controls=mapOf(
        "setting_row" to "settings_option","app_group_preview" to "apps_group","app_card" to "apps_card",
        "recent_app" to "recent_card","recent_open" to "recent_open","recent_info" to "recent_info","recent_close" to "recent_close",
        "notif_pkg_all" to "notifications_all","notif_read_filter" to "notifications_filter","notif_visible_read" to "notifications_mark",
        "notif_category_filter" to "notifications_filter","notif_time_filter" to "notifications_filter",
        "notif_group_by_app" to "notifications_group","notif_collapse_bursts" to "notifications_group",
        "notif_popup_close" to "notifications_close","notif_popup_all" to "notifications_all",
        "weather_close" to "weather_close","cc_tile" to "control_tile","studio_widget_close" to "widget_close",
        "shelf_movies" to "shelf_movies","shelf_series" to "shelf_series","shelf_channels" to "shelf_channels","shelf_radio" to "shelf_radio",
        "shelf_favorite_tv" to "shelf_favorite_tv","shelf_favorite_radio" to "shelf_favorite_radio","shelf_widgets" to "shelf_widgets"
    )
    fun code(section:String,key:String):String?=if(section in navigationSections)nav[key]?:controls[key]else controls[key]
    fun visibleOnPage(code:String,page:String):Boolean=when{
        code in nav.values->page=="home"
        code=="settings_option"->page=="settings"
        code in setOf("apps_group","apps_card")->page in setOf("apps","home")
        code in setOf("recent_card","recent_open","recent_info","recent_close")->page in setOf("other","home")
        code in controls.values->page in setOf("home","other","settings","apps")
        else->false
    }
}
