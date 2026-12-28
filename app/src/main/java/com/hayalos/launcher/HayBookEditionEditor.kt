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
import java.util.Locale

@Composable internal fun HayBookEditionEditor(context:Context,anchor:HayBookRecord,books:List<HayBookRecord>,profile:HayalProfile,onOpen:(HayBookRecord)->Unit){
    if(profile!=HayalProfile.MAIN||!HayBookEditionStore.allowed(context))return
    val palette=LocalHayBookPalette.current
    var revision by remember(anchor){mutableIntStateOf(0)}
    val groups=remember(anchor,books,revision){HayBookEditionStore.read(context)}
    val current=groups?.singleOrNull{g->g.members.any{it.id==anchor.id}}
    var expanded by remember(anchor){mutableStateOf(false)}
    var confirm by remember(anchor,current){mutableStateOf(false)}
    var query by remember(anchor){mutableStateOf("")}
    var page by remember(anchor,query){mutableIntStateOf(0)}
    var chosen by remember(anchor,current){mutableStateOf<List<HayBookRecord>>(emptyList())}
    var message by remember(anchor){mutableStateOf("")}
    val owned=groups.orEmpty().flatMap{it.members}.map{it.id}.toSet()
    val existing=current?.members?:listOf(HayBookEditionStore.member(anchor))
    val capacity=HayBookEditionPolicy.MAX_MEMBERS-existing.size
    val candidates=remember(anchor,books,owned,query){
        val term=query.trim().lowercase(Locale("tr","TR"))
        books.filter{b->b.id!=anchor.id&&b.id !in owned&&
            (term.isBlank()||"${b.title} ${b.author} ${b.format}".lowercase(Locale("tr","TR")).contains(term))}
            .sortedWith(compareBy<HayBookRecord>{!it.title.equals(anchor.title,true)}.thenBy{!it.author.equals(anchor.author,true)}.thenBy{it.title.lowercase(Locale("tr","TR"))}.thenBy{it.id})
    }
    BookPanel(Modifier.fillMaxWidth()){
        Text("Kitabın diğer sürümleri",color=palette.accent,fontSize=15.sp)
        Text("PDF, EPUB, sesli kitap ve diğer biçimleri birlikte göster. Dosyalar ve okuma konumları birbirinden bağımsız kalır.",color=palette.muted,fontSize=11.sp)
        if(groups==null){Text("Sürüm ilişkileri okunamadı; hiçbir kayıt değiştirilmedi.",color=palette.muted,fontSize=12.sp);return@BookPanel}
        current?.let{group->
            group.members.filter{it.id!=anchor.id}.forEach{member->
                val version=books.singleOrNull{HayBookEditionStore.member(it)==member}
                if(version==null)Text("${member.format.uppercase(Locale.ROOT)} · Dosya şu anda erişilebilir değil",color=palette.muted,fontSize=11.sp)
                else BookKey("${version.format.uppercase(Locale.ROOT)} · ${version.title}",Icons.Rounded.PlayCircle,Modifier.fillMaxWidth(),contentId="edition_${version.id}"){
                    if(HayBookEditionStore.openable(context,anchor,group,version))onOpen(version)
                    else{message="Kitap veya ilişki değişmiş. Yeniden kontrol et.";revision++}
                }
            }
            BookKey(if(confirm)"Vazgeç" else "İlişkiyi kaldır",Icons.Rounded.Close,Modifier.fillMaxWidth()){confirm=!confirm;expanded=false}
            if(confirm){
                Text("Tüm sürüm bağlantıları kaldırılacak. Kitapların, notların ve konumların korunacak.",color=palette.muted,fontSize=11.sp)
                BookKey("Onayla · yalnız ilişkiyi kaldır",Icons.Rounded.Check,Modifier.fillMaxWidth()){
                    val ok=HayBookEditionStore.unlink(context,anchor,group)
                    message=if(ok)"Sürüm bağlantısı kaldırıldı." else "İlişki değişmiş olabilir, yeniden kontrol et."
                    confirm=false;revision++
                }
            }
        }
        if(capacity>0&&(current!=null||groups.size<HayBookEditionPolicy.MAX_GROUPS)){
            BookKey(if(expanded)"Sürüm seçimini kapat" else if(current==null)"Sürümleri ilişkilendir" else "Başka sürüm ekle",Icons.Rounded.Edit,Modifier.fillMaxWidth()){
                expanded=!expanded;confirm=false;chosen=emptyList();query="";page=0
            }
        }
        if(expanded){
            Text("Aynı esere ait olduğunu bildiğin sürümleri seç. Otomatik eşleştirme yapılmaz.",color=palette.ink,fontSize=12.sp)
            HayalGatedTextField(query,{query=it.take(100)},label={Text("Kitap, yazar veya biçim ara")},singleLine=true,modifier=Modifier.fillMaxWidth())
            Text("Seçilen: ${chosen.size} / $capacity",color=palette.accent,fontSize=12.sp)
            chosen.forEach{b->
                BookKey("Seçimden çıkar · ${b.format.uppercase(Locale.ROOT)} · ${b.title}",Icons.Rounded.Close,Modifier.fillMaxWidth(),true,contentId="edition_remove_${b.id}"){chosen=chosen.filterNot{it.id==b.id}}
            }
            val maxPage=(candidates.size-1).coerceAtLeast(0)/6
            val safePage=page.coerceIn(0,maxPage)
            candidates.drop(safePage*6).take(6).filter{b->chosen.none{it.id==b.id}}.forEach{b->
                BookKey("${b.format.uppercase(Locale.ROOT)} · ${b.title}",Icons.Rounded.Add,Modifier.fillMaxWidth(),contentId="edition_add_${b.id}"){
                    if(chosen.size<capacity)chosen=chosen+b else message="Bu gruptaki sürüm sınırına ulaşıldı."
                }
            }
            if(candidates.isEmpty())Text("Uygun başka kitap bulunamadı.",color=palette.muted,fontSize=12.sp)
            if(maxPage>0)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                if(safePage>0)BookKey("Önceki",Icons.Rounded.ChevronLeft,Modifier.weight(1f)){page=safePage-1}
                Text("${safePage+1} / ${maxPage+1}",color=palette.muted,fontSize=12.sp)
                if(safePage<maxPage)BookKey("Sonraki",Icons.Rounded.ChevronRight,Modifier.weight(1f)){page=safePage+1}
            }
            val different=(existing.map{it.format}+chosen.map{it.format}).distinct().size>=2
            if(chosen.isNotEmpty()&&different)BookKey("Onayla · ${chosen.size} sürümü bağla",Icons.Rounded.Check,Modifier.fillMaxWidth()){
                val ok=HayBookEditionStore.update(context,anchor,current,chosen)
                message=if(ok)"Sürüm bağlantıları kaydedildi." else "Kaydetme doğrulanamadı; katalog veya ilişki değişmiş olabilir."
                chosen=emptyList();expanded=false;revision++
            } else if(chosen.isNotEmpty())Text("En az iki farklı biçim seçmelisin.",color=palette.muted,fontSize=11.sp)
        }
        if(message.isNotBlank())Text(message,color=palette.muted,fontSize=12.sp)
    }
}
