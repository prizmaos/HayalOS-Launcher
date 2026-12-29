package com.hayalos.launcher

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.io.FileNotFoundException
import java.util.UUID

/** No-backup private storage; all mutations require a fresh owner and exact reviewed snapshot. */
internal object HayBookReadAloudHistory {
    private fun owner(context:Context,current:()->Boolean):Boolean =
        current()&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&HayalSections.enabled(context,"book")
    private fun path(context:Context)=File(context.noBackupFilesDir,"haybook-practice-summary-v1")
    private fun read(context:Context):List<HayBookReadAloudHistoryPolicy.Record>?{
        val file=path(context)
        return try{
            val bytes=AtomicFile(file).openRead().use{input->
                val out=java.io.ByteArrayOutputStream()
                val buffer=ByteArray(512)
                while(true){
                    val count=input.read(buffer)
                    if(count<0)break
                    if(count==0||out.size()+count>HayBookReadAloudHistoryPolicy.MAX_BYTES)return null
                    out.write(buffer,0,count)
                }
                out.toByteArray()
            }
            if(bytes.any{(it.toInt() and 255)>127})return null
            HayBookReadAloudHistoryPolicy.decode(String(bytes,Charsets.US_ASCII))
        }catch(_:FileNotFoundException){
            if(file.exists()||File(file.path+".bak").exists()||File(file.path+".new").exists())null else emptyList()
        }catch(_:Exception){null}
    }
    @Synchronized fun snapshot(context:Context,current:()->Boolean):List<HayBookReadAloudHistoryPolicy.Record>?{
        if(!owner(context,current))return null
        val rows=read(context)?:return null
        return rows.takeIf{owner(context,current)}
    }
    private fun write(context:Context,expected:List<HayBookReadAloudHistoryPolicy.Record>,
                      next:List<HayBookReadAloudHistoryPolicy.Record>,current:()->Boolean):Boolean{
        val encoded=HayBookReadAloudHistoryPolicy.encode(next)?:return false
        if(!owner(context,current)||read(context)!=expected)return false
        val atomic=AtomicFile(path(context))
        val stream=try{atomic.startWrite()}catch(_:Exception){return false}
        try{
            stream.write(encoded.toByteArray(Charsets.US_ASCII))
            if(!owner(context,current)){
                atomic.failWrite(stream)
                return false
            }
            atomic.finishWrite(stream)
        }catch(_:Exception){
            runCatching{atomic.failWrite(stream)}
            return false
        }
        // Do not present a successful save unless exact content can be read back.
        return read(context)==next
    }
    @Synchronized fun save(context:Context,expected:List<HayBookReadAloudHistoryPolicy.Record>,
                           result:HayBookReadAloudPolicy.Result,current:()->Boolean):Boolean{
        if(!owner(context,current))return false
        val row=HayBookReadAloudHistoryPolicy.Record(UUID.randomUUID().toString(),System.currentTimeMillis(),result)
        val next=HayBookReadAloudHistoryPolicy.add(expected,row)?:return false
        return write(context,expected,next,current)
    }
    @Synchronized fun delete(context:Context,expected:List<HayBookReadAloudHistoryPolicy.Record>,
                             id:String,current:()->Boolean):Boolean{
        if(!owner(context,current))return false
        val next=HayBookReadAloudHistoryPolicy.remove(expected,id)?:return false
        return write(context,expected,next,current)
    }
}
