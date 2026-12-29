package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Only completed, exactly matched local transfers are offered; never .part files or remote storage. */
@Composable internal fun StorageTransferReviewDialog(context:Context,onClose:()->Unit,onChanged:()->Unit){
    HayalDialogFocusGuard("storage_transfer_review")
    val scope=rememberCoroutineScope()
    var rows by remember{mutableStateOf<List<HayCastFileTransferStore.FileDetails>>(emptyList())}
    var selection by remember{mutableStateOf<Set<String>>(emptySet())}
    var revision by remember{mutableIntStateOf(0)}
    var loading by remember{mutableStateOf(true)}
    var confirm by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    val allowed=StorageOverview.allowed(context)
    LaunchedEffect(revision,allowed){
        selection=emptySet();loading=true
        rows=if(allowed)withContext(Dispatchers.IO){HayTvPhoneRemote.storageTransferDetails(context)}else emptyList()
        loading=false
    }
    if(!allowed){LaunchedEffect(Unit){onClose()};return}
    val chosen=rows.filter{it.file.name in selection}
    val total=chosen.fold(0L){sum,row->StorageOverviewPolicy.safeAdd(sum,row.bytes)}
    AlertDialog(onDismissRequest={if(!busy)onClose()},title={Text("Tamamlanan yerel aktarımlar")},text={
        Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(5.dp)){
            Text("En büyük 100 tamamlanan dosya. Devam eden ve uzak cihazdaki aktarımlar silinmez. Silme öncesinde yeniden doğrulanır.",fontSize=12.sp)
            if(loading)CircularProgressIndicator()
            else if(rows.isEmpty())Text("Tamamlanan dosya bulunamadı. Gerekirse önce HayCast aktarım bölümünü aç.")
            rows.forEach{row->
                Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                    Checkbox(row.file.name in selection,onCheckedChange={selected->selection=if(selected)selection+row.file.name else selection-row.file.name},enabled=!busy&&!confirm)
                    Column(Modifier.weight(1f)){
                        Text(row.name.take(120),maxLines=2)
                        Text(StorageOverview.size(row.bytes)+" • "+row.direction,fontSize=11.sp)
                    }
                }
            }
            if(message.isNotBlank())Text(message,fontSize=12.sp)
            Text("Seçili: "+chosen.size+" • "+StorageOverview.size(total))
        }
    },confirmButton={TextButton(enabled=!busy&&!confirm&&chosen.isNotEmpty(),onClick={confirm=true}){Text("Seçilenleri sil")}},
    dismissButton={TextButton(enabled=!busy&&!confirm,onClick=onClose){Text("Kapat")}})
    if(confirm){
        AlertDialog(onDismissRequest={confirm=false},title={Text("Seçilen dosyalar silinsin mi?")},text={Text(chosen.size.toString()+" yerel aktarım • "+StorageOverview.size(total)+". Bu işlem geri alınamaz.")},confirmButton={TextButton(onClick={
            val expected=chosen.toList();confirm=false;busy=true
            scope.launch{
                try{
                    val removed=withContext(Dispatchers.IO){expected.count{StorageOverview.allowed(context)&&HayTvPhoneRemote.deleteStorageTransfer(context,it)}}
                    message="Silinen: "+removed+" / "+expected.size+". Değişmiş veya kullanılan dosyalar korundu."
                    onChanged();revision++
                }finally{busy=false}
            }
        }){Text("Onayla")}},dismissButton={TextButton(onClick={confirm=false}){Text("Vazgeç")}})
    }
}
