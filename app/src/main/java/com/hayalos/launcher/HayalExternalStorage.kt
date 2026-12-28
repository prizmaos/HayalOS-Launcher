package com.hayalos.launcher

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.SecureRandom
import java.util.UUID

internal object HayalExternalStorage {
    data class Volume(val title:String,val state:String,val removable:Boolean,val free:Long?,val total:Long?)
    data class Folder(val label:String,val create:Boolean)
    fun volumes(ctx:Context):List<Volume>{
        if(!StorageOverview.allowed(ctx))return emptyList()
        val manager=ctx.getSystemService(StorageManager::class.java)?:return emptyList()
        return runCatching{manager.storageVolumes.take(32).map{v->
            val mount=v.state
            val stat=if(Build.VERSION.SDK_INT>=30 && mount in setOf(Environment.MEDIA_MOUNTED,Environment.MEDIA_MOUNTED_READ_ONLY))
                runCatching{v.directory?.let{StatFs(it.path)}}.getOrNull() else null
            Volume(v.getDescription(ctx).take(100),when(mount){
                Environment.MEDIA_MOUNTED->"Bağlı"
                Environment.MEDIA_MOUNTED_READ_ONLY->"Salt okunur"
                Environment.MEDIA_REMOVED,Environment.MEDIA_BAD_REMOVAL->"Çıkarılmış"
                Environment.MEDIA_CHECKING->"Denetleniyor"
                else->"Kullanılamıyor"
            },v.isRemovable,stat?.availableBytes,stat?.totalBytes)
        }}.getOrDefault(emptyList())
    }
    private fun parent(tree:Uri)=DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree))
    fun folder(ctx:Context, tree:Uri):Folder? {
        if(!StorageOverview.allowed(ctx)||tree.scheme!="content"||!DocumentsContract.isTreeUri(tree))return null
        return runCatching{
            val doc=parent(tree)
            ctx.contentResolver.query(doc,arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,DocumentsContract.Document.COLUMN_FLAGS),null,null,null)?.use{c->
                if(!c.moveToFirst()||c.getString(1)!=DocumentsContract.Document.MIME_TYPE_DIR)null else
                    Folder(c.getString(0)?.take(100)?:"Seçilen klasör",c.getInt(2) and DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE!=0)
            }
        }.getOrNull()
    }
    fun probe(ctx:Context,tree:Uri):Pair<ExternalStorageProbe.Outcome,String>{
        val name="HayalOS-test-"+UUID.randomUUID()+".bin"
        val data=ByteArray(16).also{SecureRandom().nextBytes(it)}
        val resolver=ctx.contentResolver
        val port=object:ExternalStorageProbe.Port<Uri>{
            override fun allowed()=StorageOverview.allowed(ctx)&&folder(ctx,tree)?.create==true
            override fun create(name:String):Uri? = DocumentsContract.createDocument(resolver,parent(tree),"application/octet-stream",name)
            override fun write(handle:Uri,data:ByteArray) {
                resolver.openOutputStream(handle,"w")?.use{it.write(data)}?:error("Yazma açılamadı")
            }
            override fun readExactly(handle:Uri,expectedSize:Int):ByteArray?=
                resolver.openInputStream(handle)?.use{input->
                    val result=ByteArray(expectedSize);var offset=0
                    while(offset<result.size){val count=input.read(result,offset,result.size-offset);if(count<=0)return@use null;offset+=count}
                    if(input.read()==-1)result else null
                }
            override fun delete(handle:Uri):Boolean=DocumentsContract.deleteDocument(resolver,handle)
        }
        return ExternalStorageProbe.run(port,name,data) to name
    }
}

