package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable internal fun NotificationQuietHoursDialog(context:Context,onClose:()->Unit,onSaved:()->Unit){
    val before=remember{NotificationQuietHoursStore.read(context)}
    var enabled by remember{mutableStateOf(before.enabled)}
    var start by remember{mutableStateOf(NotificationQuietHoursPolicy.label(before.start))}
    var end by remember{mutableStateOf(NotificationQuietHoursPolicy.label(before.end))}
    var feedback by remember{mutableStateOf("")}
    val allowed=NotificationQuietHoursStore.allowed(context)
    val s=NotificationQuietHoursPolicy.parseMinute(start)
    val e=NotificationQuietHoursPolicy.parseMinute(end)
    val next=if(s!=null&&e!=null)NotificationQuietHoursPolicy.Window(enabled,s,e).takeIf{it.valid()} else null
    HayalDialogFocusGuard("settings_notification_quiet_hours")
    AlertDialog(onDismissRequest=onClose,title={Text("Bildirim sessiz saatleri")},text={
        Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(7.dp)){
            Text("Yalnız HayalOS ekran üstü kartları gizlenir. Bildirim Merkezi, Android'in kendi uyarıları ve ekran paylaşımı/kayıt güvenlik göstergeleri etkilenmez.",fontSize=12.sp)
            if(!allowed)Text("Bu ayarı yalnız ana kullanıcı değiştirebilir.")
            else{
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                    Text(if(enabled)"Her gün etkin" else "Devre dışı")
                    Switch(checked=enabled,onCheckedChange={enabled=it})
                }
                fun shifted(value:String,delta:Int,fallback:Int)=NotificationQuietHoursPolicy.label(((NotificationQuietHoursPolicy.parseMinute(value)?:fallback)+delta+1440)%1440)
                HayalGatedTextField(start,{start=it.take(5)},label={Text("Başlangıç (SS:DD)")},singleLine=true,modifier=Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    OutlinedButton(onClick={start=shifted(start,-30,before.start)},modifier=Modifier.weight(1f)){Text("−30 dk")}
                    OutlinedButton(onClick={start=shifted(start,30,before.start)},modifier=Modifier.weight(1f)){Text("+30 dk")}
                }
                HayalGatedTextField(end,{end=it.take(5)},label={Text("Bitiş (SS:DD)")},singleLine=true,modifier=Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    OutlinedButton(onClick={end=shifted(end,-30,before.end)},modifier=Modifier.weight(1f)){Text("−30 dk")}
                    OutlinedButton(onClick={end=shifted(end,30,before.end)},modifier=Modifier.weight(1f)){Text("+30 dk")}
                }
                if(next==null)Text("Geçerli ve birbirinden farklı iki saat gir.",fontSize=11.sp)
                else Text(if(next.start>next.end)"Gece yarısını aşan günlük aralık." else "Aynı gün içinde günlük aralık.",fontSize=11.sp)
                if(feedback.isNotBlank())Text(feedback,fontSize=11.sp)
            }
        }
    },confirmButton={
        if(allowed)TextButton(enabled=next!=null,onClick={
            if(next!=null&&NotificationQuietHoursStore.save(context,before,next)){onSaved();onClose()}
            else feedback="Kaydedilemedi; ayarı yeniden aç."
        }){Text("Kaydet")}
    },dismissButton={TextButton(onClick=onClose){Text("Kapat")}})
}
