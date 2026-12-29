package com.hayalos.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.net.Uri
import android.util.AtomicFile
import androidx.compose.runtime.mutableIntStateOf
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Locale

/** Private local-only asset registry. All paths are generated from validated SHA-256, not picker names. */
internal object HayalThemeAssetStore {
    private val policy=HayalThemeAssetPolicy
    val revision=mutableIntStateOf(0)
    data class Prepared(val kind:HayalThemeAssetPolicy.Kind,val bytes:ByteArray,val preview:Bitmap?,val typeface:Typeface?)
    data class Record(val theme:String,val slot:String,val kind:HayalThemeAssetPolicy.Kind,val sha:String,val bytes:Long,
                      val provenance:HayalThemeAssetPolicy.Provenance) {
        val name get()="$sha.${kind.ext}"
    }
    private const val INDEX="index-v1.json"
    private const val MAX_INDEX=128*1024
    private val hashPattern=Regex("[a-f0-9]{64}")
    private val filePattern=Regex("[a-f0-9]{64}\\.(png|ttf|otf)")
    private val fontCache=linkedMapOf<String,Typeface>()
    private val iconCache=linkedMapOf<String,Bitmap>()
    private var cachedRecords:List<Record>?=null
    private var cachedPath:String?=null
    fun owner(context:Context)=runCatching{AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&
        context.getSharedPreferences("hayalos_advanced",Context.MODE_PRIVATE).getString("profile","MAIN")=="MAIN"}.getOrDefault(false)
    private fun validTheme(id:String)=Themes.any{it.id==id}
    private fun directory(context:Context)=File(context.noBackupFilesDir,"hayalos_local_theme_assets_v1")
    private fun safeDir(context:Context,create:Boolean=false):File {
        val dir=directory(context)
        if(create&&!dir.exists())require(dir.mkdirs())
        require(!Files.isSymbolicLink(dir.toPath())&&(!dir.exists()||dir.isDirectory)&&
            dir.canonicalFile.parentFile==context.noBackupFilesDir.canonicalFile)
        return dir
    }
    private fun bounded(input:java.io.InputStream,max:Int):ByteArray=input.use{
        val out=ByteArrayOutputStream();val buffer=ByteArray(16*1024)
        while(true){
            val n=it.read(buffer,0,minOf(buffer.size,max-out.size()+1))
            if(n<0)break
            require(n>0&&out.size()+n<=max){"Dosya boyut sınırını aşıyor."}
            out.write(buffer,0,n)
        }
        out.toByteArray()
    }
    private fun read(context:Context):List<Record>?=runCatching{
        val dir=safeDir(context)
        val path=dir.absolutePath
        if(cachedPath==path&&cachedRecords!=null)return@runCatching cachedRecords
        val file=File(dir,INDEX)
        if(!file.exists()&&!File(dir,INDEX+".bak").exists()){
            cachedPath=path;cachedRecords=emptyList();return@runCatching emptyList<Record>()
        }
        require(!Files.isSymbolicLink(file.toPath())&&!Files.isSymbolicLink(File(dir,INDEX+".bak").toPath())&&!Files.isSymbolicLink(File(dir,INDEX+".new").toPath()))
        val raw=bounded(AtomicFile(file).openRead(),MAX_INDEX).toString(Charsets.UTF_8)
        val array=JSONArray(raw);require(array.length()<=policy.MAX_RECORDS)
        val records=(0 until array.length()).map{n->
            val row=array.getJSONObject(n)
            val kind=HayalThemeAssetPolicy.Kind.valueOf(row.getString("kind"))
            val provenance=HayalThemeAssetPolicy.Provenance(row.getString("name"),row.getString("creator"),
                row.getString("source"),HayalThemeAssetPolicy.License.valueOf(row.getString("license")))
            val record=Record(row.getString("theme"),row.getString("slot"),kind,row.getString("sha"),row.getLong("bytes"),provenance)
            require(validTheme(record.theme)&&policy.validSlot(record.slot,kind)&&hashPattern.matches(record.sha)&&
                record.bytes in 1L..(if(kind==HayalThemeAssetPolicy.Kind.PNG)policy.MAX_ICON_BYTES else policy.MAX_FONT_BYTES).toLong()&&
                policy.validProvenance(provenance,kind))
            record
        }
        require(records.map{it.theme to it.slot}.distinct().size==records.size)
        require(records.groupBy{it.name}.values.all{rows->rows.map{it.bytes}.distinct().size==1})
        cachedPath=path;cachedRecords=records
        records
    }.getOrNull()
    private fun write(context:Context,records:List<Record>,stillAuthorized:()->Boolean):Boolean {
        if(!owner(context)||!stillAuthorized()||records.size>policy.MAX_RECORDS)return false
        val dir=safeDir(context,true)
        val data=JSONArray()
        records.forEach{r->data.put(JSONObject().put("theme",r.theme).put("slot",r.slot).put("kind",r.kind.name)
            .put("sha",r.sha).put("bytes",r.bytes).put("name",r.provenance.name).put("creator",r.provenance.creator)
            .put("source",r.provenance.source).put("license",r.provenance.license.name))}
        val bytes=data.toString().toByteArray(Charsets.UTF_8)
        if(bytes.size>MAX_INDEX)return false
        val file=File(dir,INDEX)
        if(Files.isSymbolicLink(file.toPath())||Files.isSymbolicLink(File(dir,INDEX+".bak").toPath())||Files.isSymbolicLink(File(dir,INDEX+".new").toPath()))return false
        val atomic=AtomicFile(file)
        val oldRaw=if(file.exists()||File(dir,INDEX+".bak").exists()) {
            runCatching{bounded(atomic.openRead(),MAX_INDEX)}.getOrNull()?:return false
        }else null
        var output:FileOutputStream?=null
        return try{
            val stream=atomic.startWrite();output=stream;stream.write(bytes)
            if(!owner(context)||!stillAuthorized()){atomic.failWrite(stream);output=null;return false}
            atomic.finishWrite(stream);output=null
            cachedPath=null;cachedRecords=null
            val checked=read(context)==records
            if(checked)revision.intValue++ else {
                // Verify before claiming success; restore the previous exact registry on readback failure.
                runCatching {
                    if(oldRaw==null)atomic.delete() else {
                        val rollback=atomic.startWrite()
                        try{rollback.write(oldRaw);atomic.finishWrite(rollback)}catch(error:Exception){atomic.failWrite(rollback);throw error}
                    }
                }
                cachedPath=null;cachedRecords=null
            }
            checked
        }catch(_:Exception){
            output?.let{atomic.failWrite(it)}
            cachedPath=null;cachedRecords=null
            false
        }
    }
    @Synchronized fun records(context:Context,theme:String):List<Record>?=
        if(owner(context)&&validTheme(theme))read(context)?.filter{it.theme==theme}else null

