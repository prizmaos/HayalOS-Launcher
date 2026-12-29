package com.hayalos.launcher

internal object HayalTroubleshootPolicy{
    enum class Topic(val label:String,val route:String,val instruction:String){
        PLAYER("HayPlayer","haytv","Kaynaklar bölümünde izinli kaynağı seç; kaynak sağlığı raporunu ve oynatıcı ayarını kontrol et. Ağ durumu tek başına bir yayının çalıştığını göstermez."),
        CAST("HayCast","haycast","TV ve telefonu aynı güvenilir yerel ağa bağla, eşleştirme ekranını aç ve bekleyen cihazı onayla. Onaylı cihaz sayısı çevrimiçi bağlantı garantisi değildir."),
        REMOTE("Kumanda","keytest","Tuş testi ekranında yön, OK ve geri tuşlarına sırayla bas. Algılanmayan fiziksel tuşları kumanda ayarından incele."),
        BOOK("HayBook","haybook","Kitaplığından izinli bir dosyayı aç. PDF görüntüsü ile metin tabanlı kitap farklıdır; desteklenmeyen formatta dosya bilgisine bak."),
        UPDATE("Güncelleme","update","Güncelleme merkezinde resmî sürümü kontrol et. İmza eşleşmezse mevcut uygulamayı silmeden önce yedek ve doğru imzalı paket gerekir."),
        SYSTEM("Sistem","perf","Bellek ve güvenli başlangıç kayıtları gerçek cihaz verisidir; tek başına kök nedeni kanıtlamaz."),
        STORAGE("Depolama","storage_overview","Kök kategoriyi ve kullandığı alanı incele. Uygulama verileri otomatik silinmez."),
        NOTIFICATIONS("Bildirim","permissions","Android bildirim erişimini ve dinleyici bağlantısını kontrol et.")
    }
    enum class Network(val label:String){UNKNOWN("Ölçülemedi"),OFFLINE("Etkin ağ yok"),CONNECTED("Ağ var, internet doğrulanmadı"),VALIDATED("Android interneti doğruladı")}
    data class Snapshot(val network:Network=Network.UNKNOWN,val sources:Int?=null,val paired:Int?=null,val inputDevices:Int?=null,val freeMb:Long?=null,val version:String?=null,val safeMode:Boolean?=null,val crashCount:Int?=null,val lowMemory:Boolean?=null,val notificationAllowed:Boolean?=null,val listenerConnected:Boolean?=null)
    data class Observation(val label:String,val value:String,val attention:Boolean=false)
    fun rows(topic:Topic,s:Snapshot):List<Observation> = buildList{
        if(topic in setOf(Topic.PLAYER,Topic.CAST,Topic.UPDATE))add(Observation("İnternet",s.network.label,s.network in setOf(Network.OFFLINE,Network.CONNECTED)))
        if(topic==Topic.PLAYER)s.sources?.let{add(Observation("Onaylı kaynaklar",it.toString(),it==0))}
        if(topic==Topic.CAST)s.paired?.let{add(Observation("Onaylı cihazlar",it.toString(),it==0))}
        if(topic==Topic.REMOTE)add(Observation("Fiziksel giriş aygıtları",s.inputDevices?.toString()?:"Ölçülemedi",s.inputDevices==0))
        if(topic in setOf(Topic.BOOK,Topic.UPDATE,Topic.STORAGE))add(Observation("Boş depolama",s.freeMb?.let{"$it MB"}?:"Ölçülemedi",s.freeMb?.let{it<300}==true))
        if(topic==Topic.UPDATE)add(Observation("Kurulu sürüm",s.version?:"Ölçülemedi"))
        if(topic==Topic.SYSTEM){
            add(Observation("Güvenli başlangıç",s.safeMode?.let{if(it)"Etkin"else "Kapalı"}?:"Ölçülemedi",s.safeMode==true))
            add(Observation("Son çökme penceresi",s.crashCount?.toString()?:"Ölçülemedi",(s.crashCount?:0)>0))
            add(Observation("Android düşük bellek uyarısı",s.lowMemory?.let{if(it)"Var"else "Yok"}?:"Ölçülemedi",s.lowMemory==true))
        }
        if(topic==Topic.NOTIFICATIONS){
            add(Observation("Bildirim erişimi",s.notificationAllowed?.let{if(it)"İzinli"else "Kapalı"}?:"Ölçülemedi",s.notificationAllowed==false))
            add(Observation("Dinleyici bağlantısı",s.listenerConnected?.let{if(it)"Bağlı"else "Bağlı değil"}?:"Ölçülemedi",s.listenerConnected==false&&s.notificationAllowed==true))
        }
    }
    data class Action(val label:String,val route:String,val reason:String)
    fun actions(topic:Topic,s:Snapshot):List<Action> = buildList{
        if(topic in setOf(Topic.PLAYER,Topic.CAST,Topic.UPDATE)&&s.network in setOf(Network.OFFLINE,Network.CONNECTED))add(Action("Ağ denetimini aç","perf","Android bağlantı doğrulamasını tamamlayamadı; yayın veya sunucu erişimi ölçülmedi."))
        if(topic==Topic.PLAYER&&s.sources==0)add(Action("Kaynak bölümüne git","haytv","Onaylı kaynak sayısı sıfır. İzinli kaynak seç veya ekle."))
        if(topic==Topic.CAST&&s.paired==0)add(Action("Eşleştirmeyi aç","haycast","Onaylı cihaz kaydı yok."))
        if(topic==Topic.REMOTE&&s.inputDevices==0)add(Action("Kumanda testi","keytest","Android fiziksel giriş aygıtı bildirmedi."))
        if(s.freeMb?.let{it<300}==true)add(Action("Depolama denetimi","storage_overview","Ölçülen boş alan 300 MB altında. Kategoriyi incele; silme yapılmaz."))
        if(topic==Topic.SYSTEM&&(s.safeMode==true||(s.crashCount?:0)>0||s.lowMemory==true))add(Action("Sağlık ve kurtarma","perf","Cihazdan okunan çökme / güvenli mod / bellek bulgularını incele."))
        if(topic==Topic.NOTIFICATIONS&&(s.notificationAllowed==false||s.notificationAllowed==true&&s.listenerConnected==false))add(Action("İzin Merkezi","permissions","Yerel izin veya dinleyici bağlantısı kapalı."))
    }
}
