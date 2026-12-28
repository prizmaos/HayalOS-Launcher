package com.hayalos.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun MediaDetailAppearanceDialog(initial:MediaDetailAppearancePolicy.Settings,onSave:(MediaDetailAppearancePolicy.Settings)->Boolean,onDismiss:()->Unit){
    var draft by remember(initial){mutableStateOf(initial)}
    var failed by remember(initial){mutableStateOf(false)}
    HayalDialogFocusGuard("media_detail_appearance")
    AlertDialog(onDismissRequest=onDismiss,title={Text("Görünüm ve eylemler")},text={
        Column(Modifier.heightIn(max=400.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(5.dp)){
            Text("Bu tema ve profil için seç. Oynatma, kaynak, içerik bilgisi ve kapatma eylemleri her zaman korunur.")
            DetailButton("Favori düğmesi: "+(if(draft.showFavorite)"Açık" else "Kapalı"),Icons.Rounded.Favorite,Modifier.fillMaxWidth(),focusKey="detail_appearance_favorite"){draft=draft.copy(showFavorite=!draft.showFavorite)}
            DetailButton("İzleme listesi: "+(if(draft.showWatchlist)"Açık" else "Kapalı"),Icons.Rounded.Bookmark,Modifier.fillMaxWidth(),focusKey="detail_appearance_watchlist"){draft=draft.copy(showWatchlist=!draft.showWatchlist)}
            DetailButton("Rafta gezinme: "+(if(draft.showNavigation)"Açık" else "Kapalı"),Icons.Rounded.NavigateNext,Modifier.fillMaxWidth(),focusKey="detail_appearance_navigation"){draft=draft.copy(showNavigation=!draft.showNavigation)}
            DetailButton("Benzer içerikler: "+(if(draft.showSimilar)"Açık" else "Kapalı"),Icons.Rounded.Movie,Modifier.fillMaxWidth(),focusKey="detail_appearance_similar"){draft=draft.copy(showSimilar=!draft.showSimilar)}
            DetailButton("Yazı boyutu: %${draft.textScale}",Icons.Rounded.TextFields,Modifier.fillMaxWidth(),focusKey="detail_appearance_scale"){
                val scales=MediaDetailAppearancePolicy.scales;draft=draft.copy(textScale=scales[(scales.indexOf(draft.textScale)+1)%scales.size])
            }
            Text("Yazı büyütme yalnız ana bilgi penceresinde kullanılır. %120 seçildiğinde kompakt görünüm yerine tam pencere açılır.")
            DetailButton("Varsayılanları geri getir",Icons.Rounded.Restore,Modifier.fillMaxWidth(),focusKey="detail_appearance_reset"){draft=MediaDetailAppearancePolicy.Settings()}
            if(failed)Text("Ayar kaydedilemedi; önceki seçim korunuyor.")
        }
    },confirmButton={TextButton(enabled=draft.valid()&&draft!=initial,onClick={if(onSave(draft))onDismiss()else failed=true}){Text("Kaydet")}},
        dismissButton={TextButton(onClick=onDismiss){Text("Vazgeç")}})
}
