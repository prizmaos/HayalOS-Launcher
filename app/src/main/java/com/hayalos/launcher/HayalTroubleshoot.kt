package com.hayalos.launcher

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.StatFs
import android.view.InputDevice
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun localTroubleshootSnapshot(context:Context,topic:HayalTroubleshootPolicy.Topic,profile:HayalProfile):HayalTroubleshootPolicy.Snapshot{
    val owner=profile==HayalProfile.MAIN&&AdvancedPrefs.get(context).profile==profile
    val network=if(topic in setOf(HayalTroubleshootPolicy.Topic.PLAYER,HayalTroubleshootPolicy.Topic.CAST,HayalTroubleshootPolicy.Topic.UPDATE))runCatching{
        val manager=context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?:return@runCatching HayalTroubleshootPolicy.Network.UNKNOWN
        val active=manager.activeNetwork?:return@runCatching HayalTroubleshootPolicy.Network.OFFLINE
        val capabilities=manager.getNetworkCapabilities(active)?:return@runCatching HayalTroubleshootPolicy.Network.UNKNOWN
        if(capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))HayalTroubleshootPolicy.Network.VALIDATED
        else HayalTroubleshootPolicy.Network.CONNECTED
    }.getOrDefault(HayalTroubleshootPolicy.Network.UNKNOWN)else HayalTroubleshootPolicy.Network.UNKNOWN
    val sources=if(owner&&topic==HayalTroubleshootPolicy.Topic.PLAYER)runCatching{
        (IptvVault.load(context)+(HAYALOS_BUILTIN_IPTV_SOURCES+HAYALOS_OPEN_FILMS).filter{HayTvSourceConsent.builtInAllowed(context,it)}).distinctBy{it.id}.size
    }.getOrNull()else null
    val pairs=if(owner&&topic==HayalTroubleshootPolicy.Topic.CAST)runCatching{HayTvPhoneRemote.pairedDevices().size}.getOrNull()else null
    val inputs=if(topic==HayalTroubleshootPolicy.Topic.REMOTE)runCatching{
        InputDevice.getDeviceIds().count{InputDevice.getDevice(it)?.isVirtual==false}
    }.getOrNull()else null
    val free=if(topic in setOf(HayalTroubleshootPolicy.Topic.BOOK,HayalTroubleshootPolicy.Topic.UPDATE,HayalTroubleshootPolicy.Topic.STORAGE))runCatching{
        StatFs(context.filesDir.path).availableBytes/(1024L*1024L)
    }.getOrNull()else null
    val system=owner&&topic==HayalTroubleshootPolicy.Topic.SYSTEM
    val notifications=owner&&topic==HayalTroubleshootPolicy.Topic.NOTIFICATIONS
    val memory=if(system)runCatching{
        val am=context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        android.app.ActivityManager.MemoryInfo().also{am.getMemoryInfo(it)}.lowMemory
    }.getOrNull()else null
    val notifAllowed=if(notifications)runCatching{
        context.packageName in androidx.core.app.NotificationManagerCompat.getEnabledListenerPackages(context)
    }.getOrNull()else null
    return HayalTroubleshootPolicy.Snapshot(network,sources,pairs,inputs,free,BuildConfig.VERSION_NAME.takeIf{topic==HayalTroubleshootPolicy.Topic.UPDATE},
        if(system)runCatching{HayalDiagnostics.isSafeModeActive(context)}.getOrNull()else null,
        if(system)runCatching{HayalDiagnostics.crashCountInWindow(context)}.getOrNull()else null,memory,notifAllowed,
        if(notifications)com.hayalos.launcher.service.HayalNotificationListener.connected else null)
}

/** Explicit read-only check; no streaming, network request, setting changes or private export. */
@Composable
internal fun HayalTroubleshootCard(ui:UiCtx){
    val context=LocalContext.current
    val profile=AdvancedPrefs.get(context).profile
    var topic by remember(profile){mutableStateOf(HayalTroubleshootPolicy.Topic.PLAYER)}
    var check by remember(profile,topic){mutableIntStateOf(1)}
    var snapshot by remember(profile,topic){mutableStateOf<HayalTroubleshootPolicy.Snapshot?>(null)}
    var busy by remember(profile,topic){mutableStateOf(false)}
    LaunchedEffect(profile,topic,check){
        if(check==0)return@LaunchedEffect
        busy=true;snapshot=null
        try{
            val result=withContext(Dispatchers.IO){localTroubleshootSnapshot(context,topic,profile)}
            if(AdvancedPrefs.get(context).profile==profile)snapshot=result
        }finally{busy=false}
    }
    InformationCard("Adım adım sorun tanı",Modifier.fillMaxWidth().testTag("hayal-guide-diagnostics")){
        InfoText("Yaşadığın sorunu seç. Yalnız anlık yerel durum okunur; hiçbir ayar değiştirilmez veya yayın açılmaz.",muted=true)
        LazyRow(horizontalArrangement=Arrangement.spacedBy(5.dp)){
            items(HayalTroubleshootPolicy.Topic.entries.toList(),key={it.name}){option->
                InfoActionButton(option.label,Modifier.widthIn(min=115.dp),selected=topic==option){topic=option}
            }
        }
        InfoText("1. Yerel durumu kontrol et.")
        InfoActionButton(if(busy)"Kontrol ediliyor…" else if(snapshot==null)"Kontrol et" else "Yeniden kontrol et",Modifier.fillMaxWidth(),enabled=!busy){check++}
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        snapshot?.let{current->
            HayalTroubleshootPolicy.rows(topic,current).forEach{row->
                InfoText((if(row.attention)"Dikkat • " else "")+"${row.label}: ${row.value}")
            }
            val actions=HayalTroubleshootPolicy.actions(topic,current)
            if(actions.isEmpty())InfoText("Yerel bulgulardan belirli bir sorun doğrulanamadı. Bu, bütün hizmetlerin çalıştığını kanıtlamaz.",muted=true)
            actions.forEach{action->
                InfoText(action.reason,muted=true)
                InfoActionButton(action.label,Modifier.fillMaxWidth(),enabled=profile==HayalProfile.MAIN&&HayalSections.pageEnabled(context,action.route)){
                    if(AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&HayalSections.pageEnabled(context,action.route))ui.go(action.route)
                }
            }
            InfoText("Bu sonuçları cihazın o anki durumu olarak değerlendir.",muted=true)
        }
        InfoText("2. "+topic.instruction)
        val enabled=HayalSections.pageEnabled(context,topic.route)
        InfoActionButton(topic.label+" bölümünü aç",Modifier.fillMaxWidth(),enabled=enabled){
            if(AdvancedPrefs.get(context).profile==profile&&HayalSections.pageEnabled(context,topic.route))ui.go(topic.route)
        }
        if(!enabled)InfoText("Bölüm kapalı. Yetkili profilinden Ayarlar Merkezi'ni kontrol et.",muted=true)
    }
}
