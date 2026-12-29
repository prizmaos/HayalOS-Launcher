package com.hayalos.launcher

import android.content.Context
import android.net.Uri

/** SAF transport only; actual position/mark/note review and CAS are reused from HayBookLibrary. */
internal object HayBookProtectedProgressStore{
    fun export(c:Context,local:HayBookLibrary.ProgressTransferLocal,includeNotes:Boolean,password:CharArray,uri:Uri,authorized:()->Boolean):Boolean {return runCatching{
        if(uri.scheme!="content"||!authorized()||!HayBookLibrary.progressTransferAllowed(c)||HayBookLibrary.prepareProgressTransfer(c,local.record)!=local)return false
        val snapshot=if(includeNotes)local.snapshot else local.snapshot.copy(notes=emptyList())
        val data=HayBookProtectedProgressCodec.encrypt(snapshot,password)
        if(!authorized()||!HayBookLibrary.progressTransferAllowed(c))return false
        c.contentResolver.openOutputStream(uri,"wt")?.use{it.write(data);it.flush()}?:return false
        val readback=c.contentResolver.openInputStream(uri)?.use(HayBookProtectedProgressCodec::read)?:return false
        authorized()&&HayBookLibrary.progressTransferAllowed(c)&&readback.contentEquals(data)&&HayBookProtectedProgressCodec.decrypt(readback,password)==snapshot
    }.getOrDefault(false)}
    fun read(c:Context,uri:Uri,password:CharArray,authorized:()->Boolean):HayBookProgressTransferPolicy.Snapshot? {return runCatching{
        if(uri.scheme!="content"||!authorized()||!HayBookLibrary.progressTransferAllowed(c))return null
        val data=c.contentResolver.openInputStream(uri)?.use(HayBookProtectedProgressCodec::read)?:return null
        val result=HayBookProtectedProgressCodec.decrypt(data,password)
        result.takeIf{authorized()&&HayBookLibrary.progressTransferAllowed(c)}
    }.getOrNull()}
    fun localDevices(c:Context):List<HayCastPairedDevice> =
        if(!HayBookLibrary.progressTransferAllowed(c)||!HayalSections.enabled(c,"cast"))emptyList()
        else HayTvPhoneRemote.pairedDevices().filter{!it.isRelay&&it.guestMinutes==0&&"media" in it.scopes}
    fun shareLocal(c:Context,local:HayBookLibrary.ProgressTransferLocal,includeNotes:Boolean,password:CharArray,
        target:HayCastPairedDevice,authorized:()->Boolean):Boolean {return runCatching{
        fun permitted()=authorized()&&target in localDevices(c)
        if(!permitted()||HayBookLibrary.prepareProgressTransfer(c,local.record)!=local)return false
        val snapshot=if(includeNotes)local.snapshot else local.snapshot.copy(notes=emptyList())
        val bytes=HayBookProtectedProgressCodec.encrypt(snapshot,password)
        if(!permitted())return false
        val digest=java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(java.util.Locale.ROOT,it.toInt() and 255)}
        val delivered=bytes.inputStream().use{input->
            HayTvPhoneRemote.shareProtectedProgressWithPhone(c,target.id,"HayBook-ilerleme.haysecure",bytes.size.toLong(),digest,input){_,_->
                require(permitted()){"Hedef cihaz veya ana profil izni değişti."}
            }
        }
        // Completed means present in this particular device's existing transfer queue; not downloaded.
        delivered.isFile&&delivered.length()==bytes.size.toLong()
    }.getOrDefault(false)}
    fun received(c:Context):List<HayCastFileTransferStore.FileDetails>{
        if(!HayBookLibrary.progressTransferAllowed(c)||!HayalSections.enabled(c,"cast"))return emptyList()
        return HayTvPhoneRemote.transferFiles().asSequence().filter{it.extension.equals("haysecure",true)}
            .mapNotNull{HayTvPhoneRemote.transferDetails(it.name)}
            .filter{it.direction=="Telefon → TV"&&HayBookProtectedProgressCodec.headerMatches(it.file)}
            .take(30).toList().takeIf{HayBookLibrary.progressTransferAllowed(c)}.orEmpty()
    }
    fun readReceived(c:Context,expected:HayCastFileTransferStore.FileDetails,password:CharArray,authorized:()->Boolean):HayBookProgressTransferPolicy.Snapshot? {return runCatching{
        fun allowed()=authorized()&&HayBookLibrary.progressTransferAllowed(c)&&HayalSections.enabled(c,"cast")
        if(!allowed()||expected.direction!="Telefon → TV"||!expected.file.extension.equals("haysecure",true)||
            expected !in received(c))return null
        val bytes=expected.file.inputStream().use(HayBookProtectedProgressCodec::read)
        if(bytes.size.toLong()!=expected.bytes||!allowed()||expected!=HayTvPhoneRemote.transferDetails(expected.file.name))return null
        HayBookProtectedProgressCodec.decrypt(bytes,password).takeIf{allowed()&&expected==HayTvPhoneRemote.transferDetails(expected.file.name)}
    }.getOrNull()}

    /** Explicit subset; never adds private notes until receiver chooses them. Default keeps local position. */
    fun selected(incoming:HayBookProgressTransferPolicy.Snapshot,marks:Boolean,notes:Boolean)=incoming.copy(
        marks=if(marks)incoming.marks else emptyList(),notes=if(notes)incoming.notes else emptyList())
    fun review(local:HayBookLibrary.ProgressTransferLocal,incoming:HayBookProgressTransferPolicy.Snapshot,marks:Boolean,notes:Boolean,usePosition:Boolean)=
        HayBookLibrary.progressPlan(local,selected(incoming,marks,notes),usePosition)
}