    /** Local assets never leave private storage. Another theme may reference the same verified font blob. */
    @Synchronized fun fontRecords(context:Context):List<Record>?=
        if(owner(context))read(context)?.filter{it.slot=="font"}else null

    @Synchronized fun copyFont(context:Context,source:Record,destination:String,expectedDestination:Record?,currentOwner:()->Boolean):Boolean=runCatching{
        if(!owner(context)||!currentOwner()||source.slot!="font"||source.theme==destination||!validTheme(destination))return@runCatching false
        val records=read(context)?:return@runCatching false
        if(records.singleOrNull{it.theme==source.theme&&it.slot=="font"}!=source||
            records.singleOrNull{it.theme==destination&&it.slot=="font"}!=expectedDestination)return@runCatching false
        val dir=safeDir(context)
        val verified=verifiedFile(dir,source)?:return@runCatching false
        if(Typeface.Builder(verified).build()==null)return@runCatching false
        val next=records.filterNot{it.theme==destination&&it.slot=="font"}+source.copy(theme=destination)
        if(!owner(context)||!currentOwner()||!write(context,next,currentOwner))return@runCatching false
        prune(dir,next)
        true
    }.getOrDefault(false)

    /** Only reads the SAF selection. Temporary font validation stays in the private cache. */
    fun prepare(context:Context,uri:Uri,slot:String):Prepared {
        require(owner(context)&&slot in policy.slots&&uri.scheme=="content"&&uri.query==null&&uri.fragment==null)
        val mime=context.contentResolver.getType(uri)
        val limit=if(slot=="font")policy.MAX_FONT_BYTES else policy.MAX_ICON_BYTES
        val bytes=context.contentResolver.openInputStream(uri)?.let{bounded(it,limit)}?:error("Dosya okunamadı.")
        require(owner(context))
        if(slot=="font"){
            val kind=policy.font(bytes)?:error("Desteklenmeyen veya bozuk TTF/OTF.")
            require(policy.acceptsMime(kind,mime)){"Yazı tipi MIME türü uyuşmuyor."}
            val temp=File.createTempFile("theme-font-", "."+kind.ext,context.cacheDir)
            val face=try{
                temp.outputStream().use{it.write(bytes)}
                // Platform validation follows the bounded structural SFNT check.
                Typeface.Builder(temp).build()
            }finally{temp.delete()}
            requireNotNull(face){"Android yazı tipini açamadı."}
            return Prepared(kind,bytes,null,face)
        }
        require(policy.acceptsMime(HayalThemeAssetPolicy.Kind.PNG,mime)){"Yalnız PNG ikon kabul edilir."}
        val bounds=policy.png(bytes)?:error("Bozuk veya desteklenmeyen PNG.")
        val bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.size)?:error("PNG çözülemedi.")
        require(bitmap.width==bounds.width&&bitmap.height==bounds.height)
        if(bitmap.width<=0||bitmap.height<=0)error("PNG ölçüsü geçersiz.")
        val out=ByteArrayOutputStream()
        require(bitmap.compress(Bitmap.CompressFormat.PNG,100,out)){"PNG yeniden kodlanamadı."}
        val clean=out.toByteArray()
        require(policy.png(clean)!=null){"PNG güvenli biçimde yeniden kodlanamadı."}
        return Prepared(HayalThemeAssetPolicy.Kind.PNG,clean,bitmap,null)
    }
    private fun verifiedFile(dir:File,record:Record):File?=runCatching{
        val file=File(dir,record.name)
        if(!file.isFile||Files.isSymbolicLink(file.toPath())||file.canonicalFile.parentFile!=dir.canonicalFile||file.length()!=record.bytes)
            return@runCatching null
        val bytes=bounded(file.inputStream(),if(record.kind==HayalThemeAssetPolicy.Kind.PNG)policy.MAX_ICON_BYTES else policy.MAX_FONT_BYTES)
        if(policy.sha256(bytes)!=record.sha)return@runCatching null
        if(record.kind==HayalThemeAssetPolicy.Kind.PNG&&policy.png(bytes)==null)return@runCatching null
        if(record.kind!=HayalThemeAssetPolicy.Kind.PNG&&policy.font(bytes)!=record.kind)return@runCatching null
        file
    }.getOrNull()
    private fun prune(dir:File,records:List<Record>) {
        val keep=records.map{it.name}.toSet()
        runCatching{Files.newDirectoryStream(dir.toPath()).use{entries->
            for(path in entries.asSequence().take(256)){
                val file=path.toFile()
                if(filePattern.matches(file.name)&&file.name !in keep&&file.isFile&&!Files.isSymbolicLink(path)&&file.canonicalFile.parentFile==dir.canonicalFile)
                    file.delete()
            }
        }}
    }
    private fun usage(dir:File):Long {
        if(!dir.exists())return 0L
        var count=0;var size=0L
        Files.newDirectoryStream(dir.toPath()).use{rows->for(path in rows){
            require(++count<=256&&!Files.isSymbolicLink(path))
            val file=path.toFile()
            require(file.isFile&&file.canonicalFile.parentFile==dir.canonicalFile)
            val bytes=file.length()
            require(bytes>=0&&size<=Long.MAX_VALUE-bytes)
            size+=bytes
        }}
        return size
    }
    @Synchronized fun install(context:Context,theme:String,slot:String,prepared:Prepared,provenance:HayalThemeAssetPolicy.Provenance,
        currentOwner:()->Boolean):Boolean=runCatching{
        if(!owner(context)||!currentOwner()||!validTheme(theme)||!policy.validSlot(slot,prepared.kind)||!policy.validProvenance(provenance,prepared.kind))
            return@runCatching false
        val bytes=prepared.bytes
        if(prepared.kind==HayalThemeAssetPolicy.Kind.PNG){if(policy.png(bytes)==null)return@runCatching false}
        else if(policy.font(bytes)!=prepared.kind||prepared.typeface==null)return@runCatching false
        val old=read(context)?:return@runCatching false
        val record=Record(theme,slot,prepared.kind,policy.sha256(bytes),bytes.size.toLong(),provenance)
        val next=old.filterNot{it.theme==theme&&it.slot==slot}+record
        if(next.size>policy.MAX_RECORDS)return@runCatching false
        val dir=safeDir(context,true);val target=File(dir,record.name)
        val existed=target.exists()
        if(existed&&verifiedFile(dir,record)==null)return@runCatching false
        var created=false
        try{
            if(!existed){
                if(usage(dir)+record.bytes+MAX_INDEX>policy.MAX_TOTAL_BYTES)return@runCatching false
                val temp=File.createTempFile(".asset-",".stage",dir)
                try{
                    temp.outputStream().use{out->out.write(bytes);out.fd.sync()}
                    require(temp.length()==record.bytes&&policy.sha256(bounded(temp.inputStream(),bytes.size))==record.sha)
                    if(!owner(context)||!currentOwner())return@runCatching false
                    try{Files.move(temp.toPath(),target.toPath(),StandardCopyOption.ATOMIC_MOVE)}
                    catch(_:java.nio.file.AtomicMoveNotSupportedException){Files.move(temp.toPath(),target.toPath())}
                    created=true
                }finally{if(temp.exists())temp.delete()}
            }
            if(verifiedFile(dir,record)==null||!owner(context)||!currentOwner()||!write(context,next,currentOwner))return@runCatching false
            prune(dir,next)
            true
        }finally{
            // Remove only our unreferenced new blob, never pre-existing content.
            if(created&&read(context)?.none{it.name==record.name}==true&&verifiedFile(dir,record)!=null)target.delete()
        }
    }.getOrDefault(false)
    @Synchronized fun remove(context:Context,expected:Record,currentOwner:()->Boolean):Boolean=runCatching{
        if(!owner(context)||!currentOwner())return@runCatching false
        val old=read(context)?:return@runCatching false
        if(old.singleOrNull{it.theme==expected.theme&&it.slot==expected.slot}!=expected)return@runCatching false
        val next=old.filterNot{it==expected}
        if(!currentOwner()||!write(context,next,currentOwner))return@runCatching false
        prune(safeDir(context),next)
        true
    }.getOrDefault(false)
    @Synchronized fun font(context:Context,theme:String):Typeface?=runCatching{
        if(!owner(context))return@runCatching null
        val record=read(context)?.singleOrNull{it.theme==theme&&it.slot=="font"}?:return@runCatching null
        fontCache[record.sha]?.let{return@runCatching it}
        val file=verifiedFile(safeDir(context),record)?:return@runCatching null
        val face=Typeface.Builder(file).build()?:return@runCatching null
        fontCache[record.sha]=face;while(fontCache.size>8)fontCache.remove(fontCache.keys.first())
        face
    }.getOrNull()
    @Synchronized fun icon(context:Context,theme:String,rawSlot:String):Bitmap?=runCatching{
        if(!owner(context))return@runCatching null
        val slot=policy.canonicalSlot(rawSlot)?:return@runCatching null
        val record=read(context)?.singleOrNull{it.theme==theme&&it.slot==slot&&it.kind==HayalThemeAssetPolicy.Kind.PNG}?:return@runCatching null
        iconCache[record.sha]?.let{return@runCatching it}
        val file=verifiedFile(safeDir(context),record)?:return@runCatching null
        val bitmap=BitmapFactory.decodeFile(file.path)?.takeIf{it.width in policy.MIN_ICON..policy.MAX_ICON&&it.height in policy.MIN_ICON..policy.MAX_ICON}
            ?:return@runCatching null
        iconCache[record.sha]=bitmap;while(iconCache.size>16)iconCache.remove(iconCache.keys.first())
        bitmap
    }.getOrNull()
}
