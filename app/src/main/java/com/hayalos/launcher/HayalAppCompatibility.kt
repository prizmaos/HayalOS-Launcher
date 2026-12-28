package com.hayalos.launcher

import android.app.ActivityManager
import android.content.Context
import android.content.pm.FeatureInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.zip.ZipFile

internal object AppCompatibilityPolicy {
    enum class EntryPoint(val label:String){
        TV("Android TV giriş noktası bulundu"),
        STANDARD("Normal uygulama giriş noktası bulundu"),
        NONE("Görünür açma noktası yok"),
        UNKNOWN("Giriş noktası okunamadı")
    }
    fun entry(tv:Boolean?,standard:Boolean?):EntryPoint=when{
        tv==true->EntryPoint.TV
        standard==true->EntryPoint.STANDARD
        tv==false&&standard==false->EntryPoint.NONE
        else->EntryPoint.UNKNOWN
    }
    private val abis=setOf("arm64-v8a","armeabi-v7a","armeabi","x86","x86_64","riscv64","mips","mips64")
    fun abiFromEntry(name:String):String? {
        val parts=name.split('/')
        return parts.getOrNull(1)?.takeIf{parts.size==3&&parts[0]=="lib"&&it in abis&&parts[2].endsWith(".so")&&parts[2].length>3}
    }
    enum class AbiEvidence(val label:String){
        MATCH("Kurulu APK'lardaki yerel kitaplık ABI'si cihazla eşleşiyor"),
        NO_MATCH("Okunan yerel kitaplık ABI'si cihazla eşleşmiyor"),
        NO_LIBS("Okunan APK'larda lib dizini bulunmadı"),
        UNKNOWN("Yerel kitaplıklar tam okunamadı")
    }
    fun abiEvidence(complete:Boolean,found:Set<String>,device:Set<String>)=when{
        !complete||device.isEmpty()->AbiEvidence.UNKNOWN
        found.isEmpty()->AbiEvidence.NO_LIBS
        found.any{it in device}->AbiEvidence.MATCH
        else->AbiEvidence.NO_MATCH
    }
}

internal object HayalAppCompatibility {
    data class Feature(val name:String,val supported:Boolean?)
    data class Report(
        val pkg:String,val version:String,val minSdk:Int?,val targetSdk:Int?,val enabled:Boolean?,
        val entry:AppCompatibilityPolicy.EntryPoint,val installer:String?,val signatures:List<String>,
        val abi:AppCompatibilityPolicy.AbiEvidence,val installedAbis:Set<String>,val deviceAbis:Set<String>,
        val requiredFeatures:List<Feature>,val featureCount:Int,val activities:Int,val services:Int,val receivers:Int,val providers:Int,
        val permissions:Int?,val granted:Int?
    )
    fun allowed(c:Context)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN
    @Suppress("DEPRECATION")
    fun inspect(c:Context,pkg:String):Report?=runCatching{
        require(allowed(c)&&ShizukuCommandPolicy.acceptsPackageName(pkg))
        val pm=c.packageManager
        val flags=PackageManager.GET_PERMISSIONS or PackageManager.GET_CONFIGURATIONS or PackageManager.GET_ACTIVITIES or
            PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS or PackageManager.GET_PROVIDERS or
            (if(Build.VERSION.SDK_INT>=28)PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES)
        val info=pm.getPackageInfo(pkg,flags)
        val application=info.applicationInfo
        val tv=runCatching{pm.getLeanbackLaunchIntentForPackage(pkg)!=null}.getOrNull()
        val normal=runCatching{pm.getLaunchIntentForPackage(pkg)!=null}.getOrNull()
        val installer=runCatching{
            if(Build.VERSION.SDK_INT>=30)pm.getInstallSourceInfo(pkg).installingPackageName else pm.getInstallerPackageName(pkg)
        }.getOrNull()
        val signerBytes=if(Build.VERSION.SDK_INT>=28)info.signingInfo?.apkContentsSigners.orEmpty() else info.signatures.orEmpty()
        val hashes=signerBytes.map{signature->MessageDigest.getInstance("SHA-256").digest(signature.toByteArray()).joinToString(""){"%02x".format(it.toInt() and 255)}}.distinct().take(8)
        val required=info.reqFeatures.orEmpty().filter{it.flags and FeatureInfo.FLAG_REQUIRED!=0}
        val glVersion=runCatching{(c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).deviceConfigurationInfo.reqGlEsVersion}.getOrNull()
        val features=required.take(100).map{feature->
            val name=feature.name
            val supported=if(name!=null)runCatching{pm.hasSystemFeature(name,feature.version)}.getOrNull()
                else glVersion?.takeIf{it>0}?.let{it>=feature.reqGlEsVersion}
            Feature(name?:"OpenGL ES ${feature.glEsVersion}",supported)
        }
        val found=linkedSetOf<String>()
        val scanComplete=runCatching{
            val files=HayalAppTools.apkFiles(c,pkg);require(files.size<=64)
            var scanned=0
            files.forEach{f->ZipFile(f).use{zip->
                val entries=zip.entries()
                while(entries.hasMoreElements()){
                    require(++scanned<=200_000)
                    AppCompatibilityPolicy.abiFromEntry(entries.nextElement().name)?.let{found.add(it)}
                }
            }}
            true
        }.getOrDefault(false)
        val device=Build.SUPPORTED_ABIS.toSet()
        val counts=AppDetailFacts.permissionCounts(info.requestedPermissions,info.requestedPermissionsFlags,android.content.pm.PackageInfo.REQUESTED_PERMISSION_GRANTED)
        require(allowed(c))
        // Do not present stale results if the package was replaced while scanning.
        val latest=pm.getPackageInfo(pkg,0)
        require(latest.lastUpdateTime==info.lastUpdateTime)
        Report(pkg,info.versionName.orEmpty(),application?.minSdkVersion,application?.targetSdkVersion,application?.enabled,
            AppCompatibilityPolicy.entry(tv,normal),installer,hashes,AppCompatibilityPolicy.abiEvidence(scanComplete,found,device),found.toSet(),device,
            features,required.size,info.activities.orEmpty().size,info.services.orEmpty().size,info.receivers.orEmpty().size,info.providers.orEmpty().size,
            counts?.declared,counts?.granted)
    }.getOrNull()
}

