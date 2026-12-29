package com.hayalos.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.Locale

internal fun mayBrowseHayTvLocalMedia(context: Context): Boolean = canManageHayTvSources(context)

private object HayTvLocalMediaSaf {
    private const val READ = Intent.FLAG_GRANT_READ_URI_PERMISSION
    // Only platform-local SAF providers, never unknown/cloud provider roots or the whole filesystem.
    private val authorities = setOf("com.android.externalstorage.documents","com.android.providers.downloads.documents",
        "com.android.providers.media.documents")
    fun validTree(context:Context,uri:Uri):Boolean {
        if(uri.scheme != "content" || uri.authority !in authorities || uri.query != null || uri.fragment != null ||
            uri.pathSegments.size != 2 || uri.pathSegments.firstOrNull() != "tree") return false
        return runCatching {
            DocumentsContract.isTreeUri(uri) && DocumentsContract.getTreeDocumentId(uri).let { it.isNotBlank() && it.length<=8192 } &&
                context.packageManager.resolveContentProvider(uri.authority.orEmpty(),0)?.applicationInfo?.let {
                    (it.flags and (android.content.pm.ApplicationInfo.FLAG_SYSTEM or android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
                } == true
        }.getOrDefault(false)
    }
    private fun canRead(context:Context,uri:Uri) =
        context.checkUriPermission(uri,Process.myPid(),Process.myUid(),READ) == PackageManager.PERMISSION_GRANTED
    private fun persisted(context:Context,uri:Uri) = context.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
    private fun marker(context:Context) = File(context.noBackupFilesDir,"haytv_local_media_root_v1")
    private data class Remembered(val uri:Uri,val owned:Boolean)
    private fun readMarker(context:Context):Remembered? = runCatching {
        val file = marker(context)
        if(!file.isFile || file.length() !in 1L..32768L) return@runCatching null
        val lines = file.readLines()
        if(lines.size!=2 || lines[0] !in setOf("owned","shared")) return@runCatching null
        Remembered(Uri.parse(lines[1]),lines[0]=="owned").takeIf { validTree(context,it.uri) }
    }.getOrNull()
    fun restore(context:Context):Uri? {
        if(!mayBrowseHayTvLocalMedia(context)) return null
        return readMarker(context)?.uri?.takeIf { persisted(context,it) && canRead(context,it) }
    }
    fun isRemembered(context:Context,uri:Uri) = readMarker(context)?.uri == uri && persisted(context,uri)
    fun forget(context:Context) {
        if(!mayBrowseHayTvLocalMedia(context)) return
        val old = readMarker(context)
        // Never revoke a preexisting grant belonging to another feature.
        if(old?.owned == true) runCatching { context.contentResolver.releasePersistableUriPermission(old.uri,READ) }
        marker(context).delete()
    }
    fun select(context:Context,uri:Uri):Boolean {
        if(!mayBrowseHayTvLocalMedia(context) || !validTree(context,uri) || !canRead(context,uri)) return false
        val old = readMarker(context)
        val existed = persisted(context,uri)
        if(!existed) runCatching { context.contentResolver.takePersistableUriPermission(uri,READ) }
        if(!mayBrowseHayTvLocalMedia(context)) {
            if(!existed && persisted(context,uri)) runCatching { context.contentResolver.releasePersistableUriPermission(uri,READ) }
            return false
        }
        if(old?.uri != uri) forget(context)
        if(persisted(context,uri)) {
            val owned = if(old?.uri == uri) old?.owned == true || !existed else !existed
            val written = runCatching { marker(context).writeText((if(owned) "owned" else "shared")+"\n"+uri); true }.getOrDefault(false)
            if(!written && !existed) runCatching { context.contentResolver.releasePersistableUriPermission(uri,READ) }
        }
        return canRead(context,uri)
    }
    private fun requireAccess(context:Context,tree:Uri) {
        if(!mayBrowseHayTvLocalMedia(context) || !validTree(context,tree) || !canRead(context,tree))
            throw SecurityException("Folder access expired")
    }
    suspend fun scan(context:Context,tree:Uri):HayTvLocalMediaPolicy.Result = withContext(Dispatchers.IO) {
        requireAccess(context,tree)
        val jobContext = coroutineContext
        val root = DocumentsContract.getTreeDocumentId(tree)
        val resolver = context.contentResolver
        val cols = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,DocumentsContract.Document.COLUMN_FLAGS)
        HayTvLocalMediaPolicy.scan(root) { parent, visit ->
            jobContext.ensureActive()
            requireAccess(context,tree)
            val childUri = DocumentsContract.buildChildDocumentsUriUsingTree(tree,parent)
            val cursor = resolver.query(childUri,cols,null,null,null) ?: error("Folder unreadable")
            cursor.use {
                var completed = true
                while(it.moveToNext()) {
                    jobContext.ensureActive()
                    if(!mayBrowseHayTvLocalMedia(context)) throw SecurityException("Profile changed")
                    val row = HayTvLocalMediaPolicy.Row(it.getString(0).orEmpty(),it.getString(1).orEmpty(),
                        it.getString(2).orEmpty(),if(it.isNull(3)) null else it.getLong(3),
                        if(it.isNull(4)) null else it.getLong(4),
                        (it.getInt(5) and DocumentsContract.Document.FLAG_VIRTUAL_DOCUMENT) != 0)
                    if(!visit(row)) { completed = false; break }
                }
                completed
            }
        }.also { jobContext.ensureActive(); requireAccess(context,tree) }
    }
    /** Recheck the actual local document grant whenever Player owns the URI. */
    fun playbackAllowed(context:Context,entry:IptvEntry):Boolean=runCatching{
        if(entry.sourceId!=HAYTV_LOCAL_SAF_SOURCE||entry.kind !in setOf("movie","radio")||!mayBrowseHayTvLocalMedia(context))return false
        val uri=Uri.parse(entry.streamUrl)
        if(uri.scheme!="content"||uri.authority !in authorities||uri.query!=null||uri.fragment!=null||
            uri.pathSegments.size!=4||uri.pathSegments[0]!="tree"||uri.pathSegments[2]!="document"||
            !DocumentsContract.isDocumentUri(context,uri))return false
        val tree=DocumentsContract.buildTreeDocumentUri(uri.authority.orEmpty(),DocumentsContract.getTreeDocumentId(uri))
        if(!validTree(context,tree)||!canRead(context,tree)||!canRead(context,uri))return false
        val key=MessageDigest.getInstance("SHA-256").digest(uri.toString().toByteArray(Charsets.UTF_8))
            .joinToString(""){"%02x".format(Locale.ROOT,it.toInt() and 0xff)}
        entry.id=="saf:$key"
    }.getOrDefault(false)
    suspend fun verifyPlayback(context:Context,entry:IptvEntry):Boolean=withContext(Dispatchers.IO){
        if(!playbackAllowed(context,entry))return@withContext false
        try{
            val uri=Uri.parse(entry.streamUrl);val resolver=context.contentResolver
            val columns=arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE,DocumentsContract.Document.COLUMN_FLAGS)
            val expected=if(entry.kind=="radio")HayTvLocalMediaPolicy.Kind.AUDIO else HayTvLocalMediaPolicy.Kind.VIDEO
            val matched=resolver.query(uri,columns,null,null,null)?.use{cursor->
                cursor.moveToFirst()&&HayTvLocalMediaPolicy.displayName(cursor.getString(0).orEmpty())==entry.name&&
                    (cursor.getInt(2) and DocumentsContract.Document.FLAG_VIRTUAL_DOCUMENT)==0&&
                    HayTvLocalMediaPolicy.kind(cursor.getString(0).orEmpty(),cursor.getString(1).orEmpty())==expected
            }==true
            if(!matched)return@withContext false
            resolver.openFileDescriptor(uri,"r")?.use{}?:return@withContext false
            coroutineContext.ensureActive()
            playbackAllowed(context,entry)
        }catch(cancel:CancellationException){throw cancel}catch(_:Exception){false}
    }
    suspend fun open(context:Context,tree:Uri,item:HayTvLocalMediaPolicy.Entry):IptvEntry = withContext(Dispatchers.IO) {
        requireAccess(context,tree)
        val uri = DocumentsContract.buildDocumentUriUsingTree(tree,item.id)
        require(DocumentsContract.isDocumentUri(context,uri) && uri.scheme=="content" && uri.authority==tree.authority)
        val cols = arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_FLAGS)
        val resolver = context.contentResolver
        val match = resolver.query(uri,cols,null,null,null)?.use { c ->
            c.moveToFirst() && (c.getInt(2) and DocumentsContract.Document.FLAG_VIRTUAL_DOCUMENT)==0 &&
                HayTvLocalMediaPolicy.kind(c.getString(0).orEmpty(),c.getString(1).orEmpty()) == item.kind
        } == true
        require(match)
        resolver.openFileDescriptor(uri,"r")?.use { } ?: error("Media unreadable")
        coroutineContext.ensureActive()
        requireAccess(context,tree)
        val key = MessageDigest.getInstance("SHA-256").digest(uri.toString().toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(Locale.ROOT,it.toInt() and 0xff) }
        IptvEntry(id="saf:$key",name=item.name,streamUrl=uri.toString(),group="Yerel medya",
            kind=if(item.kind==HayTvLocalMediaPolicy.Kind.AUDIO) "radio" else "movie",sourceId=HAYTV_LOCAL_SAF_SOURCE)
    }
}

