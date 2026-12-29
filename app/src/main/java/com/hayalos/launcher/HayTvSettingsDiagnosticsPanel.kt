package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hayalos.launcher.HayTvSettingsDiagnosticsPolicy.Change

@Composable
internal fun HayTvSettingsDiagnosticsPanel(context: Context) {
    var revision by remember { mutableIntStateOf(0) }
    var changedOnly by remember { mutableStateOf(true) }
    var lastChange by remember { mutableStateOf<Change?>(null) }
    var message by remember { mutableStateOf("") }
    val allowed=HayTvSettingsDiagnostics.allowed(context)
    val prefs=remember(context){context.getSharedPreferences("haytv_player",Context.MODE_PRIVATE)}
    DisposableEffect(prefs){
        val listener=android.content.SharedPreferences.OnSharedPreferenceChangeListener{_,key ->
            if(key==null || HayTvSettingsDiagnosticsPolicy.descriptors.any{it.key==key})revision++
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose{prefs.unregisterOnSharedPreferenceChangeListener(listener)}
    }
    val rows=remember(allowed,revision){HayTvSettingsDiagnostics.rows(context)}
    if(!allowed){Text("Bu ayar yönetimi ana kullanıcıya özeldir.");return}
    Text("Ayar denetimi", fontWeight=FontWeight.Bold)
    Text("Yalnız desteklenen oynatma ve görünüm ayarları. Kaynaklar, PIN ve veriler değişmez.",fontSize=11.sp)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
        HayTvTextButton(onClick={changedOnly=true},modifier=Modifier.weight(1f)){
            Text((if(changedOnly)"✓ " else "")+"Değişen (${rows.count{it.changed}})")
        }
        HayTvTextButton(onClick={changedOnly=false},modifier=Modifier.weight(1f)){
            Text((if(!changedOnly)"✓ " else "")+"Tümü (${rows.size})")
        }
    }
    lastChange?.let { change ->
        HayTvTextButton(onClick={
            if(HayTvSettingsDiagnostics.undo(context,change)){message="Son sıfırlama geri alındı.";lastChange=null}
            else {message="Ayar sonradan değişti veya artık erişilemiyor; üzerine yazılmadı.";lastChange=null}
            revision++
        },modifier=Modifier.fillMaxWidth().testTag("hayplayer_settings_undo")){Text("Son sıfırlamayı geri al")}
    }
    val shown=rows.filter{!changedOnly||it.changed}
    if(shown.isEmpty())Text("Bu grupta varsayılandan farklı ayar bulunmuyor.",fontSize=12.sp)
    shown.forEach{row ->
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            Column(Modifier.weight(1f)){
                Text(row.label,fontWeight=FontWeight.SemiBold)
                Text("Şu an: ${row.currentLabel} • Varsayılan: ${row.defaultLabel}",fontSize=11.sp)
            }
            HayTvTextButton(enabled=row.changed,onClick={
                val change=HayTvSettingsDiagnostics.reset(context,row)
                if(change!=null){lastChange=change.takeIf { HayTvSettingsDiagnosticsPolicy.canUndo(it.key,it.previous,false) };message="${row.label} varsayılana döndü."}
                else message="Ayar değişti; mevcut değer korunuyor."
                revision++
            },modifier=Modifier.testTag("hayplayer_reset_"+row.key)){Text("Sıfırla")}
        }
    }
    if(message.isNotBlank())Text(message,fontSize=11.sp)
    Spacer(Modifier.height(10.dp))
    HayTvSettingsHistoryPanel(context,rows)
    Spacer(Modifier.height(10.dp))
    Text("Bağlantı zaman aşımı kuralları", fontWeight=FontWeight.Bold)
    Text("Kaynak türü başına bağlanma/okuma beklemesi, yeniden deneme aralığı ve vazgeçme eşiği.",fontSize=11.sp)
    var connRevision by remember { mutableIntStateOf(0) }
    HayTvConnectionPolicy.SourceProfile.entries.forEach { profile ->
        val saved = remember(profile, connRevision) { HayTvConnectionPolicyStore.read(context, profile) }
        val active = remember(profile, saved) {
            HayTvConnectionPolicy.resolve(
                packaged = profile == HayTvConnectionPolicy.SourceProfile.PACKAGED,
                isRadio = profile == HayTvConnectionPolicy.SourceProfile.RADIO,
                sourceType = when (profile) {
                    HayTvConnectionPolicy.SourceProfile.HLS_DASH -> "hls"
                    HayTvConnectionPolicy.SourceProfile.PORTAL -> "xtream"
                    HayTvConnectionPolicy.SourceProfile.RADIO -> "radio-browser"
                    else -> "m3u"
                },
                streamUrl = if (profile == HayTvConnectionPolicy.SourceProfile.LOCAL) "content://local/item" else "https://example.invalid/stream",
                override = saved
            )
        }
        val currentOverride = saved ?: HayTvConnectionPolicy.Override(
            profile.defaultConnectSec, profile.defaultReadSec, profile.defaultRetryDelayMs, profile.defaultMaxRetries
        )
        Column(Modifier.fillMaxWidth().padding(vertical=4.dp), verticalArrangement=Arrangement.spacedBy(2.dp)){
            Text(HayTvConnectionPolicy.summary(active), fontSize=11.sp, fontWeight=FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(4.dp)){
                HayTvTextButton(onClick={
                    val list = HayTvConnectionPolicy.timeoutChoicesSec
                    val next = list[(list.indexOfFirst { it >= currentOverride.connectSec }.takeIf { it >= 0 } ?: 0).let { (it + 1) % list.size }]
                    HayTvConnectionPolicyStore.save(context, profile, currentOverride.copy(connectSec = next, readSec = maxOf(currentOverride.readSec, next)))
                    connRevision++
                }, modifier=Modifier.weight(1f).testTag("px38_connect_${profile.key}")){
                    Text("Bağlan: ${active.connectTimeoutMs/1000} sn", fontSize=10.sp)
                }
                HayTvTextButton(onClick={
                    val list = HayTvConnectionPolicy.maxRetryChoices
                    val next = list[(list.indexOf(currentOverride.maxRetries).takeIf { it >= 0 } ?: 0).let { (it + 1) % list.size }]
                    HayTvConnectionPolicyStore.save(context, profile, currentOverride.copy(maxRetries = next))
                    connRevision++
                }, modifier=Modifier.weight(1f).testTag("px38_retries_${profile.key}")){
                    Text("Deneme: ${active.maxRetries}", fontSize=10.sp)
                }
                HayTvTextButton(onClick={
                    val list = HayTvConnectionPolicy.retryDelayChoicesMs
                    val next = list[(list.indexOfFirst { it >= currentOverride.retryDelayMs }.takeIf { it >= 0 } ?: 0).let { (it + 1) % list.size }]
                    HayTvConnectionPolicyStore.save(context, profile, currentOverride.copy(retryDelayMs = next))
                    connRevision++
                }, modifier=Modifier.weight(1f).testTag("px38_delay_${profile.key}")){
                    Text("Aralık: ${active.retryDelayMs} ms", fontSize=10.sp)
                }
                if (saved != null) {
                    HayTvTextButton(onClick={
                        HayTvConnectionPolicyStore.reset(context, profile)
                        connRevision++
                    }, modifier=Modifier.testTag("px38_reset_${profile.key}")){
                        Text("Sıfırla", fontSize=10.sp)
                    }
                }
            }
        }
    }
}
