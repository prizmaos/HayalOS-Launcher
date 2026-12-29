package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Edits only the queue, not Player channels. Explicit play is the sole playback dispatch. */
@Composable internal fun HayTvPlayQueueDialog(
    context:Context,entries:List<IptvEntry>,sources:List<IptvSource>,active:IptvEntry?,
    controller:HayTvPlayQueueController,familyAllowed:(IptvEntry)->Boolean,onClose:()->Unit,onPlay:(HayTvPlayQueueController.Request)->Boolean
){
    if(!HayTvPlayQueueStore.allowed(context)){LaunchedEffect(Unit){onClose()};return}
    var state by remember{mutableStateOf(HayTvPlayQueueStore.read(context))}
    var inventory by remember{mutableStateOf(emptyList<HayTvPlayQueueStore.Candidate>())}
    var refresh by remember{mutableIntStateOf(0)}
    var busy by remember{mutableStateOf(true)}
    var status by remember{mutableStateOf("")}
    var search by remember{mutableStateOf("")}
    var catalogPage by remember{mutableIntStateOf(0)}
    var queuePage by remember{mutableIntStateOf(0)}
    var removeKey by remember{mutableStateOf<String?>(null)}
    LaunchedEffect(entries,sources,refresh){
        busy=true;inventory=emptyList()
        try{
            val local=withContext(Dispatchers.IO){HayTvPlayQueueStore.candidates(context,entries,sources)}
            if(HayTvPlayQueueStore.allowed(context))inventory=local
        }finally{busy=false}
    }
    fun save(next:HayTvPlayQueuePolicy.State?){
        val before=state
        if(before==null||next==null||!HayTvPlayQueueStore.replace(context,before,next)){
            state=HayTvPlayQueueStore.read(context);status="Sıra güncellenemedi; liste yeniden okundu."
        }else{
            state=next;controller.stop()
            status="Kaydedildi; açık oynatım değişmedi."
        }
    }
    val byKey=remember(inventory){inventory.associateBy{it.key}}
    HayTvAlertDialog(onDismissRequest=onClose,dialogId="haytv_owner_play_queue",title={Text("HayPlayer • film ve dosya sırası")},text={
        Column(Modifier.fillMaxWidth().heightIn(max=500.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
            val current=state
            if(current==null){Text("Sıra okunamadı veya ana profil izni yok.",fontSize=12.sp)}
            else{
                Text("Yalnız ana profil. Kaynak ve dosyalar açılışta yeniden doğrulanır. Film ve HayCast tamamlanmış yerel medya desteklenir; portal komutu, YouTube, kilitli öğe ve belirsiz kaynak eklenmez.",fontSize=11.sp)
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    HayTvTextButton(onClick={save(current.copy(enabled=!current.enabled,autoNext=false))},modifier=Modifier.weight(1f)){
                        Text(if(current.enabled)"✓ Sıra açık" else "Sırayı etkinleştir")
                    }
                    HayTvTextButton(enabled=current.enabled,onClick={save(current.copy(autoNext=!current.autoNext))},modifier=Modifier.weight(1f)){
                        Text(if(current.autoNext)"✓ Otomatik devam açık" else "Otomatik devam kapalı")
                    }
                }
                Text("Otomatik devam yalnız 'Sırayı buradan başlat' ile seçilen oturumda ve doğal bitişte çalışır. Sıra düzenlenirse açık medya değişmeden otomatik devam durur.",fontSize=10.sp)
                Text(controller.status,fontSize=11.sp)
                Text("Sıra • ${current.keys.size}/${HayTvPlayQueuePolicy.MAX_ITEMS}",fontWeight=FontWeight.Bold)
                val maxQueuePage=(current.keys.size-1).coerceAtLeast(0)/5
                val page=queuePage.coerceIn(0,maxQueuePage)
                val resolved=current.keys.mapNotNull{byKey[it]}
                current.keys.drop(page*5).take(5).forEachIndexed{index,key->
                    val candidate=byKey[key]
                    val isActive=candidate?.entry?.let{it.id==active?.id&&it.sourceId==active?.sourceId}==true
                    Text("${page*5+index+1}. ${if(isActive)"▶ " else ""}${candidate?.entry?.name?:if(busy)"Doğrulanıyor…" else "Öğe erişilebilir değil"}",
                        fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                    candidate?.let{Text(it.label,fontSize=10.sp,maxLines=1,overflow=TextOverflow.Ellipsis)}
                    Row(horizontalArrangement=Arrangement.spacedBy(3.dp),verticalAlignment=Alignment.CenterVertically){
                        if(candidate!=null&&current.enabled&&!busy){
                            HayTvTextButton(onClick={
                                if(onPlay(HayTvPlayQueueController.Request(current,candidate,resolved,false)))onClose()
                                else status="Öğe veya izin değişti; açık oynatım korunuyor."
                            }){Text("Oynat")}
                            if(current.autoNext)HayTvTextButton(onClick={
                                if(onPlay(HayTvPlayQueueController.Request(current,candidate,resolved,true)))onClose()
                                else status="Sıra veya izin değişti; yeniden deneyin."
                            }){Text("Sırayı başlat")}
                        }
                        HayTvTextButton(enabled=page*5+index>0,onClick={save(HayTvPlayQueuePolicy.move(current,key,-1))}){Text("↑")}
                        HayTvTextButton(enabled=page*5+index<current.keys.lastIndex,onClick={save(HayTvPlayQueuePolicy.move(current,key,1))}){Text("↓")}
                        HayTvTextButton(onClick={removeKey=key}){Text("Çıkar")}
                    }
                    if(removeKey==key)Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        Text("Yalnız sıradan çıkar; dosya silinmez.",Modifier.weight(1f),fontSize=10.sp)
                        HayTvTextButton(onClick={save(HayTvPlayQueuePolicy.remove(current,key));removeKey=null}){Text("Onayla")}
                        HayTvTextButton(onClick={removeKey=null}){Text("Vazgeç")}
                    }
                }
                if(current.keys.isEmpty())Text("Sıra boş. Aşağıdaki güncel listeden ekle.",fontSize=11.sp)
                Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    HayTvTextButton(enabled=page>0,onClick={queuePage=page-1}){Text("Önceki")}
                    Text("${page+1}/${maxQueuePage+1}",fontSize=11.sp)
                    HayTvTextButton(enabled=page<maxQueuePage,onClick={queuePage=page+1}){Text("Sonraki")}
                }
                Text("Güncel film ve yerel medya",fontWeight=FontWeight.Bold)
                OutlinedTextField(search,{search=it.take(80);catalogPage=0},label={Text("Film / ses / kaynak ara")},singleLine=true,
                    modifier=Modifier.fillMaxWidth().testTag("haytv_queue_search"))
                HayTvTextButton(enabled=!busy,onClick={refresh++;catalogPage=0}){Text(if(busy)"Doğrulanıyor…" else "Yerel listeyi yenile")}
                val available=remember(inventory,search,current.keys){
                    inventory.filter{it.key !in current.keys&&HayTvWatchCollectionPolicy.matches(it.entry.name+" "+it.label,search)}
                }
                val maxPage=(available.size-1).coerceAtLeast(0)/6
                val cPage=catalogPage.coerceIn(0,maxPage)
                if(!busy&&available.isEmpty())Text("Eklenebilecek güncel, uygun öğe bulunamadı.",fontSize=11.sp)
                available.drop(cPage*6).take(6).forEach{candidate->
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        Column(Modifier.weight(1f)){
                            Text(candidate.entry.name,maxLines=1,overflow=TextOverflow.Ellipsis)
                            Text(candidate.label,fontSize=10.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                        }
                        HayTvTextButton(enabled=current.enabled&&current.keys.size<HayTvPlayQueuePolicy.MAX_ITEMS,onClick={
                            val fresh=HayTvPlayQueueStore.resolveFresh(context,candidate,entries,sources,familyAllowed)
                            if(fresh!=null)save(HayTvPlayQueuePolicy.add(current,fresh.key)) else {status="Kaynak veya dosya değişti; öğe eklenmedi.";refresh++}
                        },modifier=Modifier.testTag("haytv_queue_add")){Text("Ekle")}
                    }
                }
                Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    HayTvTextButton(enabled=cPage>0,onClick={catalogPage=cPage-1}){Text("Önceki")}
                    Text("${cPage+1}/${maxPage+1}",fontSize=11.sp)
                    HayTvTextButton(enabled=cPage<maxPage,onClick={catalogPage=cPage+1}){Text("Sonraki")}
                }
                if(status.isNotBlank())Text(status,fontSize=11.sp)
            }
        }
    },confirmButton={HayTvTextButton(onClick=onClose){Text("Tamam")}})
}