internal const val HAYTV_LOCAL_SAF_SOURCE = "haytv-local-saf"
internal fun mayPlayHayTvLocalMedia(context:Context,entry:IptvEntry)=HayTvLocalMediaSaf.playbackAllowed(context,entry)
internal suspend fun verifyHayTvLocalMedia(context:Context,entry:IptvEntry)=HayTvLocalMediaSaf.verifyPlayback(context,entry)

/** Integration: display only from owner-only library action; pass the returned real content URI to openEntry. */
@Composable
internal fun HayTvLocalMediaBrowser(onDismiss:()->Unit,onOpen:(IptvEntry)->Unit,
                                     actionLabel:String="Aç",dialogTitle:String="Yerel medya klasörü") {
    val context = LocalContext.current
    if(!mayBrowseHayTvLocalMedia(context)) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }
    val scope = rememberCoroutineScope()
    var tree by remember { mutableStateOf(HayTvLocalMediaSaf.restore(context)) }
    var result by remember { mutableStateOf<HayTvLocalMediaPolicy.Result?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf<HayTvLocalMediaPolicy.Kind?>(null) }
    var busy by remember { mutableStateOf(false) }
    var opening by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val latestClose by rememberUpdatedState(onDismiss)
    val latestOpen by rememberUpdatedState(onOpen)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if(!mayBrowseHayTvLocalMedia(context)) { latestClose(); return@rememberLauncherForActivityResult }
        if(uri==null) return@rememberLauncherForActivityResult
        if(!HayTvLocalMediaSaf.select(context,uri)) {
            message="Bu klasör yerel bir Android belge sağlayıcısı değil veya okuma izni yok."
        } else {
            tree=uri;result=null;query="";filter=null;message="";revision++
        }
    }
    LaunchedEffect(tree,revision) {
        val selected = tree ?: return@LaunchedEffect
        result=null;busy=true;message=""
        try {
            val found = HayTvLocalMediaSaf.scan(context,selected)
            if(mayBrowseHayTvLocalMedia(context) && tree==selected) result=found else latestClose()
        } catch(cancel:CancellationException) { throw cancel }
        catch(_:Exception) { message="Klasör okunamadı. İzni kontrol edin veya başka bir klasör seçin." }
        finally { busy=false }
    }
    LaunchedEffect(Unit) {
        // Prevent retaining a browsable session on a profile/section switch even if the parent remains composed.
        while(true) {
            kotlinx.coroutines.delay(500L)
            if(!mayBrowseHayTvLocalMedia(context)) { latestClose(); return@LaunchedEffect }
        }
    }
    val visible = remember(result,query,filter) { result?.search(query,filter).orEmpty() }
    val firstFocus = remember { FocusRequester() }
    Dialog(onDismissRequest=onDismiss,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(shape=RoundedCornerShape(20.dp),tonalElevation=8.dp,modifier=Modifier.widthIn(max=850.dp).fillMaxWidth(.94f).fillMaxHeight(.87f)) {
            Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    Text(dialogTitle,style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f))
                    TextButton(onClick=onDismiss) { Text("Kapat") }
                }
                Text("Yalnız seçtiğin yerel klasör okunur. Video ve ses; en fazla 6.000 belge, 256 klasör ve 1.200 medya. Dosyalar yüklenmez veya kopyalanmaz.",
                    style=MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
                    Button(onClick={ if(mayBrowseHayTvLocalMedia(context)) picker.launch(null) },enabled=!busy&&!opening,
                        modifier=Modifier.focusRequester(firstFocus)) { Text("Klasör seç") }
                    TextButton(onClick={revision++},enabled=tree!=null&&!busy&&!opening) { Text("Yenile") }
                    TextButton(onClick={
                        if(mayBrowseHayTvLocalMedia(context)) {
                            HayTvLocalMediaSaf.forget(context);tree=null;result=null;message="";revision++;query=""
                        }
                    },enabled=tree!=null&&!opening) { Text("Unut") }
                }
                if(tree!=null) Text(if(HayTvLocalMediaSaf.isRemembered(context,tree!!)) "Klasör okuma izni saklandı." else
                    "Geçici okuma izni; yeniden açtığınızda klasörü seçmeniz gerekebilir.",style=MaterialTheme.typography.bodySmall)
                OutlinedTextField(value=query,onValueChange={query=it.take(128)},label={Text("Dosya veya klasör ara")},
                    singleLine=true,enabled=result!=null&&!opening,modifier=Modifier.fillMaxWidth())
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    listOf(null to "Tümü",HayTvLocalMediaPolicy.Kind.VIDEO to "Video",HayTvLocalMediaPolicy.Kind.AUDIO to "Ses").forEach { (kind,label) ->
                        FilterChip(selected=filter==kind,onClick={filter=kind},label={Text(label)},enabled=!opening)
                    }
                }
                if(message.isNotBlank()) Text(message,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
                when {
                    busy -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    result==null -> Text("Başlamak için klasörü seç.",style=MaterialTheme.typography.bodyMedium)
                    else -> {
                        val indexed = result!!
                        Text("${visible.size} / ${indexed.media.size} medya • ${indexed.scannedDirectories} klasör" +
                            if(indexed.truncated) " • Sınır nedeniyle kısmi liste; daha küçük klasör seç." else "",
                            style=MaterialTheme.typography.bodySmall)
                        if(visible.isEmpty()) Text("Uygun medya bulunamadı.",style=MaterialTheme.typography.bodyMedium)
                    }
                }
                LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                    items(visible,key={it.id}) { item ->
                        OutlinedButton(onClick={
                            val selected=tree ?: return@OutlinedButton
                            if(!mayBrowseHayTvLocalMedia(context) || opening) return@OutlinedButton
                            opening=true;message=""
                            scope.launch {
                                try {
                                    val entry=HayTvLocalMediaSaf.open(context,selected,item)
                                    if(tree==selected && mayBrowseHayTvLocalMedia(context)) latestOpen(entry)
                                } catch(cancel:CancellationException) { throw cancel }
                                catch(_:Exception) { message="Dosya açılamadı. Klasörü yenileyin veya okuma iznini kontrol edin." }
                                finally { opening=false }
                            }
                        },enabled=!busy&&!opening,modifier=Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(item.name,maxLines=1,overflow=TextOverflow.Ellipsis)
                                Text(actionLabel,style=MaterialTheme.typography.labelSmall)
                                Text(listOfNotNull(if(item.kind==HayTvLocalMediaPolicy.Kind.AUDIO) "Ses" else "Video",
                                    item.relativeFolder.takeIf { it.isNotBlank() },item.bytes?.let { "${it/1024L} KB" }).joinToString(" • "),
                                    style=MaterialTheme.typography.bodySmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
        LaunchedEffect(Unit) { runCatching { firstFocus.requestFocus() } }
    }
}
