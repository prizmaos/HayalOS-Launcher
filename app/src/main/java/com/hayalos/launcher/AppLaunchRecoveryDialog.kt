package com.hayalos.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.draw.alpha
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable internal fun AppLaunchRecoveryDialog(app:TvApp,outcome:AppLaunchOutcome,owner:Boolean,onDismiss:()->Unit,onRetry:()->Unit,onDetails:()->Unit,animate:Boolean=false){
    if(!outcome.canRecover)return
    HayalDialogFocusGuard("app_launch_recovery")
    var ready by remember(app.pkg){mutableStateOf(!animate)}
    LaunchedEffect(app.pkg,animate){ready=true}
    val opacity by animateFloatAsState(if(ready||!animate)1f else 0f,label="launch recovery")
    AlertDialog(onDismissRequest=onDismiss,title={Text(outcome.title)},
        text={Column(Modifier.fillMaxWidth().alpha(opacity),verticalArrangement=Arrangement.spacedBy(9.dp)){
            Text(app.label.take(120),fontWeight=FontWeight.SemiBold)
            Text(outcome.detail,fontSize=13.sp)
            Text("Mevcut ana ekran ve uygulama sırası korundu; herhangi bir ayar değiştirilmedi.",fontSize=11.sp)
            if(owner)GlassButton("Android uygulama bilgileri",Icons.Rounded.Info,Modifier.fillMaxWidth(),onClick=onDetails)
        }},confirmButton={TextButton(onClick=onRetry){Text("Yeniden dene")}},
        dismissButton={TextButton(onClick=onDismiss){Text("Geri dön")}})
}
