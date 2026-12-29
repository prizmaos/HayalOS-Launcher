package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable internal fun NotificationCategoryDialog(context:Context,onClose:()->Unit,onSaved:()->Unit){
    val before=remember{NotificationCategoryStore.muted(context)}
    var muted by remember{mutableStateOf(before)}
    val beforePresentation=remember{NotificationCategoryStore.presentation(context)}
    var presentation by remember{mutableStateOf(beforePresentation)}
    var feedback by remember{mutableStateOf("")}
    val allowed=NotificationCategoryStore.allowed(context)
    HayalDialogFocusGuard("settings_notification_categories")
    AlertDialog(onDismissRequest=onClose,title={Text("Ekran üstü bildirim kategorileri")},text={
        Column(Modifier.fillMaxWidth().heightIn(max=390.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(5.dp)){
            Text("Uygulamaların Android'e bildirdiği kategorilere göre yalnız HayalOS kartlarını seç. Kategori belirtmeyenler Diğer grubundadır. Android uyarıları, Bildirim Merkezi ve güvenlik göstergeleri değişmez.",fontSize=12.sp)
            NotificationCategoryPolicy.Group.entries.forEach{category->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                    Text(category.label,modifier=Modifier.weight(1f),fontSize=13.sp)
                    Switch(checked=category !in muted,enabled=allowed,onCheckedChange={show->muted=if(show)muted-category else muted+category})
                }
            }
            HorizontalDivider()
            Text("Ekran üstü kart gizliliği • kategoriye göre",fontSize=13.sp)
            NotificationCategoryPolicy.Group.entries.forEach{category->
                val mode=presentation.mode(category)
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Text(category.label,modifier=Modifier.weight(1f),fontSize=11.sp)
                    TextButton(enabled=allowed,onClick={
                        val modes=NotificationPrivacyPolicy.PreviewMode.entries
                        val next=modes[(modes.indexOf(mode)+1)%modes.size]
                        presentation=presentation.copy(categoryPrivacy=if(next==NotificationPrivacyPolicy.PreviewMode.FULL)presentation.categoryPrivacy-category else presentation.categoryPrivacy+(category to next))
                    }){Text(mode.label,fontSize=11.sp)}
                }
            }
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text("Özel Android içeriklerini TV kartında açık göster",modifier=Modifier.weight(1f),fontSize=12.sp)
                Switch(checked=presentation.revealPrivateHeadsUp,enabled=allowed,onCheckedChange={presentation=presentation.copy(revealPrivateHeadsUp=it)})
            }
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text("Bildirim Merkezi’nde özel içerikleri maskele",modifier=Modifier.weight(1f),fontSize=12.sp)
                Switch(checked=presentation.maskPrivateCenter,enabled=allowed,onCheckedChange={presentation=presentation.copy(maskPrivateCenter=it)})
            }
            Text("Android tarafından gizli bildirilen kartların içeriği açılmaz. Misafir ve çocuk profiline cihaz sahibinin bildirimi gösterilmez.",fontSize=11.sp)
            HorizontalDivider()
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text("Seçtiğim kategorileri önce göster",modifier=Modifier.weight(1f),fontSize=13.sp)
                Switch(checked=presentation.priority,enabled=allowed,onCheckedChange={presentation=presentation.copy(priority=it)})
            }
            if(presentation.priority){NotificationCategoryPolicy.Group.entries.forEach{category->
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Text(category.label,modifier=Modifier.weight(1f),fontSize=11.sp)
                    Checkbox(category in presentation.priorityGroups,{checked->presentation=presentation.copy(priorityGroups=if(checked)presentation.priorityGroups+category else presentation.priorityGroups-category)},enabled=allowed)
                }
            }}
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text("HayalOS kartı için kısa ek uyarı sesi",modifier=Modifier.weight(1f),fontSize=13.sp)
                Switch(checked=presentation.chime,enabled=allowed,onCheckedChange={presentation=presentation.copy(chime=it)})
            }
            val vibrator=context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
            val hasVibrator=runCatching{vibrator?.hasVibrator()==true}.getOrDefault(false)
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text(if(hasVibrator)"Ana profil • kısa titreşim" else "Bu cihazda titreşim motoru yok",modifier=Modifier.weight(1f),fontSize=13.sp)
                Switch(checked=presentation.vibration,enabled=allowed&&hasVibrator,onCheckedChange={presentation=presentation.copy(vibration=it)})
            }
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text("Sessiz aralıkta yalnız doğrulanan HayalOS kritik durum göstergesi",modifier=Modifier.weight(1f),fontSize=12.sp)
                Switch(checked=presentation.showCriticalLocal,enabled=allowed,onCheckedChange={presentation=presentation.copy(showCriticalLocal=it)})
            }
            Text("Kritik göstergede yalnız gerçek güvenli başlangıç veya ölçülen çok düşük disk alanı yer alır. Sessizdir; dış uygulama kategorisi istisna oluşturmaz.",fontSize=11.sp)
            Text("İsteğe bağlı ek ses Android sessiz ve rahatsız etmeyin modlarını aşmaz. Bu, uygulamanın kendi bildirim sesinden ayrıdır.",fontSize=11.sp)
            if(!allowed)Text("Yalnız ana kullanıcı değiştirebilir.",fontSize=11.sp)
            if(feedback.isNotBlank())Text(feedback,fontSize=11.sp)
        }
    },confirmButton={
        if(allowed)TextButton(onClick={
            if(NotificationCategoryStore.save(context,before,muted,beforePresentation,presentation)){onSaved();onClose()}
            else feedback="Kaydedilemedi; ayarı yeniden aç."
        }){Text("Kaydet")}
    },dismissButton={TextButton(onClick=onClose){Text("Kapat")}})
}
