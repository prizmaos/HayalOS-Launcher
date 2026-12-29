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
    Text("Tüm raf gruplarının gerçek sırası",color=palette.accent,fontWeight=FontWeight.Bold)
    val full=draft.fullOrder
    BookKey(if(full==null)"Temanın özgün akıllı sırası"else"Tüm rafları kendin sırala",Icons.Rounded.Tune,Modifier.fillMaxWidth(),full!=null,contentId="haybook_all_shelf_order"){
        onChange(draft.copy(fullOrder=if(full==null)HayBookShelfLayoutPrefs.DEFAULT_FULL_ORDER else null))
    }
    if(full!=null){
        Text("Seçilen sıra tam kitaplıkta uygulanır. Kategori, kapak duvarı ve mevcut küçük raflar korunur.",color=palette.muted,fontSize=11.sp)
        full.forEachIndexed{position,id->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                Text("${position+1}. ${HayBookShelfLayoutPrefs.SECTION_LABELS.getValue(id)}",Modifier.weight(1f),color=palette.ink,fontSize=12.sp)
                BookKey("↑",Icons.Rounded.KeyboardArrowUp,Modifier.width(52.dp),contentId="haybook_all_${id}_up"){if(position>0)onChange(draft.moveFull(id,-1))}
                BookKey("↓",Icons.Rounded.KeyboardArrowDown,Modifier.width(52.dp),contentId="haybook_all_${id}_down"){if(position<full.lastIndex)onChange(draft.moveFull(id,1))}
            }
        }
    }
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
