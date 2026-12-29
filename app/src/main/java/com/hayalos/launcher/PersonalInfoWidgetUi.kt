package com.hayalos.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import java.time.ZoneId
import java.util.UUID

@Composable
private fun personalWidgetClock(seconds:Int):Long{
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val focused=LocalWindowInfo.current.isWindowFocused
    return produceState(System.currentTimeMillis(),seconds,lifecycle,focused){
        if(focused)lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){
            while(true){value=System.currentTimeMillis();delay(seconds.coerceIn(15,60)*1000L)}
        }
    }.value
}
@Composable
internal fun PersonalInfoWidgetRail(ui:UiCtx,theme:AppTheme,compact:Boolean){
    val context=LocalContext.current
    val owner=PersonalInfoWidgetPrefs.owner(context)&&!ui.store.guestMode
    if(!owner)return
    val cards=remember(theme.id,PersonalInfoWidgetPrefs.revision){PersonalInfoWidgetPrefs.read(context,theme.id)}?:return
    if(cards.isEmpty())return
    var openId by remember(theme.id){mutableStateOf<String?>(null)}
    var editing by remember(theme.id){mutableStateOf(false)}
    val interval=cards.filter{it.kind==PersonalInfoWidgetPolicy.Kind.COUNTDOWN}.minOfOrNull{it.refreshSeconds}?:60
    val now=personalWidgetClock(interval)
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(5.dp)){
        Text("Kişisel bilgi kartlarım",color=homeInk(theme),fontSize=if(compact)12.sp else 16.sp,fontWeight=FontWeight.Bold)
        LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            items(cards,key={it.id}){card->
                FocusBox(Modifier.width(if(compact)178.dp else 235.dp).height(if(compact)70.dp else 100.dp),
                    theme.shape(),contentId=card.id,focusSection="personal_info_widgets",onClick={openId=card.id;editing=false},
                    onLongClick={openId=card.id;editing=true}){
                    Column(Modifier.fillMaxSize().padding(9.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        Text(card.name,color=homeInk(theme),fontSize=13.sp,fontWeight=FontWeight.Bold,maxLines=1)
                        Text(when(card.kind){
                            PersonalInfoWidgetPolicy.Kind.NOTE->card.body
                            PersonalInfoWidgetPolicy.Kind.CHECKLIST->"${card.checked.size} / ${card.lines().size} tamamlandı"
                            PersonalInfoWidgetPolicy.Kind.COUNTDOWN->PersonalInfoWidgetPolicy.remaining(card.targetMs,now)
                        },color=homeMuted(theme),fontSize=12.sp,maxLines=2)
                    }
                }
            }
        }
    }
    openId?.let{id->
        if(editing)PersonalInfoWidgetManager(ui,theme,id){openId=null;editing=false}
        else cards.firstOrNull{it.id==id}?.let{card->PersonalInfoWidgetDetail(ui,theme,card,cards,onEdit={editing=true},onClose={openId=null})}
    }
}
@Composable
private fun PersonalInfoWidgetDetail(ui:UiCtx,theme:AppTheme,card:PersonalInfoWidgetPolicy.Card,all:List<PersonalInfoWidgetPolicy.Card>,onEdit:()->Unit,onClose:()->Unit){
    val context=LocalContext.current
    val now=personalWidgetClock(card.refreshSeconds)
    HayalDialogFocusGuard("personal_info_widget_detail")
    AlertDialog(onDismissRequest=onClose,title={Text(card.name)},
        text={
            Column(Modifier.heightIn(max=320.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                when(card.kind){
                    PersonalInfoWidgetPolicy.Kind.NOTE->Text(card.body)
                    PersonalInfoWidgetPolicy.Kind.COUNTDOWN->{
                        Text(PersonalInfoWidgetPolicy.remaining(card.targetMs,now))
                        Text(PersonalInfoWidgetPolicy.targetText(card.targetMs,ZoneId.systemDefault()))
                        if(card.body.isNotBlank())Text(card.body)
                    }
                    PersonalInfoWidgetPolicy.Kind.CHECKLIST->card.lines().forEachIndexed{index,line->
                        GlassButton(line,Icons.Rounded.CheckCircle,selected=index in card.checked){
                            val checked=if(index in card.checked)card.checked-index else card.checked+index
                            if(!ui.store.guestMode)PersonalInfoWidgetPrefs.save(context,theme.id,all,all.map{if(it.id==card.id)it.copy(checked=checked)else it})
                        }
                    }
                }
            }
        },confirmButton={TextButton(onClick=onEdit){Text("Düzenle")}},dismissButton={TextButton(onClick=onClose){Text("Kapat")}})
}
@Composable
internal fun PersonalInfoWidgetManager(ui:UiCtx,theme:AppTheme,initialId:String?=null,onClose:()->Unit){
    val context=LocalContext.current
    val owner=PersonalInfoWidgetPrefs.owner(context)&&!ui.store.guestMode
    if(!owner){LaunchedEffect(Unit){onClose()};return}
    HayalDialogFocusGuard("personal_info_widget_manager")
    val records=remember(theme.id,PersonalInfoWidgetPrefs.revision){PersonalInfoWidgetPrefs.read(context,theme.id)}
    var editingId by remember(initialId){mutableStateOf(initialId)}
    var adding by remember{mutableStateOf(false)}
    var failed by remember{mutableStateOf(false)}
    val current=records?.firstOrNull{it.id==editingId}
    val editing=adding||current!=null
    if(editing&&records!=null){
        val key=current?.id?:"new"
        var title by remember(key){mutableStateOf(current?.name.orEmpty())}
        var body by remember(key){mutableStateOf(current?.body.orEmpty())}
        var kind by remember(key){mutableStateOf(current?.kind?:PersonalInfoWidgetPolicy.Kind.NOTE)}
        var target by remember(key){mutableStateOf(current?.targetMs?.takeIf{it>0L}?.let{PersonalInfoWidgetPolicy.targetText(it,ZoneId.systemDefault())}.orEmpty())}
        var interval by remember(key){mutableIntStateOf(current?.refreshSeconds?:30)}
        val (keyboard,gate)=rememberTvKeyboardGate()
        var confirmDelete by remember(key){mutableStateOf(false)}
        AlertDialog(onDismissRequest={adding=false;editingId=null},title={Text(if(current==null)"Kişisel kart oluştur"else"Kartı düzenle")},
            text={
                Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(7.dp)){
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                        PersonalInfoWidgetPolicy.Kind.entries.forEach{option->GlassButton(option.label,Icons.Rounded.CheckCircle,selected=kind==option){kind=option}}
                    }
                    OutlinedTextField(title,{if(it.length<=36)title=it},modifier=gate,readOnly=!keyboard,label={Text("Başlık")},singleLine=true)
                    OutlinedTextField(body,{if(it.length<=200)body=it},modifier=gate,readOnly=!keyboard,label={Text(if(kind==PersonalInfoWidgetPolicy.Kind.CHECKLIST)"Her satır bir görev (en çok 6)"else"Not")})
                    if(kind==PersonalInfoWidgetPolicy.Kind.COUNTDOWN){
                        OutlinedTextField(target,{if(it.length<=16)target=it},modifier=gate,readOnly=!keyboard,label={Text("YYYY-AA-GG SS:DD")},singleLine=true)
                        Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                            listOf(15,30,60).forEach{sec->GlassButton("$sec sn",Icons.Rounded.CheckCircle,selected=interval==sec){interval=sec}}
                        }
                        Text("Geri sayım yalnız kart görünürken, seçili aralıkta güncellenir.")
                    }
                    if(current!=null){
                        GlassButton(if(confirmDelete)"Silme işlemini onayla"else"Bu kartı sil",Icons.Rounded.Delete){
                            if(confirmDelete){
                                val ok=!ui.store.guestMode&&PersonalInfoWidgetPrefs.save(context,theme.id,records,records.filterNot{it.id==current.id})
                                if(ok){editingId=null;adding=false}else failed=true
                            }else confirmDelete=true
                        }
                    }
                    if(failed)Text("Kart kaydedilemedi: metni, tarihi veya profil durumunu kontrol et.")
                }
            },confirmButton={TextButton(onClick={
                val id=current?.id?:UUID.randomUUID().toString().replace("-","")
                val millis=if(kind==PersonalInfoWidgetPolicy.Kind.COUNTDOWN)PersonalInfoWidgetPolicy.parseTarget(target,ZoneId.systemDefault())?:-1L else 0L
                val marks=if(current!=null&&current.kind==kind&&kind==PersonalInfoWidgetPolicy.Kind.CHECKLIST&&body==current.body)current.checked else emptySet()
                val candidate=PersonalInfoWidgetPolicy.Card(id,title.trim(),kind,body.trim(),marks,millis,interval)
                val next=if(current==null)records+candidate else records.map{if(it.id==id)candidate else it}
                if(candidate.valid()&&!ui.store.guestMode&&(next==records||PersonalInfoWidgetPrefs.save(context,theme.id,records,next))){adding=false;editingId=null;failed=false}
                else failed=true
            }){Text("Kaydet")}},dismissButton={TextButton(onClick={adding=false;editingId=null}){Text("Vazgeç")}})
    }else{
        AlertDialog(onDismissRequest=onClose,title={Text("Kişisel bilgi kartları")},
            text={
                Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(7.dp)){
                    Text("Yerel not, kontrol listesi ve geri sayım kartları. Yalnız ana profilde gösterilir, ağdan veri çekmez.")
                    val sections=UnifiedHomeSections(context,theme.id)
                    val shown=sections.visible("widgets")
                    GlassButton(if(shown)"Ana ekran widget rafı açık"else"Ana ekranda widget rafını göster",Icons.Rounded.CheckCircle,selected=shown){
                        if(!ui.store.guestMode&&PersonalInfoWidgetPrefs.owner(context)&&sections.canEditLayout())sections.set("widgets",!shown)
                    }
                    records?.forEach{card->GlassButton("${card.name} • ${card.kind.label}",Icons.Rounded.Edit){editingId=card.id;failed=false}}
                    GlassButton("Yeni kart",Icons.Rounded.Add,enabled=records!=null&&records.size<PersonalInfoWidgetPolicy.LIMIT){adding=true;failed=false}
                    if(records==null)Text("Kart kayıtları okunamadı; mevcut kayıtlar korunacak.")
                }
            },confirmButton={TextButton(onClick=onClose){Text("Kapat")}})
    }
}
