package com.hayalos.launcher

import android.content.Context
import android.util.AtomicFile
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

internal object HayBookQuestionPolicy {
    const val MAX=500
    const val GROUP="Kendi Testlerim"
    data class Draft(val exam:String="",val section:String="Genel",val stem:String="",val options:List<String> = listOf("","","",""),val correct:Int=0,val note:String="")
    fun normalized(draft:Draft):Draft? {
        val d=draft.copy(exam=draft.exam.trim(),section=draft.section.trim(),stem=draft.stem.trim(),
            options=draft.options.map{it.trim()},note=draft.note.trim())
        if(d.exam.length !in 1..80 || d.section.length !in 1..80 || d.stem.length !in 1..2000 ||
            d.options.size !in 2..6 || d.correct !in d.options.indices || d.options.any{it.isBlank()||it.length>500} ||
            d.options.map{it.lowercase(java.util.Locale("tr","TR"))}.distinct().size!=d.options.size || d.note.length>1000)return null
        return d
    }
    fun from(q:HayExamQuestion)=Draft(q.exam,q.section,q.stem,q.options,q.correct,q.note)
    fun question(id:String,draft:Draft):HayExamQuestion?{
        if(!id.startsWith("custom-") || runCatching{UUID.fromString(id.removePrefix("custom-")).toString()}.getOrNull()!=id.removePrefix("custom-"))return null
        val d=normalized(draft)?:return null
        return HayExamQuestion(id,GROUP,d.exam,d.section,d.stem,d.options,d.correct,d.note,"HayBook • Kendi sorum")
    }
    /** An edit gets a new ID so a restored old in-progress exam can never score changed content. */
    fun change(rows:List<HayExamQuestion>,expected:HayExamQuestion?,new:HayExamQuestion):List<HayExamQuestion>? {
        if(rows.size>MAX || rows.any{it.id==new.id} || (expected==null && rows.size>=MAX))return null
        if(expected==null)return rows+new
        val index=rows.indexOf(expected);if(index<0)return null
        return rows.toMutableList().apply{this[index]=new}
    }
}

internal object HayBookCustomQuestions {
    private const val MAX_BYTES=2_000_000
    fun allowed(c:Context)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN
    private fun file(c:Context)=AtomicFile(File(c.filesDir,"haybook_authored_questions_v1.json"))
    private fun loadStrict(c:Context):List<HayExamQuestion>{
        val f=file(c)
        if(!f.baseFile.exists()&&!File(f.baseFile.path+".bak").exists())return emptyList()
        val raw=f.openRead().use{input->
            val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(4096)
            while(true){val n=input.read(buffer);if(n<0)break;require(out.size()+n<=MAX_BYTES);out.write(buffer,0,n)}
            out.toString("UTF-8")
        }
        val array=JSONArray(raw);require(array.length()<=HayBookQuestionPolicy.MAX)
        val rows=(0 until array.length()).map{i->
            val o=array.getJSONObject(i);val options=o.getJSONArray("options")
            require(options.length() in 2..6)
            val d=HayBookQuestionPolicy.Draft(o.getString("exam"),o.getString("section"),o.getString("stem"),
                (0 until options.length()).map{options.getString(it)},o.getInt("correct"),o.optString("note"))
            requireNotNull(HayBookQuestionPolicy.question(o.getString("id"),d))
        }
        require(rows.map{it.id}.distinct().size==rows.size)
        return rows
    }
    @Synchronized fun load(c:Context):List<HayExamQuestion>{
        if(!allowed(c))return emptyList()
        return runCatching{loadStrict(c)}.getOrDefault(emptyList()).takeIf{allowed(c)}.orEmpty()
    }
    private fun write(c:Context,rows:List<HayExamQuestion>):Boolean=runCatching{
        require(allowed(c)&&rows.size<=HayBookQuestionPolicy.MAX)
        val raw=JSONArray().apply{rows.forEach{q->put(JSONObject().put("id",q.id).put("exam",q.exam).put("section",q.section)
            .put("stem",q.stem).put("options",JSONArray(q.options)).put("correct",q.correct).put("note",q.note))}}.toString().toByteArray(Charsets.UTF_8)
        require(raw.size<=MAX_BYTES&&allowed(c))
        val f=file(c);val stream=f.startWrite()
        try{stream.write(raw);f.finishWrite(stream)}catch(e:Exception){f.failWrite(stream);throw e}
        true
    }.getOrDefault(false)
    @Synchronized fun save(c:Context,expected:HayExamQuestion?,draft:HayBookQuestionPolicy.Draft):Boolean=runCatching{
        require(allowed(c))
        val current=loadStrict(c)
        val normalized=requireNotNull(HayBookQuestionPolicy.normalized(draft))
        if(expected!=null&&expected in current&&HayBookQuestionPolicy.from(expected)==normalized)return@runCatching true
        val q=requireNotNull(HayBookQuestionPolicy.question("custom-"+UUID.randomUUID().toString(),normalized))
        val next=requireNotNull(HayBookQuestionPolicy.change(current,expected,q))
        write(c,next)
    }.getOrDefault(false)
    @Synchronized fun delete(c:Context,expected:HayExamQuestion):Boolean=runCatching{
        require(allowed(c))
        val rows=loadStrict(c);require(expected in rows)
        write(c,rows.filterNot{it.id==expected.id})
    }.getOrDefault(false)
    @Synchronized fun export(c:Context,uri:Uri):Boolean=runCatching{
        require(allowed(c))
        val rows=loadStrict(c)
        require(rows.isNotEmpty()&&allowed(c))
        val output=JSONArray().apply{rows.forEach{q->
            put(JSONObject().put("id",q.id).put("group",q.group).put("exam",q.exam).put("section",q.section)
                .put("stem",q.stem).put("options",JSONArray(q.options)).put("correct",q.correct).put("note",q.note).put("source",q.source))
        }}.toString(2).toByteArray(Charsets.UTF_8)
        require(output.size<=MAX_BYTES&&allowed(c))
        c.contentResolver.openOutputStream(uri,"w")?.use{it.write(output)}?:error("Dosya açılamadı.")
        true
    }.getOrDefault(false)

}

