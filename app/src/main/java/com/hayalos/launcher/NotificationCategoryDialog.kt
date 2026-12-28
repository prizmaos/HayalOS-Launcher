package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable internal fun NotificationCategoryDialog(context:Context,onClose:()->Unit,onSaved:()->Unit){
    val before=remember{NotificationCategoryStore.muted(context)}
    var muted by remember{mutableStateOf(before)}
    var feedback by remember{mutableStateOf("")}
    val allowed=NotificationCategoryStore.allowed(context)
    HayalDialogFocusGuard("settings_notification_categories")
    AlertDialog(onDismissRequest=onClose,title={Text("Ekran üstü bildirim kategorileri")},text={
        Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(5.dp)){
            Text("Uygulamaların Android'e bildirdiği kategorilere göre yalnız HayalOS kartlarını seç. Kategori belirtmeyenler Diğer grubundadır. Android uyarıları, Bildirim Merkezi ve güvenlik göstergeleri değişmez.",fontSize=12.sp)
            NotificationCategoryPolicy.Group.entries.forEach{category->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                    Text(category.label,modifier=Modifier.weight(1f),fontSize=13.sp)
                    Switch(checked=category !in muted,enabled=allowed,onCheckedChange={show->muted=if(show)muted-category else muted+category})
                }
            }
            if(!allowed)Text("Yalnız ana kullanıcı değiştirebilir.",fontSize=11.sp)
            if(feedback.isNotBlank())Text(feedback,fontSize=11.sp)
        }
    },confirmButton={
        if(allowed)TextButton(onClick={
            if(NotificationCategoryStore.save(context,before,muted)){onSaved();onClose()}
            else feedback="Kaydedilemedi; ayarı yeniden aç."
        }){Text("Kaydet")}
    },dismissButton={TextButton(onClick=onClose){Text("Kapat")}})
}
