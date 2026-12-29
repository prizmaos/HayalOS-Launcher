package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Child card playback is bound to the reviewed local catalog entry, never to a guessed title. */
internal object HayTvFamilyPreviewPolicy {
    fun automaticAllowed(profile:String)=profile!="CHILD"
    fun allowed(state:HayTvFamilyAgePolicy.State,source:IptvSource,entry:IptvEntry,kind:String,locks:Set<String>):Boolean{
        if(!state.valid()||entry.sourceId!=source.id||entry.id.isBlank()||"${source.id}|${entry.id}" in locks)return false
        val actualKind=if(hayRadioKind(entry.kind,entry.group,source.id,source.type,entry.streamUrl))"radio" else entry.kind
        return kind in setOf("movie","series","episode","live","radio")&&actualKind==kind&&
            HayTvFamilyAgePolicy.allows("CHILD",state,source,entry)
    }
}

private data class FamilyPreviewMatch(val source:IptvSource,val entry:IptvEntry,val age:Int?)
private val familyPreviewCacheAge=12L*60*60*1000

private fun familyPreviewSource(context:Context,id:String):IptvSource?{
    if(id.isBlank())return null
    val builtins=HAYALOS_BUILTIN_IPTV_SOURCES+HAYALOS_OPEN_FILMS
    val source=(builtins+IptvVault.load(context)).distinct().filter{it.id==id}.singleOrNull()?:return null
    return source.takeIf{
        if(builtins.any{b->b.id==id})HayTvSourceConsent.builtInAllowed(context,it)
        else HayTvSourceConsent.accepted(context,it.address,it.type)
    }
}
private fun familyPreviewLocks(context:Context)=context.getSharedPreferences("haytv_player",Context.MODE_PRIVATE)
    .getStringSet("locked_channels",emptySet()).orEmpty().toSet()

private fun familyPreviewMatch(context:Context,media:MosaicMediaEntry,kind:String):FamilyPreviewMatch?=runCatching{
    if(!HayalSections.enabled(context,"player")||media.sourceItemId.isBlank())return@runCatching null
    val source=familyPreviewSource(context,media.sourceId)?:return@runCatching null
    // Read only the exact-config encrypted cache. Do not fetch a catalog, trailer or stream.
    val entry=IptvVault.readCatalog(context,source,familyPreviewCacheAge)
        .singleOrNull{it.id==media.sourceItemId&&it.sourceId==source.id}?:return@runCatching null
    val state=HayTvFamilyAgeStore.read(context)
    if(!HayTvFamilyPreviewPolicy.allowed(state,source,entry,kind,familyPreviewLocks(context)))return@runCatching null
    FamilyPreviewMatch(source,entry,HayTvFamilyAgePolicy.age(state,source,entry))
}.getOrNull()

/** No posters, trailers, outside-app deep links, provider probes or suggested siblings in child detail. */
@Composable
internal fun HayTvChildPreviewCard(media:MosaicMediaEntry,kind:String,onClose:()->Unit,onPlay:(MosaicMediaEntry)->Unit){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var revision by remember{mutableIntStateOf(0)}
    val prefs=remember(context){
        listOf(HayTvFamilyAgeStore.prefs(context),
            context.getSharedPreferences("haytv_player",Context.MODE_PRIVATE),
            context.getSharedPreferences("hayalos_iptv_secure",Context.MODE_PRIVATE),
            context.getSharedPreferences("haytv_source_consent_v2",Context.MODE_PRIVATE))
    }
    DisposableEffect(prefs){
        val listener=android.content.SharedPreferences.OnSharedPreferenceChangeListener{_,_->revision++}
        prefs.forEach{it.registerOnSharedPreferenceChangeListener(listener)}
        onDispose{prefs.forEach{it.unregisterOnSharedPreferenceChangeListener(listener)}}
    }
    val identity=remember(media.sourceId,media.sourceItemId,kind,revision){Any()}
    val currentIdentity by rememberUpdatedState(identity)
    var item by remember(identity){mutableStateOf<FamilyPreviewMatch?>(null)}
    var loading by remember(identity){mutableStateOf(true)}
    var opening by remember(identity){mutableStateOf(false)}
    var error by remember(identity){mutableStateOf("")}
    LaunchedEffect(identity){
        try{
            val match=withContext(Dispatchers.IO){familyPreviewMatch(context,media,kind)}
            if(currentIdentity===identity&&AdvancedPrefs.get(context).profile==HayalProfile.CHILD)item=match
        }finally{loading=false}
    }
    val selected=item
    AlertDialog(onDismissRequest=onClose,title={Text("Aile güvenli önizleme")},
        text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            if(loading)Text("Ebeveyn değerlendirmesi kontrol ediliyor…")
            else if(selected==null){
                Text("Bu içerik için güvenli yerel katalog eşleşmesi veya yaş izni bulunamadı.")
                Text("Ebeveyn değerlendirmesini ve kaynak erişimini HayPlayer üzerinden kontrol edin.")
            }else{
                Text(selected.entry.name.take(120))
                Text(HayTvFamilyAgePolicy.label(selected.age))
                if(selected.age==null)Text("Ebeveyn bilinmeyen yaşa açıkça izin verdi.")
                if(kind=="series")Text("Her bölüm oynatmadan önce ayrıca denetlenir.")
                if(kind=="live"||kind=="radio")Text("Canlı yayının içeriği değişebilir; değerlendirme her programa güvence değildir.")
                Text("Otomatik fragman, harici bağlantı ve canlı önizleme çocuk profilinde kapalıdır.")
            }
            if(error.isNotBlank())Text(error)
        }},
        confirmButton={
            if(selected!=null&&!loading)TextButton(enabled=!opening,onClick={
                opening=true;error=""
                scope.launch{
                    try{
                        val fresh=withContext(Dispatchers.IO){familyPreviewMatch(context,media,kind)}
                        val profile=AdvancedPrefs.get(context).profile
                        if(fresh==selected&&profile==HayalProfile.CHILD&&currentIdentity===identity&&
                            HayalSections.enabled(context,"player")&&familyPreviewSource(context,media.sourceId)==selected.source&&
                            HayTvFamilyPreviewPolicy.allowed(HayTvFamilyAgeStore.read(context),selected.source,selected.entry,kind,familyPreviewLocks(context))){
                            // Only the existing HayPlayer source/item handoff, never a direct stream or app.
                            onPlay(media.copy(title=selected.entry.name,packageName="",intentUri="",streamUrl="",sourceName=selected.source.name))
                        }else{item=null;error="Kaynak veya aile izni değişti."}
                    }finally{opening=false}
                }
            }){Text(if(opening)"Kontrol ediliyor…" else "HayPlayer'da aç")}
        },dismissButton={TextButton(onClick=onClose){Text("Kapat")}})
}
