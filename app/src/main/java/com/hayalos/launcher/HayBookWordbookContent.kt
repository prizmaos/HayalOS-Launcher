package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date
import com.hayalos.launcher.HayBookWordbookPolicy.Card
import com.hayalos.launcher.HayBookWordbookPolicy.Grade

/** Composable within the existing themed HayBook modal; no extra activity or remote data. */
@Composable
internal fun HayBookWordbookContent(context: Context, suggestions: List<String>) {
    val palette = LocalHayBookPalette.current
    val owner = HayBookWordbookStore.allowed(context)
    var cards by remember(owner) { mutableStateOf(HayBookWordbookStore.read(context)) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var reviewMode by remember { mutableStateOf(false) }
    var revealed by remember { mutableStateOf<Card?>(null) }
    var editing by remember { mutableStateOf(false) }
    var expectedEdit by remember { mutableStateOf<Card?>(null) }
    var term by remember { mutableStateOf("") }
    var meaning by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var page by remember(query) { mutableIntStateOf(0) }
    var candidatePage by remember(suggestions) { mutableIntStateOf(0) }
    var deleting by remember { mutableStateOf<Card?>(null) }
    var status by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while(true) { now = System.currentTimeMillis(); delay(30_000L) }
    }
    if (!owner) {
        Text("Kelime defteri yalnız ana profilden kullanılabilir.", color = palette.muted)
        return
    }
    if (cards == null) {
        Text("Kelime defteri okunamadı. Kayıtlı verinin üzerine yazılmayacak.", color = palette.muted)
        return
    }
    fun refresh() {
        cards = HayBookWordbookStore.read(context)
        now = System.currentTimeMillis()
    }
    fun edit(card: Card?) {
        expectedEdit = card; term = card?.term.orEmpty(); meaning = card?.meaning.orEmpty()
        editing = true; deleting = null; revealed = null; status = ""
    }
    val all = cards.orEmpty()
    val due = remember(all, now) { HayBookWordbookPolicy.due(all, now) }
    BookPanel(Modifier.fillMaxWidth().testTag("haybook_wordbook_root")) {
        Text("KELİME DEFTERİ • TEKRAR", color = palette.accent, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text("${all.size} / ${HayBookWordbookPolicy.MAX_CARDS} kart • ${due.size} tekrar bekliyor", color = palette.ink, fontSize = 12.sp)
        Text("Sözlük hizmeti bağlı değil. Anlamı veya çeviriyi sen eklersin. Yalnızca cihazda, ana profilde saklanır.", color = palette.muted, fontSize = 11.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            BookKey("Kartlar", Icons.Rounded.MenuBook, Modifier.weight(1f), !reviewMode, contentId = "wordbook_list") {
                reviewMode = false; revealed = null
            }
            BookKey("Tekrar (${due.size})", Icons.Rounded.Quiz, Modifier.weight(1f), reviewMode, contentId = "wordbook_review") {
                reviewMode = true; revealed = null; editing = false; term = ""; meaning = ""; deleting = null; status = ""
            }
        }
    }

    if (reviewMode) {
        val current = due.firstOrNull()
        if (current == null) {
            Text("Şu anda tekrar bekleyen, açıklaması yazılmış kart yok.", color = palette.muted, fontSize = 12.sp)
        } else BookPanel(Modifier.fillMaxWidth().testTag("wordbook_review_card")) {
            Text("Hatırlamaya çalış", color = palette.accent, fontSize = 12.sp)
            Text(current.term, color = palette.ink, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            Text("Aşama ${current.stage + 1} / ${HayBookWordbookPolicy.intervals.size} • ${current.reviews} önceki tekrar", color = palette.muted, fontSize = 11.sp)
            if (revealed != current) {
                BookKey("Anlamı göster", Icons.Rounded.Visibility, Modifier.fillMaxWidth(), contentId = "wordbook_reveal") {
                    revealed = current; status = ""
                }
            } else {
                Text(current.meaning, color = palette.ink, fontSize = 16.sp)
                listOf(Grade.AGAIN to "Tekrar • 10 dakika", Grade.HARD to "Zor • 1 gün",
                    Grade.KNOWN to "Bildim • ${HayBookWordbookPolicy.intervals[current.stage]} gün").forEach { (grade,label) ->
                    BookKey(label, Icons.Rounded.Check, Modifier.fillMaxWidth(), contentId = "wordbook_grade_${grade.name}") {
                        if (revealed == current && HayBookWordbookStore.allowed(context) &&
                            HayBookWordbookStore.grade(context, current, grade, System.currentTimeMillis())) {
                            status = "Tekrar planı kaydedildi."
                        } else status = "Kart veya tekrar zamanı değişti. İşlem kaydedilmedi."
                        revealed = null; refresh()
                    }
                }
            }
        }
    } else {
        if (!editing && all.size < HayBookWordbookPolicy.MAX_CARDS) {
            BookKey("Yeni kart", Icons.Rounded.Add, Modifier.fillMaxWidth(), contentId = "wordbook_new") { edit(null) }
        }
        if (editing) BookPanel(Modifier.fillMaxWidth().testTag("wordbook_editor")) {
            Text(if (expectedEdit == null) "Yeni kelime / kart" else "Kartı düzenle", color = palette.accent, fontWeight = FontWeight.Bold)
            if (expectedEdit == null && suggestions.isNotEmpty()) {
                val pages = (suggestions.size + 7) / 8
                val selectedPage = candidatePage.coerceIn(0, pages - 1)
                Text("Okuduğun sayfadan bir kelime seç • ${selectedPage + 1}/$pages", color = palette.muted, fontSize = 11.sp)
                suggestions.drop(selectedPage * 8).take(8).forEachIndexed { index, word ->
                    BookKey(word, Icons.Rounded.TextFields, Modifier.fillMaxWidth(), selected = word == term,
                        contentId = "wordbook_pick_${selectedPage}_$index") { term = word }
                }
                if (pages > 1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (selectedPage > 0) BookKey("Önceki", Icons.Rounded.ChevronLeft, Modifier.weight(1f)) { candidatePage = selectedPage - 1 }
                    if (selectedPage + 1 < pages) BookKey("Sonraki", Icons.Rounded.ChevronRight, Modifier.weight(1f)) { candidatePage = selectedPage + 1 }
                }
            }
            HayalGatedTextField(term, { term = it.take(HayBookWordbookPolicy.MAX_TERM) }, singleLine = true,
                modifier = Modifier.fillMaxWidth(), label = { Text("Kelime veya soru") })
            HayalGatedTextField(meaning, { meaning = it.take(HayBookWordbookPolicy.MAX_MEANING) }, singleLine = true,
                modifier = Modifier.fillMaxWidth(), label = { Text("Kendi açıklaman / cevabın") })
            Text(if(expectedEdit == null) "Açıklama boşsa deftere kaydedilir; tekrar kartı olarak kullanılmaz."
                else "Kelime veya açıklama değişirse tekrar planı baştan başlar.", color = palette.muted, fontSize = 11.sp)
            if (term.isNotBlank()) BookKey("Kartı kaydet", Icons.Rounded.Save, Modifier.fillMaxWidth(), contentId = "wordbook_save") {
                if (HayBookWordbookStore.save(context, expectedEdit, term, meaning, System.currentTimeMillis())) {
                    editing = false; expectedEdit = null; term = ""; meaning = ""; status = "Kart kaydedildi."; refresh()
                } else status = "Kart kaydedilemedi. Aynı kelime, sınır veya kayıt değişikliği olabilir."
            }
            BookKey("Vazgeç", Icons.Rounded.Close, Modifier.fillMaxWidth(), contentId = "wordbook_cancel") {
                editing = false; expectedEdit = null; term = ""; meaning = ""; status = ""
            }
        }
        if (all.isNotEmpty()) {
            HayalGatedTextField(query, { query = it.take(80) }, singleLine = true,
                modifier = Modifier.fillMaxWidth(), label = { Text("Kelime veya açıklama ara") })
            val filtered = remember(all,query) { all.filter { HayBookWordbookPolicy.matches(it, query) }.sortedBy { it.term.lowercase() } }
            val pages = ((filtered.size + 5) / 6).coerceAtLeast(1)
            val currentPage = page.coerceIn(0, pages - 1)
            val date = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
            Text("${filtered.size} kart • ${currentPage + 1}/$pages", color = palette.muted, fontSize = 12.sp)
            filtered.drop(currentPage * 6).take(6).forEach { card ->
                key(card.id) {
                    BookPanel(Modifier.fillMaxWidth()) {
                        Text(card.term, color = palette.accent, fontWeight = FontWeight.Bold)
                        Text(card.meaning.ifBlank { "Açıklama bekliyor" }, color = palette.ink, fontSize = 12.sp)
                        Text(if(card.meaning.isBlank()) "Tekrar kapalı" else "Tekrar: ${date.format(Date(card.dueAt))} • ${card.reviews} kez çalışıldı",
                            color = palette.muted, fontSize = 11.sp)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            BookKey("Düzenle", Icons.Rounded.Edit, Modifier.weight(1f), contentId = "wordbook_edit_${card.id}") { edit(card) }
                            BookKey("Sil", Icons.Rounded.Delete, Modifier.weight(1f), contentId = "wordbook_delete_${card.id}") {
                                deleting = card; editing = false; term = ""; meaning = ""; status = ""
                            }
                        }
                        deleting?.takeIf { it == card }?.let { expected ->
                            Text("Silme onayı • ${expected.term}", color = palette.accent, fontSize = 12.sp)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                BookKey("Kartı sil", Icons.Rounded.Delete, Modifier.weight(1f), contentId = "wordbook_delete_confirm") {
                                    status = if(HayBookWordbookStore.remove(context, expected)) "Kart silindi." else "Kart değişti veya silinemedi."
                                    deleting = null; refresh()
                                }
                                BookKey("Vazgeç", Icons.Rounded.Close, Modifier.weight(1f), contentId = "wordbook_delete_cancel") { deleting = null }
                            }
                        }
                    }
                }
            }
            if(pages > 1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if(currentPage > 0) BookKey("Önceki", Icons.Rounded.ChevronLeft, Modifier.weight(1f)) { page = currentPage - 1 }
                if(currentPage + 1 < pages) BookKey("Sonraki", Icons.Rounded.ChevronRight, Modifier.weight(1f)) { page = currentPage + 1 }
            }
        } else if (!editing) Text("Henüz kartın yok. Yeni kart ile başla.", color = palette.muted, fontSize = 12.sp)
    }
    if(status.isNotBlank()) Text(status, color = palette.ink, fontSize = 12.sp)
}
