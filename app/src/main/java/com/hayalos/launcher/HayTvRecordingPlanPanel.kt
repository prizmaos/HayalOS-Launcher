package com.hayalos.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** Both recording surfaces show the same persistent plan model and exact cancel confirmation. */
@Composable internal fun HayTvRecordingPlanPanel(plans:List<HayTvRecordPlan>,history:Boolean,onCancel:(HayTvRecordPlan)->Boolean){
    var armed by remember{mutableStateOf<HayTvRecordPlan?>(null)}
    var message by remember{mutableStateOf("")}
    val active=plans.filter{it.active}.sortedBy{it.start}
    val finished=plans.filterNot{it.active}.sortedByDescending{it.start}
    LaunchedEffect(plans,armed){
        if(armed!=null&&plans.none{it==armed}){
            armed=null;message="Planın durumu değişti. İptal etmek için yeniden seç."
        }
    }
    val format=remember{DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT)}
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(5.dp)){
        Text("Etkin arka plan kayıtları • ${active.size}",fontWeight=FontWeight.Bold,fontSize=13.sp)
        if(active.isEmpty())Text("Bekleyen arka plan kaydı yok.",fontSize=11.sp)
        active.forEach{plan->key(plan.id){
            Text(plan.title.ifBlank{"Kayıt planı"},fontWeight=FontWeight.SemiBold,fontSize=12.sp)
            if(plan.start>0L&&plan.end>plan.start)Text(format.format(Date(plan.start))+" – "+format.format(Date(plan.end)),fontSize=11.sp)
            if(plan.targetLabel.isNotBlank())Text("Hedef: "+plan.targetLabel,fontSize=11.sp)
            Text(plan.status,fontSize=11.sp)
            if(armed==plan){
                Text("Android kayıt işi durdurulacak. Varsa kaydedilen yerel içerik silinmez.",fontSize=11.sp,color=Color(0xFFFFB4A9))
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                    HayTvTextButton(modifier=Modifier.weight(1f),onClick={
                        val accepted=onCancel(plan);armed=null
                        message=if(accepted)"İptal isteği gönderildi; durumu doğrulanıyor." else "Plan değişti veya iptal isteği gönderilemedi."
                    }){Text("İptali onayla")}
                    HayTvTextButton(modifier=Modifier.weight(1f),onClick={armed=null}){Text("Vazgeç")}
                }
            }else HayTvTextButton(modifier=Modifier.fillMaxWidth(),onClick={armed=plan;message=""}){
                Text(when(plan.phase){"cancel_requested"->"İptal isteğini yinele";"recording","transferring"->"Kayıt işini durdur";else->"Planı iptal et"})
            }
            Spacer(Modifier.height(4.dp))
        }}
        if(history){
            Text("Son kayıt işleri • ${finished.size}",fontWeight=FontWeight.Bold,fontSize=13.sp)
            if(finished.isEmpty())Text("Geçmiş kayıt işi yok.",fontSize=11.sp)
            finished.forEach{plan->key(plan.id){
                Text(plan.title+" • "+plan.status,fontSize=11.sp)
                if(plan.start>0L&&plan.end>plan.start)Text(format.format(Date(plan.start))+" – "+format.format(Date(plan.end)),fontSize=10.sp)
            }}
        }
        if(message.isNotBlank())Text(message,fontSize=11.sp)
    }
}

@Composable internal fun HayTvForegroundRecordingPanel(title:String,startWall:Long,endWall:Long,active:Boolean,paused:Boolean,
    finishing:Boolean,seconds:Int,onCancel:()->Unit,onPause:()->Unit,onStop:()->Unit){
    if(startWall<=0L&&!active)return
    val format=remember{DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT)}
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(3.dp)){
        Text("Player içi kayıt • "+title,fontWeight=FontWeight.Bold,fontSize=13.sp)
        if(startWall>0L){
            Text("Başlangıç: "+format.format(Date(startWall)),fontSize=11.sp)
            if(endWall>startWall)Text("Bitiş: "+format.format(Date(endWall)),fontSize=11.sp)
            Text(String.format(Locale.ROOT,"Başlamasına %02d:%02d",seconds/60,seconds%60),fontSize=11.sp)
            Text("Player ve aynı yayın açık kalmalı.",fontSize=11.sp)
            HayTvTextButton(modifier=Modifier.fillMaxWidth(),onClick=onCancel){Text("Player içi planı iptal et")}
        }else{
            val status=when{finishing->"Sonlandırılıyor";paused->"Duraklatıldı";else->"Kayıt sürüyor"}
            Text(status+" • "+String.format(Locale.ROOT,"%02d:%02d",seconds/60,seconds%60),fontSize=11.sp)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                HayTvTextButton(modifier=Modifier.weight(1f),enabled=!finishing,onClick=onPause){Text(if(paused)"Devam et" else "Duraklat")}
                HayTvTextButton(modifier=Modifier.weight(1f),enabled=!finishing,onClick=onStop){Text("Sonlandır")}
            }
        }
    }
}
