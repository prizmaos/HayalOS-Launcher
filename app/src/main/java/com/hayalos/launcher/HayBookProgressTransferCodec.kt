package com.hayalos.launcher

import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

internal object HayBookProgressTransferCodec{
    private const val FORMAT="HAYBOOK_PROGRESS_V1"
    private fun keys(j:JSONObject)=j.keys().asSequence().toSet()
    private fun pos(p:HayBookPosition)=JSONObject().put("p",p.page).put("o",p.offset).put("a",p.audio)
    private fun readPosition(j:JSONObject):HayBookPosition{
        require(keys(j)==setOf("p","o","a"))
        val audio=j.get("a")
        require(audio is Int||audio is Long)
        return HayBookPosition(j.get("p") as Int,j.get("o") as Int,(audio as Number).toLong())
    }
    private fun note(n:HayBookNote)=JSONObject().put("p",n.page).put("o",n.offset).put("t",n.text)
    private fun readNote(j:JSONObject):HayBookNote {
        require(keys(j)==setOf("p","o","t"))
        return HayBookNote(j.get("p") as Int,j.get("o") as Int,j.get("t") as String)
    }
    fun marks(array:JSONArray):List<HayBookPosition>{
        require(array.length()<=HayBookProgressTransferPolicy.MAX_MARKS)
        return (0 until array.length()).map{readPosition(array.getJSONObject(it))}
    }
    fun notes(array:JSONArray):List<HayBookNote>{
        require(array.length()<=HayBookProgressTransferPolicy.MAX_NOTES)
        return (0 until array.length()).map{readNote(array.getJSONObject(it))}
    }
    fun encodeMarks(values:List<HayBookPosition>)=JSONArray().apply{values.forEach{put(pos(it))}}.toString()
    fun encodeNotes(values:List<HayBookNote>)=JSONArray().apply{values.forEach{put(note(it))}}.toString()
    fun encode(s:HayBookProgressTransferPolicy.Snapshot):ByteArray{
        require(HayBookProgressTransferPolicy.valid(s))
        val result=JSONObject().put("format",FORMAT).put("digest",s.digest).put("total",s.total)
            .put("position",pos(s.position)).put("marks",JSONArray(encodeMarks(s.marks))).put("notes",JSONArray(encodeNotes(s.notes)))
            .toString().toByteArray(Charsets.UTF_8)
        require(result.size<=HayBookProgressTransferPolicy.MAX_BYTES)
        return result
    }
    fun decode(bytes:ByteArray):HayBookProgressTransferPolicy.Snapshot{
        require(bytes.isNotEmpty()&&bytes.size<=HayBookProgressTransferPolicy.MAX_BYTES)
        val str=Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
        val j=JSONObject(str)
        require(keys(j)==setOf("format","digest","total","position","marks","notes")&&j.getString("format")==FORMAT)
        val result=HayBookProgressTransferPolicy.Snapshot(j.get("digest") as String,j.get("total") as Int,
            readPosition(j.getJSONObject("position")),marks(j.getJSONArray("marks")),notes(j.getJSONArray("notes")))
        require(HayBookProgressTransferPolicy.valid(result))
        return result
    }
    fun read(input:InputStream):ByteArray{
        val out=ByteArrayOutputStream()
        val buf=ByteArray(8192)
        while(true){
            val count=input.read(buf,0,minOf(buf.size,HayBookProgressTransferPolicy.MAX_BYTES+1-out.size()))
            if(count<0)return out.toByteArray()
            require(count>0)
            out.write(buf,0,count)
            require(out.size()<=HayBookProgressTransferPolicy.MAX_BYTES)
        }
    }
}
