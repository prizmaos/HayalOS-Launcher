package com.hayalos.launcher

import android.content.Context
import android.content.pm.ApplicationInfo
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private fun proposedAppGroup(context: Context, app: TvApp): String? {
    val info = runCatching { context.packageManager.getApplicationInfo(app.pkg, 0) }.getOrNull() ?: return null
    if (info.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0) return null
    return when (info.category) {
        ApplicationInfo.CATEGORY_GAME -> "Akıllı Oyun"
        ApplicationInfo.CATEGORY_AUDIO -> "Akıllı Müzik"
        ApplicationInfo.CATEGORY_VIDEO -> "Akıllı Medya"
        ApplicationInfo.CATEGORY_IMAGE -> "Akıllı Fotoğraf"
        ApplicationInfo.CATEGORY_SOCIAL -> "Akıllı İletişim"
        ApplicationInfo.CATEGORY_NEWS -> "Akıllı Haber"
        ApplicationInfo.CATEGORY_MAPS -> "Akıllı Harita"
        ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Akıllı Araçlar"
        else -> when (app.kind) {
            Kind.GAME -> "Akıllı Oyun"
            Kind.MUSIC -> "Akıllı Müzik"
            Kind.VIDEO -> "Akıllı Medya"
            else -> null
        }
    }
}

@Composable
internal fun AppAutoGroupDialog(ui: UiCtx, apps: List<TvApp>, dismiss: () -> Unit) {
    val context = LocalContext.current
    val store = ui.store
    fun owner() = AdvancedPrefs.get(context).profile == HayalProfile.MAIN && !store.guestMode
    fun plan(): Map<String, String> {
        if (!owner()) return emptyMap()
        val candidates = apps.map { app -> AppAutoGroupPolicy.Candidate(
            app.pkg, proposedAppGroup(context, app), app.system, app.pkg in store.hidden || !AdvancedPrefs.get(context).canLaunch(app.pkg)
        ) }
        return AppAutoGroupPolicy.proposals(candidates, store.appGroups, store.appFolders)
    }
    if (!owner()) return
    val expected = remember { plan() }
    val groups = remember(expected) { expected.entries.groupBy { it.value } }
    var selected by remember(expected) { mutableStateOf(groups.keys.toSet()) }
    val count = expected.count { it.value in selected }
    HayalDialogFocusGuard("apps_auto_group_review")
    AlertDialog(onDismissRequest = dismiss,
        title = { Text("Akıllı gruplandırma önizlemesi") },
        text = {
            Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Android'in verdiği kategori ve mevcut bilinen uygulama türleri kullanılır. Atanmamış uygulamalar önerilir; mevcut grup, klasör, gizli ve sistem uygulamaları korunur.")
                if (groups.isEmpty()) Text("Önerilebilecek atanmamış uygulama yok.")
                groups.forEach { (group, members) ->
                    FilterChip(selected = group in selected,
                        onClick = { selected = if (group in selected) selected - group else selected + group },
                        label = { Text("$group • ${members.size} uygulama") },
                        modifier = Modifier.hayTvFocusOutline())
                    val labels = members.take(6).map { item -> apps.firstOrNull { it.pkg == item.key }?.label ?: item.key }
                    Text(labels.joinToString(" • ") + if (members.size > 6) " ve ${members.size - 6} diğer" else "")
                }
                Text("$count uygulama eklenecek. Seçimi onaylamadan hiçbir ayar değişmez.")
            }
        },
        confirmButton = { TextButton(enabled = count > 0, onClick = {
            val current = plan()
            val ok = if (!owner() || current != expected) false
                else store.applySuggestedAppGroups(expected.filterValues { it in selected })
            Toast.makeText(context, if (ok) "Gruplar oluşturuldu" else "Uygulamalar değişti; önerileri yeniden açın.", Toast.LENGTH_SHORT).show()
            dismiss()
        }) { Text("Seçilenleri uygula") } },
        dismissButton = { TextButton(onClick = dismiss) { Text("Vazgeç") } }
    )
}
