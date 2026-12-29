package com.hayalos.launcher

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Properties

/** Private, bounded transfer events. No file names, paths, content, raw owner IDs or credentials. */
internal class HayCastTransferHistory(private val directory: File) {
    data class Event(val id: String, val state: String, val category: String, val bytes: Long, val outgoing: Boolean, val at: Long)
    private data class Record(val ownerHash: String, val event: Event)
    private val states=setOf("stored","deleted","browser_received","picker_written")
    private val categories=HayCastStorageCategory.entries.map{it.folder}.toSet()
    private val idPattern=Regex("[a-f0-9]{32}")
    private val hashPattern=Regex("[a-f0-9]{64}")
    private val target=File(directory,"transfer-history.properties")
    private val maxRows=120
    private val maxAge=14L*86400000L

    @Synchronized
    fun events(owner: String, now: Long = System.currentTimeMillis()): List<Event> {
        if(owner.isBlank()||owner.length>128)return emptyList()
        val hash=hashOwner(owner)
        return load(now).filter{it.ownerHash==hash}.map{it.event}
    }

    @Synchronized
    fun record(owner: String, event: Event, now: Long = System.currentTimeMillis()): Boolean {
        if(owner.isBlank()||owner.length>128||!validEvent(event,now)||!safeDirectory()||Files.isSymbolicLink(target.toPath()))return false
        val hash=hashOwner(owner)
        val records=(listOf(Record(hash,event))+load(now).filterNot{it.ownerHash==hash&&it.event.id==event.id&&it.event.state==event.state})
            .sortedByDescending{it.event.at}.take(maxRows)
        val props=Properties().apply{
            setProperty("version","1");setProperty("count",records.size.toString())
            records.forEachIndexed{i,row->
                val prefix="$i."
                setProperty(prefix+"ownerHash",row.ownerHash)
                setProperty(prefix+"id",row.event.id);setProperty(prefix+"state",row.event.state)
                setProperty(prefix+"category",row.event.category);setProperty(prefix+"bytes",row.event.bytes.toString())
                setProperty(prefix+"outgoing",row.event.outgoing.toString());setProperty(prefix+"at",row.event.at.toString())
            }
        }
        return runCatching{
            val temp=Files.createTempFile(directory.toPath(),"transfer-history-",".tmp").toFile()
            try{
                FileOutputStream(temp).use{output->props.store(output,"HayCast private transfer events");output.fd.sync()}
                check(!Files.isSymbolicLink(target.toPath()))
                Files.move(temp.toPath(),target.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING)
                true
            }finally{temp.delete()}
        }.getOrDefault(false)
    }

    private fun load(now:Long):List<Record> = runCatching{
        if(!safeDirectory()||!target.isFile||Files.isSymbolicLink(target.toPath())||target.canonicalFile.parentFile!=directory.canonicalFile||target.length() !in 1L..131072L)return emptyList()
        val props=Properties().apply{target.inputStream().use{load(it)}}
        if(props.getProperty("version")!="1")return emptyList()
        val count=props.getProperty("count").toIntOrNull()?.takeIf{it in 0..maxRows}?:return emptyList()
        (0 until count).mapNotNull{i->
            val prefix="$i."
            val hash=props.getProperty(prefix+"ownerHash").orEmpty()
            if(!hashPattern.matches(hash))return@mapNotNull null
            val direction=props.getProperty(prefix+"outgoing")
            if(direction!="true"&&direction!="false")return@mapNotNull null
            val bytes=props.getProperty(prefix+"bytes")?.toLongOrNull()?:return@mapNotNull null
            val at=props.getProperty(prefix+"at")?.toLongOrNull()?:return@mapNotNull null
            val event=Event(props.getProperty(prefix+"id").orEmpty(),props.getProperty(prefix+"state").orEmpty(),
                props.getProperty(prefix+"category").orEmpty(),bytes,direction=="true",at)
            if(validEvent(event,now))Record(hash,event)else null
        }.distinctBy{Triple(it.ownerHash,it.event.id,it.event.state)}.sortedByDescending{it.event.at}
    }.getOrDefault(emptyList())

    private fun safeDirectory():Boolean=runCatching{directory.isDirectory&&!Files.isSymbolicLink(directory.toPath())}.getOrDefault(false)
    private fun validEvent(event:Event,now:Long):Boolean=idPattern.matches(event.id)&&event.state in states&&event.category in categories&&
        event.bytes in 1L..HayCastFileTransferStore.DEFAULT_MAX_FILE_BYTES&&event.at>0&&event.at<=now&&now-event.at<=maxAge
    private fun hashOwner(owner:String):String=MessageDigest.getInstance("SHA-256").digest(owner.toByteArray(Charsets.UTF_8))
        .joinToString(""){"%02x".format(it.toInt() and 0xff)}
}
