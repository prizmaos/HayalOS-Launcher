package com.hayalos.launcher

import android.content.Context
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.Semaphore

/** No raw paths, contents or credentials leave this helper; callers enforce an independent resume grant. */
internal object HayCastLocalResumeBridge {
    data class Identity(val transferId:String,val digest:String,val key:String,val file:File,val bytes:Long,val modified:Long){
        fun unchanged()=runCatching{file.isFile&&file.canRead()&&file.canonicalFile==file&&file.length()==bytes&&file.lastModified()==modified}.getOrDefault(false)
    }
    data class PhoneRead(val revision:String,val position:HayCastLocalResumePolicy.Position?)
    private val gate=Semaphore(1,true)
    private val media=setOf("mp4","m4v","mkv","webm","mov","avi","ts","mpeg","mpg","mp3","m4a","aac","ogg","opus","wav","flac")
    /** Actual streaming SHA-256; no whole-file buffer or external request. Explicit one-at-a-time work. */
    fun verify(file:File,detail:HayCastFileTransferStore.FileDetails,expected:String?,authorized:()->Boolean):Identity?{
        if(!authorized()||!gate.tryAcquire())return null
        return try{
            if(expected!=null&&!expected.matches(Regex("[a-f0-9]{64}")))return null
            val canonical=file.canonicalFile
            val id=file.name.substringBefore('-')
            if(!id.matches(Regex("[a-f0-9]{32}"))||canonical!=file.absoluteFile||detail.file.canonicalFile!=canonical||
                !canonical.isFile||!canonical.canRead()||canonical.extension.lowercase(Locale.ROOT) !in media||
                canonical.length() !in 1..HayCastLocalResumePolicy.MAX_BYTES||canonical.length()!=detail.bytes||
                canonical.lastModified()<=0)return null
            val size=canonical.length();val modified=canonical.lastModified()
            val hash=MessageDigest.getInstance("SHA-256")
            var total=0L;var lastCheck=0L
            canonical.inputStream().buffered(64*1024).use{input->
                val buffer=ByteArray(64*1024)
                try{
                    while(true){
                        if(total-lastCheck>=2L*1024*1024){if(!authorized())return null;lastCheck=total}
                        val n=input.read(buffer);if(n<0)break
                        total+=n
                        if(total>size||total>HayCastLocalResumePolicy.MAX_BYTES)return null
                        hash.update(buffer,0,n)
                    }
                }finally{buffer.fill(0)}
            }
            if(total!=size||canonical.length()!=size||canonical.lastModified()!=modified||!authorized())return null
            val digest=hash.digest().joinToString(""){"%02x".format(it.toInt() and 255)}
            if((expected!=null&&digest!=expected)||(detail.verifiedSha256!=null&&detail.verifiedSha256!=digest))return null
            val key=HayCastLocalResumePolicy.key(id,digest)?:return null
            Identity(id,digest,key,canonical,size,modified)
        }catch(_:Exception){null}finally{gate.release()}
    }

    private fun localAllowed(context:Context,file:File):Boolean=AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&
        "haycast-received|haycast_file:${file.name}" !in context.getSharedPreferences("haytv_player",Context.MODE_PRIVATE).getStringSet("locked_channels",emptySet()).orEmpty()
    private fun pairedIdentity(context:Context,store:HayCastFileTransferStore,owner:String,id:String,digest:String,
        authorized:()->Boolean):Identity?{
        if(owner.isBlank()||HayCastLocalResumePolicy.key(id,digest)==null||!authorized()||!store.ownedBy(id,owner))return null
        val file=store.completedFileById(id)?:return null
        val detail=store.details(file.name)?:return null
        if(!localAllowed(context,file))return null
        val result=verify(file,detail,digest){authorized()&&store.ownedBy(id,owner)&&localAllowed(context,file)}?:return null
        return result.takeIf{authorized()&&store.ownedBy(id,owner)&&localAllowed(context,file)&&it.unchanged()&&runCatching{store.completedFileById(id)?.canonicalFile==it.file}.getOrDefault(false)}
    }

    /** Require fresh independently approved local device resume scope AND same existing media owner.
     * The caller runs this on an IO/server worker, rechecks grant before emitting any response.
     */
    fun readPhone(context:Context,transfer:HayCastFileTransferStore,owner:String,id:String,digest:String,authorized:()->Boolean):PhoneRead?{
        val store=HayCastLocalResumeStore(context)
        if(!store.enabled())return null
        val identity=pairedIdentity(context,transfer,owner,id,digest){authorized()&&store.enabled()}?:return null
        val row=store.read(identity.key)?:return null
        return PhoneRead(row.revision,row.tv).takeIf{authorized()&&store.enabled()&&transfer.ownedBy(id,owner)&&localAllowed(context,identity.file)&&identity.unchanged()}
    }

    /** Phone submits an explicit proposal, never a direct seek or autoplay. */
    fun submitPhone(context:Context,transfer:HayCastFileTransferStore,owner:String,id:String,digest:String,
        revision:String,positionMs:Long,durationMs:Long,authorized:()->Boolean,
        commitGuard:((()->Boolean)->Boolean)={it()}):Boolean{
        val store=HayCastLocalResumeStore(context)
        val position=HayCastLocalResumePolicy.position(positionMs,durationMs)?:return false
        if(!store.enabled())return false
        val identity=pairedIdentity(context,transfer,owner,id,digest){authorized()&&store.enabled()}?:return false
        return commitGuard {
            if(!authorized())false else store.submitPhone(identity.key,revision,position){
                authorized()&&store.enabled()&&transfer.ownedBy(id,owner)&&localAllowed(context,identity.file)&&identity.unchanged()
            }
        }
    }
}
