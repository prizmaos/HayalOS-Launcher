package com.hayalos.launcher

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hayalos.launcher.HayTvSceneBookmarkPolicy.Bookmark
import com.hayalos.launcher.HayTvSceneBookmarkPolicy.Playback
import com.hayalos.launcher.HayTvSceneBookmarkPolicy.Scope
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/** The document picker grants access to the selected file only. No URL fetch or automatic playback action. */
@Composable internal fun HayTvSceneEdlImport(context:Context,scope:Scope,currentPlayback:()->Playback?,marks:List<Bookmark>,onSaved:()->Unit){
    val latestPlayback by rememberUpdatedState(currentPlayback)
    val latestMarks by rememberUpdatedState(marks)
    val latestSaved by rememberUpdatedState(onSaved)
    val worker=rememberCoroutineScope()
    var captured by remember(scope){mutableStateOf<Playback?>(null)}
    var busy by remember(scope){mutableStateOf(false)}
    var preview by remember(scope){mutableStateOf<HayTvSceneEdlPolicy.Review?>(null)}
    var message by remember(scope){mutableStateOf("")}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        val initial=captured
        captured=null
        if(uri==null||initial==null){busy=false}
        else if(uri.scheme!="content"||latestPlayback()?.scope!=scope||!HayTvSceneBookmarkStore.allowed(context)){
            busy=false;message="Oynatma veya dosya erişimi değişti. Yeniden seç."
        }else worker.launch{
            try{
                val parsed=withContext(Dispatchers.IO){
                    val bytes=context.contentResolver.openInputStream(uri)?.use{input->
                        val out=ByteArrayOutputStream();val buffer=ByteArray(4096)
                        while(true){
                            val n=input.read(buffer);if(n<0)break
                            require(n>0&&out.size()+n<=HayTvSceneEdlPolicy.MAX_BYTES)
                            out.write(buffer,0,n)
                        }
                        out.toByteArray()
                    }?:error("Dosya açılamadı")
                    val text=Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                        .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
                    HayTvSceneEdlPolicy.parse(text)?:error("Geçersiz dosya")
                }
                val current=latestPlayback()?.takeIf{it.scope==scope}
                val stored=HayTvSceneBookmarkStore.forContent(context,scope.mediaKey)
                preview=if(current!=null&&stored!=null&&HayTvSceneBookmarkStore.allowed(context))
                    HayTvSceneEdlPolicy.review(parsed,initial,current,stored)else null
                message=if(preview==null)"Oynatma değişti. İşaretler eklenmedi."else ""
            }catch(c:CancellationException){throw c}
            catch(_:Exception){message="EDL okunamadı. UTF-8, en fazla 64 KiB ve 1024 satırlık yerel dosya seç."}
            finally{busy=false}
        }
    }
    Text("Yerel .edl dosyasından yalnız zaman tabanlı sahne işareti (2) al. Kesme, sessize alma ve reklam atlama uygulanmaz.",fontSize=11.sp)
    HayTvTextButton(onClick={
        val current=latestPlayback()?.takeIf{it.scope==scope}
        if(current!=null&&HayTvSceneBookmarkStore.allowed(context)&&!busy){
            captured=current;busy=true;preview=null;message=""
            runCatching{picker.launch(arrayOf("text/*","application/octet-stream","*/*"))}
                .onFailure{busy=false;captured=null;message="Dosya seçici açılamadı."}
        }
    },enabled=!busy&&latestMarks.size<HayTvSceneBookmarkPolicy.MAX_PER_CONTENT,modifier=Modifier.fillMaxWidth().testTag("scene_edl_open")){Text(if(busy)"Dosya inceleniyor…" else "EDL sahne işaretlerini içe aktar")}
    preview?.let{review->
        Text(review.marks.size.toString()+" yeni işaret • "+review.duplicates+" yinelenen • "+review.outside+" süre dışı • "+review.capacity+" kapasite sınırı",fontSize=12.sp)
        Text(review.ignored.toString()+" diğer eylem ve "+review.invalid+" geçersiz/çerçeve tabanlı satır uygulanmayacak.",fontSize=11.sp)
        review.marks.forEach{mark->Text(HayTvSceneBookmarkPolicy.timestamp(mark.positionMs)+" • EDL sahnesi",fontSize=12.sp)}
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
            HayTvTextButton(onClick={preview=null;message=""},modifier=Modifier.weight(1f)){Text("Vazgeç")}
            if(review.marks.isNotEmpty())HayTvTextButton(onClick={
                val current=latestPlayback()?.takeIf{it.scope==scope}
                val ok=current!=null&&review.captured.scope==current.scope&&HayTvSceneBookmarkStore.addBatch(context,review.expected,review.marks,current)
                message=if(ok)review.marks.size.toString()+" işaret kaydedildi."else "Kayıt doğrulanamadı veya oynatma değişti; yeniden incele."
                preview=null;if(ok)latestSaved()
            },modifier=Modifier.weight(1f).testTag("scene_edl_confirm")){Text("İçe aktarmayı onayla")}
        }
    }
    if(message.isNotBlank())Text(message,fontSize=12.sp)
}
