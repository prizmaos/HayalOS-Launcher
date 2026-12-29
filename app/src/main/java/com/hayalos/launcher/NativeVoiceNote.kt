package com.hayalos.launcher

import android.content.Context
import android.util.AtomicFile
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

internal object NativeVoiceNotePolicy {
    const val MAX_NOTES=30
    const val MAX_CHARS=1000
    fun clean(raw:String):String?=raw.trim().takeIf{
        it.isNotBlank()&&it.length<=MAX_CHARS&&it.none{c->c.isISOControl()&&c!='\n'&&c!='\t'}
    }
}

/** Private local transcript notes; no audio, backend, cloud upload, or Android backup. */
internal object NativeVoiceNoteStore {
    data class Note(val id:String,val text:String,val timestamp:Long)
    private fun owner(c:Context)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN
    private fun file(c:Context)=AtomicFile(File(c.noBackupFilesDir,"hayal_voice_notes_v1.json"))
    private fun readInternal(c:Context):List<Note>?=runCatching{
        val f=file(c)
        if(!f.baseFile.exists()&&!File(f.baseFile.path+".bak").exists())return@runCatching emptyList<Note>()
        val bytes=f.openRead().use{ input->
            val output=java.io.ByteArrayOutputStream()
            val buffer=ByteArray(4096)
            while(true){
                val count=input.read(buffer)
                if(count<0)break
                require(output.size()+count<=192_000)
                output.write(buffer,0,count)
            }
            output.toByteArray()
        }
        val array=JSONArray(bytes.toString(Charsets.UTF_8))
        require(array.length()<=NativeVoiceNotePolicy.MAX_NOTES)
        (0 until array.length()).map{i->
            val row=array.getJSONObject(i)
            val id=UUID.fromString(row.getString("id")).toString()
            val text=NativeVoiceNotePolicy.clean(row.getString("text"))?:error("invalid note")
            val time=row.getLong("timestamp");require(time>0)
            Note(id,text,time)
        }.also{require(it.distinctBy{n->n.id}.size==it.size)}
    }.getOrNull()
    @Synchronized fun read(c:Context):List<Note>?=if(owner(c))readInternal(c) else null
    @Synchronized fun change(c:Context,before:List<Note>,id:String?,raw:String?,now:Long=System.currentTimeMillis()):Boolean {
        if(!owner(c)||now<=0||readInternal(c)!=before)return false
        val next=if(raw==null){
            if(id==null||before.none{it.id==id})return false
            before.filterNot{it.id==id}
        }else{
            val text=NativeVoiceNotePolicy.clean(raw)?:return false
            if(id==null){
                if(before.size>=NativeVoiceNotePolicy.MAX_NOTES)return false
                listOf(Note(UUID.randomUUID().toString(),text,now))+before
            }else{
                if(before.none{it.id==id})return false
                before.map{if(it.id==id)it.copy(text=text,timestamp=now)else it}
            }
        }
        val bytes=JSONArray().apply{next.forEach{put(JSONObject().put("id",it.id).put("text",it.text).put("timestamp",it.timestamp))}}.toString().toByteArray(Charsets.UTF_8)
        if(bytes.size>192_000||!owner(c))return false
        val f=file(c)
        val stream=runCatching{f.startWrite()}.getOrNull()?:return false
        return try{
            stream.write(bytes)
            if(!owner(c)){f.failWrite(stream);false}
            else{f.finishWrite(stream);readInternal(c)==next}
        }catch(e:Exception){runCatching{f.failWrite(stream)};false}
    }
}

@Composable internal fun NativeVoiceNoteEditor(initial:String,onClose:()->Unit){
    val context=LocalContext.current
    val profile=AdvancedPrefs.get(context).profile
    if(profile!=HayalProfile.MAIN){LaunchedEffect(profile){onClose()};return}
    val theme=LocalTheme.current
    var notes by remember{mutableStateOf(NativeVoiceNoteStore.read(context))}
    var selected by remember{mutableStateOf<String?>(null)}
    var draft by remember(initial){mutableStateOf(initial.take(NativeVoiceNotePolicy.MAX_CHARS))}
    var status by remember{mutableStateOf("")}
    var confirmDelete by remember{mutableStateOf(false)}
    var index by remember{mutableIntStateOf(0)}
    val snapshot=notes
    Column(Modifier.fillMaxWidth().heightIn(max=220.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(5.dp)){
        Text("Sesli notlar • yalnızca yazı • bu cihaz",color=homeInk(theme),fontSize=13.sp)
        Text("Mikrofon sesi kaydedilmez. Düzenle ve açıkça kaydet; notlar Android yedeklemesine girmez.",color=homeMuted(theme),fontSize=10.sp)
        if(snapshot==null){Text("Notlar okunamadı; veri değiştirilmeyecek.",color=homeMuted(theme),fontSize=11.sp);return@Column}
        HayalGatedTextField(draft,{draft=it.take(NativeVoiceNotePolicy.MAX_CHARS);confirmDelete=false},Modifier.fillMaxWidth().testTag("native_voice_note_text"),label={Text("Not metni")},singleLine=false)
        Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
            GlassButton("Kaydet",Icons.Rounded.Check,Modifier.weight(1f).testTag("native_voice_note_save")){
                if(NativeVoiceNoteStore.change(context,snapshot,selected,draft)){
                    notes=NativeVoiceNoteStore.read(context);selected=null;draft="";confirmDelete=false;status="Not kaydedildi"
                }else status="Kaydedilemedi • boş not, sınır veya güncel veri değişikliği."
            }
            GlassButton("Yeni not",Icons.Rounded.Add,Modifier.weight(1f)){selected=null;draft="";confirmDelete=false}
            GlassButton("Kapat",Icons.Rounded.Close,Modifier.weight(.7f),onClick=onClose)
        }
        val item=snapshot.getOrNull(index.coerceIn(0,(snapshot.size-1).coerceAtLeast(0)))
        if(item!=null){
            Text("${snapshot.size}/${NativeVoiceNotePolicy.MAX_NOTES} • ${item.text.take(70)}",color=homeMuted(theme),fontSize=11.sp)
            Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
                GlassButton("Not ${index.coerceIn(0,snapshot.lastIndex)+1}",Icons.Rounded.ArrowForward,Modifier.weight(.75f)){index=(index+1)%snapshot.size;confirmDelete=false}
                GlassButton("Düzenle",Icons.Rounded.Edit,Modifier.weight(1f)){selected=item.id;draft=item.text;confirmDelete=false}
                GlassButton(if(confirmDelete)"Silmeyi onayla" else "Sil",Icons.Rounded.Delete,Modifier.weight(1f)){
                    if(!confirmDelete)confirmDelete=true
                    else if(NativeVoiceNoteStore.change(context,snapshot,item.id,null)){
                        notes=NativeVoiceNoteStore.read(context);if(selected==item.id){selected=null;draft=""};index=0;confirmDelete=false;status="Not silindi"
                    }else{confirmDelete=false;status="Silinemedi • veri değişmiş olabilir."}
                }
            }
        }
        if(status.isNotBlank())Text(status,color=theme.hues.a,fontSize=10.sp)
    }
}
