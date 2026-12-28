package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal object HayBookLearningPolicy {
    const val RETENTION_MS=90L*24*60*60*1000
    data class Attempt(val id:String,val at:Long,val group:String,val practice:Boolean,val correct:Int,val wrong:Int,val total:Int)
    fun valid(a:Attempt,now:Long):Boolean =
        a.id.length==36 && runCatching{UUID.fromString(a.id).toString()==a.id}.getOrDefault(false) &&
            a.at>0 && a.at<=now && now-a.at<=RETENTION_MS &&
            a.group.isNotBlank() && a.group.length<=80 && a.total in 1..10000 && a.correct in 0..a.total &&
            a.wrong in 0..(a.total-a.correct)
    fun bounded(items:List<Attempt>,now:Long):List<Attempt> =
        items.filter{valid(it,now)}.distinctBy{it.id}.sortedByDescending{it.at}.take(100)
    fun add(items:List<Attempt>,attempt:Attempt,now:Long):List<Attempt> {
        val current=bounded(items,now)
        return if(!valid(attempt,now)||current.any{it.id==attempt.id})current else bounded(current+attempt,now)
    }
}

internal object HayBookLearningStats {
    data class LibrarySummary(val installed:Int,val checked:Int,val opened:Int,val openedLastWeek:Int,val opens:Long,
        val bookmarks:Long,val notes:Long,val recent:List<Pair<String,Long>>)
    fun allowed(c:Context)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN
    private fun prefs(c:Context)=c.getSharedPreferences("haybook_learning_stats_v1",Context.MODE_PRIVATE)
    private fun decode(c:Context):List<HayBookLearningPolicy.Attempt> {
        val raw=prefs(c).getString("attempts","[]").orEmpty()
        if(raw.length>128*1024)return emptyList()
        val array=runCatching{JSONArray(raw)}.getOrNull() ?: return emptyList()
        return (0 until minOf(array.length(),100)).mapNotNull{ i ->
            val row=array.optJSONObject(i) ?: return@mapNotNull null
            runCatching{HayBookLearningPolicy.Attempt(row.getString("id"),row.getLong("at"),row.getString("group"),
                row.getBoolean("practice"),row.getInt("correct"),row.getInt("wrong"),row.getInt("total"))}.getOrNull()
        }
    }
    private fun serialize(items:List<HayBookLearningPolicy.Attempt>):String =
        JSONArray().apply{items.forEach{a->put(JSONObject().put("id",a.id).put("at",a.at).put("group",a.group)
            .put("practice",a.practice).put("correct",a.correct).put("wrong",a.wrong).put("total",a.total))}}.toString()
    @Synchronized fun recordAttempt(c:Context,a:HayBookLearningPolicy.Attempt):Boolean {
        if(!allowed(c))return false
        val now=System.currentTimeMillis()
        if(!HayBookLearningPolicy.valid(a,now))return false
        val next=HayBookLearningPolicy.add(decode(c),a,now)
        if(!allowed(c))return false
        return prefs(c).edit().putString("attempts",serialize(next)).commit()
    }
    @Synchronized fun attempts(c:Context):List<HayBookLearningPolicy.Attempt> {
        if(!allowed(c))return emptyList()
        val previous=decode(c);val current=HayBookLearningPolicy.bounded(previous,System.currentTimeMillis())
        if(previous!=current && allowed(c))prefs(c).edit().putString("attempts",serialize(current)).apply()
        return if(allowed(c))current else emptyList()
    }
    fun library(c:Context):LibrarySummary? {
        if(!allowed(c))return null
        val books=HayBookLibrary.books(c)
        val checked=books.take(2000)
        val now=System.currentTimeMillis()
        val opened=checked.map{b->Triple(b.title,HayBookLibrary.openedAt(c,b.id),HayBookLibrary.openCount(c,b.id).coerceAtLeast(0))}
        val summary=LibrarySummary(books.size,checked.size,
            opened.count{it.second>0 || it.third>0},
            opened.count{it.second>0 && it.second<=now && now-it.second<=7L*24*60*60*1000},
            opened.sumOf{it.third.toLong()},
            checked.sumOf{HayBookLibrary.marks(c,it.id).size.toLong()},
            checked.sumOf{HayBookLibrary.notes(c,it.id).size.toLong()},
            opened.filter{it.second in 1..now}.sortedByDescending{it.second}.take(5).map{it.first to it.second})
        return if(allowed(c))summary else null
    }
}

