package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable internal fun HayBookBibliographicBulkEditor(context:Context,selected:List<HayBookSmartCollections.Entry>,onSaved:()->Unit){
    if(!HayBookBibliographicStore.allowed(context)||selected.isEmpty())return
    val palette=LocalHayBookPalette.current
    var publisher by remember(selected){mutableStateOf("")}
    var series by remember(selected){mutableStateOf("")}
    var changePublisher by remember(selected){mutableStateOf(true)}
    var changeSeries by remember(selected){mutableStateOf(false)}
    var changeLabel by remember(selected){mutableStateOf(false)}
    var label by remember(selected){mutableStateOf("")}
    var removeLabel by remember(selected){mutableStateOf(false)}
    var preview by remember(selected){mutableStateOf<List<HayBookBibliographicBulkPolicy.Change>?>(null)}
    var status by remember(selected){mutableStateOf("")}
    BookPanel(Modifier.fillMaxWidth()){
        Text("Toplu katalog düzenleme · ${selected.size} kitap",color=palette.accent,fontSize=15.sp)
        Text("Yalnız seçili kitaplar. ISBN, açıklama ve mevcut seri sıra numaraları korunur. Yayınevi/seri silme için tek kitap düzenleyicisini kullan.",color=palette.muted,fontSize=11.sp)
        BookKey("Yayınevi değiştir",Icons.Rounded.Edit,Modifier.fillMaxWidth(),changePublisher){changePublisher=!changePublisher;preview=null}
        if(changePublisher)HayalGatedTextField(publisher,{publisher=it.take(120);preview=null},label={Text("Yeni yayınevi")},singleLine=true,modifier=Modifier.fillMaxWidth())
        BookKey("Seri adı değiştir",Icons.Rounded.Edit,Modifier.fillMaxWidth(),changeSeries){changeSeries=!changeSeries;preview=null}
        if(changeSeries)HayalGatedTextField(series,{series=it.take(120);preview=null},label={Text("Yeni seri adı")},singleLine=true,modifier=Modifier.fillMaxWidth())
        BookKey("Özel etiketi düzenle",Icons.Rounded.Edit,Modifier.fillMaxWidth(),changeLabel){changeLabel=!changeLabel;if(changeLabel&&publisher.isBlank())changePublisher=false;preview=null}
        if(changeLabel){
            HayalGatedTextField(label,{label=it.take(24);preview=null},label={Text("Etiket")},singleLine=true,modifier=Modifier.fillMaxWidth())
            BookKey(if(removeLabel)"İşlem: etiketi kaldır" else "İşlem: etiketi ekle",Icons.Rounded.Edit,Modifier.fillMaxWidth()){removeLabel=!removeLabel;preview=null}
        }
        BookKey("Önizle",Icons.Rounded.Info,Modifier.fillMaxWidth()){
            preview=HayBookBibliographicBulkPolicy.preview(selected.map{HayBookBibliographicBulkPolicy.Selection(it.record,it.bibliographic)},publisher.takeIf{changePublisher},series.takeIf{changeSeries},label.takeIf{changeLabel},removeLabel)
            status=if(preview==null)"Geçerli yeni bilgi veya değiştirilecek kitap yok." else ""
        }
        preview?.let{changes->
            Text("${changes.size} kitap değişecek",color=palette.ink,fontSize=13.sp)
            changes.forEach{change->
                Text(change.record.title,color=palette.ink,fontSize=12.sp,maxLines=2)
                if(change.before.publisher!=change.after.publisher)Text("Yayınevi: ${change.before.publisher.ifBlank{"—"}} → ${change.after.publisher}",color=palette.muted,fontSize=11.sp)
                if(change.before.series!=change.after.series)Text("Seri: ${change.before.series.ifBlank{"—"}} → ${change.after.series}",color=palette.muted,fontSize=11.sp)
                if(change.before.labels!=change.after.labels)Text("Etiketler: ${change.before.labels.joinToString(", ").ifBlank{"—"}} → ${change.after.labels.joinToString(", ").ifBlank{"—"}}",color=palette.muted,fontSize=11.sp)
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                BookKey("Vazgeç",Icons.Rounded.Close,Modifier.weight(1f)){preview=null}
                BookKey("Kaydetme işlemini onayla",Icons.Rounded.Check,Modifier.weight(1f)){
                    val ok=HayBookBibliographicStore.applyBatch(context,changes)
                    status=if(ok)"Seçili kitaplar kaydedildi." else "Kaydetme doğrulanamadı; katalog değişmiş olabilir. Yeniden incele."
                    preview=null
                    if(ok)onSaved()
                }
            }
        }
        if(status.isNotBlank())Text(status,color=palette.muted,fontSize=11.sp)
    }
}
