package com.hayalos.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable internal fun AppBulkDialog(ui:UiCtx,all:List<TvApp>,onDismiss:()->Unit){
    val context=LocalContext.current
    val store=ui.store
    val allowed=!store.guestMode&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN
    var query by remember{mutableStateOf("")}
    var selection by remember{mutableStateOf(emptySet<String>())}
    var operation by remember{mutableStateOf(AppBulkOperation.FAVORITE)}
    var folder by remember{mutableStateOf<String?>(null)}
    var reviewed by remember{mutableStateOf<AppBulkPolicy.Plan?>(null)}
    var note by remember{mutableStateOf("")}
    val eligibleApps=all.filter{it.pkg!=context.packageName}.distinctBy{it.pkg}
    val eligible=eligibleApps.map{it.pkg}.toSet()
    val knownFolders=(store.appFolderNames+store.appFolders.values).toSet()
    val candidates=AppSearchPolicy.rankVisible(eligibleApps,query){AppSearchPolicy.matchScore(it.label,it.pkg,it.kind.label,query,it.originalLabel)}
    LaunchedEffect(allowed,eligible){if(!allowed){selection=emptySet();reviewed=null}else if(!eligible.containsAll(selection)){selection=selection.intersect(eligible);reviewed=null}}
    HayalDialogFocusGuard("apps_bulk_selection")
    val (editing,gate)=rememberTvKeyboardGate()
    AlertDialog(onDismissRequest=onDismiss,title={Text(if(reviewed==null)"Toplu uygulama düzenleme" else "Değişiklikleri incele")},text={
        Column(Modifier.heightIn(max=440.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            if(!allowed)Text("Bu değişiklikler yalnız ana profilde yapılabilir.")
            else if(reviewed==null){
                Text("Uygulamaları kaldırmaz. Yalnız HayalOS görünümünü ve düzenini değiştirir.",fontSize=12.sp)
                OutlinedTextField(query,{query=it.take(100)},singleLine=true,readOnly=!editing,label={Text("Uygulama ara")},modifier=Modifier.fillMaxWidth().then(gate))
                TvTextEditActions(query,onValueChange={query=it.take(100)})
                Text("${selection.size} / ${AppBulkPolicy.MAX_SELECTION} seçili",fontSize=12.sp)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    GlassButton("Sonuçları seç",Icons.Rounded.DoneAll,Modifier.weight(1f)){selection=(selection+candidates.map{it.pkg}).take(AppBulkPolicy.MAX_SELECTION).toSet()}
                    GlassButton("Temizle",Icons.Rounded.Close,Modifier.weight(1f)){selection=emptySet()}
                }
                LazyColumn(Modifier.weight(1f,fill=false).heightIn(min=72.dp,max=150.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
                    items(candidates,key={it.pkg}){app->val checked=app.pkg in selection
                        GlassButton((if(checked)"✓ "else "")+app.label+(if(app.pkg in store.hidden)" • Gizli"else ""),Icons.Rounded.Apps,Modifier.fillMaxWidth(),selected=checked){
                            selection=if(checked)selection-app.pkg else if(selection.size<AppBulkPolicy.MAX_SELECTION)selection+app.pkg else selection
                        }
                    }
                }
                AppBulkOperation.entries.chunked(2).forEach{ops->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){ops.forEach{op->GlassButton(op.label,Icons.Rounded.Tune,Modifier.weight(1f),selected=operation==op){operation=op;note=""}}}}
                if(operation==AppBulkOperation.FOLDER){
                    if(knownFolders.isEmpty())Text("Önce gruplar menüsünden bir klasör oluştur.",fontSize=11.sp)
                    else LazyColumn(Modifier.heightIn(max=80.dp)){items(knownFolders.sorted()){name->GlassButton(name,Icons.Rounded.Folder,Modifier.fillMaxWidth(),selected=folder==name){folder=name}}}
                }
            }else{
                val plan=reviewed!!
                Text("${plan.packages.size} uygulama • ${plan.operation.label}"+(plan.folder?.let{" → $it"}.orEmpty()),fontSize=14.sp)
                Text("Uygulama kaldırılmaz. Gizlemek Android güvenlik kilidi değildir; klasör taşıma önceki klasör üyeliğini değiştirir.",fontSize=12.sp)
                LazyColumn(Modifier.heightIn(max=220.dp)){items(plan.packages){pkg->Text(eligibleApps.firstOrNull{it.pkg==pkg}?.label?:pkg,fontSize=12.sp)}}
            }
            if(note.isNotBlank())Text(note,fontSize=12.sp)
        }
    },confirmButton={
        if(allowed)TextButton(enabled=selection.isNotEmpty(),onClick={
            val current=reviewed
            if(current==null){
                reviewed=AppBulkPolicy.plan(selection,eligible,operation,folder,knownFolders,store.favorites,store.hidden,store.appFolders)
                if(reviewed==null)note="Seçimi veya hedef klasörü kontrol edin."
            }else{
                if(store.applyBulkAppChanges(context,current,eligible)){selection=emptySet();reviewed=null;note="Toplu düzenleme tamamlandı."}
                else{reviewed=null;note="Uygulama, profil veya ayarlar değişti. Yeniden inceleyin."}
            }
        }){Text(if(reviewed==null)"İncele" else "Onayla ve uygula")}
    },dismissButton={TextButton(onClick={if(reviewed!=null)reviewed=null else onDismiss()}){Text(if(reviewed!=null)"Geri"else "Kapat")}})
}
