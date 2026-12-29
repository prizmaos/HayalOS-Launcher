package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Keeps source identities local and separate from exported layouts. An empty selection is unrestricted. */
internal object HomeShelfSourcePrefs {
    private const val FILE="hayalos_shelf_sources_v1"
    var revision by mutableIntStateOf(0);private set
    private fun token(id:String):String=java.security.MessageDigest.getInstance("SHA-256")
        .digest(id.toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it.toInt() and 255)}
    private fun key(theme:String,shelf:String)="$theme::$shelf"
    fun allowed(c:Context,theme:String)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN&&
        ThemeAppearanceScope.currentId()==theme&&UnifiedHomeSections(c,theme).canEditLayout()
    fun selected(c:Context,theme:String,shelf:String):Set<String> = runCatching {
        c.getSharedPreferences(FILE,Context.MODE_PRIVATE).getStringSet(key(theme,shelf),null).orEmpty()
            .filter{it.matches(Regex("[0-9a-f]{64}"))}.toSet()
    }.getOrDefault(emptySet())
    fun isSelected(id:String,selected:Set<String>)=token(id) in selected
    fun toggle(c:Context,theme:String,shelf:String,id:String,expected:Set<String>):Boolean{
        if(!allowed(c,theme)||shelf !in HomeShelfGeometryPolicy.shelves||id.isBlank()||selected(c,theme,shelf)!=expected)return false
        val hash=token(id);val next=if(hash in expected)expected-hash else expected+hash
        if(next.size>128)return false
        val ok=c.getSharedPreferences(FILE,Context.MODE_PRIVATE).edit().putStringSet(key(theme,shelf),next).commit()
        if(ok)revision++
        return ok
    }
    fun clear(c:Context,theme:String,shelf:String):Boolean{
        if(!allowed(c,theme)||shelf !in HomeShelfGeometryPolicy.shelves)return false
        val ok=c.getSharedPreferences(FILE,Context.MODE_PRIVATE).edit().remove(key(theme,shelf)).commit()
        if(ok)revision++
        return ok
    }
    fun filter(c:Context,theme:String,shelf:String,items:List<MosaicMediaEntry>):List<MosaicMediaEntry>{
        revision
        if(AdvancedPrefs.get(c).profile!=HayalProfile.MAIN)return items
        val ids=selected(c,theme,shelf)
        return if(ids.isEmpty())items else items.filter{it.sourceId.isNotBlank()&&isSelected(it.sourceId,ids)}
    }
}
@Composable internal fun HomeShelfSourceEditor(theme:AppTheme,shelf:String,guest:Boolean){
    val context=LocalContext.current
    val selected=remember(theme.id,shelf,HomeShelfSourcePrefs.revision){HomeShelfSourcePrefs.selected(context,theme.id,shelf)}
    val sources by produceState(initialValue=emptyList<Pair<String,String>>(),theme.id){
        value=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){
            IptvHomeContentRepository.read(context).map{it.sourceId to it.sourceName}.filter{it.first.isNotBlank()}.distinctBy{it.first}.take(128)
        }
    }
    val allowed=!guest&&HomeShelfSourcePrefs.allowed(context,theme.id)
    var status by remember(theme.id,shelf){mutableStateOf("")}
    Text("Bu rafa özel kaynaklar",color=homeInk(theme))
    Text(if(selected.isEmpty())"Tüm mevcut içerikler gösteriliyor." else "Yalnız seçilmiş kaynakların kartları gösteriliyor. Silinmiş kaynaklar otomatik açılmaz.",color=homeMuted(theme))
    GlassButton("Tüm kaynaklar ve yerel kartlar",Icons.Rounded.CheckCircle,selected=selected.isEmpty(),enabled=allowed){
        status=if(HomeShelfSourcePrefs.clear(context,theme.id,shelf))"Kayıt silindi."else"Değişiklik uygulanmadı."
    }
    sources.forEach{(id,title)->
        GlassButton(title.ifBlank{"Kaynak"},Icons.Rounded.CheckCircle,selected=HomeShelfSourcePrefs.isSelected(id,selected),enabled=allowed){
            status=if(HomeShelfSourcePrefs.toggle(context,theme.id,shelf,id,selected))"Kaynak filtresi kaydedildi."else"Değişiklik uygulanmadı."
        }
    }
    if(sources.isEmpty())Text("Önbellekte kullanılabilir kaynak bulunamadı.")
    if(status.isNotBlank())Text(status)
}

