package com.hayalos.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** TV-only owner review. A remote proposal can never invoke these owner callbacks. */
@Composable
internal fun HayCastLayoutReviewPanel(
    ownerAllowed:()->Boolean,
    pending:()->List<HayCastLayoutProposalQueue.Pending>,
    preview:(String)->HayCastLayoutProposalQueue.Preview?,
    reject:(String)->Boolean,
    confirm:(HayCastLayoutProposalQueue.Preview)->HayCastLayoutProposalQueue.Status,
    onDismiss:()->Unit
) {
    val context=LocalContext.current
    fun owner()=AdvancedPrefs.get(context).profile==HayalProfile.MAIN && ownerAllowed()
    if(!owner()) { LaunchedEffect(Unit){onDismiss()};return }
    var rows by remember { mutableStateOf(emptyList<HayCastLayoutProposalQueue.Pending>()) }
    var selected by remember { mutableStateOf<HayCastLayoutProposalQueue.Preview?>(null) }
    var status by remember { mutableStateOf("") }
    val labels=remember { HayalSettingsCatalog.homeSectionLabels.toMap() }
    val first=remember { FocusRequester() }
    val latestPending by rememberUpdatedState(pending)
    val latestAllowed by rememberUpdatedState(ownerAllowed)
    val latestDismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(Unit) {
        while(true) {
            if(AdvancedPrefs.get(context).profile!=HayalProfile.MAIN || !latestAllowed()) { latestDismiss();return@LaunchedEffect }
            rows=latestPending()
            if(selected?.pending?.id?.let { id -> rows.none{it.id==id} }==true) {
                selected=null; status="Öneri artık geçerli değil veya bağlantı izni kaldırıldı."
            }
            kotlinx.coroutines.delay(1000L)
        }
    }
    Dialog(onDismissRequest=onDismiss,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(shape=RoundedCornerShape(18.dp),modifier=Modifier.widthIn(max=850.dp).fillMaxWidth(.94f).fillMaxHeight(.85f),tonalElevation=8.dp) {
            Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    Text("Telefon yerleşim önerileri",style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f))
                    TextButton(onClick=onDismiss,modifier=Modifier.focusRequester(first)){Text("Kapat")}
                }
                Text("Telefon yalnızca sabit ana ekran bölümlerini önerir. Yerleşim, TV'deki açık onayın olmadan değişmez. Öneriler üç dakika içinde sona erer.",
                    style=MaterialTheme.typography.bodySmall)
                if(status.isNotBlank()) Text(status,style=MaterialTheme.typography.bodyMedium)
                val active=selected
                if(active==null) {
                    if(rows.isEmpty()) Text("Bekleyen öneri yok.")
                    LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                        items(rows,key={it.id}) { row ->
                            OutlinedButton(onClick={
                                if(owner()) {
                                    selected=preview(row.id)
                                    status=if(selected==null) "Öneri geçersiz, aynı tema etkin değil veya yerleşim kilitli." else ""
                                }
                            },modifier=Modifier.fillMaxWidth()) {
                                val name=Themes.firstOrNull{it.id==row.patch.themeId}?.title.orEmpty()
                                Text("Tema: $name • ${row.patch.visible.size+row.patch.size.size} değer"+if(row.patch.order!=null) " • Raf sırası" else "")
                            }
                        }
                    }
                } else {
                    val before=active.review.before
                    val after=active.review.after
                    Text("Önizleme • "+(Themes.firstOrNull{it.id==before.themeId}?.title ?: ""),style=MaterialTheme.typography.titleMedium)
                    Text("Şematik karşılaştırma; mevcut ekran değişmedi.",style=MaterialTheme.typography.bodySmall)
                    LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        if(before.order!=after.order) item {
                            Text("Raf sıralaması",style=MaterialTheme.typography.titleSmall)
                            Text("Şimdi: "+before.order.joinToString(" › "){labels[it] ?: it})
                            Text("Öneri: "+after.order.joinToString(" › "){labels[it] ?: it})
                        }
                        items(after.visible.keys.sorted().filter{before.visible[it]!=after.visible[it]},key={"visible:$it"}) { key ->
                            Text((labels[key] ?: key)+" • "+(if(before.visible[key]==true)"Görünür" else "Gizli")+" → "+
                                (if(after.visible[key]==true)"Görünür" else "Gizli"))
                        }
                        items(after.size.keys.sorted().filter{before.size[it]!=after.size[it]},key={"size:$it"}) { key ->
                            Text((labels[key] ?: key)+" • %${before.size[key]} → %${after.size[key]}")
                        }
                    }
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End) {
                        TextButton(onClick={selected=null;status=""}){Text("Geri")}
                        OutlinedButton(onClick={
                            if(owner()&&reject(active.pending.id)){selected=null;status="Öneri reddedildi."}
                            else {selected=null;status="Öneri geçerli değil."}
                        }){Text("Reddet")}
                        Button(onClick={
                            if(owner()) {
                                val outcome=confirm(active)
                                selected=null
                                status=when(outcome) {
                                    HayCastLayoutProposalQueue.Status.ACCEPTED -> "Yerleşim TV onayıyla kaydedildi."
                                    HayCastLayoutProposalQueue.Status.STALE -> "Yerleşim değişti. Öneriyi yeniden önizle."
                                    HayCastLayoutProposalQueue.Status.FAILED -> "Yerleşim kaydedilemedi; değişiklik onaylanmadı."
                                    else -> "Öneri artık geçerli değil veya yetki kaldırıldı."
                                }
                            }
                        }){Text("Bu yerleşimi uygula")}
                    }
                }
            }
        }
        LaunchedEffect(Unit){runCatching{first.requestFocus()}}
    }
}
