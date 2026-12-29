package com.hayalos.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Owner-only discovery in the app's existing bundled source catalog. No network until an explicit existing download action. */
@Composable internal fun HayBookRelatedCatalogPanel(author:String,catalog:List<HayBookCatalog>,books:List<HayBookRecord>,busy:Boolean,onChoose:(HayBookCatalog)->Unit){
    val palette=LocalHayBookPalette.current
    val related=remember(author,catalog){HayBookRelatedCatalogPolicy.matches(author,catalog)}
    var expanded by remember(author){mutableStateOf(false)}
    var page by remember(author,catalog){mutableIntStateOf(0)}
    val slice=HayBookBookmarkTimeline.slice(related,page)
    BookPanel(Modifier.fillMaxWidth()){
        BookKey("Aynı yazar etiketli katalog • ${related.size}",Icons.Rounded.AutoStories,Modifier.fillMaxWidth(),expanded,contentId="related_author_catalog"){expanded=!expanded}
        if(expanded){
            Text("Mevcut Gutenberg/Vikikaynak kataloğundaki yazar etiketi eşleşmeleri gösterilir. Kimlik ve yayınevi eşleşmiş sayılmaz; yalnız açık bibliyografik kayıtla bilinen seri/cilt ayrı belirtilir. İndirme öncesi kaynak hak bildirimi denetlenir.",color=palette.muted,fontSize=11.sp)
            if(related.isEmpty())Text("Bu yazar etiketiyle eşleşen hazır katalog kaydı yok.",color=palette.muted,fontSize=12.sp)
            slice.items.forEach{item->
                val installed=remember(books,item){HayBookLibrary.findInstalledMatch(books,item)}
                Text(item.title,color=palette.ink,fontWeight=FontWeight.SemiBold)
                HayBookRelatedCatalogPolicy.confirmedSeries(item)?.let{series->Text("${series.label} • ${series.volume}. kitap • doğrulanmış bibliyografik sıra",color=palette.muted,fontSize=11.sp)}
                Text((if(item.wikiPage.isNotBlank())"Vikikaynak" else "Project Gutenberg")+" • "+item.language.uppercase(java.util.Locale.ROOT),color=palette.muted,fontSize=11.sp)
                BookKey(if(installed!=null)"Yerel kitabı aç" else if(busy)"İşlem sürüyor" else "Bu baskıyı indir",if(installed!=null)Icons.Rounded.MenuBook else Icons.Rounded.Download,Modifier.fillMaxWidth(),contentId="related_author_${item.id}_${item.language}_${item.wikiPage}"){if(!busy)onChoose(item)}
            }
            if(slice.pages>1)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                if(slice.index>0)BookKey("Önceki",Icons.Rounded.ChevronLeft,Modifier.weight(1f)){page=slice.index-1}
                if(slice.index+1<slice.pages)BookKey("Sonraki",Icons.Rounded.ChevronRight,Modifier.weight(1f)){page=slice.index+1}
            }
        }
    }
}
