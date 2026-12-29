package com.hayalos.launcher

import android.content.Context
import android.os.Looper

/** Trusted native TV bridge. Transport must hold its session authorization lock throughout.
 * No HTTP/RPC method may invoke apply; the TV owner confirmation callback is the sole caller. */
internal object HayCastLayoutProposalAdapter {
    private fun activeTheme(context:Context):String? {
        val active=ThemeAppearanceScope.currentId()
        val prefs=context.getSharedPreferences("hayalos_v2",Context.MODE_PRIVATE)
        val configured=runCatching {
            Themes[unifiedThemeIndex(prefs.getInt("theme",0),prefs.getBoolean("signatureSkinCatalogV1",false),
                prefs.all[ThemeSelectionPolicy.KEY] as? String)].id
        }.getOrNull()
        // Fail closed during theme transitions, including when UI and preferences disagree.
        return active.takeIf{it==configured && Themes.any{theme->theme.id==it}}
    }
    private fun ownerFor(context:Context,theme:String):Boolean =
        AdvancedPrefs.get(context).profile==HayalProfile.MAIN && HayalSections.enabled(context,"cast") &&
            activeTheme(context)==theme &&
            !context.getSharedPreferences("hayalos_home_geometry_lock_v1",Context.MODE_PRIVATE).getBoolean(theme,false)

    fun ownerAllowed(context:Context):Boolean = runCatching {
        val theme=activeTheme(context)?:return@runCatching false
        ownerFor(context,theme)
    }.getOrDefault(false)

    fun snapshot(context:Context):HayCastLayoutProposalPolicy.Snapshot? = runCatching {
        val theme=activeTheme(context)?:return@runCatching null
        if(!ownerFor(context,theme))return@runCatching null
        val sections=UnifiedHomeSections(context,theme,migrateOnInit=false)
        sections.remoteLayoutSnapshot().takeIf{ownerFor(context,theme)}
    }.getOrNull()

    fun apply(context:Context,review:HayCastLayoutProposalPolicy.Review,stillAuthorized:()->Boolean):Boolean = runCatching {
        // Only a physical TV UI callback runs on the UI thread, never background HTTP proposal handler.
        // The caller also enforces !ui.store.guestMode and authenticated grant lifecycle.
        if(Looper.myLooper()!=Looper.getMainLooper() || !ownerFor(context,review.before.themeId) || !stillAuthorized())
            return@runCatching false
        val theme=review.before.themeId
        UnifiedHomeSections(context,theme,migrateOnInit=false).compareAndSetRemoteLayout(review) {
            ownerFor(context,theme) && stillAuthorized()
        }
    }.getOrDefault(false)
}
