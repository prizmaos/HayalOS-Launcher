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
}
