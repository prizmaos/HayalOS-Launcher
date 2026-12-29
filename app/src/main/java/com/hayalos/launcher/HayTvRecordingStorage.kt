package com.hayalos.launcher

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object HayTvRecordingStorage {
    private fun safe(value:String)=value.replace(Regex("[^\\p{L}\\p{N} ._-]"),"_").trim('.',' ').take(80).ifBlank{"Bilinmiyor"}
    fun root(context:Context)=File(context.filesDir,"haytv_recordings")
    fun validId(id:String)=id.matches(Regex("haytv-dvr-[0-9a-fA-F-]{36}"))
    fun folder(context:Context,id:String,title:String,meta:HayRecordingMeta):File{
        require(validId(id))
        val date=SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).format(Date())
        val parts=when(meta.kind){
            "movie"->listOf("Filmler",safe(title))
            "episode"->listOf("Diziler",safe(meta.series.ifBlank{title}),"Sezon "+safe(meta.season),safe(meta.episode.ifBlank{title}))
            else->listOf("TV",safe(meta.channel.ifBlank{title}),safe(title))
        }
        return (parts+date+id).fold(root(context)){dir,part->File(dir,part)}
    }
    fun find(context:Context,id:String):File?=if(!validId(id))null else root(context).walkTopDown().maxDepth(8).firstOrNull{it.isDirectory&&it.name==id}
    private fun mime(file:File)=when(file.extension.lowercase(Locale.ROOT)){
        "m3u8"->"application/vnd.apple.mpegurl";"ts"->"video/mp2t";"mp4"->"video/mp4";"mkv"->"video/x-matroska"
        "mov"->"video/quicktime";"webm"->"video/webm";"json"->"application/json";else->"text/plain"
    }
    private fun completedFiles(local:File):List<File>{
        require(File(local,"title.txt").isFile){"Kayıt tamamlanmadı."}
        val all=local.listFiles()?:error("Yerel kayıt okunamadı.")
        require(all.size in 1..HayalSafVerification.MAX_CHILDREN&&all.all{it.isFile&&it.canonicalFile.parentFile==local.canonicalFile})
        return all.sortedWith(compareBy<File>{it.name=="title.txt"}.thenBy{it.extension=="m3u8"}.thenBy{it.name})
    }
    suspend fun copyToTree(ctx:Context,address:String,id:String)=withContext(Dispatchers.IO){
        if(address.isBlank())return@withContext
        if(address.startsWith(HayTvWebDavRecording.PREFIX)){
            HayTvWebDavRecording.copy(ctx,address,id)
            return@withContext
        }
        if(address.startsWith(HayTvDriveRecording.PREFIX)){
            HayTvDriveRecording.copy(ctx,address.removePrefix(HayTvDriveRecording.PREFIX),id)
            return@withContext
        }
        val target=HayalSafTarget.open(ctx,address)
        val local=find(ctx,id)?:error("Yerel kayıt bulunamadı.")
        val files=completedFiles(local)
        require(local.canonicalFile.toPath().startsWith(root(ctx).canonicalFile.toPath()))
        val parts=local.relativeTo(root(ctx)).invariantSeparatorsPath.split("/")
        var dest=target.directory(target.root,"HayalOS Kayıtlar")
        parts.dropLast(1).forEach{coroutineContext.ensureActive();dest=target.directory(dest,it)}
        val parent=dest
        val before=target.children(parent)
        val existing=HayalSafVerification.named(before,id,HayalSafVerification.DIRECTORY)
        val jobContext=coroutineContext
        var lastCheck=Long.MIN_VALUE
        fun checkpoint(){
            jobContext.ensureActive()
            val now=android.os.SystemClock.elapsedRealtime()
            if(lastCheck==Long.MIN_VALUE||now-lastCheck>=2000L){target.checkGrant();lastCheck=now}
        }
        fun verify(file:File,doc:Uri,localDigest:HayalSafVerification.Digest?=null,sizeAtCopy:Long?=null,modifiedAtCopy:Long?=null){
            checkpoint();target.checkGrant()
            val info=target.info(doc)
            require(info.name==file.name&&info.mime!=HayalSafVerification.DIRECTORY&&
                (info.flags and DocumentsContract.Document.FLAG_VIRTUAL_DOCUMENT)==0)
            val size=sizeAtCopy?:file.length()
            val modified=modifiedAtCopy?:file.lastModified()
            require(file.length()==size&&file.lastModified()==modified)
            val expected=localDigest?:file.inputStream().use{HayalSafVerification.digest(it,size,checkpoint=::checkpoint)}
            require(expected.bytes==size)
            val readback=target.input(doc).use{HayalSafVerification.digest(it,size,checkpoint=::checkpoint)}
            require(HayalSafVerification.matches(expected,readback)&&file.length()==size&&file.lastModified()==modified){"Kayıt kopyası doğrulanamadı."}
        }
        if(existing!=null){
            val leaf=target.uri(existing.id)
            val remote=target.children(leaf)
            require(remote.size==files.size&&remote.map{it.name}.toSet()==files.map{it.name}.toSet()){"Hedefte tamamlanmamış veya farklı kayıt var. Yerel kayıt korundu."}
            files.forEach{file->
                val child=HayalSafVerification.named(remote,file.name)?:error("Hedef kayıt eksik.")
                require(child.mime!=HayalSafVerification.DIRECTORY)
                verify(file,target.uri(child.id))
            }
            require(target.children(leaf).toSet()==remote.toSet()){"Hedef dosya listesi değişti."}
            target.checkGrant()
            return@withContext
        }
        val leaf=target.create(parent,id,HayalSafVerification.DIRECTORY,before)
        val owned=ArrayList<Pair<Uri,String>>()
        try{
            val known=target.children(leaf).toMutableList()
            require(known.isEmpty()){"Yeni klasör boş değil."}
            for(file in files){
                checkpoint()
                val size=file.length();val modified=file.lastModified()
                val output=target.create(leaf,file.name,mime(file),known)
                val info=target.info(output)
                owned.add(output to file.name)
                known.add(HayalSafVerification.Child(info.id,info.name,info.mime))
                val digest=target.output(output).use{out->file.inputStream().use{input->
                    HayalSafVerification.digest(input,size,out,::checkpoint)
                }}
                require(file.length()==size&&file.lastModified()==modified){"Yerel kayıt değişti."}
                verify(file,output,digest,size,modified)
            }
            val actual=target.children(leaf)
            require(actual.map{it.id to it.name}.toSet()==known.map{it.id to it.name}.toSet()){"Hedef dosya listesi değişti."}
        }catch(error:Throwable){
            // Delete only IDs this attempt created and that remain in its exact parent. Do not
            // remove a pre-existing file, shared parent, nonempty leaf, or the local source.
            withContext(kotlinx.coroutines.NonCancellable+Dispatchers.IO){
                owned.asReversed().forEach{(doc,name)->target.deleteOwned(leaf,doc,name)}
                target.deleteOwned(parent,leaf,id,emptyDirectory=true)
            }
            throw error
        }
    }
}
