package com.hayalos.launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

@Composable
internal fun MediaDetailAppearanceDialog(
    initial:MediaDetailAppearancePolicy.Settings, themeId:String, screenWidthDp:Int, screenHeightDp:Int,
    compactRequested:Boolean, live:Boolean, onSave:(MediaDetailAppearancePolicy.Settings)->Boolean,onDismiss:()->Unit
){
    var draft by remember(initial){mutableStateOf(initial)}
    var failed by remember(initial){mutableStateOf(false)}
    HayalDialogFocusGuard("media_detail_appearance")
    AlertDialog(onDismissRequest=onDismiss,title={Text("Görünüm ve eylemler")},text={
        Column(Modifier.heightIn(max=400.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(5.dp)){
            Text("Bu tema ve profil için seç. Oynatma, kaynak, içerik bilgisi ve kapatma eylemleri her zaman korunur.")
            DetailButton("Düzen: "+draft.template.title,Icons.Rounded.Movie,Modifier.fillMaxWidth(),focusKey="detail_appearance_template"){
                val choices=MediaDetailAppearancePolicy.Template.values()
                draft=draft.copy(template=choices[(draft.template.ordinal+1)%choices.size])
            }
            DetailButton("Aralık: "+draft.density.title,Icons.Rounded.Tune,Modifier.fillMaxWidth(),focusKey="detail_appearance_density"){
                val choices=MediaDetailAppearancePolicy.Density.values()
                draft=draft.copy(density=choices[(draft.density.ordinal+1)%choices.size])
            }
            // The schematic follows the same policy used by the real detail window.
            // A draft never mutates the open detail dialog until confirmed.
            val previewWindow=MediaDetailWindowPolicy.layout(screenWidthDp,screenHeightDp,compactRequested&&MediaDetailAppearancePolicy.canCompact(draft.textScale))
            val previewLayout=MediaDetailPresentation.layout(themeId,screenWidthDp*previewWindow.widthFraction,screenHeightDp*previewWindow.heightFraction,draft.template,draft.density)
            MediaDetailTemplatePreview(previewLayout,live)
            Text("Dar ekranda afiş, dar veya kısa ekranda yayın akışı tek sütuna uyarlanır.")
            DetailButton("Favori düğmesi: "+(if(draft.showFavorite)"Açık" else "Kapalı"),Icons.Rounded.Favorite,Modifier.fillMaxWidth(),focusKey="detail_appearance_favorite"){draft=draft.copy(showFavorite=!draft.showFavorite)}
            DetailButton("İzleme listesi: "+(if(draft.showWatchlist)"Açık" else "Kapalı"),Icons.Rounded.Bookmark,Modifier.fillMaxWidth(),focusKey="detail_appearance_watchlist"){draft=draft.copy(showWatchlist=!draft.showWatchlist)}
            DetailButton("Rafta gezinme: "+(if(draft.showNavigation)"Açık" else "Kapalı"),Icons.Rounded.NavigateNext,Modifier.fillMaxWidth(),focusKey="detail_appearance_navigation"){draft=draft.copy(showNavigation=!draft.showNavigation)}
            DetailButton("Benzer içerikler: "+(if(draft.showSimilar)"Açık" else "Kapalı"),Icons.Rounded.Movie,Modifier.fillMaxWidth(),focusKey="detail_appearance_similar"){draft=draft.copy(showSimilar=!draft.showSimilar)}
            DetailButton("Yazı boyutu: %${draft.textScale}",Icons.Rounded.TextFields,Modifier.fillMaxWidth(),focusKey="detail_appearance_scale"){
                val scales=MediaDetailAppearancePolicy.scales;draft=draft.copy(textScale=scales[(scales.indexOf(draft.textScale)+1)%scales.size])
            }
            DetailButton("Yüksek kontrast: "+(if(draft.highContrast)"Açık" else "Kapalı"),Icons.Rounded.Visibility,Modifier.fillMaxWidth(),focusKey="detail_appearance_contrast"){draft=draft.copy(highContrast=!draft.highContrast)}
            Text("Yazı büyütme bilgi penceresi ve alt bilgi menülerine uygulanır. %120 seçildiğinde kompakt görünüm yerine tam pencere açılır.")
            DetailButton("Varsayılanları geri getir",Icons.Rounded.Restore,Modifier.fillMaxWidth(),focusKey="detail_appearance_reset"){draft=MediaDetailAppearancePolicy.Settings()}
            if(failed)Text("Ayar kaydedilemedi; önceki seçim korunuyor.")
        }
    },confirmButton={TextButton(enabled=draft.valid()&&draft!=initial,onClick={if(onSave(draft))onDismiss()else failed=true}){Text("Kaydet")}},
        dismissButton={TextButton(onClick=onDismiss){Text("Vazgeç")}})
}

@Composable
private fun MediaDetailTemplatePreview(layout:MediaDetailLayout,live:Boolean){
    val stacked=if(live)layout.stackedGuide else layout.heroStacked
    val reverse=if(live)layout.guideFirst && !stacked else layout.posterOnRight && !stacked
    val media=if(live)"Şimdi / Sonraki" else if(layout.landscapeArtwork)"Geniş afiş" else "Dikey afiş"
    val info=if(live)"Yayın akışı" else "İçerik ve oynatma"
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant)
        .padding((layout.horizontalPadding/2).dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
        Text("Yerleşim önizlemesi",style=MaterialTheme.typography.labelMedium)
        if(stacked){
            Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy((layout.spacing/2).dp)){
                MediaDetailPreviewBlock(media,Modifier.fillMaxWidth())
                MediaDetailPreviewBlock(info,Modifier.fillMaxWidth())
            }
        }else{
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy((layout.spacing/2).dp)){
                val mediaWeight=if(live){if(reverse).44f else .475f}else layout.posterFraction
                if(reverse){
                    MediaDetailPreviewBlock(info,Modifier.weight(1f-mediaWeight))
                    MediaDetailPreviewBlock(media,Modifier.weight(mediaWeight))
                }else{
                    MediaDetailPreviewBlock(media,Modifier.weight(mediaWeight))
                    MediaDetailPreviewBlock(info,Modifier.weight(1f-mediaWeight))
                }
            }
        }
    }
}

@Composable
private fun MediaDetailPreviewBlock(label:String,modifier:Modifier){
    Box(modifier.heightIn(min=38.dp).clip(RoundedCornerShape(6.dp))
        .background(MaterialTheme.colorScheme.primaryContainer).padding(4.dp),contentAlignment=Alignment.Center){
        Text(label,color=MaterialTheme.colorScheme.onPrimaryContainer,style=MaterialTheme.typography.labelSmall)
    }
}
