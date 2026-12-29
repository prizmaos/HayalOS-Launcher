package com.hayalos.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

/** Radio is a distinct content experience, never advertised as a TV programme or invented frequency. */
@Composable
internal fun HomeRadioDetailDialog(entry:MosaicMediaEntry,entries:List<MosaicMediaEntry>,onPlay:(MosaicMediaEntry)->Unit,onClose:()->Unit){
    val context=LocalContext.current
    if(AdvancedPrefs.get(context).profile==HayalProfile.CHILD){
        HayTvChildPreviewCard(entry,"radio",onClose,onPlay)
        return
    }
    val theme=LocalTheme.current
    val openingProfile=remember(entry.id){AdvancedPrefs.get(context).profile}
    var selected by remember(entry.id){mutableStateOf(entry)}
    var favoriteRevision by remember{mutableIntStateOf(0)}
    HayalDialogFocusGuard("home_radio_detail_${entry.id}")
    fun sourceAllowed(item:MosaicMediaEntry):Boolean{
        if(AdvancedPrefs.get(context).profile!=openingProfile||!HayalSections.enabled(context,"player")||
            item.sourceId.isBlank()||item.sourceItemId.isBlank())return false
        val locked=context.getSharedPreferences("haytv_player",android.content.Context.MODE_PRIVATE)
            .getStringSet("locked_channels",emptySet()).orEmpty()
        if("${item.sourceId}|${item.sourceItemId}" in locked)return false
        val builtin=HAYALOS_BUILTIN_IPTV_SOURCES.firstOrNull{it.id==item.sourceId}
        return if(builtin!=null)HayTvSourceConsent.builtInAllowed(context,builtin)else IptvVault.load(context).any{it.id==item.sourceId}
    }
    val actual=entries.distinctBy{it.sourceId+"|"+it.sourceItemId}
    fun sibling(direction:Int):MosaicMediaEntry?{
        val index=actual.indexOfFirst{it.sourceId==selected.sourceId&&it.sourceItemId==selected.sourceItemId}
        if(index<0)return null
        return generateSequence(index+direction){it+direction}.takeWhile{it in actual.indices}.map{actual[it]}.firstOrNull(::sourceAllowed)
    }
    val allowed=sourceAllowed(selected)
    val mini=HayRadioMini.entry?.takeIf{it.sourceId==selected.sourceId&&it.id==selected.sourceItemId}
    val owner=openingProfile==HayalProfile.MAIN
    val favorite=remember(selected.id,selected.sourceId,favoriteRevision){owner&&IptvVault.isFavorite(IptvVault.favorites(context),selected.sourceItemId,selected.sourceId)}
    AlertDialog(onDismissRequest=onClose,title={Text(selected.title)},
        text={
            Column(Modifier.heightIn(max=340.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("CANLI RADYO • SES YAYINI")
                if(selected.artwork.isNotBlank())AsyncImage(model=selected.artwork,contentDescription=selected.title,
                    modifier=Modifier.fillMaxWidth().height(105.dp),contentScale=ContentScale.Fit)
                if(selected.subtitle.isNotBlank())Text("Kategori: ${selected.subtitle}")
                if(selected.sourceName.isNotBlank())Text("Kaynak: ${selected.sourceName}")
                Text(if(allowed)"Yayın kaynağı seçilebilir."else"Yayın kaynağına erişim yok veya kaynak izni kaldırılmış.")
                Text("FM frekansı veya bitrate, kaynak tarafından sağlanmadıkça gösterilmez.")
                if(mini!=null&&allowed){
                    if(HayRadioMini.trackTitle.isNotBlank())Text("Şu an: ${HayRadioMini.trackTitle}")
                    if(HayRadioMini.trackArtist.isNotBlank())Text("Sanatçı: ${HayRadioMini.trackArtist}")
                    if(HayRadioMini.trackAlbum.isNotBlank())Text("Albüm: ${HayRadioMini.trackAlbum}")
                    if(HayRadioMini.nowPlaying.isNotBlank())Text(HayRadioMini.nowPlaying)
                    if(HayRadioMini.audioChannels>0)Text("Ses kanalı: ${HayRadioMini.audioChannels}")
                    if(HayRadioMini.status.isNotBlank())Text(HayRadioMini.status)
                    GlassButton(if(HayRadioMini.requested)"Duraklat"else"Devam et",Icons.Rounded.PlayArrow){
                        if(sourceAllowed(selected)&&HayRadioMini.entry?.sourceId==selected.sourceId&&HayRadioMini.entry?.id==selected.sourceItemId)HayRadioMini.toggle()
                    }
                }
                if(owner&&allowed)GlassButton(if(favorite)"Favoriden çıkar"else"Favoriye ekle",Icons.Rounded.Star,selected=favorite){
                    if(sourceAllowed(selected)&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN){
                        IptvVault.toggleFavorite(context,selected.sourceItemId,selected.sourceId);favoriteRevision++
                    }
                }
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    GlassButton("Önceki radyo",Icons.Rounded.PlayArrow,enabled=sibling(-1)!=null){sibling(-1)?.let{selected=it}}
                    GlassButton("Sonraki radyo",Icons.Rounded.PlayArrow,enabled=sibling(1)!=null){sibling(1)?.let{selected=it}}
                }
            }
        },confirmButton={TextButton(enabled=allowed,onClick={if(sourceAllowed(selected)){onClose();onPlay(selected)}}){Text("HayPlayer'da dinle")}},
        dismissButton={TextButton(onClick=onClose){Text("Kapat")}})
}
