package com.hayalos.launcher

import android.content.Context
import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date

/** Owner-only source receipts, not a licence certification or wallpaper recovery catalog. */
@Composable
internal fun WallpaperSourceLicenseDialog(onClose:()->Unit){
    val context=LocalContext.current
    if(AdvancedPrefs.get(context).profile!=HayalProfile.MAIN)return
    val prefs=remember(context){context.getSharedPreferences("hayalos_advanced",Context.MODE_PRIVATE)}
    val selected=WallpaperState.uri
    val active=WallpaperCreditPrefs.read(prefs,selected)
    var revision by remember { mutableIntStateOf(0) }
    val history=remember(revision,selected,active){WallpaperCreditPrefs.history(prefs)}
    var clearConfirm by remember {mutableStateOf(false)}
    fun owner()=AdvancedPrefs.get(context).profile==HayalProfile.MAIN
    fun open(url:String){
        if(!owner())return
        runCatching{context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))}
            .onFailure{Toast.makeText(context,"Bağlantıyı açacak uygulama bulunamadı.",Toast.LENGTH_SHORT).show()}
    }
    HayalDialogFocusGuard("wallpaper_source_license")
    AlertDialog(onDismissRequest=onClose,title={Text("Arka plan • Kaynak ve lisans")},text={
        Column(Modifier.heightIn(max=430.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("SEÇİLİ SABİT ARKA PLAN",style=MaterialTheme.typography.labelLarge)
            if(active!=null){
                WallpaperCreditEntry(active,null,::open){
                    if(owner()){
                        val board=context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        board?.setPrimaryClip(ClipData.newPlainText("Görsel atfı",
                            listOf(active.title.removePrefix("File:"),active.artist,active.license,active.page).filter{it.isNotBlank()}.joinToString(" • ")))
                    }
                }
            }else{
                Text(when{
                    selected==null -> "Temanın varsayılan arka planı."
                    selected.startsWith("hayal-art://") -> "HayalOS yerel sanat sahnesi."
                    selected.startsWith("hayal-photo://")||selected.startsWith("content://") -> "Kişisel galeri seçimi; lisans bilgisi otomatik olarak doğrulanmadı."
                    else -> "Bu kayıt için doğrulanmış Commons kaynak bilgisi yok."
                })
            }
            Text("Zamanlama, bölüm sahneleri ve yerel video görüntüleri bu sabit görselden bağımsızdır. Kişisel dosyalarda kullanım hakkı kullanıcıya aittir.")
            HorizontalDivider()
            Text("SON COMMONS SEÇİMLERİ • ${history.size}/20",style=MaterialTheme.typography.labelLarge)
            if(history.isEmpty())Text("Henüz seçim geçmişi yok. Yeni Commons seçimleri burada görünür.")
            history.forEach{item->
                WallpaperCreditEntry(item.credit,item.selectedAt,::open,null)
                HorizontalDivider()
            }
            Text("Kaynak sayfasındaki lisans koşulları ve değişiklik belirtme gerekliliklerini ayrıca kontrol edin. Geçmişte özel dosya adresi veya indirme bağlantısı tutulmaz.")
        }
    },confirmButton={TextButton(onClick=onClose){Text("Kapat")}},dismissButton={
        if(history.isNotEmpty())TextButton(onClick={clearConfirm=true}){Text("Geçmişi temizle")}
    })
    if(clearConfirm){
        HayalDialogFocusGuard("wallpaper_history_clear")
        AlertDialog(onDismissRequest={clearConfirm=false},title={Text("Kaynak geçmişini temizle")},
            text={Text("Yalnız eski Commons seçim kayıtları silinir; mevcut arka plan ve onun kaynak bilgisi korunur.")},
            confirmButton={TextButton(onClick={
                if(owner()&&WallpaperCreditPrefs.clearHistory(prefs))revision++
                clearConfirm=false
            }){Text("Temizle")}},dismissButton={TextButton(onClick={clearConfirm=false}){Text("Vazgeç")}})
    }
}

@Composable
private fun WallpaperCreditEntry(credit:WallpaperCredit,at:Long?,open:(String)->Unit,copy:(()->Unit)?){
    if(!WallpaperCreditPolicy.valid(credit))return
    Text(credit.title.removePrefix("File:"),style=MaterialTheme.typography.titleSmall)
    Text("Yazar: "+credit.artist.ifBlank{"Belirtilmedi"}+" • "+credit.license)
    at?.let{Text("Seçim: "+DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(Date(it)))}
    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
        TextButton(onClick={open(credit.page)}){Text("Kaynak")}
        WallpaperCreditPolicy.licensePage(credit)?.let{page->TextButton(onClick={open(page)}){Text("Lisans")}}
        copy?.let{action->TextButton(onClick=action){Text("Atfı kopyala")}}
    }
}
