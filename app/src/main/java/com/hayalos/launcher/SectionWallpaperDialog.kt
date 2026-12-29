package com.hayalos.launcher

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Draw behind content only; explicitly placed inside each opaque section root. */
@Composable
internal fun SectionWallpaperLayer(route:String){
    val context=LocalContext.current
    val theme=LocalTheme.current
    val owner=AdvancedPrefs.get(context).profile==HayalProfile.MAIN
    val section=SectionWallpaperPolicy.section(route)?:return
    val choice=remember(owner,theme.id,section,SectionWallpaperPrefs.revision){
        if(owner)SectionWallpaperPrefs.read(context,theme.id,section)else null
    }?:return
    val uri=choice.uri()?:return
    key(theme.id,section,uri){
        rememberWallpaperBitmap(uri)?.let{image->
            Image(image,contentDescription=null,modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Crop,alpha=choice.opacity/100f)
        }
    }
}

@Composable
internal fun SectionWallpaperDialog(onDismiss:()->Unit){
    val context=LocalContext.current
    val theme=LocalTheme.current
    if(AdvancedPrefs.get(context).profile!=HayalProfile.MAIN)return
    var section by remember(theme.id){mutableStateOf("home")}
    val original=remember(theme.id,section,SectionWallpaperPrefs.revision){SectionWallpaperPrefs.read(context,theme.id,section)}
    var draft by remember(theme.id,section,original){mutableStateOf(original?:SectionWallpaperPolicy.Choice())}
    fun <T> next(items:List<T>,current:T)=items[(items.indexOf(current)+1).coerceAtLeast(0)%items.size]
    val photos=remember(AmbientGalleryPrefs.photoRevision){PersonalWallpaperAccess.list(context)}
    val photoChoices=listOf<String?>(null)+photos.map{it.id}
    fun photoLabel(id:String?)=if(id==null)"Yerel sanat" else photos.firstOrNull{it.id==id}?.label?:"Fotoğraf erişilemiyor; sanat kullanılır"
    HayalDialogFocusGuard("section_wallpapers")
    AlertDialog(onDismissRequest=onDismiss,title={Text("Bölüm arka planları")},
        text={
            Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
                Text("Her tema ve bölüm için ayrı sanat sahnesi veya önceden izin verilmiş galeri fotoğrafı. Video ve kitap sayfalarının üzerine çizilmez. Fotoğraf erişilemiyorsa seçilen sanat sahnesi kullanılır. Kaydetmeden bölüm değiştirirsen taslak uygulanmaz.")
                SectionWallpaperPolicy.sections.entries.toList().chunked(2).forEach{row->
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                        row.forEach{(id,label)->FilterChip(selected=section==id,onClick={section=id},label={Text(label)},modifier=Modifier.weight(1f).hayTvFocusOutline())}
                    }
                }
                if(original==null)Text("Ayar okunamadı. Mevcut kayıt korunuyor.")
                else {
                    val previewUri=draft.copy(enabled=true).uri()
                    key(previewUri){
                        rememberWallpaperBitmap(previewUri,personalPreviewLimit=960)?.let{
                            Box(Modifier.fillMaxWidth().aspectRatio(16f/9).background(homeBackgroundBrush(theme))){
                                Image(it,null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop,alpha=draft.opacity/100f)
                            }
                        }
                    }
                    TextButton(onClick={draft=draft.copy(enabled=!draft.enabled)}){Text(if(draft.enabled)"Özel sahne açık" else "Tema varsayılanı")}
                    TextButton(onClick={draft=draft.copy(photoId=next(photoChoices,draft.photoId))}){Text("Görsel: "+photoLabel(draft.photoId))}
                    if(photos.isEmpty())Text("Kişisel görselleri Hayal Galeri bölümünden ekle.")
                    TextButton(onClick={draft=draft.copy(art=next(GalleryArt.entries.filter{it!=GalleryArt.ALL},draft.art))}){Text("Sahne: ${draft.art.label}")}
                    TextButton(onClick={draft=draft.copy(palette=next(GalleryPalette.entries.toList(),draft.palette))}){Text("Renk: ${draft.palette.label}")}
                    TextButton(onClick={draft=draft.copy(opacity=next(SectionWallpaperPolicy.opacities,draft.opacity))}){Text("Yoğunluk: %${draft.opacity}")}
                }
            }
        },
        confirmButton={
            TextButton(enabled=original!=null&&draft.valid()&&draft!=original,onClick={
                val saved=original?.let{SectionWallpaperPrefs.save(context,theme.id,section,it,draft)}==true
                Toast.makeText(context,if(saved)"Bölüm arka planı kaydedildi." else "Ayar değişti veya kaydedilemedi.",Toast.LENGTH_SHORT).show()
            }){Text("Kaydet")}
        },dismissButton={TextButton(onClick=onDismiss){Text("Kapat")}}
    )
}
