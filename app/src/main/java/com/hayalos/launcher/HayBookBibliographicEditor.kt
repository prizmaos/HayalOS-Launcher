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
import kotlinx.coroutines.*

@Composable internal fun HayBookBibliographicEditor(context:Context,entry:HayBookRecord,onSaved:()->Unit){
    val palette=LocalHayBookPalette.current
    if(!HayBookBibliographicStore.allowed(context))return
    var before by remember(entry){mutableStateOf(HayBookBibliographicStore.read(context,entry))}
    var draft by remember(entry){mutableStateOf(before?:HayBookBibliographic())}
    var labelsText by remember(entry){mutableStateOf(draft.labels.joinToString(", "))}
    var message by remember(entry){mutableStateOf("")}
    var inspecting by remember(entry){mutableStateOf(false)}
    var candidate by remember(entry){mutableStateOf<HayBookBibliographic?>(null)}
    val scope=rememberCoroutineScope()
    BookPanel(Modifier.fillMaxWidth()){
        Text("ISBN / yayınevi / seri / etiketler",color=palette.accent,fontSize=15.sp)
        Text("Kendi eklediğin bilgiler • Yalnız ana profil ve bu cihaz. Kitap dosyası değişmez; çevrimiçi doğrulama yapılmaz.",color=palette.muted,fontSize=11.sp)
        if(before==null)Text("Kayıt okunamadı; mevcut bilgi korunur.",color=palette.muted)
        else{
            if(entry.format=="epub"){
                if(!inspecting)BookKey("EPUB içindeki bilgileri incele",Icons.Rounded.Info,Modifier.fillMaxWidth()){
                    if(HayBookBibliographicStore.allowed(context)){
                        inspecting=true;candidate=null
                        scope.launch{
                            try{
                                val found=withContext(Dispatchers.IO){HayBookLibrary.inspectEpubBibliographic(context,entry)}
                                if(HayBookBibliographicStore.allowed(context)){
                                    candidate=found.takeIf{it!=HayBookBibliographic()}
                                    message=if(candidate==null)"EPUB içinde benzersiz ek katalog bilgisi bulunamadı." else ""
                                }
                            }catch(c:CancellationException){throw c}catch(_:Exception){message="EPUB bilgileri okunamadı."}
                            finally{inspecting=false}
                        }
                    }
                } else Text("EPUB bilgileri okunuyor…",color=palette.muted,fontSize=11.sp)
                candidate?.let{found->
                    Text("Dosyanın kendi metadata bilgileri (doğrulanmış yayıncı kaydı değildir):",color=palette.accent,fontSize=12.sp)
                    if(found.isbn.isNotBlank())Text("ISBN: "+found.isbn,color=palette.ink,fontSize=11.sp)
                    if(found.publisher.isNotBlank())Text("Yayınevi: "+found.publisher,color=palette.ink,fontSize=11.sp)
                    if(found.series.isNotBlank())Text("Seri: "+found.series+" "+found.volume,color=palette.ink,fontSize=11.sp)
                    if(found.description.isNotBlank())Text(found.description,color=palette.muted,fontSize=11.sp)
                    if(found.year.isNotBlank())Text("Yayın yılı: "+found.year,color=palette.ink,fontSize=11.sp)
                    BookKey("Boş alanlara uygula",Icons.Rounded.Check,Modifier.fillMaxWidth()){
                        if(HayBookBibliographicStore.allowed(context)){
                            draft=HayBookEpubBibliographic.fillEmpty(draft,found);candidate=null
                            message="Boş alanlar dolduruldu. Kaydet seçilmeden katalog değişmez."
                        }
                    }
                    BookKey("Önizlemeyi kapat",Icons.Rounded.Close,Modifier.fillMaxWidth()){candidate=null}
                }
            }
            val suggestedYear=remember(entry.sourceName){
                HayBookCatalogIdentityPolicy.suggest(entry.sourceName)?.year
                    ?.let{HayBookBibliographicPolicy.year(it)?.takeIf(String::isNotBlank)}
            }
            if(suggestedYear!=null&&draft.year.isBlank()){
                BookKey("Dosya adından yıl öner: $suggestedYear",Icons.Rounded.AutoAwesome,Modifier.fillMaxWidth()){
                    draft=draft.copy(year=suggestedYear)
                    message="Yayın yılı dosya adından dolduruldu. Kaydet seçilmeden katalog değişmez."
                }
            }
            HayalGatedTextField(draft.isbn,{draft=draft.copy(isbn=it.take(32));message=""},label={Text("ISBN-10 veya ISBN-13")},singleLine=true,modifier=Modifier.fillMaxWidth())
            HayalGatedTextField(draft.publisher,{draft=draft.copy(publisher=it.take(120));message=""},label={Text("Yayınevi")},singleLine=true,modifier=Modifier.fillMaxWidth())
            HayalGatedTextField(draft.series,{draft=draft.copy(series=it.take(120));message=""},label={Text("Seri adı")},singleLine=true,modifier=Modifier.fillMaxWidth())
            HayalGatedTextField(draft.volume,{draft=draft.copy(volume=it.filter{c->c in '0'..'9'}.take(5));message=""},label={Text("Seri sıra numarası")},singleLine=true,modifier=Modifier.fillMaxWidth())
            HayalGatedTextField(draft.year,{draft=draft.copy(year=it.filter{c->c in '0'..'9'}.take(4));message=""},label={Text("Yayın yılı (isteğe bağlı)")},singleLine=true,modifier=Modifier.fillMaxWidth())
            HayalGatedTextField(draft.description,{draft=draft.copy(description=it.take(1000));message=""},label={Text("Katalog açıklaması")},singleLine=true,modifier=Modifier.fillMaxWidth())
            HayalGatedTextField(labelsText,{labelsText=it.take(210);message=""},label={Text("Özel etiketler (virgülle ayır, en çok 8)")},singleLine=true,modifier=Modifier.fillMaxWidth())
            val labels=HayBookBibliographicPolicy.parseLabels(labelsText)
            if(labels==null)Text("Her etiket 1–24 karakter ve birbirinden farklı olmalı.",color=palette.muted,fontSize=11.sp)
            val valid=labels?.let{HayBookBibliographicPolicy.normalize(draft.copy(labels=it))}
            if(valid==null)Text("ISBN doğrulama hanesini, seri sıra numarasını veya yayın yılını (1450–2100) kontrol et.",color=palette.muted,fontSize=12.sp)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                BookKey("Alanları temizle",Icons.Rounded.Close,Modifier.weight(1f)){draft=HayBookBibliographic();labelsText="";message="Alanlar temizlendi; kaydedilene kadar eski bilgiler korunur."}
                if(valid!=null&&valid!=before)BookKey("Kaydet",Icons.Rounded.Check,Modifier.weight(1f)){
                    val old=before
                    if(old!=null&&HayBookBibliographicStore.save(context,entry,old,valid)){
                        before=valid;draft=valid;labelsText=valid.labels.joinToString(", ");message="Katalog bilgileri kaydedildi.";onSaved()
                    }else message="Kaydedilemedi; kitap veya kayıt değişmiş olabilir. Pencereyi yeniden aç."
                }
            }
        }
        if(message.isNotBlank())Text(message,color=palette.muted,fontSize=11.sp)
    }
}
