package com.hayalos.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
internal fun LauncherSceneManagerDialog(ui:UiCtx,onDismiss:()->Unit) {
    val ctx=LocalContext.current
    val cfg=ui.cfg
    if(!ui.store.mayManageLibrary()){LaunchedEffect(Unit){onDismiss()};return}
    var revision by remember{mutableIntStateOf(0)}
    var name by remember{mutableStateOf("")}
    var message by remember{mutableStateOf("")}
    var selected by remember{mutableStateOf<LauncherSceneStore.Scene?>(null)}
    var preview by remember{mutableStateOf<Map<String,Pair<Any,Any>>>(emptyMap())}
    var scheduleHour by remember{mutableIntStateOf(LauncherSceneStore.schedule(ctx)?.hour?:20)}
    var undo by remember{mutableStateOf<LauncherSceneStore.Change?>(null)}
    val scenes=remember(revision){LauncherSceneStore.scenes(ctx)}
    val history=remember(revision){LauncherSceneStore.history(ctx)}
    val boot=remember(revision){LauncherSceneStore.bootId(ctx)}
    val scheduled=remember(revision){LauncherSceneStore.schedule(ctx)}
    HayalDialogFocusGuard("launcher_local_scene_manager")
    AlertDialog(onDismissRequest=onDismiss,title={Text("Kişisel sahneler ve geçmiş")},text={
        Column(Modifier.heightIn(max=430.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Yalnız görünüm, tema, widget ve modül tercihleri. Kaynaklar, dosyalar, hesabınız ve parolalar dahil edilmez.")
            val (editing,gate)=rememberTvKeyboardGate()
            OutlinedTextField(name,{name=it.take(40)},label={Text("Yeni sahne adı")},singleLine=true,readOnly=!editing,modifier=Modifier.fillMaxWidth().then(gate))
            TextButton(onClick={
                if(ui.store.mayManageLibrary()&&LauncherSceneStore.save(ctx,cfg,name)){name="";revision++;message="Sahne kaydedildi."}
                else message="Adı girin. En fazla 12 farklı adlı sahne."
            }){Text("Geçerli görünümü kaydet")}
            if(boot!=null)TextButton(onClick={if(ui.store.mayManageLibrary()&&LauncherSceneStore.setBoot(ctx,null)){revision++;message="Otomatik açılış sahnesi kapalı."}}){Text("Otomatik açılışı kapat")}
            if(scheduled!=null)TextButton(onClick={if(LauncherSceneStore.configureSchedule(ctx,null,0)){revision++;message="Günlük sahne kısayolu kapatıldı."}}){Text("Günlük sahne kısayolunu kapat • "+scheduled.hour+":00")}
            if(scenes.isEmpty())Text("Henüz kişisel sahne yok.")
            scenes.forEach{scene->
                Text(scene.name+(if(boot==scene.id)" • Açılışta uygulanır" else ""))
                TextButton(onClick={preview=LauncherSceneStore.diff(ctx,cfg,scene);selected=scene}){Text("İncele / uygula")}
            }
            HorizontalDivider()
            Text("Son "+history.size+" görünüm değişikliği")
            history.take(12).forEach{item->
                val label=java.text.DateFormat.getDateTimeInstance().format(java.util.Date(item.at))
                TextButton(onClick={undo=item}){Text(label+" • "+item.after.size+" ayar")}
            }
            if(message.isNotBlank())Text(message)
        }
    },confirmButton={TextButton(onClick=onDismiss){Text("Kapat")}})
    selected?.let{scene->
        HayalDialogFocusGuard("launcher_local_scene_preview")
        AlertDialog(onDismissRequest={selected=null},title={Text(scene.name)},text={
            Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState())){
                if(preview.isEmpty())Text("Görünüm zaten aynı.")
                preview.forEach{(k,v)->Text((LauncherSceneStore.labels[k]?:k)+": "+v.first+" → "+v.second)}
                TextButton(onClick={scheduleHour=(scheduleHour+1)%24}){Text("Günlük saat • "+scheduleHour+":00")}
                TextButton(onClick={
                    if(LauncherSceneStore.configureSchedule(ctx,scene,scheduleHour)){message="Günlük yerel sahne kısayolu etkin. HayalOS ön planda ve ana ekrandaysa çalışır.";revision++;selected=null}
                }){Text("Günlük saat kısayolunu onayla")}
                TextButton(onClick={
                    if(ui.store.mayManageLibrary()&&LauncherSceneStore.setBoot(ctx,scene.id)){message="Bu sahne sonraki normal HayalOS açılışında uygulanacak.";revision++;selected=null}
                }){Text("Açılışta otomatik uygula • Onayla")}
            }
        },confirmButton={TextButton(onClick={
            message=if(ui.store.mayManageLibrary()&&LauncherSceneStore.apply(ctx,cfg,scene,preview))"Görünüm uygulandı."else "Ayarlar değişti, yeniden önizleyin."
            revision++;selected=null
        }){Text("Şimdi uygula")}},dismissButton={TextButton(onClick={selected=null}){Text("Vazgeç")}})
    }
    undo?.let{item->
        HayalDialogFocusGuard("launcher_history_undo")
        AlertDialog(onDismissRequest={undo=null},title={Text("Görünüm değişikliğini geri al?")},text={
            Column(Modifier.heightIn(max=350.dp).verticalScroll(rememberScrollState())){
                Text("Sonradan değiştirilmiş herhangi bir alan varsa hiçbir değer üzerine yazılmaz.")
                item.before.forEach{(k,v)->Text((LauncherSceneStore.labels[k]?:k)+": "+item.after[k]+" → "+v)}
            }
        },confirmButton={TextButton(onClick={
            message=if(ui.store.mayManageLibrary()&&LauncherSceneStore.undo(ctx,cfg,item))"Değişiklik geri alındı."else "Ayarlar değişti; güvenli geri alma iptal edildi."
            revision++;undo=null
        }){Text("Geri al")}},dismissButton={TextButton(onClick={undo=null}){Text("Vazgeç")}})
    }
}