@Composable internal fun HayalExternalStoragePanel(){
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    var volumes by remember{mutableStateOf<List<HayalExternalStorage.Volume>>(emptyList())}
    var tree by remember{mutableStateOf<Uri?>(null)}
    var folder by remember{mutableStateOf<HayalExternalStorage.Folder?>(null)}
    var status by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var confirm by remember{mutableStateOf(false)}
    var revision by remember{mutableIntStateOf(0)}
    val allowed=StorageOverview.allowed(ctx)
    LaunchedEffect(allowed,revision){
        if(!allowed){tree=null;folder=null;volumes=emptyList();status="";confirm=false}
        else volumes=withContext(Dispatchers.IO){HayalExternalStorage.volumes(ctx)}
    }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()){selected->
        if(selected!=null&&StorageOverview.allowed(ctx)){
            tree=null;folder=null;status="";busy=true
            scope.launch{
                val inspected=withContext(Dispatchers.IO){HayalExternalStorage.folder(ctx,selected)}
                if(StorageOverview.allowed(ctx)){
                    tree=selected;folder=inspected
                    status=if(inspected==null)"Klasör izin bilgisi okunamadı."else if(inspected.create)"Sağlayıcı dosya oluşturmayı desteklediğini bildiriyor; yazma henüz sınanmadı."else "Sağlayıcı bu klasörde dosya oluşturmayı desteklemiyor."
                }
                busy=false
            }
        }
    }
    if(!allowed)return
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text("USB ve harici depolama",color=homeInk(LocalTheme.current),fontWeight=FontWeight.Bold,fontSize=15.sp)
        if(volumes.isEmpty())Text("Android depolama birimi bildirmedi.",color=homeMuted(LocalTheme.current),fontSize=12.sp)
        volumes.forEach{v->
            Text("${v.title} • ${if(v.removable)"Harici"else"Cihaz"} • ${v.state} • ${StorageOverview.size(v.free)} boş / ${StorageOverview.size(v.total)} toplam",color=homeMuted(LocalTheme.current),fontSize=12.sp)
        }
        Text("Boş alan yalnız Android erişime izin verdiğinde ölçülür. Klasör seçimi tüm diske erişim vermez ve kalıcı izin istenmez.",color=homeMuted(LocalTheme.current),fontSize=11.sp)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
            GlassButton("Birimleri yenile",Icons.Rounded.Refresh,Modifier.weight(1f),enabled=!busy){revision++}
            GlassButton("Klasör seç",Icons.Rounded.FolderOpen,Modifier.weight(1f),enabled=!busy){
                if(StorageOverview.allowed(ctx))runCatching{picker.launch(null)}.onFailure{status="Android klasör seçici açılamadı."}
            }
        }
        folder?.let{Text(it.label,color=homeInk(LocalTheme.current),fontSize=12.sp)}
        GlassButton("Yazma/okuma testi",Icons.Rounded.CheckCircle,Modifier.fillMaxWidth(),enabled=!busy&&tree!=null&&folder?.create==true){confirm=true}
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(status.isNotBlank())Text(status,color=homeInk(LocalTheme.current),fontSize=12.sp)
    }
    if(confirm){
        HayalDialogFocusGuard("external_storage_probe")
        AlertDialog(onDismissRequest={confirm=false},title={Text("Klasör erişimini test et")},
            text={Text("Seçilen klasörde yalnızca 16 baytlık yeni, rastgele bir test dosyası oluşturulur, okunur ve silinir. Var olan dosyalara dokunulmaz. Klasör sağlayıcısı uzak depolama ise test orada yapılır.")},
            confirmButton={TextButton(onClick={
                confirm=false
                val chosen=tree
                if(chosen!=null&&!busy&&StorageOverview.allowed(ctx)){busy=true;scope.launch{
                    val result=withContext(Dispatchers.IO){HayalExternalStorage.probe(ctx,chosen)}
                    if(StorageOverview.allowed(ctx)){
                        status=when(result.first){
                            ExternalStorageProbe.Outcome.VERIFIED->"Yazma, okuma ve test dosyasının silinmesi doğrulandı."
                            ExternalStorageProbe.Outcome.NOT_ALLOWED->"Klasör erişimi veya ana profil değişti; test başlatılmadı."
                            ExternalStorageProbe.Outcome.FAILED->"Yazma veya okuma doğrulanamadı. Aygıtı ve klasör iznini denetle."
                            ExternalStorageProbe.Outcome.CLEANUP_UNCONFIRMED->"Test dosyası kaldıysa yalnız '${result.second}' adlı dosyayı seçilen klasörde kontrol et."
                        }
                        folder=withContext(Dispatchers.IO){HayalExternalStorage.folder(ctx,chosen)}
                        revision++
                    }
                    busy=false
                }}
            }){Text("Onayla ve test et")}},dismissButton={TextButton(onClick={confirm=false}){Text("Vazgeç")}})
    }
}
