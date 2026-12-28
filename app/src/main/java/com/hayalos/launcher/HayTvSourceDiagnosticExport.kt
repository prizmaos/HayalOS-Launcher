package com.hayalos.launcher

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class DiagnosticReview(val source:IptvSource,val capturedAt:Long,val json:String)

/** Local-only report. Source identity is checked but is never written to the report. */
internal fun sourceStillCurrent(context:Context,source:IptvSource):Boolean =
    canManageHayTvSources(context) && (
        IptvVault.load(context).any{it==source} ||
        (HAYALOS_BUILTIN_IPTV_SOURCES+HAYALOS_OPEN_FILMS).any{it==source&&HayTvSourceConsent.builtInAllowed(context,it)}
    )

private fun captureLocalDiagnostics(context:Context,source:IptvSource,now:Long):DiagnosticReview?{
    if(!sourceStillCurrent(context,source))return null
    val summary=runCatching{IptvHomeContentRepository.sourceCatalogSummary(context,source)}.getOrNull()
    val history=HayTvSourceProbeHistoryStore(context).read(source,now)
    val frame=HayTvFrameSampleStore(context).read(source,now)
    if(!sourceStillCurrent(context,source))return null
    return DiagnosticReview(source,now,HayTvSourceDiagnosticPolicy.report(source.type,now,summary,history,frame))
}

private fun writeReviewedDiagnostics(context:Context,uri:Uri,reviewed:DiagnosticReview):String{
    if(uri.scheme!="content"||!sourceStillCurrent(context,reviewed.source))return "Kaydetme iptal edildi; kaynak veya profil artık geçerli değil."
    // Cleared history, changed source, opted-out timing, or newer catalog invalidate the reviewed payload.
    val fresh=captureLocalDiagnostics(context,reviewed.source,reviewed.capturedAt)
    if(fresh?.json!=reviewed.json||!sourceStillCurrent(context,reviewed.source))return "Rapor değişti; yeniden önizleyip kaydet."
    return writeHayTvDiagnosticFile(context,uri,reviewed.json){sourceStillCurrent(context,reviewed.source)}
}

internal fun writeHayTvDiagnosticFile(context:Context,uri:Uri,json:String,maxBytes:Int=8192,allowed:()->Boolean):String{
    if(uri.scheme!="content"||!allowed())return "Kaydetme iptal edildi."
    val bytes=json.toByteArray(Charsets.UTF_8)
    if(maxBytes !in 8192..65536||bytes.size>maxBytes)return "Rapor boyutu geçersiz."
    try{
        context.contentResolver.openOutputStream(uri,"wt")?.use{
            if(!allowed())return "Kaydetme iptal edildi."
            it.write(bytes)
        }?:return "Belge açılamadı."
    }catch(_:Exception){return "Dosya yazılamadı."}
    val readback=runCatching{
        context.contentResolver.openInputStream(uri)?.use{input->
            val buffer=ByteArray(bytes.size+1)
            var pos=0
            while(pos<buffer.size){
                val n=input.read(buffer,pos,buffer.size-pos)
                if(n<=0)break
                pos+=n
            }
            pos==bytes.size&&buffer.copyOf(pos).contentEquals(bytes)&&input.read()==-1
        }==true
    }.getOrDefault(false)
    return if(readback)"Dosya kaydedildi ve doğrulandı." else "Dosya yazıldı fakat yeniden okunarak doğrulanamadı."
}

@Composable
internal fun HayTvSourceDiagnosticExportPanel(source:IptvSource,inCurrentList:Boolean){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val currentInList by rememberUpdatedState(inCurrentList)
    val currentSource by rememberUpdatedState(source)
    var reviewed by remember(source){mutableStateOf<DiagnosticReview?>(null)}
    var pending by remember(source){mutableStateOf<DiagnosticReview?>(null)}
    var busy by remember(source){mutableStateOf(false)}
    var message by remember(source){mutableStateOf("")}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->
        val ticket=pending
        pending=null
        if(uri!=null&&ticket!=null&&currentInList&&currentSource==ticket.source&&canManageHayTvSources(context)){
            busy=true
            scope.launch{
                try{
                    message=withContext(Dispatchers.IO){
                        if(!currentInList||currentSource!=ticket.source)return@withContext "Kaynak değişti; dosya yazılmadı."
                        writeReviewedDiagnostics(context,uri,ticket)
                    }
                    reviewed=null
                }catch(cancel:CancellationException){throw cancel}
                finally{busy=false}
            }
        }else if(uri!=null)message="Kaydetme iptal edildi; rapor artık geçerli değil."
    }
    if(!canManageHayTvSources(context))return
    Text("Tanı raporu dışa aktar",color=Color.White,fontSize=13.sp)
    Text("Yalnız gerçek yerel ölçümler ve katalog sayıları. Kaynak adı, adres, kimlik, hesap, kanal/film başlığı ve diğer gizli bilgiler dahil edilmez. Yeni bağlantı testi yapılmaz.",color=Color.LightGray,fontSize=11.sp)
    HayTvTextButton(enabled=!busy&&pending==null&&inCurrentList,onClick={
        val target=source;busy=true;message="";reviewed=null
        scope.launch{
            try{
                val result=withContext(Dispatchers.IO){captureLocalDiagnostics(context,target,System.currentTimeMillis())}
                if(currentInList&&currentSource==target&&canManageHayTvSources(context)){
                    reviewed=result
                    if(result==null)message="Kaynak artık geçerli değil."
                }
            }catch(cancel:CancellationException){throw cancel}
            catch(_:Exception){message="Tanı raporu hazırlanamadı."}
            finally{busy=false}
        }
    }){Text(if(busy)"Hazırlanıyor…" else "Kimliksiz raporu önizle")}
    reviewed?.let{preview->
        Text("Dosyaya yazılacak içeriğin tamamı:",color=Color.LightGray,fontSize=11.sp)
        Text(preview.json,color=Color.White,fontSize=11.sp)
        Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
            HayTvTextButton(enabled=!busy&&pending==null&&inCurrentList,onClick={
                if(!canManageHayTvSources(context)||currentSource!=preview.source||!currentInList)return@HayTvTextButton
                pending=preview
                runCatching{picker.launch("HayalOS-kaynak-tani.json")}.onFailure{pending=null;message="Dosya seçici açılamadı."}
            }){Text("İnceledim • Kaydet")}
            HayTvTextButton(enabled=pending==null&&!busy,onClick={reviewed=null}){Text("Vazgeç")}
        }
    }
    if(message.isNotBlank())Text(message,color=Color.White,fontSize=12.sp)
}
