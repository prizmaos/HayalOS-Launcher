package com.hayalos.launcher

internal object HayalTroubleshootPolicy{
    enum class Topic(val label:String,val route:String,val instruction:String){
        PLAYER("HayPlayer","haytv","Kaynaklar bölümünde izinli kaynağı seç; kaynak sağlığı raporunu ve oynatıcı ayarını kontrol et. Ağ durumu tek başına bir yayının çalıştığını göstermez."),
        CAST("HayCast","haycast","TV ve telefonu aynı güvenilir yerel ağa bağla, eşleştirme ekranını aç ve bekleyen cihazı onayla. Onaylı cihaz sayısı çevrimiçi bağlantı garantisi değildir."),
        REMOTE("Kumanda","keytest","Tuş testi ekranında yön, OK ve geri tuşlarına sırayla bas. Algılanmayan fiziksel tuşları kumanda ayarından incele."),
        BOOK("HayBook","haybook","Kitaplığından izinli bir dosyayı aç. PDF görüntüsü ile metin tabanlı kitap farklıdır; desteklenmeyen formatta dosya bilgisine bak."),
        UPDATE("Güncelleme","update","Güncelleme merkezinde resmî sürümü kontrol et. İmza eşleşmezse mevcut uygulamayı silmeden önce yedek ve doğru imzalı paket gerekir.")
    }
    enum class Network(val label:String){UNKNOWN("Ölçülemedi"),OFFLINE("Etkin ağ yok"),CONNECTED("Ağ var, internet doğrulanmadı"),VALIDATED("Android interneti doğruladı")}
    data class Snapshot(val network:Network=Network.UNKNOWN,val sources:Int?=null,val paired:Int?=null,val inputDevices:Int?=null,val freeMb:Long?=null,val version:String?=null)
    data class Observation(val label:String,val value:String,val attention:Boolean=false)
    fun rows(topic:Topic,s:Snapshot):List<Observation> = buildList{
        if(topic in setOf(Topic.PLAYER,Topic.CAST,Topic.UPDATE))add(Observation("İnternet",s.network.label,s.network in setOf(Network.OFFLINE,Network.CONNECTED)))
        if(topic==Topic.PLAYER)s.sources?.let{add(Observation("Onaylı kaynaklar",it.toString(),it==0))}
        if(topic==Topic.CAST)s.paired?.let{add(Observation("Onaylı cihazlar",it.toString(),it==0))}
        if(topic==Topic.REMOTE)add(Observation("Fiziksel giriş aygıtları",s.inputDevices?.toString()?:"Ölçülemedi",s.inputDevices==0))
        if(topic in setOf(Topic.BOOK,Topic.UPDATE))add(Observation("Boş depolama",s.freeMb?.let{"$it MB"}?:"Ölçülemedi",s.freeMb?.let{it<300}==true))
        if(topic==Topic.UPDATE)add(Observation("Kurulu sürüm",s.version?:"Ölçülemedi"))
    }
}