@Composable
internal fun HayBookLearningDashboard(context:Context) {
    val palette=LocalHayBookPalette.current
    val allowed=HayBookLearningStats.allowed(context)
    var revision by remember{mutableIntStateOf(0)}
    var summary by remember{mutableStateOf<HayBookLearningStats.LibrarySummary?>(null)}
    var attempts by remember{mutableStateOf<List<HayBookLearningPolicy.Attempt>>(emptyList())}
    var loaded by remember{mutableStateOf(false)}
    LaunchedEffect(revision,allowed) {
        summary=null;attempts=emptyList();loaded=false
        if(allowed){
            val result=withContext(Dispatchers.IO){runCatching{HayBookLearningStats.library(context) to HayBookLearningStats.attempts(context)}.getOrNull()}
            if(HayBookLearningStats.allowed(context)){summary=result?.first;attempts=result?.second.orEmpty();loaded=true}
        }
    }
    if(!allowed){Text("Öğrenme panosu yalnız ana kullanıcı içindir.",color=palette.muted);return}
    Text("Yerel öğrenme panosu",color=palette.accent,fontSize=18.sp)
    Text("Gerçek kütüphane açılış ve sınav sonuçları; açık kalma süresi veya kitap bitirme tahmini değildir.",color=palette.muted,fontSize=11.sp)
    if(!loaded)LinearProgressIndicator(Modifier.fillMaxWidth())
    if(loaded && summary==null)Text("Kitaplık bilgisi okunamadı",color=palette.muted)
    summary?.let { data ->
        BookPanel(Modifier.fillMaxWidth()){
            Text("${data.installed} kurulu kitap • ${data.opened} açılmış",color=palette.ink,fontSize=14.sp)
            if(data.checked<data.installed)Text("Özet ilk ${data.checked} kayıtla sınırlıdır.",color=palette.muted,fontSize=11.sp)
            Text("Son 7 günde en son açılan farklı kitap: ${data.openedLastWeek}",color=palette.muted,fontSize=12.sp)
            Text("Toplam açılış: ${data.opens} • ${data.bookmarks} yer işareti • ${data.notes} not",color=palette.muted,fontSize=12.sp)
            data.recent.forEach { (title,time) ->
                Text("• $title  · "+java.text.DateFormat.getDateInstance().format(java.util.Date(time)),color=palette.ink,fontSize=11.sp,maxLines=1)
            }
        }
    }
    BookPanel(Modifier.fillMaxWidth()){
        Text("Deneme ve konu çalışmaları • son 90 gün",color=palette.accent,fontSize=15.sp)
        Text("Bu özellikten sonra tamamlanan en çok 100 oturum. Önceki metin geçmişi Sınav Merkezi'nde korunuyor.",color=palette.muted,fontSize=11.sp)
        if(attempts.isEmpty())Text("Henüz ölçümlü sonuç yok.",color=palette.ink,fontSize=12.sp)
        else {
            val total=attempts.sumOf{it.total}
            val correct=attempts.sumOf{it.correct}
            Text("${attempts.size} oturum • $correct/$total doğru • %${(correct*100L/total.coerceAtLeast(1)).toInt()}",color=palette.ink,fontSize=13.sp)
            attempts.take(10).forEach{row->
                Text("${row.group} • ${if(row.practice)"Konu çalışması" else "Deneme"} • ${row.correct}/${row.total} doğru, ${row.wrong} yanlış",color=palette.muted,fontSize=11.sp,maxLines=2)
                LinearProgressIndicator(progress={row.correct.toFloat()/row.total},modifier=Modifier.fillMaxWidth().height(3.dp),color=palette.accent)
            }
        }
    }
    BookKey("Yenile",Icons.Rounded.Refresh,Modifier.fillMaxWidth()){revision++}
}