@Composable
internal fun HayalAppCompatibilityDialog(context:Context,app:TvApp,onDismiss:()->Unit){
    val owner=HayalAppCompatibility.allowed(context)
    var report by remember(app.pkg){mutableStateOf<HayalAppCompatibility.Report?>(null)}
    var done by remember(app.pkg){mutableStateOf(false)}
    var revision by remember{mutableIntStateOf(0)}
    var showHashes by remember{mutableStateOf(false)}
    var showFeatures by remember{mutableStateOf(false)}
    LaunchedEffect(owner,app.pkg,revision){
        report=null;done=false;showHashes=false;showFeatures=false
        if(owner){val value=withContext(Dispatchers.IO){HayalAppCompatibility.inspect(context,app.pkg)}
            if(HayalAppCompatibility.allowed(context)){report=value;done=true}}
    }
    if(!owner){LaunchedEffect(Unit){onDismiss()};return}
    HayalDialogFocusGuard("app_compatibility_${app.pkg}")
    AlertDialog(onDismissRequest=onDismiss,title={Text("Uygulama uyumluluk raporu")},
        text={Column(Modifier.heightIn(max=450.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(7.dp)){
            Text(app.label,fontWeight=FontWeight.Bold,fontSize=17.sp)
            Text("Yalnız kurulu paket ve Android API kanıtları. TV açılış noktası, kumanda veya mağaza sertifikasyonu garantisi değildir.",fontSize=11.sp)
            if(!done)Text("Yerel paket inceleniyor…")
            else if(report==null)Text("Paket okunamadı, değişti veya izinli değil. Herhangi bir veri değiştirilmedi.")
            report?.let{r->
                Text("TV / CİHAZ",fontWeight=FontWeight.Bold)
                Text(r.entry.label)
                Text("Sürüm ${r.version.ifBlank{"bilinmiyor"}} • Durum: ${when(r.enabled){true->"Etkin";false->"Devre dışı";else->"Bilinmiyor"}}")
                Text("Android cihaz API ${Build.VERSION.SDK_INT} • Minimum ${r.minSdk ?: "?"} • Hedef ${r.targetSdk ?: "?"}")
                if(r.minSdk!=null&&r.minSdk>Build.VERSION.SDK_INT)Text("Bildirilen minimum Android sürümü bu cihazdan yüksek.")
                Text("Yerel kitaplık: ${r.abi.label}")
                Text("Kurulu APK ABI: ${r.installedAbis.joinToString().ifBlank{"tespit edilmedi"}} • Cihaz: ${r.deviceAbis.joinToString().ifBlank{"bilinmiyor"}}",fontSize=11.sp)
                Text("Bildirilen zorunlu özellikler: ${r.featureCount} • Okunan ${r.requiredFeatures.size} • desteklenmedi ${r.requiredFeatures.count{it.supported==false}}")
                if(r.requiredFeatures.isNotEmpty()){
                    TextButton(onClick={showFeatures=!showFeatures}){Text(if(showFeatures)"Özellik listesini gizle" else "Zorunlu özellikler")}
                    if(showFeatures)r.requiredFeatures.forEach{f->Text("${f.name}: ${when(f.supported){true->"Var";false->"Yok";else->"Bilinmiyor"}}",fontSize=11.sp)}
                }
                Text("PAKET VE İZİN",fontWeight=FontWeight.Bold)
                Text("Android'in döndürdüğü bileşenler: Etkinlik ${r.activities} • Servis ${r.services} • Alıcı ${r.receivers} • Sağlayıcı ${r.providers}")
                Text(if(r.granted==null||r.permissions==null)"İzin sayısı okunamadı." else "${r.granted} / ${r.permissions} bildirilen izin verilmiş")
                Text("Kurulum yapan paket: ${r.installer ?: "Android bildirmedi"}")
                Text("Etkin imzalayan sertifikalar: ${if(r.signatures.isEmpty())"Okunamadı" else r.signatures.size.toString()}")
                if(r.signatures.isNotEmpty()){
                    TextButton(onClick={showHashes=!showHashes}){Text(if(showHashes)"SHA-256 gizle" else "İmza SHA-256")}
                    if(showHashes)r.signatures.forEach{Text(it,fontSize=10.sp)}
                }
                Text("İmza özeti kimlik kanıtıdır; tek başına güvenilirlik veya Play Store kaynağı kanıtı değildir.",fontSize=11.sp)
            }
        }},
        confirmButton={TextButton(onClick=onDismiss){Text("Kapat")}},
        dismissButton={TextButton(onClick={revision++}){Text("Yenile")}})
}
