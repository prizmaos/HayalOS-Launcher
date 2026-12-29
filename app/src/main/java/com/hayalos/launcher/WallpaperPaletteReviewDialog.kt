package com.hayalos.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
internal fun WallpaperPaletteReviewDialog(
    themeId:String,wallpaperUri:String,swatch:WallpaperPalettePolicy.Swatch,guest:Boolean,onResult:(Boolean)->Unit,onClose:()->Unit
){
    val context=LocalContext.current
    HayalDialogFocusGuard("wallpaper_palette_review")
    fun allowed()=!guest&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&
        ThemeAppearanceScope.currentId()==themeId&&WallpaperState.uri==wallpaperUri
    val request=remember(themeId,wallpaperUri,swatch){WallpaperAppearancePalettePolicy.proposals(swatch)}
    val review=remember(themeId,wallpaperUri,swatch){if(allowed())ThemeElementAppearancePrefs.reviewPreset(context,themeId,request)else null}
    var selected by remember(review){mutableStateOf(review?.components?.toSet().orEmpty())}
    AlertDialog(
        onDismissRequest=onClose,
        title={Text("Duvar kâğıdından renk • ${swatch.hex}")},
        text={
            Column(Modifier.heightIn(max=320.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(7.dp)){
                Text("Renk, bu temanın seçtiğiniz kategori şeritleri ve dock bileşenlerine uygulanır. Tek tek özelleştirdiğiniz kategoriler korunur; ekran yerleşimi değişmez.")
                if(review==null||review.changes.isEmpty())Text("Değişiklik yok veya görünüm doğrulanamadı.")
                review?.components?.forEach{component->
                    GlassButton(WallpaperAppearancePalettePolicy.label(component),Icons.Rounded.CheckCircle,selected=component in selected){
                        selected=if(component in selected)selected-component else selected+component
                    }
                    review.changes.filter{it.component==component}.forEach{field->
                        Text("${ThemeAppearanceChangePolicy.propertyLabel(field.key)}: ${ThemeAppearanceChangePolicy.beforeLabel(field)} → ${ThemeAppearanceChangePolicy.valueLabel(field.key,field.target)}")
                    }
                }
                Text("Son görünüm değişikliği geri alma kaydı bu işlemle güncellenir.")
            }
        },
        confirmButton={TextButton(enabled=review!=null&&selected.isNotEmpty(),onClick={
            val ok=review!=null&&allowed()&&ThemeElementAppearancePrefs.applyReviewedPreset(context,themeId,review,selected)
            onResult(ok);onClose()
        }){Text("Seçilenleri uygula")}},
        dismissButton={TextButton(onClick=onClose){Text("Vazgeç")}}
    )
}
