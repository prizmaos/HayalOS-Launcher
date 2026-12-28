package com.hayalos.launcher

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun HayTvNativeDiagnosticExportPanel(snapshot:HayTvNativeDiagnosticSnapshot?,eligible:(Any)->Boolean){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val latestSnapshot by rememberUpdatedState(snapshot)
    val latestEligible by rememberUpdatedState(eligible)
    var reviewed by remember(snapshot?.token){mutableStateOf<HayTvNativeDiagnosticSnapshot?>(null)}
    var pending by remember(snapshot?.token){mutableStateOf<HayTvNativeDiagnosticSnapshot?>(null)}
    var status by remember(snapshot?.token){mutableStateOf("")}
    var busy by remember(snapshot?.token){mutableStateOf(false)}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->
        val ticket=pending
        pending=null
        if(uri!=null&&ticket!=null&&latestSnapshot?.token===ticket.token&&latestEligible(ticket.token)&&canManageHayTvSources(context)){
            busy=true
            scope.launch{
                try{
                    // Export the exact previously reviewed snapshot, not newer player data.
                    status=withContext(Dispatchers.IO){writeHayTvDiagnosticFile(context,uri,ticket.json){canManageHayTvSources(context)}}
                    reviewed=null
                }finally{busy=false}
            }
        }else if(uri!=null)status="İçerik veya profil değişti; rapor yazılmadı."
    }
    if(snapshot==null||!canManageHayTvSources(context))return
    HayTvTextButton(enabled=!busy&&pending==null,onClick={
        latestSnapshot?.takeIf{latestEligible(it.token)}?.let{reviewed=it;status=""}
    }){Text("Kimliksiz oynatma raporunu önizle")}
    reviewed?.let{preview->
        Text("Ölçüm anındaki veri; adres veya içerik kimliği yoktur. Bilinmeyen ölçümler null olarak kalır.",color=Color.LightGray,fontSize=11.sp)
        Text(preview.json,color=Color.White,fontSize=11.sp)
        Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
            HayTvTextButton(enabled=!busy&&pending==null,onClick={
                if(!canManageHayTvSources(context)||!latestEligible(preview.token)||latestSnapshot?.token!==preview.token)return@HayTvTextButton
                pending=preview
                runCatching{picker.launch("HayalOS-oynatma-tani.json")}.onFailure{pending=null;status="Dosya seçici açılamadı."}
            }){Text("İnceledim • Kaydet")}
            HayTvTextButton(enabled=!busy&&pending==null,onClick={reviewed=null}){Text("Vazgeç")}
        }
    }
    if(status.isNotBlank())Text(status,fontSize=12.sp)
}
