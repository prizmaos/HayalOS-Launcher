package com.hayalos.launcher

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal object HayalMeteredPolicy {
    enum class Task(val key:String) { AUTO_CATALOG("unmetered_auto_catalog"), CARD_PREVIEW("unmetered_card_preview") }
    enum class Network { UNMETERED, METERED, UNKNOWN }

    private fun prefs(context:Context)=context.getSharedPreferences("hayalos_network_budget",Context.MODE_PRIVATE)
    fun restricted(context:Context,task:Task):Boolean=runCatching{prefs(context).getBoolean(task.key,false)}.getOrDefault(true)
    fun setRestricted(context:Context,task:Task,value:Boolean):Boolean =
        AdvancedPrefs.get(context).profile==HayalProfile.MAIN && prefs(context).edit().putBoolean(task.key,value).commit()
    fun allows(restricted:Boolean, network:Network):Boolean = !restricted || network==Network.UNMETERED

    private fun network(context:Context):Network=runCatching{
        val manager=context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return@runCatching Network.UNKNOWN
        val current=manager.activeNetwork ?: return@runCatching Network.UNKNOWN
        val capabilities=manager.getNetworkCapabilities(current) ?: return@runCatching Network.UNKNOWN
        if(!capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))return@runCatching Network.UNKNOWN
        if(manager.isActiveNetworkMetered || !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)) Network.METERED else Network.UNMETERED
    }.getOrDefault(Network.UNKNOWN)

    fun allows(context:Context,task:Task):Boolean =
        if(!restricted(context,task))true else allows(true,network(context))
}

/** Scoped to the focused preview; stops the automatic decoder on a restricted network.
 * Explicit playback, source refresh and DVR are not routed through this policy.
 */
@Composable
internal fun rememberAutomaticPreviewNetworkAllowed():Boolean {
    val context=LocalContext.current
    var allowed by remember(context){mutableStateOf(HayalMeteredPolicy.allows(context,HayalMeteredPolicy.Task.CARD_PREVIEW))}
    LaunchedEffect(context) {
        while(true) {
            allowed=withContext(Dispatchers.IO){HayalMeteredPolicy.allows(context,HayalMeteredPolicy.Task.CARD_PREVIEW)}
            delay(1_000)
        }
    }
    return allowed
}