@Composable
internal fun HayBookQuestionEditor(context:Context,onChanged:()->Unit){
    val palette=LocalHayBookPalette.current
    val scope=rememberCoroutineScope()
    var rows by remember{mutableStateOf<List<HayExamQuestion>>(emptyList())}
    var revision by remember{mutableIntStateOf(0)}
    var page by remember{mutableIntStateOf(0)}
    var editing by remember{mutableStateOf<HayExamQuestion?>(null)}
    var draft by remember{mutableStateOf(HayBookQuestionPolicy.Draft())}
    var pendingDelete by remember{mutableStateOf<HayExamQuestion?>(null)}
    var busy by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    val allowed=HayBookCustomQuestions.allowed(context)
    val exportPicker=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->
        if(uri!=null&&HayBookCustomQuestions.allowed(context)&&!busy){
            busy=true
            scope.launch{
                val ok=withContext(Dispatchers.IO){HayBookCustomQuestions.export(context,uri)}
                busy=false;message=if(ok)"Kendi soruların JSON dosyasına kaydedildi." else "Dosya oluşturulamadı."
            }
        }
    }
    LaunchedEffect(allowed,revision){
        if(!allowed){rows=emptyList();editing=null;draft=HayBookQuestionPolicy.Draft();pendingDelete=null;return@LaunchedEffect}
        val value=withContext(Dispatchers.IO){HayBookCustomQuestions.load(context)}
        if(HayBookCustomQuestions.allowed(context)){rows=value;page=page.coerceIn(0,(value.size-1).coerceAtLeast(0)/6)}
    }
    if(!allowed){Text("Soru düzenleme yalnız ana kullanıcı içindir.",color=palette.muted);return}
    BookPanel(Modifier.fillMaxWidth()){
        Text("Kendi Testlerim • ${rows.size}/${HayBookQuestionPolicy.MAX}",color=palette.accent,fontSize=17.sp)
        Text("Kendi sorularını oluştur; bölüm ve test adıyla düzenle. Resmî ve içe aktarılan bankalar değişmez.",color=palette.muted,fontSize=11.sp)
        if(rows.isNotEmpty())BookKey("Kendi testlerini JSON dışa aktar",Icons.Rounded.Save,Modifier.fillMaxWidth()){
            if(!busy&&HayBookCustomQuestions.allowed(context))exportPicker.launch("HayBook-Kendi-Testlerim.json")
        }
        rows.drop(page*6).take(6).forEach{q->
            Text("${q.exam} / ${q.section} • ${q.stem}",color=palette.ink,fontSize=12.sp,maxLines=2)
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                BookKey("Düzenle",Icons.Rounded.Edit,Modifier.weight(1f)){if(!busy){editing=q;draft=HayBookQuestionPolicy.from(q);pendingDelete=null}}
                BookKey("Sil",Icons.Rounded.Delete,Modifier.weight(1f)){if(!busy)pendingDelete=q}
            }
        }
        if(rows.size>6)Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            BookKey("Önceki",Icons.Rounded.ArrowBack,Modifier.weight(1f)){page=(page-1).coerceAtLeast(0)}
            Text("${page+1} / ${(rows.size+5)/6}",color=palette.ink)
            BookKey("Sonraki",Icons.Rounded.ArrowForward,Modifier.weight(1f)){page=(page+1).coerceAtMost((rows.size-1)/6)}
        }
        pendingDelete?.let{q->
            Text("Bu kişisel soru silinecek: ${q.stem.take(100)}",color=palette.accent,fontSize=12.sp)
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                BookKey("Silmeyi onayla",Icons.Rounded.Delete,Modifier.weight(1f)){
                    if(!busy){busy=true;scope.launch{
                        val ok=withContext(Dispatchers.IO){HayBookCustomQuestions.delete(context,q)}
                        busy=false;pendingDelete=null
                        if(ok){if(editing==q){editing=null;draft=HayBookQuestionPolicy.Draft()};revision++;onChanged();message="Soru silindi."}else message="Soru değişmiş veya silinemedi."
                    }}
                }
                BookKey("Vazgeç",Icons.Rounded.Close,Modifier.weight(1f)){pendingDelete=null}
            }
        }
        Text(if(editing==null)"Yeni soru" else "Soruyu düzenle",color=palette.accent,fontSize=15.sp)
        HayalGatedTextField(draft.exam,{draft=draft.copy(exam=it.take(80))},Modifier.fillMaxWidth(),enabled=!busy,label={Text("Test adı")},singleLine=true)
        HayalGatedTextField(draft.section,{draft=draft.copy(section=it.take(80))},Modifier.fillMaxWidth(),enabled=!busy,label={Text("Konu / kategori")},singleLine=true)
        HayalGatedTextField(draft.stem,{draft=draft.copy(stem=it.take(2000))},Modifier.fillMaxWidth(),enabled=!busy,label={Text("Soru")},maxLines=4)
        draft.options.forEachIndexed{i,value->
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                HayalGatedTextField(value,{text->draft=draft.copy(options=draft.options.toMutableList().apply{this[i]=text.take(500)})},
                    Modifier.weight(1f),enabled=!busy,label={Text("Seçenek ${'A'+i}")},maxLines=2)
                BookKey(if(draft.correct==i)"Doğru" else "Seç",Icons.Rounded.Check,Modifier.width(95.dp),draft.correct==i){if(!busy)draft=draft.copy(correct=i)}
            }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            if(draft.options.size<6)BookKey("Şık ekle",Icons.Rounded.Add,Modifier.weight(1f)){if(!busy)draft=draft.copy(options=draft.options+"")}
            if(draft.options.size>2)BookKey("Son şıkkı kaldır",Icons.Rounded.Remove,Modifier.weight(1f)){if(!busy)draft=draft.copy(options=draft.options.dropLast(1),correct=draft.correct.coerceAtMost(draft.options.size-2))}
        }
        HayalGatedTextField(draft.note,{draft=draft.copy(note=it.take(1000))},Modifier.fillMaxWidth(),enabled=!busy,label={Text("Cevap açıklaması")},maxLines=3)
        val valid=HayBookQuestionPolicy.normalized(draft)
        if(valid==null)Text("Test adı, konu, soru, 2–6 farklı dolu şık ve doğru cevap gerekli.",color=palette.muted,fontSize=11.sp)
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            BookKey(if(busy)"İşleniyor…" else "Kaydet",Icons.Rounded.Save,Modifier.weight(1f)){
                if(!busy&&valid!=null){val expected=editing;busy=true;scope.launch{
                    val ok=withContext(Dispatchers.IO){HayBookCustomQuestions.save(context,expected,valid)}
                    busy=false
                    if(ok){editing=null;draft=HayBookQuestionPolicy.Draft(exam=valid.exam,section=valid.section);revision++;onChanged();message="Soru kaydedildi."}else message="Kaydedilemedi; önceki banka korundu."
                }}
            }
            BookKey("Yeni / vazgeç",Icons.Rounded.Close,Modifier.weight(1f)){if(!busy){editing=null;draft=HayBookQuestionPolicy.Draft()}}
        }
        if(message.isNotBlank())Text(message,color=palette.muted,fontSize=11.sp)
    }
}
