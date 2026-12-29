package com.hayalos.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Owner-configured review only. No background job, auto-deletion or guessed upload success. */
internal object HayTvRecordingRetentionPolicy{
    val DAY_OPTIONS=listOf(0,7,30,90,180)
    val MIB_OPTIONS=listOf(0,1024,4096,8192,16384,32768)
    data class Policy(val days:Int,val maximumMiB:Int){
        fun valid()=days in DAY_OPTIONS&&maximumMiB in MIB_OPTIONS
    }
    data class Item(val id:String,val created:Long,val bytes:Long)
    data class Review(val items:List<Item>,val totalBytes:Long,val projectedBytes:Long)
    fun review(policy:Policy,items:List<Item>,excluded:Set<String>,now:Long):Review{
        val unique=items.filter{it.id.isNotBlank()&&it.bytes>=0L&&it.created in 1L..now}
            .groupBy{it.id}.mapNotNull{(_,same)->same.singleOrNull()}
        val total=unique.fold(0L){sum,item->if(Long.MAX_VALUE-sum<item.bytes)Long.MAX_VALUE else sum+item.bytes}
        if(!policy.valid())return Review(emptyList(),total,total)
        val ordered=unique.filterNot{it.id in excluded}.sortedWith(compareBy<Item>{it.created}.thenBy{it.id})
        var remaining=total
        val selected=ArrayList<Item>()
        val cutoff=if(policy.days>0)(now-policy.days*86_400_000L).coerceAtLeast(0L) else 0L
        val cap=policy.maximumMiB*1024L*1024L
        for(item in ordered){
            if((cutoff>0L&&item.created<=cutoff)||(cap>0L&&remaining>cap)){
                selected.add(item);remaining=(remaining-item.bytes).coerceAtLeast(0L)
            }
        }
        return Review(selected,total,remaining)
    }
}
@Composable internal fun HayTvRecordingRetentionPanel(policy:HayTvRecordingRetentionPolicy.Policy,recordings:List<HayTvRecording>,
    excluded:Set<String>,busy:Boolean,now:Long,onPolicy:(HayTvRecordingRetentionPolicy.Policy)->Unit,onReview:(HayTvRecording)->Unit){
    val review=HayTvRecordingRetentionPolicy.review(policy,recordings.map{HayTvRecordingRetentionPolicy.Item(it.id,it.created,it.bytes)},excluded,now)
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)){
        Text("Kayıt saklama denetimi",fontSize=13.sp)
        Text("Otomatik silme yok. Yalnız tamamlanmış yerel kayıtlar incelenir; her silme için ayrı onay gerekir. Bulut kopyası dokunulmaz.",fontSize=10.sp)
        Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
            HayTvTextButton(modifier=Modifier.weight(1f),enabled=!busy,onClick={
                val options=HayTvRecordingRetentionPolicy.DAY_OPTIONS
                onPolicy(policy.copy(days=options[(options.indexOf(policy.days)+1)%options.size]))
            }){Text(if(policy.days==0)"Yaş: Kapalı"else "Yaş: ${policy.days} gün")}
            HayTvTextButton(modifier=Modifier.weight(1f),enabled=!busy,onClick={
                val options=HayTvRecordingRetentionPolicy.MIB_OPTIONS
                onPolicy(policy.copy(maximumMiB=options[(options.indexOf(policy.maximumMiB)+1)%options.size]))
            }){Text(if(policy.maximumMiB==0)"Boyut: Kapalı"else "Boyut: ${policy.maximumMiB} MB")}
        }
        Text("Yerel tamamlananlar: ${review.totalBytes/1048576L} MB • öneri: ${review.items.size} kayıt • kalan tahmin: ${review.projectedBytes/1048576L} MB",fontSize=11.sp)
        if(busy)Text("Kayıt veya aktarım işlemi sürüyor; silme denetimi bekliyor.",fontSize=10.sp)
        review.items.take(12).forEach{item->
            val record=recordings.singleOrNull{it.id==item.id}?:return@forEach
            HayTvTextButton(enabled=!busy,onClick={onReview(record)},modifier=Modifier.fillMaxWidth()){
                Text("İncele: "+record.title.take(90)+" • "+item.bytes/1048576L+" MB",maxLines=1)
            }
        }
        if(review.items.size>12)Text("İlk 12 eski öneri gösteriliyor; kalanlar her işlemden sonra güncellenir.",fontSize=10.sp)
    }
}
