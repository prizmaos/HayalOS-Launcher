package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

internal object HayTvRecordingBudget{
    private val lock=Any()
    private const val RESERVE="recording_reserve_mib"
    private const val CAP="recording_cap_mib"
    private const val QUALITY="recording_hls_quality_v1"
    private fun prefs(context:Context)=context.getSharedPreferences("haytv_player",Context.MODE_PRIVATE)
    fun read(context:Context):HayTvRecordingBudgetPolicy.Settings=runCatching{
        HayTvRecordingBudgetPolicy.Settings(prefs(context).getInt(RESERVE,64),prefs(context).getInt(CAP,2048),runCatching{HayTvRecordingQualityPolicy.Quality.valueOf(prefs(context).getString(QUALITY,"BEST").orEmpty())}.getOrDefault(HayTvRecordingQualityPolicy.Quality.BEST)).takeIf{it.valid()}
    }.getOrNull()?:HayTvRecordingBudgetPolicy.Settings()
    fun change(context:Context,expected:HayTvRecordingBudgetPolicy.Settings,next:HayTvRecordingBudgetPolicy.Settings):Boolean=synchronized(lock){
        if(!canManageHayTvSources(context)||!next.valid()||read(context)!=expected)return@synchronized false
        prefs(context).edit().putInt(RESERVE,next.reserveMiB).putInt(CAP,next.capMiB).putString(QUALITY,next.quality.name).commit()&&read(context)==next
    }
    fun canStart(context:Context)=HayTvRecordingBudgetPolicy.canWriteMedia(read(context),context.filesDir.usableSpace,0)
    fun requireStart(context:Context,budget:HayTvRecordingBudgetPolicy.Settings=read(context)){
        if(!HayTvRecordingBudgetPolicy.canWriteMedia(budget,context.filesDir.usableSpace,0))throw HayTvRecordingSpaceException("Kayıt ve sonlandırma için boş alan yetersiz.")
    }
    fun <T> withWriteSpace(folder:File,budget:HayTvRecordingBudgetPolicy.Settings,plannedBytes:Long,write:()->T):T=synchronized(lock){
        if(!HayTvRecordingBudgetPolicy.canWriteMedia(budget,folder.usableSpace,plannedBytes))throw HayTvRecordingSpaceException("Kayıt için ayrılan boş alan sınırına ulaşıldı.")
        write()
    }
    fun <T> withFinalizationSpace(folder:File,budget:HayTvRecordingBudgetPolicy.Settings,plannedBytes:Long,write:()->T):T=synchronized(lock){
        if(!HayTvRecordingBudgetPolicy.canWrite(budget,folder.usableSpace,plannedBytes))throw HayTvRecordingSpaceException("Kayıt sonlandırma alanı yetersiz.")
        write()
    }
}
internal class HayTvRecordingSpaceException(message:String):IllegalStateException(message)

@Composable
internal fun HayTvRecordingBudgetPanel(context:Context){
    var settings by remember{mutableStateOf(HayTvRecordingBudget.read(context))}
    var networkMode by remember{mutableIntStateOf(HayTvRecordingNetworkPrefs.read(context))}
    var message by remember{mutableStateOf("")}
    val allowed=canManageHayTvSources(context)
    fun update(next:HayTvRecordingBudgetPolicy.Settings){
        if(HayTvRecordingBudget.change(context,settings,next)){
            settings=next;message="Yeni kayıtlar için depolama politikası kaydedildi."
        }else message="Ayar değişti veya erişim kapalı."
    }
    fun cycle(options:List<Int>,current:Int)=options[(options.indexOf(current)+1)%options.size]
    Text("Yerel kayıt depolama politikası",fontSize=12.sp)
    Text("USB ve Drive kayıtları da önce cihazda hazırlanır. Boş alan korunur; kayıtlar otomatik silinmez. Değişiklikler sonraki kayıt başlangıcında geçerli olur.",fontSize=11.sp)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
        HayTvTextButton(enabled=allowed,onClick={update(settings.copy(reserveMiB=cycle(HayTvRecordingBudgetPolicy.reserves,settings.reserveMiB)))},modifier=Modifier.weight(1f)){
            Text("Boş alan bırak: ${settings.reserveMiB} MiB")
        }
        HayTvTextButton(enabled=allowed,onClick={update(settings.copy(capMiB=cycle(HayTvRecordingBudgetPolicy.caps,settings.capMiB)))},modifier=Modifier.weight(1f)){
            Text("Kayıt sınırı: ${settings.capMiB} MiB")
        }
    }
    HayTvTextButton(enabled=allowed,onClick={val options=HayTvRecordingQualityPolicy.Quality.values();update(settings.copy(quality=options[(settings.quality.ordinal+1)%options.size]))},modifier=Modifier.fillMaxWidth()){Text("HLS kayıt kalitesi: "+settings.quality.label)}
    Text("Çok varyantlı HLS kaynaklarında gerçek varyant seçilir. Tek kalite veya doğrudan dosya aynen kaydedilir; dönüştürme yapılmaz. Uygun varyant yoksa açık sınır seçimi durdurulur.",fontSize=11.sp)
    Text("Medya yazımlarında sonlandırma için ayrıca 2 MiB korunur.",fontSize=11.sp)
    HayTvTextButton(enabled=allowed,onClick={
        val next=cycle(HayTvRecordingNetworkPolicy.options,networkMode)
        if(HayTvRecordingNetworkPrefs.change(context,networkMode,next)){
            networkMode=next;message="Yeni kayıt bağlantısı ayarı kaydedildi."
        }else message="Bağlantı ayarı değişti veya erişim kapalı."
    },modifier=Modifier.fillMaxWidth()){Text("Kayıt bağlantısı: "+HayTvRecordingNetworkPolicy.label(networkMode))}
    Text("Bağlanma/okuma zaman aşımı yalnız yeni kayıtlar için değişir. Normal izleme etkilenmez.",fontSize=11.sp)
    var usableNow by remember(context){mutableLongStateOf(context.filesDir.usableSpace)}
    LaunchedEffect(context){while(true){usableNow=context.filesDir.usableSpace;kotlinx.coroutines.delay(2000L)}}
    val recordableBytes=remember(settings,usableNow){HayTvRecordingBudgetPolicy.safeMediaBytes(settings,usableNow)}
    val lowHeadroom=remember(settings,usableNow){HayTvRecordingBudgetPolicy.isLowHeadroom(settings,usableNow)}
    if(recordableBytes>0L){
        val sdMin=HayTvRecordingBudgetPolicy.estimatedMinutes(recordableBytes,4)
        val hdMin=HayTvRecordingBudgetPolicy.estimatedMinutes(recordableBytes,8)
        Text("Ayrılabilir tek kayıt alanı: ${StorageOverview.size(recordableBytes)} • Tahmini ~$sdMin dk (4 Mbps) / ~$hdMin dk (8 Mbps)",fontSize=11.sp)
    }
    if(lowHeadroom)Text("Uyarı: Ayrılan boş alana yaklaşılıyor; uzun kayıttan önce yer açılması önerilir.",fontSize=11.sp)
    if(!HayTvRecordingBudget.canStart(context))Text("Şu anda ayrılması gereken boş alan yetersiz. Zamanlı kayıt başlangıcında yeniden ölçülür.",fontSize=11.sp)
    if(message.isNotBlank())Text(message,fontSize=11.sp)
}
