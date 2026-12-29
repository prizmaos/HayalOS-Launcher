package com.hayalos.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable internal fun HayBookOwnerFamilyPanel(onClose:()->Unit){
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    var plan by remember{mutableStateOf<HayBookOwnerFamilyPolicy.Plan?>(null)}
    var books by remember{mutableStateOf<List<HayBookRecord>>(emptyList())}
    var childPlan by remember{mutableStateOf<HayBookFamilyClubPolicy.Plan?>(null)}
    var busy by remember{mutableStateOf(false)}
    var query by remember{mutableStateOf("")}
    var status by remember{mutableStateOf("")}
    val owner=HayBookOwnerFamilyStore.allowed(ctx)
    suspend fun refresh(){
        val data=withContext(Dispatchers.IO){
            if(!HayBookOwnerFamilyStore.allowed(ctx))null
            else Triple(HayBookOwnerFamilyStore.read(ctx),HayBookLibrary.books(ctx),HayBookFamilyClubStore.read(ctx))
        }
        if(HayBookOwnerFamilyStore.allowed(ctx)&&data!=null){plan=data.first;books=data.second;childPlan=data.third}
        else {plan=null;books=emptyList();childPlan=null}
    }
    LaunchedEffect(owner){if(owner)refresh()else {plan=null;books=emptyList();childPlan=null}}
    fun change(action:()->Boolean){
        if(busy||!HayBookOwnerFamilyStore.allowed(ctx))return
        busy=true;scope.launch{
            try{
                val ok=withContext(Dispatchers.IO){action()}
                if(HayBookOwnerFamilyStore.allowed(ctx)){status=if(ok)"Aile listesi güncellendi."else "Kitap, izin veya hafta değişti; yeniden incele.";refresh()}
            }finally{busy=false}
        }
    }
    HayalDialogFocusGuard("haybook_owner_family_shelf")
    AlertDialog(onDismissRequest={if(!busy)onClose()},title={Text("Aile kitap kulübü • ortak liste")},text={
        Column(Modifier.heightIn(max=440.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(7.dp)){
            Text("Bu cihazdaki ev içi okuma öneri listesi. Kitap içeriği kopyalanmaz, notlar veya kişisel okuma konumu paylaşılmaz. Tamamlanma işareti açıkça senin seçiminle eklenir.")
            if(!owner)Text("Yalnız ana kullanıcı ortak listeyi düzenleyebilir.")
            if(owner&&!busy&&plan==null)Text("Aile listesi henüz okunamadı; tekrar açarak kontrol et.")
            val active=plan
            if(owner&&active!=null){
                val ids=books.map{it.id}.toSet()
                Text("Hafta başlangıcı: "+active.week+" • Hedef "+HayBookOwnerFamilyPolicy.progress(active,ids)+"/"+active.goal)
                Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    HayBookOwnerFamilyPolicy.goals.forEach{goal->
                        GlassButton(goal.toString(),Icons.Rounded.CheckCircle,Modifier.weight(1f),selected=active.goal==goal,enabled=!busy){
                            change{HayBookOwnerFamilyStore.goal(ctx,active,goal)}
                        }
                    }
                }
                Text("Ortak listedeki kitaplar • "+active.selected.size+"/"+HayBookOwnerFamilyPolicy.LIMIT)
                active.selected.sortedBy{key->books.firstOrNull{it.id==key}?.title.orEmpty()}.forEach{key->
                    val b=books.firstOrNull{it.id==key}
                    Text(b?.title?:"Kitap artık bu cihazda yok")
                    Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
                        if(b!=null)GlassButton(if(key in active.marked)"Okudum işaretini kaldır"else"Okudum olarak işaretle",
                            Icons.Rounded.CheckCircle,Modifier.weight(1f),selected=key in active.marked,enabled=!busy){
                            change{HayBookOwnerFamilyStore.mark(ctx,active,key,key !in active.marked)}
                        }
                        GlassButton("Listeden çıkar",Icons.Rounded.Remove,Modifier.weight(1f),enabled=!busy){
                            change{HayBookOwnerFamilyStore.toggle(ctx,active,key)}
                        }
                    }
                }
                if(active.selected.isEmpty())Text("Henüz ortak listeye seçilmiş kitap yok.")
                Text("Kendi kitaplığından ekle")
                val (editing,gate)=rememberTvKeyboardGate()
                OutlinedTextField(query,{query=it.take(100)},label={Text("Kitap veya yazar ara")},readOnly=!editing,singleLine=true,modifier=Modifier.fillMaxWidth().then(gate))
                val available=books.filter{it.id !in active.selected&&(query.isBlank()||it.title.contains(query,true)||it.author.contains(query,true))}
                available.take(40).forEach{b->
                    GlassButton(b.title,Icons.Rounded.Add,Modifier.fillMaxWidth(),enabled=!busy&&active.selected.size<HayBookOwnerFamilyPolicy.LIMIT){
                        change{HayBookOwnerFamilyStore.toggle(ctx,active,b.id)}
                    }
                }
                if(available.size>40)Text("Daha fazla kitap için arama yap.")
                childPlan?.let{child->
                    Text("Çocuk kulübü • ayrı izinli içerik planı: "+child.stories.size+" plan kaydı (çocuk izinleri ayrı kontrol edilir), hedef "+child.goal+".")
                    Text("Çocuk hikâyesi, notlar veya kişisel ilerleme bu öneri listesine aktarılmaz.")
                }
            }
            if(busy)Text("Kontrol ediliyor…")
            if(status.isNotBlank())Text(status)
        }
    },confirmButton={TextButton(enabled=!busy,onClick=onClose){Text("Kapat")}})
}
