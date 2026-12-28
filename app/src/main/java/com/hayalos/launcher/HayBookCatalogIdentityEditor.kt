package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp

@Composable internal fun HayBookCatalogIdentityEditor(context:Context,entry:HayBookRecord,onSaved:()->Unit){
    if(!HayBookBibliographicStore.allowed(context))return
    val palette=LocalHayBookPalette.current
    var title by remember(entry){mutableStateOf(entry.title)}
    var author by remember(entry){mutableStateOf(entry.author)}
    var review by remember(entry){mutableStateOf(false)}
    var message by remember(entry){mutableStateOf("")}
    val suggestion=remember(entry){HayBookCatalogIdentityPolicy.suggest(entry.sourceName)}
    BookPanel(Modifier.fillMaxWidth()){
        Text("Başlık ve yazar",color=palette.accent,fontSize=15.sp)
        Text("Yalnız katalog bilgisi değişir. Kitabın dosyası, kapak, favoriler, notlar ve konumlar korunur.",color=palette.muted,fontSize=11.sp)
        if(entry.sourceName.isNotBlank())Text("Yerel kaynak adı: "+entry.sourceName,color=palette.muted,fontSize=11.sp)
        suggestion?.let{candidate->
            Text("Tahmin • "+candidate.identity.author+" / "+candidate.identity.title+(candidate.year?.let{" • Yıl: "+it+" (doğrulanmadı)"}?:""),color=palette.muted,fontSize=11.sp)
            BookKey("Dosya adından öneriyi kullan",Icons.Rounded.Edit,Modifier.fillMaxWidth()){
                title=candidate.identity.title;author=candidate.identity.author;review=false
                message="Tahmini alanlar düzenlemeye alındı. Yıl yalnızca bilgi amaçlı; kaydedilmez."
            }
        }
        HayalGatedTextField(title,{title=it.take(160);review=false},label={Text("Kitap başlığı")},singleLine=true,modifier=Modifier.fillMaxWidth())
        HayalGatedTextField(author,{author=it.take(100);review=false},label={Text("Yazar")},singleLine=true,modifier=Modifier.fillMaxWidth())
        val next=HayBookCatalogIdentityPolicy.normalize(title,author)
        if(next==null)Text("Geçerli bir kitap başlığı gir.",color=palette.muted,fontSize=11.sp)
        else if(next.title!=entry.title||next.author!=entry.author){
            if(!review)BookKey("Değişikliği önizle",Icons.Rounded.Info,Modifier.fillMaxWidth()){review=true}
            else{
                Text("Başlık: "+entry.title+" → "+next.title,color=palette.ink,fontSize=12.sp)
                Text("Yazar: "+entry.author.ifBlank{"—"}+" → "+next.author.ifBlank{"—"},color=palette.ink,fontSize=12.sp)
                BookKey("Vazgeç",Icons.Rounded.Close,Modifier.fillMaxWidth()){review=false}
                BookKey("Kaydetmeyi onayla",Icons.Rounded.Check,Modifier.fillMaxWidth()){
                    val result=HayBookLibrary.updateCatalogIdentity(context,entry,next.title,next.author)
                    if(result!=null){message="Kitap bilgileri kaydedildi.";review=false;onSaved()}
                    else{message="Katalog değişmiş olabilir. Pencereyi yeniden aç.";review=false}
                }
            }
        }
        if(message.isNotBlank())Text(message,color=palette.muted,fontSize=11.sp)
    }
}
