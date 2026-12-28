package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

@Composable
internal fun HayTvWatchCollectionDialog(
    context: Context,
    entries: List<IptvEntry>,
    sources: List<IptvSource>,
    onFreshEntry: (HayTvWatchCollections.Candidate) -> IptvEntry?,
    onOpen: (IptvEntry) -> Unit,
    onDismiss: () -> Unit
) {
    if (!HayTvWatchCollections.allowed(context)) { LaunchedEffect(Unit) { onDismiss() }; return }
    val p = HayTvWatchCollectionPolicy
    var collections by remember { mutableStateOf(HayTvWatchCollections.read(context)) }
    var selectedId by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<HayTvWatchCollectionPolicy.Collection?>(null) }
    var renameText by remember { mutableStateOf("") }
    var sorting by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<HayTvWatchCollectionPolicy.Collection?>(null) }
    var status by remember { mutableStateOf("") }
    var page by remember(selectedId,query,adding) { mutableIntStateOf(0) }
    val candidates by produceState<List<HayTvWatchCollections.Candidate>?>(null,entries,sources) {
        value = null
        value = withContext(Dispatchers.Default) { HayTvWatchCollections.candidates(context, entries, sources) }
    }
    val index = remember(candidates) { candidates.orEmpty().associateBy { it.key } }
    val collection = collections?.firstOrNull { it.id == selectedId }
    val filtered = remember(candidates,collection,query) {
        val saved = collection?.items.orEmpty().toSet()
        candidates.orEmpty().filter { it.key !in saved && p.matches(it.entry.name,query) }
    }
    fun refresh() { collections = HayTvWatchCollections.read(context) }
    fun replace(expected: HayTvWatchCollectionPolicy.Collection, next: HayTvWatchCollectionPolicy.Collection?): Boolean {
        val changed = HayTvWatchCollections.replace(context, expected, next)
        refresh()
        status = if (changed) "Kaydedildi." else "Liste değişti veya erişilemiyor. Mevcut kayıt korundu."
        return changed
    }
    HayTvAlertDialog(dialogId = "watch_collections", onDismissRequest = onDismiss,
        title = { Text("İzleme koleksiyonlarım") },
        text = { Column(Modifier.fillMaxWidth().heightIn(max = 400.dp).verticalScroll(rememberScrollState()).testTag("hayplayer_watch_collections"),
            verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Film, dizi ve bölümler • Yalnız ana profil • Cihazda saklanır", fontSize = 11.sp)
            if (collections == null) Text("Koleksiyonlar okunamadı; mevcut veri korunuyor.", color = MaterialTheme.colorScheme.error)
            else if (collection == null) {
                HayalGatedTextField(value = name, onValueChange = { name = it.take(p.MAX_NAME) }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Yeni liste adı, ör. Aile filmleri") }, singleLine = true)
                HayTvTextButton(enabled = name.isNotBlank() && collections.orEmpty().size < p.MAX_COLLECTIONS, onClick = {
                    val next = HayTvWatchCollectionPolicy.Collection(UUID.randomUUID().toString(),name.trim(),emptyList())
                    if (HayTvWatchCollections.create(context,next)) { selectedId = next.id; name = ""; status = "Koleksiyon oluşturuldu." }
                    else status = "Bu ad kullanılıyor veya kayıt sınırına ulaşıldı."
                    refresh()
                }, modifier = Modifier.fillMaxWidth()) { Text("Koleksiyon oluştur") }
                collections.orEmpty().forEach { saved ->
                    HayTvTextButton(onClick = { selectedId = saved.id; adding = false; sorting = false; renaming = null; query = ""; removing = null; status = "" },
                        modifier = Modifier.fillMaxWidth()) { Text("${saved.name} • ${saved.items.size} içerik") }
                }
                Text("${collections.orEmpty().size} / ${p.MAX_COLLECTIONS} koleksiyon", fontSize = 11.sp)
            } else {
                Text(collection.name, fontWeight = FontWeight.Bold)
                Text("${collection.items.size}/${p.MAX_ITEMS} içerik • ${collection.items.count { it !in index }} henüz bulunamadı",fontSize = 11.sp)
                Row(Modifier.fillMaxWidth()) {
                    HayTvTextButton(onClick = { selectedId = ""; adding = false; sorting = false; renaming = null; removing = null; status = "" },modifier = Modifier.weight(1f)) { Text("Listeler") }
                    HayTvTextButton(onClick = { adding = !adding; sorting = false; renaming = null; query = ""; removing = null },modifier = Modifier.weight(1f)) { Text(if(adding) "Koleksiyona dön" else "İçerik ekle") }
                }
                if (!adding) {
                    Row(Modifier.fillMaxWidth()) {
                        HayTvTextButton(onClick = {
                            renaming = collection; renameText = collection.name; sorting = false; removing = null
                        }, modifier = Modifier.weight(1f)) { Text("Adı değiştir") }
                        HayTvTextButton(enabled = collection.items.size > 1, onClick = {
                            sorting = !sorting; renaming = null; removing = null
                        }, modifier = Modifier.weight(1f)) { Text(if (sorting) "Sıralamayı bitir" else "Sırala") }
                    }
                    val expected = renaming
                    if (expected != null) {
                        HayalGatedTextField(value = renameText, onValueChange = { renameText = it.take(p.MAX_NAME) },
                            modifier = Modifier.fillMaxWidth(), label = { Text("Koleksiyonun yeni adı") }, singleLine = true)
                        Row(Modifier.fillMaxWidth()) {
                            HayTvTextButton(enabled = p.rename(expected, renameText) != null, onClick = {
                                val renamed = p.rename(expected, renameText)
                                if (renamed != null && replace(expected, renamed)) renaming = null
                                else { status = "Ad kullanılıyor veya liste değişti. Kayıt korunuyor."; renaming = null }
                            }, modifier = Modifier.weight(1f)) { Text("Kaydet") }
                            HayTvTextButton(onClick = { renaming = null }, modifier = Modifier.weight(1f)) { Text("Vazgeç") }
                        }
                    }
                }
                if (candidates == null) Text("Geçerli katalog hazırlanıyor…",fontSize=11.sp)
                else if (adding) {
                    Text("Yüklenmiş kataloğun ilk ${p.MAX_CATALOG} film/dizi/bölüm kaydı. Yüklenmemiş içerikler kaynakta kalır.",fontSize=11.sp)
                    HayalGatedTextField(value=query,onValueChange={query=it.take(100)},modifier=Modifier.fillMaxWidth(),label={Text("Film, dizi veya bölüm ara")},singleLine=true)
                    val pages=((filtered.size+9)/10).coerceAtLeast(1)
                    val actual=page.coerceIn(0,pages-1)
                    Row(Modifier.fillMaxWidth()) {
                        HayTvTextButton(enabled=actual>0,onClick={page=actual-1},modifier=Modifier.weight(1f)){Text("Önceki")}
                        Text("${actual+1}/$pages",fontSize=11.sp)
                        HayTvTextButton(enabled=actual<pages-1,onClick={page=actual+1},modifier=Modifier.weight(1f)){Text("Sonraki")}
                    }
                    filtered.drop(actual*10).take(10).forEach { candidate ->
                        HayTvTextButton(enabled=collection.items.size<p.MAX_ITEMS, onClick={
                            if(onFreshEntry(candidate)==null) status="İçerik veya izin değişti; eklenmedi."
                            else p.add(collection,candidate.key)?.let { replace(collection,it) }
                        },modifier=Modifier.fillMaxWidth()){
                            Column(Modifier.fillMaxWidth()){
                                Text(candidate.entry.name,maxLines=1,overflow=TextOverflow.Ellipsis)
                                Text("+ Ekle • ${candidate.sourceName}",fontSize=10.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if(filtered.isEmpty())Text("Eşleşen erişilebilir içerik yok.")
                } else {
                    val pages=((collection.items.size+9)/10).coerceAtLeast(1)
                    val actual=page.coerceIn(0,pages-1)
                    Row(Modifier.fillMaxWidth()){
                        HayTvTextButton(enabled=actual>0,onClick={page=actual-1},modifier=Modifier.weight(1f)){Text("Önceki")}
                        Text("${actual+1}/$pages",fontSize=11.sp)
                        HayTvTextButton(enabled=actual<pages-1,onClick={page=actual+1},modifier=Modifier.weight(1f)){Text("Sonraki")}
                    }
                    collection.items.drop(actual*10).take(10).forEach { item ->
                        val candidate=index[item]
                        Row(Modifier.fillMaxWidth()){
                            HayTvTextButton(enabled=candidate!=null && !sorting,onClick={
                                val fresh=candidate?.let(onFreshEntry)
                                if(fresh!=null && HayTvWatchCollections.read(context)?.contains(collection)==true) onOpen(fresh)
                                else status="İçerik veya erişim değişti; oynatılmadı."
                            },modifier=Modifier.weight(1f)){
                                Text(candidate?.entry?.name?:"Erişilemiyor",maxLines=2,overflow=TextOverflow.Ellipsis)
                            }
                            if (sorting) {
                                val at = collection.items.indexOf(item)
                                HayTvTextButton(enabled = at > 0, onClick = {
                                    p.move(collection,item,-1)?.let { replace(collection,it) }
                                }) { Text("↑") }
                                HayTvTextButton(enabled = at < collection.items.lastIndex, onClick = {
                                    p.move(collection,item,1)?.let { replace(collection,it) }
                                }) { Text("↓") }
                            } else {
                                HayTvTextButton(onClick={p.remove(collection,item)?.let{replace(collection,it)}}){Text("Çıkar")}
                            }
                        }
                    }
                    if(collection.items.isEmpty())Text("Bu listede henüz içerik yok.")
                    if(removing==collection) {
                        Text("Yalnız bu koleksiyon silinecek. Kaynaklar ve içerikler korunur.",fontSize=11.sp)
                        Row(Modifier.fillMaxWidth()){
                            HayTvTextButton(onClick={if(replace(collection,null))selectedId="";removing=null},modifier=Modifier.weight(1f)){Text("Koleksiyonu sil")}
                            HayTvTextButton(onClick={removing=null},modifier=Modifier.weight(1f)){Text("Vazgeç")}
                        }
                    }else HayTvTextButton(onClick={removing=collection; renaming=null; sorting=false}){Text("Koleksiyonu kaldır")}
                }
            }
            if(status.isNotBlank())Text(status,fontSize=11.sp)
        }},
        confirmButton={HayTvTextButton(onClick=onDismiss){Text("Kapat")}})
}
