package com.hayalos.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay

/** Multi-phone proposals remain metadata until this TV owner explicitly reviews one. */
@Composable
internal fun HayCastWatchQueuePanel(
    ownerAllowed:()->Boolean,
    pending:()->List<HayTvPhoneRemote.WatchOwnerRow>,
    move:(String,Int)->Boolean,
    reject:(String)->Boolean,
    select:(String)->Boolean,
    onDismiss:()->Unit
){
    if(!ownerAllowed()){LaunchedEffect(Unit){onDismiss()};return}
    var rows by remember{mutableStateOf(emptyList<HayTvPhoneRemote.WatchOwnerRow>())}
    var chosen by remember{mutableStateOf<HayTvPhoneRemote.WatchOwnerRow?>(null)}
    var message by remember{mutableStateOf("")}
    val latestPending by rememberUpdatedState(pending)
    val latestAllowed by rememberUpdatedState(ownerAllowed)
    val latestDismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(Unit){
        while(true){
            if(!latestAllowed()){latestDismiss();return@LaunchedEffect}
            rows=latestPending()
            if(chosen?.let{old->rows.none{it.item.id==old.item.id}}==true){chosen=null;message="Önerinin izni veya süresi değişti."}
            delay(1000)
        }
    }
    Dialog(onDismissRequest=onDismiss,properties=DialogProperties(usePlatformDefaultWidth=false)){
        Surface(modifier=Modifier.fillMaxWidth(.92f).widthIn(max=850.dp).fillMaxHeight(.84f),shape=MaterialTheme.shapes.large,tonalElevation=6.dp){
            Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Text("Ortak izleme önerileri",style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f))
                    TextButton(onClick=onDismiss){Text("Kapat")}
                }
                Text("Birden fazla izinli telefon bağlantı önerebilir. Öneriler ağdan açılmaz; yalnız TV sahibinin seçimi mevcut Player onay akışını başlatır. Otomatik oynatma/sıradaki video yoktur. 15 dakika, cihaz başına 4, toplam 20 öneri.",style=MaterialTheme.typography.bodySmall)
                if(message.isNotBlank())Text(message)
                if(rows.isEmpty())Text("Bekleyen öneri yok.")
                LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    itemsIndexed(rows,key={_,row->row.item.id}){index,row->
                        OutlinedCard(Modifier.fillMaxWidth()){
                            Column(Modifier.fillMaxWidth().padding(10.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                                Text(row.item.title,style=MaterialTheme.typography.titleMedium)
                                Text("Telefonun başlığı • "+row.deviceName,style=MaterialTheme.typography.bodySmall)
                                Text("Kaynak: "+row.item.scheme+"://"+row.item.host,style=MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                    OutlinedButton(enabled=index>0,onClick={if(ownerAllowed()&&move(row.item.id,-1))rows=pending()}){Text("↑")}
                                    OutlinedButton(enabled=index<rows.lastIndex,onClick={if(ownerAllowed()&&move(row.item.id,1))rows=pending()}){Text("↓")}
                                    TextButton(onClick={if(ownerAllowed()&&reject(row.item.id)){rows=pending();message="Öneri reddedildi."}}){Text("Reddet")}
                                    Button(onClick={if(ownerAllowed())chosen=row}){Text("İncele")}
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    chosen?.let{row->
        AlertDialog(onDismissRequest={chosen=null},title={Text("TV'de incele")},text={
            Text(row.item.title+"\n"+row.deviceName+"\nKaynak: "+row.item.scheme+"://"+row.item.host+"\nSeçerseniz mevcut HayCast Player bağlantı denetimi ve onay penceresi açılabilir. Yayının oynatılabilir olduğu henüz doğrulanmadı.")
        },confirmButton={Button(onClick={
            if(ownerAllowed()&&select(row.item.id)){chosen=null;onDismiss()}
            else{chosen=null;rows=pending();message="Öneri geçersiz veya TV alıcı akışı hazır değil."}
        }){Text("TV Player'a ilet")}},dismissButton={TextButton(onClick={chosen=null}){Text("Vazgeç")}})
    }
}
