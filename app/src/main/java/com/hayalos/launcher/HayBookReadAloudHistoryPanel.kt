package com.hayalos.launcher

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import java.text.DateFormat
import java.util.Date

private data class PracticeSaveReview(val attempt:Int,val result:HayBookReadAloudPolicy.Result,
                                     val expected:List<HayBookReadAloudHistoryPolicy.Record>)
private data class PracticeDeleteReview(val id:String,val expected:List<HayBookReadAloudHistoryPolicy.Record>)

@Composable internal fun HayBookReadAloudHistoryPanel(
    result:HayBookReadAloudPolicy.Result?,attempt:Int,allowed:Boolean,isCurrent:()->Boolean
){
    val ctx=LocalContext.current
    val palette=LocalHayBookPalette.current
    val latestAllowed by rememberUpdatedState(allowed)
    val latestCurrent by rememberUpdatedState(isCurrent)
    val latestResult by rememberUpdatedState(result)
    val latestAttempt by rememberUpdatedState(attempt)
    fun currentNow()=latestAllowed&&latestCurrent()&&AdvancedPrefs.get(ctx).profile==HayalProfile.MAIN&&HayalSections.enabled(ctx,"book")
    val active=allowed&&currentNow()
    var open by remember{mutableStateOf(false)}
    var rows by remember{mutableStateOf<List<HayBookReadAloudHistoryPolicy.Record>?>(null)}
    var saveReview by remember{mutableStateOf<PracticeSaveReview?>(null)}
    var deleteReview by remember{mutableStateOf<PracticeDeleteReview?>(null)}
    var saved by remember(attempt){mutableStateOf(false)}
    var status by remember{mutableStateOf("")}
    fun refresh(){rows=HayBookReadAloudHistory.snapshot(ctx,::currentNow)}
    LaunchedEffect(active){
        if(!active){open=false;rows=null;saveReview=null;deleteReview=null;status=""}
    }
    LaunchedEffect(attempt,result){saveReview=null;deleteReview=null}
    if(!active)return
    Text("Yerel sonuç geçmişi (isteğe bağlı)",color=palette.accent,fontSize=13.sp,fontWeight=FontWeight.Bold)
    Text("Varsayılan olarak hiçbir sonuç saklanmaz. Yalnız açıkça seçtiğin sayısal özetler (en çok 20) bu cihazda tutulur. Kitap adı, ses, konuşma metni ve bulut aktarımı yok.",color=palette.muted,fontSize=11.sp)

    if(result!=null&&!saved&&HayBookReadAloudHistoryPolicy.validResult(result)&&saveReview==null&&deleteReview==null){
        BookKey("Bu sonuç özetini sakla",Icons.Rounded.Save,Modifier.fillMaxWidth(),contentId="practice_summary_review"){
            if(currentNow()&&latestResult==result&&latestAttempt==attempt){
                val snapshot=HayBookReadAloudHistory.snapshot(ctx,::currentNow)
                if(snapshot==null)status="Yerel sonuç geçmişi okunamadı."
                else if(snapshot.size>=HayBookReadAloudHistoryPolicy.MAX_RECORDS){open=true;rows=snapshot;status="Geçmiş dolu. Önce istediğin eski özeti sil."}
                else{saveReview=PracticeSaveReview(attempt,result,snapshot);status=""}
            }
        }
    }
    saveReview?.let{review->
        Text("Saklanacak: %${review.result.agreement} • ${review.result.heardWords}/${review.result.targetWords} kelime • ${review.result.edits} fark",color=palette.ink,fontSize=12.sp)
        BookKey("Yalnız bu özeti kaydet",Icons.Rounded.Check,Modifier.fillMaxWidth(),contentId="practice_summary_confirm"){
            if(currentNow()&&latestResult==review.result&&latestAttempt==review.attempt&&saveReview==review){
                val ok=HayBookReadAloudHistory.save(ctx,review.expected,review.result,::currentNow)
                if(ok){saved=true;status="Özet yerel geçmişe kaydedildi."}
                else status="Geçmiş değişti veya yazılamadı. Yeniden incele."
                if(open)refresh()
            }
            saveReview=null
        }
        BookKey("Kaydetme",Icons.Rounded.Close,Modifier.fillMaxWidth(),contentId="practice_summary_cancel"){saveReview=null}
    }
    if(saved&&result!=null)Text("Bu alıştırmanın sayısal özeti saklandı.",color=palette.muted,fontSize=11.sp)
    if(saveReview==null&&deleteReview==null){
        BookKey(if(open)"Sonuç geçmişini kapat" else "Saklanan sonuçları göster",Icons.Rounded.History,Modifier.fillMaxWidth(),open,contentId="practice_history_toggle"){
            if(currentNow()){
                open=!open
                if(open)refresh() else rows=null
            }
        }
    }
    if(open){
        val snapshot=rows
        if(snapshot==null)Text("Yerel geçmiş okunamadı; veri değiştirilmedi.",color=palette.muted,fontSize=11.sp)
        else if(snapshot.isEmpty())Text("Henüz açıkça saklanan bir özet yok.",color=palette.muted,fontSize=11.sp)
        else{
            val formatter=DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT)
            snapshot.forEachIndexed{index,row->
                val r=row.result
                Text("${formatter.format(Date(row.savedAt))} • %${r.agreement} • ${r.heardWords}/${r.targetWords} kelime",color=palette.ink,fontSize=12.sp)
                if(deleteReview==null&&saveReview==null){
                    BookKey("Bu özeti sil",Icons.Rounded.Delete,Modifier.fillMaxWidth(),contentId="practice_summary_delete_$index"){
                        if(currentNow())deleteReview=PracticeDeleteReview(row.id,snapshot)
                    }
                }else if(deleteReview?.id==row.id){
                    Text("Yalnız seçilen yerel özet silinecek.",color=palette.muted,fontSize=11.sp)
                    BookKey("Silmeyi onayla",Icons.Rounded.Delete,Modifier.fillMaxWidth(),contentId="practice_delete_confirm"){
                        val review=deleteReview
                        if(currentNow()&&review!=null&&review.id==row.id){
                            val ok=HayBookReadAloudHistory.delete(ctx,review.expected,review.id,::currentNow)
                            status=if(ok)"Özet silindi." else "Geçmiş değişti veya silinemedi. Yeniden incele."
                            refresh()
                        }
                        deleteReview=null
                    }
                    BookKey("Vazgeç",Icons.Rounded.Close,Modifier.fillMaxWidth(),contentId="practice_delete_cancel"){deleteReview=null}
                }
            }
        }
    }
    if(status.isNotBlank())Text(status,color=palette.accent,fontSize=12.sp)
}
