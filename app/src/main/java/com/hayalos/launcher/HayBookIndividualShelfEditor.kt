package com.hayalos.launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Edits the same in-memory draft as the outer owner/theme-scoped shelf settings.
 * Applying changes remains explicit at the existing 'Raf düzenini kaydet' button.
 */
@Composable internal fun HayBookIndividualShelfEditor(
    draft:HayBookShelfLayoutPrefs,
    onChange:(HayBookShelfLayoutPrefs)->Unit
){
    val palette=LocalHayBookPalette.current
    val ids=HayBookShelfLayoutPrefs.SECTION_LABELS.keys.toList()
    var selected by remember{mutableStateOf(ids.first())}
    val size=draft.size(selected)
    val custom=draft.dimensions.containsKey(selected)
    Text("Rafa özel kart ölçüleri",color=palette.accent,fontWeight=FontWeight.Bold)
    Text("Her temada dokuz raf grubu ayrı ayarlanır. Kapak duvarı genişliği TV sütun sayısına göre uyarlanır.",color=palette.muted,fontSize=11.sp)
    val index=ids.indexOf(selected)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
        BookKey("Önceki raf",Icons.Rounded.KeyboardArrowLeft,Modifier.weight(1f),contentId="haybook_individual_prev"){selected=ids[(index+ids.size-1)%ids.size]}
        BookKey("Sonraki raf",Icons.Rounded.KeyboardArrowRight,Modifier.weight(1f),contentId="haybook_individual_next"){selected=ids[(index+1)%ids.size]}
    }
    Text("${index+1}/${ids.size} • "+HayBookShelfLayoutPrefs.SECTION_LABELS.getValue(selected),color=palette.ink,fontWeight=FontWeight.Bold)
    Text(if(custom)"Özel ölçü • ${draft.dimensions.size} raf özelleştirildi" else "Ortak ölçüyü kullanıyor",color=palette.muted,fontSize=11.sp)
    fun next(value:Int)=HayBookShelfLayoutPrefs.SIZES[(HayBookShelfLayoutPrefs.SIZES.indexOf(value)+1)%HayBookShelfLayoutPrefs.SIZES.size]
    Row(Modifier.fillMaxWidth().padding(vertical=4.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        repeat(3){
            Box(Modifier.width((46f*size.width/100f).dp).height((72f*size.height/100f).dp)
                .background(palette.panel,RoundedCornerShape(5.dp)).border(1.dp,palette.edge,RoundedCornerShape(5.dp)))
        }
    }
    BookKey("Bu raf genişliği: %${size.width}",Icons.Rounded.Tune,Modifier.fillMaxWidth(),contentId="haybook_individual_width"){
        onChange(draft.withSize(selected,size.copy(width=next(size.width))))
    }
    BookKey("Bu raf yüksekliği: %${size.height}",Icons.Rounded.Tune,Modifier.fillMaxWidth(),contentId="haybook_individual_height"){
        onChange(draft.withSize(selected,size.copy(height=next(size.height))))
    }
    if(custom)BookKey("Bu rafı ortak ölçüye döndür",Icons.Rounded.Restore,Modifier.fillMaxWidth(),contentId="haybook_individual_reset"){onChange(draft.withSize(selected,null))}
    if(draft.dimensions.isNotEmpty())BookKey("Tüm özel ölçüleri temizle",Icons.Rounded.Restore,Modifier.fillMaxWidth(),contentId="haybook_individual_reset_all"){onChange(draft.copy(dimensions=emptyMap()))}
    BookKey(if(draft.flatBooks)"Ahşap rafta düz kapaklar" else "Ahşap rafta 3B kapaklar",Icons.Rounded.MenuBook,Modifier.fillMaxWidth(),draft.flatBooks,contentId="haybook_individual_flat"){onChange(draft.copy(flatBooks=!draft.flatBooks))}
    Text("Düz kapak görünümü eğimi ve odak büyümesini kaldırır; kumanda odak çerçevesi kalır.",color=palette.muted,fontSize=11.sp)
}
