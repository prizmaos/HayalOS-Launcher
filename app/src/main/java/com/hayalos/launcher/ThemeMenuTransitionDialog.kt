package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable internal fun ThemeMenuTransitionDialog(context:Context,themeId:String,themeName:String,onClose:()->Unit,onSaved:()->Unit){
    val before=remember(themeId){ThemeMenuTransitionPrefs.read(context,themeId)}
    var draft by remember(themeId){mutableStateOf(before)}
    var feedback by remember(themeId){mutableStateOf("")}
    val allowed=ThemeMenuTransitionPrefs.allowed(context)
    HayalDialogFocusGuard("theme_menu_transition")
    AlertDialog(onDismissRequest=onClose,title={Text("Menü geçişleri · $themeName")},text={
        Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text("Yalnız bu temanın uygulamalar, ayarlar, arama ve diğer gezinme bölümlerinde giriş ve ana ekrana dönüş animasyonu. Player, ekran aktarımı ve kitap okuma değişmez. Harici uygulama açılışında Android’in desteklediği geçiş uygulanabilir. Hafif ve sistem hareket azaltma modunda animasyon uygulanmaz.",fontSize=11.sp)
            ThemeMenuTransitionPolicy.Mode.entries.chunked(2).forEach{row->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                    row.forEach{mode->FilterChip(selected=draft.mode==mode,enabled=allowed,onClick={draft=draft.copy(mode=mode)},label={Text(mode.label)},modifier=Modifier.weight(1f))}
                }
            }
            if(ThemeMenuTransitionPolicy.directional(draft.mode)){
                Text("Geçiş yönü",fontSize=13.sp)
                ThemeMenuTransitionPolicy.Direction.entries.chunked(2).forEach{row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                    row.forEach{dir->FilterChip(selected=draft.direction==dir,enabled=allowed,onClick={draft=draft.copy(direction=dir)},label={Text(dir.label)},modifier=Modifier.weight(1f))}
                }}
            }
            if(draft.mode!=ThemeMenuTransitionPolicy.Mode.OFF){
                Text("Süre",fontSize=13.sp)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                    ThemeMenuTransitionPolicy.durations.forEach{ms->FilterChip(selected=draft.duration==ms,enabled=allowed,onClick={draft=draft.copy(duration=ms)},label={Text("$ms ms")},modifier=Modifier.weight(1f))}
                }
            }
            if(!allowed)Text("Yalnız ana kullanıcı değiştirebilir.",fontSize=11.sp)
            if(feedback.isNotBlank())Text(feedback,fontSize=11.sp)
        }
    },confirmButton={if(allowed)TextButton(onClick={
        if(ThemeMenuTransitionPrefs.save(context,themeId,before,draft)){onSaved();onClose()}
        else feedback="Kaydedilemedi; ayarı yeniden aç."
    }){Text("Kaydet")}},dismissButton={TextButton(onClick=onClose){Text("Vazgeç")}})
}
