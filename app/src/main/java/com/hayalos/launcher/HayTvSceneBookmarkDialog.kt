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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hayalos.launcher.HayTvSceneBookmarkPolicy.Bookmark
import com.hayalos.launcher.HayTvSceneBookmarkPolicy.Playback
import com.hayalos.launcher.HayTvSceneBookmarkPolicy.Scope

/** Entry point for both the thematic film information panel and the common Player tools drawer. */
@Composable
internal fun HayTvSceneBookmarkDialog(
    context: Context,
    scope: Scope,
    currentPlayback: () -> Playback?,
    onSeek: (Bookmark, Scope) -> Boolean,
    onDismiss: () -> Unit
) {
    var marks by remember(scope) { mutableStateOf(HayTvSceneBookmarkStore.forContent(context, scope.mediaKey)) }
    var draft by remember(scope) { mutableStateOf<Playback?>(null) }
    var note by remember(scope) { mutableStateOf("") }
    var deleting by remember(scope) { mutableStateOf<Bookmark?>(null) }
    var status by remember(scope) { mutableStateOf("") }
    val now = currentPlayback()?.takeIf { it.scope == scope }
    LaunchedEffect(scope, now?.scope) { if (now == null) onDismiss() }
    if (now == null) return

    fun refresh() { marks = HayTvSceneBookmarkStore.forContent(context, scope.mediaKey) }

    HayTvAlertDialog(
        dialogId = "scene_bookmarks",
        onDismissRequest = onDismiss,
        title = { Text("Sahne işaretleri") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()).testTag("hayplayer_scene_marks"),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text("Yalnız bu film veya bölüm • Ana profile özel, cihazda saklanır", fontSize = 12.sp)
                if (marks == null) Text("İşaretler okunamadı; mevcut verinin üzerine yazılmayacak.", color = MaterialTheme.colorScheme.error)
                else {
                    HayTvTextButton(
                        onClick = {
                            draft = currentPlayback()?.takeIf { it.scope == scope }
                            deleting = null; note = ""; status = ""
                        },
                        enabled = now.positionMs < now.durationMs && (marks?.size ?: 0) < HayTvSceneBookmarkPolicy.MAX_PER_CONTENT,
                        modifier = Modifier.fillMaxWidth().testTag("scene_capture")
                    ) { Text("Şu anki sahneyi işaretle") }
                    draft?.let { captured ->
                        Text("Yakalanan konum: ${HayTvSceneBookmarkPolicy.timestamp(captured.positionMs)}")
                        HayalGatedTextField(
                            value = note,
                            onValueChange = { note = it.take(HayTvSceneBookmarkPolicy.MAX_NOTE) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Sahne notu (isteğe bağlı)") }, singleLine = true
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            HayTvTextButton(onClick = {
                                val current = currentPlayback()?.takeIf { it.scope == scope }
                                val mark = current?.let { HayTvSceneBookmarkPolicy.create(captured, it, note) }
                                if (mark != null && HayTvSceneBookmarkStore.add(context, mark)) {
                                    draft = null; note = ""; refresh(); status = "İşaret kaydedildi."
                                } else status = "Kaydedilemedi. Aynı sahne, dolu liste veya değişen oynatma konumu olabilir."
                            }, modifier = Modifier.weight(1f).testTag("scene_save")) { Text("Kaydet") }
                            HayTvTextButton(onClick = { draft = null; note = ""; status = "" }, modifier = Modifier.weight(1f)) { Text("Vazgeç") }
                        }
                    }
                    HayTvSceneEdlImport(context,scope,currentPlayback,marks.orEmpty()){refresh()}
                    Text("${marks.orEmpty().size} / ${HayTvSceneBookmarkPolicy.MAX_PER_CONTENT} işaret", fontSize = 12.sp)
                    if (marks.orEmpty().isEmpty()) Text("Henüz işaret eklenmedi.", fontSize = 12.sp)
                    marks.orEmpty().forEach { bookmark ->
                        key(bookmark.positionMs) {
                            Text(
                                "${HayTvSceneBookmarkPolicy.timestamp(bookmark.positionMs)}  ${bookmark.note.ifBlank { "Sahne" }}",
                                maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 13.sp
                            )
                            if (!HayTvSceneBookmarkPolicy.canJump(bookmark, now)) Text("Süre değişti; bu işarete güvenli atlama yapılamıyor.", fontSize = 11.sp)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                HayTvTextButton(onClick = {
                                    if (onSeek(bookmark, scope)) onDismiss()
                                    else status = "Oynatma değişti; atlama yapılmadı."
                                }, enabled = HayTvSceneBookmarkPolicy.canJump(bookmark, now), modifier = Modifier.weight(1f)) { Text("Sahneye git") }
                                HayTvTextButton(onClick = { deleting = bookmark; draft = null; note = ""; status = "" },
                                    modifier = Modifier.weight(1f)) { Text("Sil") }
                            }
                            deleting?.takeIf { it == bookmark }?.let { expected ->
                                Text("Silme onayı • ${HayTvSceneBookmarkPolicy.timestamp(expected.positionMs)}")
                                Row(Modifier.fillMaxWidth()) {
                                    HayTvTextButton(onClick = {
                                        val current = currentPlayback()?.takeIf { it.scope == scope }
                                        if (current != null && HayTvSceneBookmarkStore.remove(context, expected)) { refresh(); status = "İşaret silindi." }
                                        else status = "Silinemedi; oynatma veya kayıt değişmiş olabilir."
                                        deleting = null
                                    }, modifier = Modifier.weight(1f)) { Text("İşareti sil") }
                                    HayTvTextButton(onClick = { deleting = null }, modifier = Modifier.weight(1f)) { Text("Vazgeç") }
                                }
                            }
                        }
                    }
                    if (status.isNotBlank()) Text(status, fontSize = 12.sp)
                }
            }
        },
        confirmButton = { HayTvTextButton(onClick = onDismiss) { Text("Kapat") } }
    )
}