/** Per-theme optional grouping; never edits the app library, hides packages, or changes manual grid positions. */
internal object DockCategoryPrefs {
    private const val FILE="hayalos_dock_categories_v1"
    var revision by mutableIntStateOf(0);private set
    fun enabled(c:Context,theme:String)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN&&c.getSharedPreferences(FILE,Context.MODE_PRIVATE).getBoolean(theme,false)
    fun toggle(c:Context,theme:String):Boolean {
        if(!HomeShelfSourcePrefs.allowed(c,theme))return false
        val ok=c.getSharedPreferences(FILE,Context.MODE_PRIVATE).edit().putBoolean(theme,!enabled(c,theme)).commit()
        if(ok)revision++
        return ok
    }
    fun groups(apps:List<TvApp>,folders:Map<String,String>,groups:Map<String,String>):Map<String,List<TvApp>> =
        apps.distinctBy{it.pkg}.groupBy{app->folders[app.pkg]?.takeIf{it.isNotBlank()}?:groups[app.pkg]?.takeIf{it.isNotBlank()}?:app.kind.label}
}
@Composable internal fun DockCategoryDialog(theme:AppTheme,ui:UiCtx,apps:List<TvApp>,initialGroup:String?,onClose:()->Unit){
    val context=LocalContext.current
    val groups=DockCategoryPrefs.groups(apps,ui.store.appFolders,ui.store.appGroups)
    var expanded by remember(initialGroup){mutableStateOf(initialGroup)}
    HayalDialogFocusGuard("dock_category_folder")
    AlertDialog(onDismissRequest=onClose,title={Text(expanded?:"Dock klasörleri")},text={
        Column(Modifier.heightIn(max=380.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(4.dp)){
            if(expanded==null)groups.forEach{(name,members)->GlassButton("$name • ${members.size}",Icons.Rounded.CheckCircle){expanded=name}}
            else{
                GlassButton("Klasörlere dön",Icons.Rounded.Settings){expanded=null}
                expanded?.let(groups::get).orEmpty().forEach{app->
                    AppTile(app,ui,32.dp,label=true,onLongClick={ui.sheet(app)})
                }
            }
        }
    },confirmButton={TextButton(onClick=onClose){Text("Kapat")}})
}

/** Display policy for Studio widget cards. Android/app-wide permissions are not changed. */
internal object StudioWidgetDataPrefs {
    val clockKeys=setOf("clock","analog")
    val privacyKeys=setOf("weather","system","media","continue","recent","favorites","appcards")
    val intervals=listOf(0L,10_000L,30_000L,60_000L)
    private const val FILE="hayalos_widget_data_display_v1"
    var revision by mutableIntStateOf(0);private set
    private fun p(c:Context)=c.getSharedPreferences(FILE,Context.MODE_PRIVATE)
    fun interval(c:Context,theme:String,key:String):Long{
        if(key !in clockKeys)return 0L
        return runCatching{p(c).getLong("$theme::$key::interval",0L).takeIf{it in intervals}?:0L}.getOrDefault(0L)
    }
    fun masked(c:Context,theme:String,key:String):Boolean=key in privacyKeys&&runCatching{p(c).getBoolean("$theme::$key::masked",false)}.getOrDefault(false)
    fun cycle(c:Context,theme:String,key:String):Boolean{
        if(key !in clockKeys||!HomeShelfSourcePrefs.allowed(c,theme))return false
        val next=intervals[(intervals.indexOf(interval(c,theme,key))+1)%intervals.size]
        val ok=p(c).edit().putLong("$theme::$key::interval",next).commit()
        if(ok)revision++
        return ok
    }
    fun toggleMask(c:Context,theme:String,key:String):Boolean{
        if(key !in privacyKeys||!HomeShelfSourcePrefs.allowed(c,theme))return false
        val ok=p(c).edit().putBoolean("$theme::$key::masked",!masked(c,theme,key)).commit()
        if(ok)revision++
        return ok
    }
}
internal val LocalStudioWidgetClockInterval=staticCompositionLocalOf{0L}

internal object WidgetDataDisclosure {
    data class Fact(val source:String,val access:String,val refresh:String)
    fun fact(key:String)=when(key){
        "weather"->Fact("Seçilen şehir / hava hizmeti","İnternet; konum zorunlu değil","Ağ isteği ve önbellek")
        "prayer","quran"->Fact("Vakit hesaplama / Kur'an içeriği","Dahili şehir ve içerik; ses açılırsa ses çıkışı","Saat ve seçilen içerik")
        "recent","favorites","appcards"->Fact("Yerel uygulama kataloğu","Uygulama listesi; kullanım geçmişi varsa özel erişim","Yerel olaylar")
        "media","continue"->Fact("Medya oturumu ve izleme kaydı","Bildirim erişimi ve mevcut kaynakların izinleri","Oynatma oturumu değişiklikleri")
        "system"->Fact("Cihaz sistem bilgisi","RAM, bağlantı ve pil durumu","Yerel sistem durumu")
        "calendar","clock","analog","timer"->Fact("Cihaz tarihi ve yerel zaman","Kişisel takvim hesabını okumaz","Yerel saat; ağ gerekmez")
        else->Fact("Yerel hızlı araçlar","Seçilen işlevin Android izinleri geçerlidir","Kullanıcı işlemi")
    }
}
@Composable internal fun WidgetDataEditor(theme:AppTheme,ui:UiCtx){
    val context=LocalContext.current
    val allowed=!ui.store.guestMode&&HomeShelfSourcePrefs.allowed(context,theme.id)
    Text("Widget verileri ve izinler",color=homeInk(theme))
    Text("Gizleme ve maskeleme yalnız widget kartına uygulanır. Sistem izinlerini veya ortak ağ yenilemesini değiştirmez.",color=homeMuted(theme))
    StudioWidgetDataPrefs.revision
    HayalWidgetKeys.forEach{key->
        val f=WidgetDataDisclosure.fact(key)
        val visible=WidgetLayoutState.isVisible(key)
        GlassButton(widgetTitle(key)+(if(visible)" • Görünür"else" • Gizli"),Icons.Rounded.CheckCircle,selected=visible,enabled=allowed){
            WidgetLayoutState.setVisibility(context,theme.id,key,!visible)
        }
        Text("${f.source} • ${f.access} • ${f.refresh}",color=homeMuted(theme))
        if(key in StudioWidgetDataPrefs.privacyKeys){
            val masked=StudioWidgetDataPrefs.masked(context,theme.id,key)
            GlassButton(if(masked)"Kart verileri maskeli"else"Kart verileri görünür",Icons.Rounded.CheckCircle,selected=masked,enabled=allowed){StudioWidgetDataPrefs.toggleMask(context,theme.id,key)}
        }
        if(key in StudioWidgetDataPrefs.clockKeys){
            val ms=StudioWidgetDataPrefs.interval(context,theme.id,key)
            GlassButton(if(ms==0L)"Saat çizimi: normal"else"Saat çizimi: en az ${ms/1000} sn",Icons.Rounded.Settings,enabled=allowed){StudioWidgetDataPrefs.cycle(context,theme.id,key)}
        }
    }
}

@Composable internal fun HomeWidgetCopyDialog(theme:AppTheme,guest:Boolean,onClose:()->Unit){
    val context=LocalContext.current
    val known=Themes.map{it.id}.toSet()
    val keys=HayalWidgetKeys.toSet()
    val target=remember(theme.id){WidgetLayoutState.portableGeometrySnapshot(context,theme.id)}
    var source by remember{mutableStateOf<OwnerPortableLayoutPolicy.WidgetSnapshot?>(null)}
    var selected by remember{mutableStateOf(emptySet<String>())}
    var status by remember{mutableStateOf("")}
    fun allowed()=!guest&&HomeShelfSourcePrefs.allowed(context,theme.id)
    val currentSource=source
    val fields=if(currentSource!=null&&target!=null)OwnerPortableLayoutPolicy.widgetFields(currentSource,target,known,keys)else emptyList()
    HayalDialogFocusGuard("home_widget_geometry_copy")
    AlertDialog(onDismissRequest=onClose,title={Text("Widget düzenini başka temadan kopyala")},text={
        Column(Modifier.heightIn(max=390.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text("Sıra, görünürlük, boyut ve hizalama. Başlık, özel kişisel veri ve renkler kopyalanmaz.")
            if(target==null)Text("Etkin tema yerleşimi henüz hazır değil.")
            else if(currentSource==null)Themes.filter{it.id!=theme.id}.forEach{other->
                GlassButton(other.title,Icons.Rounded.CheckCircle,enabled=allowed()){
                    val next=WidgetLayoutState.copySourceGeometry(context,other.id)
                    if(next==null)status="Bu tema için kayıtlı widget düzeni yok."
                    else{source=next;selected=OwnerPortableLayoutPolicy.widgetFields(next,target,known,keys).map{it.key}.toSet();status=""}
                }
            }else{
                fields.forEach{field->
                    GlassButton("${field.key} • ${field.before} → ${field.after}",Icons.Rounded.CheckCircle,selected=field.key in selected){
                        selected=if(field.key in selected)selected-field.key else selected+field.key
                    }
                }
                if(fields.isEmpty())Text("Fark bulunmadı.")
                TextButton(onClick={source=null;selected=emptySet()}){Text("Başka tema")}
            }
            if(status.isNotBlank())Text(status)
        }
    },confirmButton={TextButton(enabled=allowed()&&selected.isNotEmpty()&&currentSource!=null&&target!=null,onClick={
        if(currentSource!=null&&target!=null){
            val review=OwnerPortableLayoutPolicy.widgetReview(currentSource,target,selected,known,keys)
            fun fresh()=allowed()&&WidgetLayoutState.copySourceGeometry(context,currentSource.themeId)==currentSource
            if(review!=null&&fresh()&&WidgetLayoutState.compareAndSetPortableGeometry(context,theme.id,review,::fresh))onClose()
            else status="Kaynak veya hedef değişmiş; kopyalanmadı."
        }
    }){Text("Seçilen farkları uygula")}},dismissButton={TextButton(onClick=onClose){Text("Vazgeç")}})
}

@Composable internal fun HomeSelectiveResetDialog(theme:AppTheme,sections:UnifiedHomeSections,guest:Boolean,onClose:()->Unit){
    val context=LocalContext.current
    val groups=linkedMapOf("sections" to "Bölüm sırası, görünürlük ve boyut",
        "shelves" to "Raf geometrisi ve kategori görünümü","header" to "Üst menü sırası ve widget tasarımı",
        "dock" to "Dock ızgara ve klasör modu","widgets" to "Widget yerleşimi ve görünümü","sources" to "Raf kaynak filtreleri")
    var selected by remember{mutableStateOf(emptySet<String>())}
    fun allowed()=!guest&&HomeShelfSourcePrefs.allowed(context,theme.id)
    HayalDialogFocusGuard("home_selective_reset")
    AlertDialog(onDismissRequest=onClose,title={Text("Seçmeli sıfırlama")},text={
        Column(Modifier.heightIn(max=350.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(5.dp)){
            Text("Yalnız seçtiğin gruplar sıfırlanır. Duvar kâğıdı, uygulamalar, kaynaklar ve kişisel dosyalar korunur.")
            groups.forEach{(key,label)->GlassButton(label,Icons.Rounded.CheckCircle,selected=key in selected,enabled=allowed()){
                selected=if(key in selected)selected-key else selected+key
            }}
        }
    },confirmButton={TextButton(enabled=allowed()&&selected.isNotEmpty(),onClick={
        if(allowed()){
            if("sections" in selected)sections.reset()
            if("shelves" in selected){HomeShelfGeometryPrefs.resetAll(context,theme.id);ShelfCategoryStylePrefs.resetAll(context,theme.id)}
            if("header" in selected){TopComponentOrderPrefs.reset(context,theme.id);HeaderWidgetDesignPrefs.reset(context,theme.id)}
            if("dock" in selected){
                DockSnapGridPrefs.read(context,theme.id)?.let{DockSnapGridPrefs.save(context,theme.id,it,DockSnapGridPolicy.Grid())}
                if(DockCategoryPrefs.enabled(context,theme.id))DockCategoryPrefs.toggle(context,theme.id)
            }
            if("widgets" in selected)WidgetLayoutState.reset(context,theme.id)
            if("sources" in selected)HomeShelfGeometryPolicy.shelves.forEach{HomeShelfSourcePrefs.clear(context,theme.id,it)}
            onClose()
        }
    }){Text("Seçileni sıfırla")}},dismissButton={TextButton(onClick=onClose){Text("Vazgeç")}})
}

/** Named, theme-scoped geometry scenes: strictly bounded and never includes sources or personal media. */
internal object HomeLayoutSceneStore {
    data class Scene(val name:String,val section:HayCastLayoutProposalPolicy.Snapshot,val widget:OwnerPortableLayoutPolicy.WidgetSnapshot?,val dock:DockSnapGridPolicy.Grid?=null)
    private const val FILE="hayalos_named_layout_scenes_v1"
    private fun known()=Themes.map{it.id}.toSet()
    private fun shelves()=UnifiedHomeSections.defaultShelfOrder.toSet()
    private fun widgets()=HayalWidgetKeys.toSet()
    private fun prefs(c:Context)=c.getSharedPreferences(FILE,Context.MODE_PRIVATE)
    fun scenes(c:Context,theme:String):List<Scene>{
        if(AdvancedPrefs.get(c).profile!=HayalProfile.MAIN)return emptyList()
        return runCatching{
            val raw=prefs(c).getString(theme,null)?:return@runCatching emptyList()
            if(raw.length>320_000)return@runCatching emptyList()
            val arr=org.json.JSONArray(raw)
            (0 until arr.length().coerceAtMost(12)).mapNotNull{i->
                val j=arr.getJSONObject(i)
                val name=j.getString("name")
                val section=OwnerPortableLayoutPolicy.decodeSections(android.util.Base64.decode(j.getString("section"),android.util.Base64.NO_WRAP),known(),shelves())
                    ?:return@mapNotNull null
                val widget=j.optString("widget").takeIf{it.isNotBlank()}?.let{OwnerPortableLayoutPolicy.decodeWidgets(android.util.Base64.decode(it,android.util.Base64.NO_WRAP),known(),widgets())}
                val dock=j.optJSONObject("dock")?.let{rawDock->
                    require(rawDock.length()==3)
                    val placements=rawDock.getJSONObject("placements")
                    require(placements.length()<=32)
                    DockSnapGridPolicy.Grid(rawDock.get("enabled") as Boolean, rawDock.get("columns") as Int,
                        placements.keys().asSequence().associateWith{placements.get(it) as Int}).also{require(it.valid())}
                }
                if(name.length !in 1..40||section.themeId!=theme||widget!=null&&widget.themeId!=theme)null else Scene(name,section,widget,dock)
            }
        }.getOrDefault(emptyList())
    }
    private fun write(c:Context,theme:String,rows:List<Scene>):Boolean{
        val arr=org.json.JSONArray()
        for(scene in rows){
            val s=OwnerPortableLayoutPolicy.encodeSections(scene.section,known(),shelves())?:return false
            val w=scene.widget?.let{OwnerPortableLayoutPolicy.encodeWidgets(it,known(),widgets())}
            val dock=scene.dock?.let{grid->
                if(!grid.valid())return false
                org.json.JSONObject().put("enabled",grid.enabled).put("columns",grid.columns).put("placements",org.json.JSONObject(grid.placements))
            }
            arr.put(org.json.JSONObject().put("name",scene.name).put("section",android.util.Base64.encodeToString(s,android.util.Base64.NO_WRAP))
                .put("widget",w?.let{android.util.Base64.encodeToString(it,android.util.Base64.NO_WRAP)}.orEmpty())
                .apply{if(dock!=null)put("dock",dock)})
        }
        return prefs(c).edit().putString(theme,arr.toString()).commit()
    }
    fun save(c:Context,theme:String,name:String,section:HayCastLayoutProposalPolicy.Snapshot,widget:OwnerPortableLayoutPolicy.WidgetSnapshot?,dock:DockSnapGridPolicy.Grid?=null):Boolean{
        val clean=name.trim().take(40)
        val previous=scenes(c,theme)
        if(!HomeShelfSourcePrefs.allowed(c,theme)||clean.isBlank()||previous.size>=12||previous.any{it.name.equals(clean,true)}||section.themeId!=theme)return false
        return write(c,theme,previous+Scene(clean,section,widget,dock))
    }
    data class Schedule(val sceneName:String,val hour:Int,val days:String,val groups:Set<String>)
    private val groupKeys=setOf("sections","widgets","dock")
    private fun scheduleKey(theme:String)="$theme::schedule"
    private fun scheduleDayKey(theme:String)="$theme::schedule_last_day"
    fun schedule(c:Context,theme:String):Schedule?{
        if(AdvancedPrefs.get(c).profile!=HayalProfile.MAIN)return null
        return runCatching{
            val raw=prefs(c).getString(scheduleKey(theme),null)?:return@runCatching null
            if(raw.length>1024)return@runCatching null
            val j=org.json.JSONObject(raw)
            val name=j.getString("scene")
            val hour=j.getInt("hour")
            val days=j.getString("days")
            val groups=j.getString("groups").split(",").toSet()
            Schedule(name,hour,days,groups).takeIf{hour in 0..23&&days in setOf("daily","weekdays","weekend")&&groups.isNotEmpty()&&groupKeys.containsAll(groups)&&scenes(c,theme).any{it.name==name}}
        }.getOrNull()
    }
    fun configureSchedule(c:Context,theme:String,next:Schedule?):Boolean{
        if(!HomeShelfSourcePrefs.allowed(c,theme))return false
        val editor=prefs(c).edit().remove(scheduleDayKey(theme))
        if(next==null)editor.remove(scheduleKey(theme))
        else{
            if(next.hour !in 0..23||next.days !in setOf("daily","weekdays","weekend")||next.groups.isEmpty()||!groupKeys.containsAll(next.groups)||scenes(c,theme).none{it.name==next.sceneName})return false
            editor.putString(scheduleKey(theme),org.json.JSONObject().put("scene",next.sceneName).put("hour",next.hour)
                .put("days",next.days).put("groups",next.groups.sorted().joinToString(",")).toString())
        }
        return editor.commit()
    }
    /** Foreground owner, bounded to one attempt per scheduled hour/day; groups use existing stale and lock checks. */
    fun applySchedule(c:Context,theme:String):Boolean{
        if(android.os.Looper.myLooper()!=android.os.Looper.getMainLooper()||!HomeShelfSourcePrefs.allowed(c,theme)||HomeLayoutScheduleGate.editing())return false
        val rule=schedule(c,theme)?:return false
        val now=java.util.Calendar.getInstance()
        val today=now.get(java.util.Calendar.YEAR).toString()+"-"+now.get(java.util.Calendar.DAY_OF_YEAR)
        if(!LauncherSceneStore.validDay(rule.days,now.get(java.util.Calendar.DAY_OF_WEEK))||
            !LauncherSceneStore.shouldApply(rule.hour,now.get(java.util.Calendar.HOUR_OF_DAY),today,prefs(c).getString(scheduleDayKey(theme),null)))return false
        val scene=scenes(c,theme).firstOrNull{it.name==rule.sceneName}?:return false
        fun authorized()=HomeShelfSourcePrefs.allowed(c,theme)&&!HomeLayoutScheduleGate.editing()&&schedule(c,theme)==rule&&scene in scenes(c,theme)
        if(!authorized()||!prefs(c).edit().putString(scheduleDayKey(theme),today).commit())return false
        val sections=UnifiedHomeSections(c,theme,migrateOnInit=false)
        val results=linkedMapOf<String,Boolean>()
        if("sections" in rule.groups){
            val before=sections.remoteLayoutSnapshot()
            val fields=if(before!=null)OwnerPortableLayoutPolicy.sectionFields(scene.section,before)else emptyList()
            val review=before?.let{OwnerPortableLayoutPolicy.sectionReview(scene.section,it,fields.map{f->f.key}.toSet(),known(),shelves())}
            results["sections"]=authorized()&&before!=null&&(fields.isEmpty()||review!=null&&sections.compareAndSetRemoteLayout(review,::authorized))
        }
        if("widgets" in rule.groups){
            val before=WidgetLayoutState.portableGeometrySnapshot(c,theme)
            val source=scene.widget
            val fields=if(before!=null&&source!=null)OwnerPortableLayoutPolicy.widgetFields(source,before,known(),widgets())else emptyList()
            val review=if(before!=null&&source!=null)OwnerPortableLayoutPolicy.widgetReview(source,before,fields.map{f->f.key}.toSet(),known(),widgets())else null
            results["widgets"]=authorized()&&before!=null&&source!=null&&(fields.isEmpty()||review!=null&&WidgetLayoutState.compareAndSetPortableGeometry(c,theme,review,::authorized))
        }
        if("dock" in rule.groups){
            val before=DockSnapGridPrefs.read(c,theme)
            val source=scene.dock
            results["dock"]=authorized()&&before!=null&&source!=null&&(before==source||DockSnapGridPrefs.save(c,theme,before,source))
        }
        prefs(c).edit().putString("$theme::schedule_result",today+" • "+results.entries.joinToString(" / "){(key,ok)->
            val label=when(key){"sections"->"Bölümler";"widgets"->"Widgetler";else->"Dock"}
            label+(if(ok) " hazır" else " uygulanmadı")
        }).commit()
        return results.isNotEmpty()&&results.values.all{it}
    }
    fun scheduleResult(c:Context,theme:String):String=if(AdvancedPrefs.get(c).profile==HayalProfile.MAIN)prefs(c).getString("$theme::schedule_result","").orEmpty()else ""
    fun remove(c:Context,theme:String,scene:Scene):Boolean{
        val rows=scenes(c,theme)
        if(!HomeShelfSourcePrefs.allowed(c,theme)||scene !in rows)return false
        if(schedule(c,theme)?.sceneName==scene.name&&!configureSchedule(c,theme,null))return false
        return write(c,theme,rows-scene)
    }
}
@Composable internal fun HomeLayoutSceneDialog(theme:AppTheme,sections:UnifiedHomeSections,guest:Boolean,onClose:()->Unit){
    HomeLayoutEditorScheduleGuard()
    val context=LocalContext.current
    val known=Themes.map{it.id}.toSet()
    val shelves=UnifiedHomeSections.defaultShelfOrder.toSet()
    val widgets=HayalWidgetKeys.toSet()
    var rev by remember{mutableIntStateOf(0)}
    var name by remember{mutableStateOf("")}
    var status by remember{mutableStateOf("")}
    var chosen by remember{mutableStateOf<HomeLayoutSceneStore.Scene?>(null)}
    var beforeSection by remember{mutableStateOf<HayCastLayoutProposalPolicy.Snapshot?>(null)}
    var beforeWidget by remember{mutableStateOf<OwnerPortableLayoutPolicy.WidgetSnapshot?>(null)}
    var beforeDock by remember{mutableStateOf<DockSnapGridPolicy.Grid?>(null)}
    var scheduleHour by remember{mutableIntStateOf(HomeLayoutSceneStore.schedule(context,theme.id)?.hour?:20)}
    var scheduleDays by remember{mutableStateOf(HomeLayoutSceneStore.schedule(context,theme.id)?.days?:"daily")}
    var scheduledGroups by remember{mutableStateOf(setOf("sections"))}
    val rows=remember(rev){HomeLayoutSceneStore.scenes(context,theme.id)}
    val schedule=remember(rev){HomeLayoutSceneStore.schedule(context,theme.id)}
    val scene=chosen
    val bs=beforeSection
    val bw=beforeWidget
    val sw=scene?.widget
    val bd=beforeDock
    val sd=scene?.dock
    fun allowed()=!guest&&HomeShelfSourcePrefs.allowed(context,theme.id)
    HayalDialogFocusGuard("home_named_layout_scene")
    AlertDialog(onDismissRequest=onClose,title={Text("Kişisel yerleşim sahneleri")},text={
        Column(Modifier.heightIn(max=390.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text("Bölüm, widget ve dock ızgarasını bu cihazda sakla. Her grup bağımsız uygulanır. Dock uygulama kimlikleri yalnız yerel sahnede kalır; medya ve kaynak bilgisi kaydedilmez.")
            val (editing,gate)=rememberTvKeyboardGate()
            androidx.compose.material3.OutlinedTextField(name,{name=it.take(40)},singleLine=true,readOnly=!editing,modifier=Modifier.fillMaxWidth().then(gate),label={Text("Sahne adı")})
            GlassButton("Geçerli yerleşimi sakla",Icons.Rounded.CheckCircle,enabled=allowed()&&name.isNotBlank()){
                val section=sections.remoteLayoutSnapshot()
                status=if(section!=null&&HomeLayoutSceneStore.save(context,theme.id,name,section,WidgetLayoutState.portableGeometrySnapshot(context,theme.id),DockSnapGridPrefs.read(context,theme.id))){
                    rev++;name="";"Sahne kaydedildi."
                }else"Sahne kaydedilemedi."
            }
            schedule?.let{rule->
                val dayLabel=when(rule.days){"weekdays"->"Hafta içi";"weekend"->"Hafta sonu";else->"Her gün"}
                Text("Otomatik sahne: ${rule.sceneName} • ${rule.hour}:00 • $dayLabel")
                GlassButton("Zamanlamayı kapat",Icons.Rounded.Settings,enabled=allowed()){if(HomeLayoutSceneStore.configureSchedule(context,theme.id,null)){rev++;status="Zamanlama kapatıldı."}}
            }
            HomeLayoutSceneStore.scheduleResult(context,theme.id).takeIf{it.isNotBlank()}?.let{Text(it)}
            RestrictedProfileLayoutEditor(theme,guest)
            rows.forEach{row->GlassButton(row.name,Icons.Rounded.CheckCircle,selected=row==scene,enabled=allowed()){
                chosen=row;beforeSection=sections.remoteLayoutSnapshot();beforeWidget=WidgetLayoutState.portableGeometrySnapshot(context,theme.id);beforeDock=DockSnapGridPrefs.read(context,theme.id);status=""
            }}
            if(scene!=null&&scene in rows){
                val sectionFields=if(bs!=null)OwnerPortableLayoutPolicy.sectionFields(scene.section,bs)else emptyList()
                val widgetFields=if(sw!=null&&bw!=null)OwnerPortableLayoutPolicy.widgetFields(sw,bw,known,widgets)else emptyList()
                Text("${sectionFields.size} bölüm farkı • ${widgetFields.size} widget farkı")
                GlassButton("Bölüm düzenini uygula",Icons.Rounded.CheckCircle,enabled=allowed()&&bs!=null&&sectionFields.isNotEmpty()){
                    val review=bs?.let{OwnerPortableLayoutPolicy.sectionReview(scene.section,it,sectionFields.map{f->f.key}.toSet(),known,shelves)}
                    status=if(review!=null&&sections.compareAndSetRemoteLayout(review){allowed()&&scene in HomeLayoutSceneStore.scenes(context,theme.id)}){
                        beforeSection=sections.remoteLayoutSnapshot();"Bölüm düzeni uygulandı."
                    }else"Yerleşim değişti; tekrar seç."
                }
                GlassButton("Widget düzenini uygula",Icons.Rounded.CheckCircle,enabled=allowed()&&sw!=null&&bw!=null&&widgetFields.isNotEmpty()){
                    val review=if(sw!=null&&bw!=null)OwnerPortableLayoutPolicy.widgetReview(sw,bw,widgetFields.map{f->f.key}.toSet(),known,widgets)else null
                    status=if(review!=null&&WidgetLayoutState.compareAndSetPortableGeometry(context,theme.id,review){allowed()&&scene in HomeLayoutSceneStore.scenes(context,theme.id)}){
                        beforeWidget=WidgetLayoutState.portableGeometrySnapshot(context,theme.id);"Widget düzeni uygulandı."
                    }else"Yerleşim değişti; tekrar seç."
                }
                Text(if(sd==null)"Bu eski sahnede dock kaydı yok." else "Dock ızgarası: ${sd.columns} sütun • ${sd.placements.size} kayıtlı konum")
                GlassButton("Dock ızgarasını uygula",Icons.Rounded.CheckCircle,enabled=allowed()&&bd!=null&&sd!=null&&bd!=sd){
                    status=if(bd!=null&&sd!=null&&allowed()&&scene in HomeLayoutSceneStore.scenes(context,theme.id)&&DockSnapGridPrefs.save(context,theme.id,bd,sd)){
                        beforeDock=DockSnapGridPrefs.read(context,theme.id);"Dock ızgarası uygulandı."
                    }else"Dock düzeni değişti; tekrar seç."
                }
                Text("Ön planda saatli otomatik uygulama • aynı tema ve ana kullanıcı")
                Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    GlassButton("Saat −",Icons.Rounded.Settings){scheduleHour=(scheduleHour+23)%24}
                    Text("$scheduleHour:00")
                    GlassButton("Saat +",Icons.Rounded.Settings){scheduleHour=(scheduleHour+1)%24}
                }
                val days=listOf("daily" to "Her gün","weekdays" to "Hafta içi","weekend" to "Hafta sonu")
                Row(horizontalArrangement=Arrangement.spacedBy(3.dp)){days.forEach{(id,label)->GlassButton(label,Icons.Rounded.CheckCircle,selected=scheduleDays==id){scheduleDays=id}}}
                val options=listOf("sections" to "Bölümler","widgets" to "Widgetler","dock" to "Dock").filter{(id,_)->id=="sections"||id=="widgets"&&sw!=null||id=="dock"&&sd!=null}
                options.forEach{(id,label)->GlassButton(label,Icons.Rounded.CheckCircle,selected=id in scheduledGroups){
                    scheduledGroups=if(id in scheduledGroups)scheduledGroups-id else scheduledGroups+id
                }}
                GlassButton("Bu sahneyi zamanla",Icons.Rounded.CheckCircle,enabled=allowed()&&scheduledGroups.intersect(options.map{it.first}.toSet()).isNotEmpty()){
                    val groups=scheduledGroups.intersect(options.map{it.first}.toSet())
                    status=if(HomeLayoutSceneStore.configureSchedule(context,theme.id,HomeLayoutSceneStore.Schedule(scene.name,scheduleHour,scheduleDays,groups))){rev++;"Ön plan zamanlaması kaydedildi."}else"Zamanlama kaydedilemedi."
                }
                TextButton(onClick={if(HomeLayoutSceneStore.remove(context,theme.id,scene)){chosen=null;rev++}}){Text("Sahne kaydını kaldır")}
            }
            if(status.isNotBlank())Text(status)
        }
    },confirmButton={TextButton(onClick=onClose){Text("Kapat")}})
}

/** In-memory guard for user layout dialogs. No scheduling while the owner is editing geometry. */
internal object HomeLayoutScheduleGate {
    private var dialogs=0
    fun enter(){dialogs++}
    fun exit(){dialogs=(dialogs-1).coerceAtLeast(0)}
    fun editing()=dialogs>0
}
@Composable internal fun HomeLayoutEditorScheduleGuard(){
    DisposableEffect(Unit){HomeLayoutScheduleGate.enter();onDispose{HomeLayoutScheduleGate.exit()}}
}
/** Profile geometry never imports owner shelves, widget data, app labels, or manual dock package IDs. */
internal object RestrictedProfileLayoutPrefs {
    data class Layout(val tileWidth:Int=145,val tileHeight:Int=100,val iconSize:Int=45,val limit:Int=16,val gap:Int=9)
    val presets=linkedMapOf("Dengeli" to Layout(),"Büyük kart" to Layout(175,120,52,12,12),"Kompakt" to Layout(120,88,36,24,7))
    private const val FILE="hayalos_restricted_layout_v1"
    var revision by mutableIntStateOf(0);private set
    private fun key(theme:String,profile:HayalProfile)="$theme::${profile.name}"
    fun selected(c:Context,theme:String,profile:HayalProfile):String{
        if(profile==HayalProfile.MAIN)return "Dengeli"
        return runCatching{c.getSharedPreferences(FILE,Context.MODE_PRIVATE).getString(key(theme,profile),"Dengeli").orEmpty().takeIf{it in presets}?:"Dengeli"}.getOrDefault("Dengeli")
    }
    fun layout(c:Context,theme:String,profile:HayalProfile)=presets.getValue(selected(c,theme,profile))
    fun save(c:Context,theme:String,profile:HayalProfile,preset:String):Boolean{
        if(!HomeShelfSourcePrefs.allowed(c,theme)||profile==HayalProfile.MAIN||preset !in presets)return false
        val ok=c.getSharedPreferences(FILE,Context.MODE_PRIVATE).edit().putString(key(theme,profile),preset).commit()
        if(ok)revision++
        return ok
    }
}
@Composable internal fun RestrictedProfileLayoutEditor(theme:AppTheme,guest:Boolean){
    val context=LocalContext.current
    val allowed=!guest&&HomeShelfSourcePrefs.allowed(context,theme.id)
    RestrictedProfileLayoutPrefs.revision
    Text("Çocuk ve misafir için bağımsız düzen",color=homeInk(theme))
    Text("Yalnız izin verilmiş uygulama kartlarının ölçü ve dizilimi değişir. Ana kullanıcının rafları, kişisel verileri ve izinleri taşınmaz.",color=homeMuted(theme))
    listOf(HayalProfile.CHILD,HayalProfile.GUEST).forEach{profile->
        Text(profile.title)
        Row(horizontalArrangement=Arrangement.spacedBy(3.dp)){
            RestrictedProfileLayoutPrefs.presets.keys.forEach{name->
                GlassButton(name,Icons.Rounded.CheckCircle,selected=RestrictedProfileLayoutPrefs.selected(context,theme.id,profile)==name,enabled=allowed){
                    RestrictedProfileLayoutPrefs.save(context,theme.id,profile,name)
                }
            }
        }
    }
}
