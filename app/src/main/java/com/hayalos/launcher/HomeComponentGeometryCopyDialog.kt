package com.hayalos.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
internal fun HomeComponentGeometryCopyDialog(theme:AppTheme,sections:UnifiedHomeSections,guest:Boolean,onResult:(Boolean)->Unit,onClose:()->Unit){
    val context=LocalContext.current
    HayalDialogFocusGuard("home_component_geometry_copy")
    fun allowed()=!guest&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&
        ThemeAppearanceScope.currentId()==theme.id&&sections.canEditLayout()
    val known=Themes.map{it.id}.toSet()
    val shelves=UnifiedHomeSections.defaultShelfOrder.toSet()
    var sourceId by remember(theme.id){mutableStateOf<String?>(null)}
    var sourceSnapshot by remember(theme.id){mutableStateOf<HayCastLayoutProposalPolicy.Snapshot?>(null)}
    var targetSnapshot by remember(theme.id){mutableStateOf<HayCastLayoutProposalPolicy.Snapshot?>(null)}
    var chosen by remember(theme.id){mutableStateOf<Set<String>>(emptySet())}
    var status by remember(theme.id){mutableStateOf("")}
    val source=sourceSnapshot
    val target=targetSnapshot
    val fields=if(source!=null&&target!=null)HomeComponentGeometryCopyPolicy.fields(source,target)else emptyList()
    val labels=HayalSettingsCatalog.shelfLabels.toMap()+mapOf("top" to "Üst menü","poster" to "Poster","dock" to "Dock","continue" to "İzlemeye devam et","radio_bar" to "Radyo barı","widgets" to "Widget rafı")
    AlertDialog(onDismissRequest=onClose,title={Text("Diğer temadan bölüm yerleşimi")},
        text={
            Column(Modifier.heightIn(max=390.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(7.dp)){
                Text("Uyumlu gerçek rafların boyut, görünürlük ve sırasını kopyala. Tema topolojisi, kişisel içerik ve görünüm dosyaları taşınmaz. Farkları seçmeden kayıt yapılmaz.")
                if(sourceId==null){
                    Themes.filter{it.id!=theme.id}.forEach{other->
                        GlassButton(other.title,Icons.Rounded.CheckCircle){
                            if(allowed()){
                                val s=UnifiedHomeSections(context,other.id,migrateOnInit=false).remoteLayoutSnapshot()
                                val t=sections.remoteLayoutSnapshot()
                                if(s!=null&&t!=null&&s.themeId!=t.themeId){
                                    sourceId=other.id;sourceSnapshot=s;targetSnapshot=t
                                    chosen=HomeComponentGeometryCopyPolicy.fields(s,t).map{it.key}.toSet();status=""
                                }else status="Kaynak düzeni kilitli, başlangıç kaydı eksik veya doğrulanamadı."
                            }
                        }
                    }
                }else{
                    if(fields.isEmpty())Text("Uyumlu değişiklik bulunmadı.")
                    fields.forEach{field->
                        val label=labels[field.label]?:field.label
                        val heading=when{field.key.startsWith("visible:")->"$label • Gösterim";field.key.startsWith("size:")->"$label • Ölçü";else->label}
                        GlassButton(heading,Icons.Rounded.CheckCircle,selected=field.key in chosen){chosen=if(field.key in chosen)chosen-field.key else chosen+field.key}
                        Text("${field.before} → ${field.after}")
                    }
                    TextButton(onClick={sourceId=null;sourceSnapshot=null;targetSnapshot=null;chosen=emptySet()}){Text("Başka tema seç")}
                }
                if(status.isNotBlank())Text(status)
            }
        },
        confirmButton={TextButton(enabled=source!=null&&target!=null&&chosen.isNotEmpty(),onClick={
            val id=sourceId
            val patch=if(source!=null&&target!=null)HomeComponentGeometryCopyPolicy.patch(source,target,chosen)else null
            val review=if(patch!=null&&target!=null)HayCastLayoutProposalPolicy.review(patch,target,known,shelves)else null
            fun stillAuthorized()=allowed()&&id!=null&&source!=null&&
                UnifiedHomeSections(context,id,migrateOnInit=false).remoteLayoutSnapshot()==source
            val ok=review!=null&&stillAuthorized()&&sections.compareAndSetRemoteLayout(review,::stillAuthorized)
            if(ok){onResult(true);onClose()}else{status="Yerleşim değişti veya izin kaldırıldı; hiçbir bölüm kopyalanmadı.";onResult(false)}
        }){Text("Seçilen farkları uygula")}},
        dismissButton={TextButton(onClick=onClose){Text("Vazgeç")}})
}
