package com.hayalos.launcher

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class LayoutReview(val source:IptvSource,val mode:String,val labels:Boolean,val json:String)
private fun captureLayout(context:Context,source:IptvSource,mode:String,channels:List<IptvEntry>,hidden:Set<String>,pins:String,aliases:Map<String,String>,includeLabels:Boolean):LayoutReview?{
    if(!sourceStillCurrent(context,source))return null
    val favorites=IptvVault.favorites(context)
    val order=IptvVault.favoriteOrder(context).withIndex().associate{it.value to it.index}
    val fingerprint=HayTvSourceProbeHistory.key(source.id,source.type,source.address)
    val entries=channels.filter{it.sourceId==source.id}.distinctBy{it.id}.map{entry->
        val itemKey="${source.id}|${entry.id}"
        val categoryKeys=HayTvCategoryAliasPolicy.keys(aliases,source.id,mode,entry.group,false)
            ?:if(mode in setOf("live","radio"))HayTvLiveCategoryPolicy.catalogKeys(entry.group)else listOf(entry.group.trim())
        HayTvSourceLayoutPolicy.Entry(entry.name,entry.group,!HayTvSourceGroupVisibilityPolicy.visible(hidden,fingerprint,mode,entry.group,false),
            categoryKeys.any{HayTvCategoryPinPolicy.isPinned(pins,mode,it)},itemKey in favorites,order[itemKey])
    }
    if(entries.isEmpty()||!sourceStillCurrent(context,source))return null
    return LayoutReview(source,mode,includeLabels,HayTvSourceLayoutPolicy.report(source.type,mode,source.timeoutSeconds,entries,includeLabels))
}
@Composable
internal fun HayTvSourceLayoutExportPanel(context:Context,channels:List<IptvEntry>,sources:List<IptvSource>,mode:String,hidden:Set<String>,pins:String,aliases:Map<String,String>){
    if(!canManageHayTvSources(context))return
    val scope=rememberCoroutineScope()
    val choices=remember(channels,sources){val ids=channels.map{it.sourceId}.toSet();sources.filter{it.id in ids}}
    var selectedId by remember(mode){mutableStateOf<String?>(null)}
    val selected=choices.singleOrNull{it.id==selectedId}
    var includeLabels by remember(mode,selected){mutableStateOf(false)}
    var reviewed by remember(mode,selected,includeLabels){mutableStateOf<LayoutReview?>(null)}
    var pending by remember(mode,selected,includeLabels){mutableStateOf<LayoutReview?>(null)}
    var busy by remember(mode,selected){mutableStateOf(false)}
    var status by remember(mode,selected){mutableStateOf("")}
    val latestSelected by rememberUpdatedState(selected)
    val latestMode by rememberUpdatedState(mode)
    val latestLabels by rememberUpdatedState(includeLabels)
    val latestChannels by rememberUpdatedState(channels)
    val latestHidden by rememberUpdatedState(hidden)
    val latestPins by rememberUpdatedState(pins)
    val latestAliases by rememberUpdatedState(aliases)
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->
        val ticket=pending;pending=null
        if(uri!=null&&ticket!=null&&latestSelected==ticket.source&&latestMode==ticket.mode&&latestLabels==ticket.labels&&canManageHayTvSources(context)){
            busy=true
            scope.launch{
                try{
                    status=withContext(Dispatchers.IO){
                        val fresh=captureLayout(context,ticket.source,ticket.mode,latestChannels,latestHidden,latestPins,latestAliases,ticket.labels)
                        if(fresh?.json!=ticket.json||latestSelected!=ticket.source||latestMode!=ticket.mode||latestLabels!=ticket.labels)
                            "Düzen değişti. Raporu yeniden önizle."
                        else writeHayTvDiagnosticFile(context,uri,ticket.json,maxBytes=65536){sourceStillCurrent(context,ticket.source)}
                    }
                    reviewed=null
                }catch(cancel:CancellationException){throw cancel}
                catch(_:Exception){status="Düzen dosyası kaydedilemedi."}
                finally{busy=false}
            }
        }else if(uri!=null)status="Kaynak veya seçim değişti; dosya yazılmadı."
    }
    Text("Kaynağa özel düzen dışa aktar",fontSize=13.sp)
    Text("Yalnız bu görünümdeki seçili kaynağın kategori sırası, gizli/sabit grup durumu ve kaynakla kesin eşleşen favorileri. Bağlantı, kullanıcı, parola ve kimlik dışarı çıkmaz; bu bir bağlantı yedeği değil, düzen referansıdır.",fontSize=11.sp)
    LazyRow(horizontalArrangement=Arrangement.spacedBy(5.dp)){
        items(choices,key={it.id}){source->
            HayTvTextButton(enabled=!busy&&pending==null,onClick={selectedId=source.id},modifier=Modifier.widthIn(min=120.dp,max=180.dp)){
                Text((if(selected==source)"✓ "else "")+source.name,maxLines=2,fontSize=11.sp)
            }
        }
    }
    val target=selected
    if(target!=null){
        HayTvTextButton(enabled=!busy&&pending==null,onClick={includeLabels=!includeLabels},modifier=Modifier.fillMaxWidth()){
            Text(if(includeLabels)"İçerik/grup etiketleri: Açık" else "İçerik/grup etiketleri: Kapalı (varsayılan)")
        }
        HayTvTextButton(enabled=!busy&&pending==null,onClick={
            busy=true;status="";reviewed=null
            val labels=includeLabels
            scope.launch{
                try{
                    val result=withContext(Dispatchers.IO){captureLayout(context,target,mode,channels,hidden,pins,aliases,labels)}
                    if(latestSelected==target&&latestMode==mode&&latestLabels==labels&&canManageHayTvSources(context)){reviewed=result;if(result==null)status="Kaynak düzeni okunamadı."}
                }catch(cancel:CancellationException){throw cancel}
                catch(_:Exception){status="Düzen okunamadı."}
                finally{busy=false}
            }
        },modifier=Modifier.fillMaxWidth()){Text(if(busy)"Düzen hazırlanıyor…" else "Düzeni önizle")}
    }
    reviewed?.let{preview->
        Text("Tam çıktı (en çok 128 grup ve 128 favori; fazlası işaretlenir). Etiketler kişisel olabilir; güvenli olmayan biçimler boş bırakılır. Kaydetmeden önce incele.",fontSize=11.sp)
        Text(preview.json,fontSize=10.sp)
        Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
            HayTvTextButton(enabled=!busy&&pending==null,onClick={pending=preview;runCatching{picker.launch("HayalOS-kaynak-duzeni.json")}.onFailure{pending=null;status="Dosya seçici açılamadı."}}){Text("İnceledim • Kaydet")}
            HayTvTextButton(enabled=!busy&&pending==null,onClick={reviewed=null}){Text("Vazgeç")}
        }
    }
    if(status.isNotBlank())Text(status,fontSize=11.sp)
}
