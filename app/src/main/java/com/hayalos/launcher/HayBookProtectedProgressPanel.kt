package com.hayalos.launcher

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ProtectedProgressAction{EXPORT,IMPORT,SEND_PHONE,READ_RECEIVED}
private data class ProtectedProgressRequest(val local:HayBookLibrary.ProgressTransferLocal,val notes:Boolean,val password:CharArray)

@Composable internal fun HayBookProtectedProgressPanel(record:HayBookRecord,isCurrent:()->Boolean,onBeginApply:()->Boolean,onFinishApply:()->Unit){
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    val current by rememberUpdatedState(isCurrent)
    val beginApply by rememberUpdatedState(onBeginApply)
    val finishApply by rememberUpdatedState(onFinishApply)
    fun authorized()=current()&&HayBookLibrary.progressTransferAllowed(ctx)&&!HayBookLibrary.isAudio(record)
    var busy by remember(record.id){mutableStateOf(false)}
    var exportNotes by remember(record.id){mutableStateOf(false)}
    var action by remember(record.id){mutableStateOf<ProtectedProgressAction?>(null)}
    var password by remember(record.id){mutableStateOf("")}
    var pendingExport by remember(record.id){mutableStateOf<ProtectedProgressRequest?>(null)}
    var pendingImport by remember(record.id){mutableStateOf<CharArray?>(null)}
    var incoming by remember(record.id){mutableStateOf<HayBookProgressTransferPolicy.Snapshot?>(null)}
    var local by remember(record.id){mutableStateOf<HayBookLibrary.ProgressTransferLocal?>(null)}
    var importMarks by remember(record.id){mutableStateOf(true)}
    var importNotes by remember(record.id){mutableStateOf(false)}
    var replacePosition by remember(record.id){mutableStateOf(false)}
    var status by remember(record.id){mutableStateOf("")}
    var localPhones by remember(record.id){mutableStateOf<List<HayCastPairedDevice>>(emptyList())}
    var receivedFiles by remember(record.id){mutableStateOf<List<HayCastFileTransferStore.FileDetails>>(emptyList())}
    var choosePhone by remember(record.id){mutableStateOf(false)}
    var chooseReceived by remember(record.id){mutableStateOf(false)}
    var targetPhone by remember(record.id){mutableStateOf<HayCastPairedDevice?>(null)}
    var targetFile by remember(record.id){mutableStateOf<HayCastFileTransferStore.FileDetails?>(null)}
    DisposableEffect(record.id){
        onDispose{pendingExport?.password?.fill('\u0000');pendingImport?.fill('\u0000')}
    }
    val exportPicker=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->
        val request=pendingExport;pendingExport=null
        if(request!=null){
            if(uri==null||!authorized()||busy){request.password.fill('\u0000')}
            else{busy=true;scope.launch{
                try{
                    val ok=withContext(Dispatchers.IO){HayBookProtectedProgressStore.export(ctx,request.local,request.notes,request.password,uri,::authorized)}
                    if(authorized())status=if(ok)"Şifreli ilerleme dosyası yazıldı ve doğrulandı."else "İlerleme değişti veya dosya doğrulanamadı."
                }finally{request.password.fill('\u0000');busy=false}
            }}
        }
    }
    val importPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        val secret=pendingImport;pendingImport=null
        if(secret!=null){
            if(uri==null||!authorized()||busy){secret.fill('\u0000')}
            else{busy=true;incoming=null;local=null;importMarks=true;importNotes=false;replacePosition=false
                scope.launch{
                    try{
                        val result=withContext(Dispatchers.IO){
                            val decoded=HayBookProtectedProgressStore.read(ctx,uri,secret,::authorized)?:return@withContext null
                            val baseline=HayBookLibrary.prepareProgressTransfer(ctx,record)?:return@withContext null
                            HayBookLibrary.progressPlan(baseline,decoded,false)?:return@withContext null
                            baseline to decoded
                        }
                        if(authorized()){
                            if(result==null)status="Şifre, paket, kitap baskısı veya yerel kayıt doğrulanamadı."
                            else{local=result.first;incoming=result.second;status="Aynı kitap için şifreli ilerleme doğrulandı. Farkları seç."}
                        }
                    }finally{secret.fill('\u0000');busy=false}
                }
            }
        }
    }
    if(!authorized())return
    val theme=LocalTheme.current
    Column(Modifier.fillMaxWidth().padding(vertical=7.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
        Text("Şifreli yerel ilerleme paylaşımı",color=homeInk(theme))
        Text("Kitap dosyası içermez. Konum ve yer imlerini, istersen özel notlarını da şifrele. Dosyayı yalnız güvendiğin kişiye aktar veya onaylı yerel telefona gönder. Otomatik içe aktarma veya bulut senkronizasyonu değildir.",color=homeMuted(theme),fontSize=11.sp)
        GlassButton("Özel notlarımı gönderime dahil et",Icons.Rounded.CheckCircle,Modifier.fillMaxWidth(),selected=exportNotes,enabled=!busy){exportNotes=!exportNotes}
        GlassButton("Şifreli dosyayı hazırla",Icons.Rounded.Save,Modifier.fillMaxWidth(),enabled=!busy){password="";action=ProtectedProgressAction.EXPORT}
        GlassButton("Şifreli dosyayı incele",Icons.Rounded.FolderOpen,Modifier.fillMaxWidth(),enabled=!busy){password="";action=ProtectedProgressAction.IMPORT}
        if(HayalSections.enabled(ctx,"cast")){
            GlassButton("Eşleşmiş yerel telefona şifreli gönder",Icons.Rounded.Security,Modifier.fillMaxWidth(),enabled=!busy){
                if(authorized()){localPhones=HayBookProtectedProgressStore.localDevices(ctx);choosePhone=true;chooseReceived=false;status=""}
            }
            if(choosePhone){
                if(localPhones.isEmpty())Text("Aktarım izni olan onaylı yerel telefon yok. HayCast ile önce eşleş.",color=homeMuted(theme),fontSize=11.sp)
                localPhones.forEach{device->GlassButton(device.deviceName,Icons.Rounded.CheckCircle,Modifier.fillMaxWidth(),enabled=!busy){
                    if(authorized()){targetPhone=device;choosePhone=false;password="";action=ProtectedProgressAction.SEND_PHONE}
                }}
            }
            GlassButton("HayCast alınan şifreli dosyaları incele",Icons.Rounded.FolderOpen,Modifier.fillMaxWidth(),enabled=!busy){
                if(authorized()){busy=true;choosePhone=false;scope.launch{try{
                    val rows=withContext(Dispatchers.IO){HayBookProtectedProgressStore.received(ctx)}
                    if(authorized()){receivedFiles=rows;chooseReceived=true;status=""}
                }finally{busy=false}}}
            }
            if(chooseReceived){
                if(receivedFiles.isEmpty())Text("HayCast gelen dosyalarında şifreli HayBook ilerleme paketi yok.",color=homeMuted(theme),fontSize=11.sp)
                receivedFiles.forEach{file->GlassButton(file.name,Icons.Rounded.FolderOpen,Modifier.fillMaxWidth(),enabled=!busy){
                    if(authorized()){targetFile=file;chooseReceived=false;password="";action=ProtectedProgressAction.READ_RECEIVED}
                }}
            }
        }
        val decoded=incoming;val baseline=local
        val review=if(decoded!=null&&baseline!=null)HayBookProtectedProgressStore.review(baseline,decoded,importMarks,importNotes,replacePosition)else null
        if(decoded!=null&&baseline!=null&&review!=null){
            Text("Yerel sayfa "+(baseline.snapshot.position.page+1)+" • gelen "+(decoded.position.page+1),color=homeInk(theme))
            Text("Eklenecek yer imi: "+(review.merged.marks.size-baseline.snapshot.marks.size)+" • not: "+(review.merged.notes.size-baseline.snapshot.notes.size),color=homeInk(theme))
            Text("Aynı mevcut veya önceden silinmiş kayıtlar yeniden eklenmez. Mevcut notlar korunur.",color=homeMuted(theme))
            GlassButton("Gelen yer işaretlerini ekle",Icons.Rounded.CheckCircle,Modifier.fillMaxWidth(),selected=importMarks,enabled=!busy){importMarks=!importMarks}
            GlassButton("Gelen özel notları ekle ("+decoded.notes.size+")",Icons.Rounded.CheckCircle,Modifier.fillMaxWidth(),selected=importNotes,enabled=!busy&&decoded.notes.isNotEmpty()){importNotes=!importNotes}
            if(importNotes){
                val additions=review.merged.notes.filterNot{it in baseline.snapshot.notes}
                additions.take(3).forEach{note->Text("Sayfa "+(note.page+1)+": "+note.text.take(100),color=homeMuted(theme))}
                if(additions.size>3)Text("İlk 3 yeni not gösteriliyor; toplam "+additions.size+".",color=homeMuted(theme))
            }
            GlassButton("Gelen okuma konumunu kullan",Icons.Rounded.CheckCircle,Modifier.fillMaxWidth(),selected=replacePosition,enabled=!busy){replacePosition=!replacePosition}
            GlassButton("Seçilen farkları onayla",Icons.Rounded.Security,Modifier.fillMaxWidth(),enabled=!busy&&(importMarks||importNotes||replacePosition)&&review.merged!=baseline.snapshot){
                if(authorized()&&beginApply()){
                    busy=true;scope.launch(start=kotlinx.coroutines.CoroutineStart.UNDISPATCHED){
                        try{
                            val ok=withContext(Dispatchers.IO){authorized()&&HayBookLibrary.applyProgressTransfer(ctx,review)}
                            if(authorized()){status=if(ok)"Seçilen ilerleme birleştirildi."else "Yerel kayıt değişti; dosyayı yeniden incele.";incoming=null;local=null}
                        }finally{busy=false;finishApply()}
                    }
                }
            }
            TextButton(enabled=!busy,onClick={incoming=null;local=null}){Text("Birleştirmeden vazgeç")}
        }
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(status.isNotBlank())Text(status,color=homeInk(theme))
    }
    action?.let{requested->
        HayalDialogFocusGuard("haybook_encrypted_progress_password")
        AlertDialog(properties=DialogProperties(securePolicy=SecureFlagPolicy.SecureOn),onDismissRequest={password="";action=null},
            title={Text(if(requested in setOf(ProtectedProgressAction.EXPORT,ProtectedProgressAction.SEND_PHONE))"Paylaşım parolası"else"Dosyanın parolası")},
            text={Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
                Text("En az 12 karakter. Parola cihazda veya dosyada saklanmaz. Kaybolursa dosya açılamaz.")
                val (editing,gate)=rememberTvKeyboardGate()
                OutlinedTextField(password,{password=it.take(128)},label={Text("Parola")},singleLine=true,readOnly=!editing,
                    modifier=Modifier.fillMaxWidth().then(gate),visualTransformation=PasswordVisualTransformation())
            }},
            confirmButton={TextButton(enabled=password.length in 12..128&&password.isNotBlank()&&!busy,onClick={
                if(!authorized())return@TextButton
                val secret=password.toCharArray();password="";action=null
                if(requested==ProtectedProgressAction.IMPORT){
                    pendingImport=secret
                    runCatching{importPicker.launch(arrayOf("application/octet-stream","*/*"))}.onFailure{pendingImport=null;secret.fill('\u0000');status="Dosya seçici açılamadı."}
                }else if(requested==ProtectedProgressAction.SEND_PHONE){
                    val device=targetPhone;targetPhone=null
                    val notes=exportNotes
                    if(device==null){secret.fill('\u0000');status="Telefonu tekrar seç.";return@TextButton}
                    busy=true
                    scope.launch{
                        try{
                            val ok=withContext(Dispatchers.IO){
                                val baseline=HayBookLibrary.prepareProgressTransfer(ctx,record)?:return@withContext false
                                HayBookProtectedProgressStore.shareLocal(ctx,baseline,notes,secret,device,::authorized)
                            }
                            if(authorized())status=if(ok)"Şifreli paket seçilen telefonun aktarım alanında doğrulandı; telefondan indir."else "Telefon, izin veya kitap kaydı değişti; paylaşım tamamlanamadı."
                        }finally{secret.fill('\u0000');busy=false}
                    }
                }else if(requested==ProtectedProgressAction.READ_RECEIVED){
                    val file=targetFile;targetFile=null
                    if(file==null){secret.fill('\u0000');status="Dosyayı tekrar seç.";return@TextButton}
                    busy=true;incoming=null;local=null;importMarks=true;importNotes=false;replacePosition=false
                    scope.launch{
                        try{
                            val result=withContext(Dispatchers.IO){
                                val decoded=HayBookProtectedProgressStore.readReceived(ctx,file,secret,::authorized)?:return@withContext null
                                val baseline=HayBookLibrary.prepareProgressTransfer(ctx,record)?:return@withContext null
                                HayBookLibrary.progressPlan(baseline,decoded,false)?:return@withContext null
                                baseline to decoded
                            }
                            if(authorized()){if(result==null)status="Dosya, şifre veya kitap baskısı doğrulanamadı."else{local=result.first;incoming=result.second;status="HayCast paketi doğrulandı. Seçilen farkları incele."}}
                        }finally{secret.fill('\u0000');busy=false}
                    }
                }else{
                    val notes=exportNotes
                    busy=true
                    scope.launch{
                        var handedOff=false
                        try{
                            val baseline=withContext(Dispatchers.IO){HayBookLibrary.prepareProgressTransfer(ctx,record)}
                            if(authorized()&&baseline!=null){
                                pendingExport=ProtectedProgressRequest(baseline,notes,secret)
                                handedOff=runCatching{exportPicker.launch("HayBook-ilerleme.haysecure")}.isSuccess
                                if(!handedOff){pendingExport=null;status="Dosya seçici açılamadı."}
                            }else if(authorized())status="Yerel kitap baskısı doğrulanamadı."
                        }finally{if(!handedOff)secret.fill('\u0000');busy=false}
                    }
                }
            }){Text("Devam")}},
            dismissButton={TextButton(onClick={password="";action=null}){Text("Vazgeç")}})
    }
}
