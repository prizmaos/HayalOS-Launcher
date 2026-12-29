package com.hayalos.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

private data class HayBookNoteChoice(
    val index:Int,val row:HayBookNote,val snapshot:List<HayBookNote>,val deleting:Boolean
)

/** Private local notes: owner editing is newly enabled; the existing profile's list
 * and delete permission stay unchanged. No extra data is transferred by this UI.
 */
@Composable internal fun HayBookNoteStudio(
    bookId:String,profile:String,notes:List<HayBookNote>,audio:Boolean,total:Int,currentPage:Int,
    ownerEdit:Boolean,onJump:(Int,HayBookNote)->Unit,
    onChange:(List<HayBookNote>,Int,HayBookNote,String?)->Boolean
){
    val palette=LocalHayBookPalette.current
    var queryDraft by remember(bookId,profile){mutableStateOf("")}
    var query by remember(bookId,profile){mutableStateOf("")}
    // Oldest retains existing order. The store has no note timestamps.
    var order by remember(bookId,profile){mutableStateOf(HayBookNoteStudioPolicy.Order.OLDEST)}
    var onlyPage by remember(bookId,profile){mutableStateOf(false)}
    val selectedPage=if(onlyPage&&!audio)currentPage else null
    var resultPage by remember(bookId,profile,query,order,selectedPage){mutableIntStateOf(0)}
    var matching by remember(bookId,profile,notes,query,order,selectedPage,total){mutableStateOf<List<IndexedValue<HayBookNote>>>(emptyList())}
    var searching by remember(bookId,profile,notes,query,order,selectedPage,total){mutableStateOf(true)}
    var choice by remember(bookId,profile){mutableStateOf<HayBookNoteChoice?>(null)}
    var editText by remember(bookId,profile){mutableStateOf("")}
    var feedback by remember(bookId,profile){mutableStateOf("")}
    LaunchedEffect(bookId,profile,notes,query,order,selectedPage,total){
        try{
            val snapshot=notes
            matching=withContext(Dispatchers.Default){
                val job=coroutineContext
                HayBookNoteStudioPolicy.project(snapshot,query,order,selectedPage,total){job.ensureActive()}
            }
        }finally{searching=false}
    }
    if(notes.isNotEmpty()){
        HayalGatedTextField(queryDraft,{queryDraft=it.take(100)},singleLine=true,modifier=Modifier.fillMaxWidth(),label={Text("Notlarda ara")})
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
            BookKey("Ara",Icons.Rounded.Search,Modifier.weight(1f)){query=queryDraft.trim();resultPage=0}
            BookKey("Temizle",Icons.Rounded.Close,Modifier.weight(1f)){queryDraft="";query="";resultPage=0}
        }
        BookKey("Sıralama: "+order.label,Icons.Rounded.Tune,Modifier.fillMaxWidth(),contentId="note_sort"){
            val choices=HayBookNoteStudioPolicy.Order.entries
            order=choices[(choices.indexOf(order)+1)%choices.size]
        }
        if(!audio&&currentPage in 0 until total)BookKey(if(onlyPage)"Yalnız sayfa ${currentPage+1}" else "Tüm sayfalardaki notlar",Icons.Rounded.MenuBook,Modifier.fillMaxWidth(),onlyPage,contentId="note_page_filter"){onlyPage=!onlyPage}
        Text("Kayıt sıralaması listenin sırasını kullanır; notların tarihi tutulmaz.",color=palette.muted,fontSize=11.sp)
    }
    if(feedback.isNotBlank())Text(feedback,color=palette.ink,fontSize=12.sp)
    val selected=choice
    if(selected!=null){
        BookPanel(Modifier.fillMaxWidth()){
            Text(if(selected.deleting)"Notu silmek istiyor musun?" else "Notu düzenle",color=palette.accent,fontWeight=FontWeight.Bold)
            Text(if(!audio&&HayBookBookmarkTimeline.valid(HayBookPosition(selected.row.page,selected.row.offset),false,total))"Kayıtlı konum: Sayfa ${selected.row.page+1} • Karakter ${selected.row.offset}" else "Bu baskıda geçerli sayfa konumu yok; not metni korunur.",color=palette.muted,fontSize=11.sp)
            if(selected.deleting)Text(selected.row.text,color=palette.ink,fontSize=12.sp)
            else HayalGatedTextField(editText,{editText=it.take(HayBookNoteStudioPolicy.MAX_TEXT)},modifier=Modifier.fillMaxWidth(),label={Text("Not metni")})
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                BookKey("Vazgeç",Icons.Rounded.Close,Modifier.weight(1f),contentId="note_action_cancel"){choice=null;editText="";feedback=""}
                BookKey(if(selected.deleting)"Silmeyi onayla" else "Değişikliği kaydet",if(selected.deleting)Icons.Rounded.Delete else Icons.Rounded.Save,Modifier.weight(1f),contentId="note_action_confirm"){
                    if(!selected.deleting&&!ownerEdit){choice=null;editText="";feedback="Bu düzenleme ana profile özeldir."}
                    else if(!selected.deleting&&editText.isBlank()){feedback="Not metni boş olamaz."}
                    else if(onChange(selected.snapshot,selected.index,selected.row,if(selected.deleting)null else editText)){
                        feedback=if(selected.deleting)"Not silindi." else "Not kaydedildi; okuma konumu değişmedi."
                        choice=null;editText=""
                    }else{
                        feedback="Değişiklik doğrulanamadı. Aynı not zaten kayıtlı olabilir veya kitap, profil ya da liste değişmiş olabilir. Yeniden seç."
                    }
                }
            }
        }
    }
    if(searching)LinearProgressIndicator(Modifier.fillMaxWidth(),color=palette.accent)
    val slice=HayBookBookmarkTimeline.slice(matching,resultPage)
    if(!searching){
        Text("${matching.size}/${notes.size} not",color=palette.muted)
        if(matching.isEmpty()&&(query.isNotBlank()||selectedPage!=null))Text("Bu filtreyle eşleşen kişisel not yok.",color=palette.muted)
    }
    if(!searching)slice.items.forEach{(index,n)->
        val valid=!audio&&HayBookBookmarkTimeline.valid(HayBookPosition(n.page,n.offset),false,total)
        BookPanel(Modifier.fillMaxWidth()){
            Text((if(valid)"Sayfa "+(n.page+1)else "Kayıtlı not")+" • "+n.text,color=palette.ink,fontSize=12.sp)
            if(choice==null)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                if(valid)BookKey("Sayfaya git",Icons.Rounded.ArrowForward,Modifier.weight(1f),contentId="note_open_$index"){onJump(index,n)}
                if(ownerEdit)BookKey("Düzenle",Icons.Rounded.Edit,Modifier.weight(1f),contentId="note_edit_$index"){if(notes.getOrNull(index)==n){if(n.text.length>HayBookNoteStudioPolicy.MAX_TEXT)feedback="Eski not düzenleme boyutu sınırını aşıyor; metin korunuyor." else{choice=HayBookNoteChoice(index,n,notes.toList(),false);editText=n.text;feedback=""}}}
                BookKey("Sil",Icons.Rounded.Delete,Modifier.weight(1f),contentId="note_remove_$index"){if(notes.getOrNull(index)==n){choice=HayBookNoteChoice(index,n,notes.toList(),true);editText="";feedback=""}}
            }
        }
    }
    if(!searching&&slice.pages>1){
        Text("Notlar • ${slice.index+1}/${slice.pages}",color=palette.muted)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
            if(slice.index>0)BookKey("Önceki",Icons.Rounded.ChevronLeft,Modifier.weight(1f)){resultPage=slice.index-1}
            if(slice.index+1<slice.pages)BookKey("Sonraki",Icons.Rounded.ChevronRight,Modifier.weight(1f)){resultPage=slice.index+1}
        }
    }
}
