package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

internal object HayalContextualTourPolicy {
    data class Tour(val route:String,val title:String,val steps:List<String>)
    val tours=listOf(
        Tour("apps","Uygulama merkezi",listOf("Yön tuşları ile uygulama kartına gel; OK açar.","Kategori şeridinden grupları ve klasörleri seç. Uygulama kartına basılı tuttuğunda yönetim seçenekleri görünür.","Liste / Izgara butonu görünümü değiştirir. Geri ile ana ekrana dön.")),
        Tour("settings","Ayarlar Merkezi",listOf("Ayar başlığı veya aramayla ilgili ayarı bul.","Ayar satırındaki değer gerçek mevcut durumu gösterir. Ön koşul yazıyorsa önce ilgili izin veya bölümü kontrol et.","Kişisel sahneler ve geçmiş bölümünde uygulamadan önce farkları incele.")),
        Tour("haytv","HayPlayer",listOf("Kaynaklar bölümünden izinli bir kanal listesini seç ya da ekle.","Canlı TV, film, dizi veya radyo kategorisini seç; kumanda ile listeyi kaydır.","Oynatma kontrollerini ekranda aç; TV yayınının EPG bilgisi varsa görünür. Yayın erişimi ayrı kontrol edilir.")),
        Tour("haycast","HayCast",listOf("Eşleştirme bölümünü aç ve bağlantı adresini telefonda kullan.","Yalnız kendi telefonuna ait eşleştirmeyi onayla.","Dosya veya medya aktarımında hedefi ve aktarım ilerlemesini kontrol et; içerik paylaşımı senin onayına bağlıdır.")),
        Tour("haybook","HayBook",listOf("Kitaplıktan izinli bir dosyayı veya kitabı seç.","Okuyucu menüsünden yazı, sayfa/sunum ve desteklenen görünüm ayarlarını aç.","Kaldığın yer ve kitap ayrıntıları kitaplıktan yönetilir.")),
        Tour("update","Güncelleme",listOf("Kurulu ve sunulan sürüm bilgilerini karşılaştır.","Yeni sürüm varsa imza ve doğrulama durumuna bak. Farklı imzalı pakette mevcut uygulamayı silme.","İndirme ve Android kurulum ekranı kullanıcının açık onayıyla devam eder.")),
        Tour("storage_overview","Depolama",listOf("Yerel depolama taramasını başlat veya güncel ölçüme bak.","Kategori boyutu ile en büyük dosyaları incele. Kısmi tarama tüm veriyi kapsamaz.","İlgili bölümden dosyaları kendin yönet; bu rehber hiçbir şeyi silmez.")),
        Tour("keytest","Kumanda",listOf("Yön ve OK tuşlarına tek tek bas; görülen gerçek tuş kodlarına bak.","Algılanmayan tuşu tekrar dene; fiziksel aygıt desteği TV üreticisine bağlıdır.","Geri ile testten çık ve gelişmiş kumanda alanından yalnız istediğin işlevi değiştir."))
    )
    fun byRoute(route:String)=tours.firstOrNull{it.route==route}
}
internal object HayalContextualTourController{
    var pendingRoute by mutableStateOf<String?>(null)
        private set
    fun start(c:Context,route:String):Boolean{
        if(AdvancedPrefs.get(c).profile!=HayalProfile.MAIN||HayalContextualTourPolicy.byRoute(route)==null||!HayalSections.pageEnabled(c,route))return false
        pendingRoute=route
        return true
    }
    fun dismiss(){pendingRoute=null}
}
@Composable internal fun HayalContextualTourGuide(ui:UiCtx){
    val ctx=LocalContext.current
    if(!ui.store.mayManageLibrary())return
    InformationCard("Ekranda adım adım turlar"){
        InfoText("Bir tur seçince gerçek uygulama sayfasına gidersin. Rehber hiçbir kontrolü kendiliğinden çalıştırmaz.",muted=true)
        HayalContextualTourPolicy.tours.chunked(2).forEach{batch->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                batch.forEach{tour->
                    InfoActionButton(tour.title,Modifier.weight(1f),enabled=HayalSections.pageEnabled(ctx,tour.route)){
                        if(ui.store.mayManageLibrary()&&HayalContextualTourController.start(ctx,tour.route))ui.go(tour.route)
                    }
                }
            }
        }
    }
}
@Composable internal fun HayalContextualScreenTour(page:String){
    val ctx=LocalContext.current
    val route=HayalContextualTourController.pendingRoute
    if(route==null)return
    if(AdvancedPrefs.get(ctx).profile!=HayalProfile.MAIN){LaunchedEffect(route){HayalContextualTourController.dismiss()};return}
    if(page!=route)return
    val tour=HayalContextualTourPolicy.byRoute(route)?:return
    var step by remember(route){mutableIntStateOf(0)}
    HayalDialogFocusGuard("hayal_contextual_tour_"+route)
    AlertDialog(onDismissRequest={HayalContextualTourController.dismiss()},title={Text(tour.title+" • "+(step+1)+"/"+tour.steps.size)},text={Text(tour.steps[step])},
        confirmButton={TextButton(onClick={if(step<tour.steps.lastIndex)step++ else HayalContextualTourController.dismiss()}){Text(if(step<tour.steps.lastIndex)"Sonraki"else "Ekranı kullan")}},
        dismissButton={Row{
            if(step>0)TextButton(onClick={step--}){Text("Önceki")}
            TextButton(onClick={HayalContextualTourController.dismiss()}){Text("Kapat")}
        }})
}
