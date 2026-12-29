package com.hayalos.launcher

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal object AppCenterLayoutStore {
    private fun prefs(c: Context) = c.getSharedPreferences("hayalos_app_center_layout", Context.MODE_PRIVATE)
    fun read(c: Context, profile: HayalProfile, theme: String, field: String, default: Boolean): Boolean {
        if (AdvancedPrefs.get(c).profile != profile) return default
        val key = LauncherProfilePolicy.layoutKey(profile, theme, field) ?: return default
        val p = prefs(c)
        val fallback = if (profile == HayalProfile.MAIN) runCatching { p.getBoolean(field, default) }.getOrDefault(default) else default
        return runCatching { p.getBoolean(key, fallback) }.getOrDefault(fallback)
    }
    fun reset(c:Context,profile:HayalProfile,theme:String):Boolean{
        if(AdvancedPrefs.get(c).profile!=profile)return false
        val list=LauncherProfilePolicy.layoutKey(profile,theme,"list_mode")?:return false
        val groups=LauncherProfilePolicy.layoutKey(profile,theme,"groups_visible")?:return false
        return prefs(c).edit().remove(list).remove(groups).commit()
    }
    fun save(c: Context, profile: HayalProfile, theme: String, field: String, value: Boolean): Boolean {
        if (AdvancedPrefs.get(c).profile != profile) return false
        val key = LauncherProfilePolicy.layoutKey(profile, theme, field) ?: return false
        return prefs(c).edit().putBoolean(key, value).commit()
    }
}

/** Child history is intentionally separate from the owner app library and guest writes nothing. */
internal object ChildAppHistoryStore {
    private fun prefs(c: Context) = c.getSharedPreferences("hayal_child_app_history_v1", Context.MODE_PRIVATE)
    fun read(c: Context): Map<String, Long> {
        if (AdvancedPrefs.get(c).profile != HayalProfile.CHILD) return emptyMap()
        return LauncherProfilePolicy.normalizeChildHistory(
            prefs(c).all.mapNotNull { (k, v) -> (v as? Long)?.let { k to it } }.toMap(),
            System.currentTimeMillis())
    }
    @Synchronized fun record(c: Context, pkg: String): Boolean {
        val current = AdvancedPrefs.get(c)
        if (current.profile != HayalProfile.CHILD || !current.canLaunch(pkg)) return false
        val now = System.currentTimeMillis()
        val next = LauncherProfilePolicy.normalizeChildHistory(read(c) + (pkg to now), now)
        if (pkg !in next || AdvancedPrefs.get(c).profile != HayalProfile.CHILD || !current.canLaunch(pkg)) return false
        val edit = prefs(c).edit().clear()
        next.forEach { (key, value) -> edit.putLong(key, value) }
        return edit.commit()
    }
    fun clear(c: Context): Boolean =
        AdvancedPrefs.get(c).profile == HayalProfile.CHILD && prefs(c).edit().clear().commit()
}

@Composable
internal fun RestrictedProfileSettings(ui: UiCtx, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val advanced = AdvancedPrefs.get(ctx)
    val profile = advanced.profile
    var pinOpen by remember(profile) { mutableStateOf(false) }
    var pin by remember(profile) { mutableStateOf("") }
    var error by remember(profile) { mutableStateOf("") }
    var revision by remember(profile) { mutableIntStateOf(0) }
    var confirmHistory by remember(profile) { mutableStateOf(false) }
    val cues = remember(profile, revision) { HayalFocusFeedback.read(ctx) }
    val homeFocus = remember(profile, revision) { HayalHomeEntryFocus.read(ctx) }
    val expired=profile==HayalProfile.GUEST&&(advanced.guestLeaseExpired||advanced.guestExpired())
    BackHandler(onBack = {if(!expired)onBack()})
    fun returnToOwner() {
        if (AdvancedPrefs.get(ctx).profile != profile || profile == HayalProfile.MAIN) return
        advanced.changeProfile(HayalProfile.MAIN)
        if(advanced.profile!=HayalProfile.MAIN)return
        ui.store.updateGuestMode(false)
        pinOpen = false
        pin = ""
        onBack()
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement=Arrangement.spacedBy(9.dp)) {
        PageHeader("Profil ayarları", profile.title, {if(!expired)onBack()})
        Text("Ana kullanıcının ayarları, uygulama kütüphanesi, yedekleri ve sistem yönetimi bu oturumda kapalıdır.",
            color=homeInk(LocalTheme.current),fontSize=15.sp)
        if (profile == HayalProfile.CHILD) {
            Text("Kendi erişilebilirlik tercihlerin", color=homeInk(LocalTheme.current),fontWeight=FontWeight.Bold)
            GlassButton("Odak sesi • " + onOff(cues.sound), Icons.Rounded.Settings, Modifier.fillMaxWidth()) {
                if (AdvancedPrefs.get(ctx).profile == profile && HayalFocusFeedback.change(ctx, true, !cues.sound)) revision++
            }
            GlassButton("Odak titreşimi • " + onOff(cues.haptic), Icons.Rounded.Settings, Modifier.fillMaxWidth()) {
                if (AdvancedPrefs.get(ctx).profile == profile && HayalFocusFeedback.change(ctx, false, !cues.haptic)) revision++
            }
            GlassButton("Başlangıç odağı • " + homeFocus.label, Icons.Rounded.Home, Modifier.fillMaxWidth()) {
                if (AdvancedPrefs.get(ctx).profile == profile && HayalHomeEntryFocus.cycle(ctx)) revision++
            }
            GlassButton("Kendi uygulama geçmişini temizle", Icons.Rounded.Delete, Modifier.fillMaxWidth()) { confirmHistory = true }
        } else {Text(if(expired)"Misafir süresi doldu. Devam etmek için ana kullanıcı PIN’i gerekli." else "Misafir tercihleri ve kullanım geçmişi kalıcı olarak saklanmaz.",color=homeMuted(LocalTheme.current))
            if(!expired&&advanced.guestRemaining()>0)Text("Kalan süre: "+((advanced.guestRemaining()+59_999)/60_000)+" dk",color=homeInk(LocalTheme.current))
        }
        GlassButton("Ana kullanıcıya dön", Icons.Rounded.Security, Modifier.fillMaxWidth()) {
            if (advanced.hasPin) { pin = ""; error = ""; pinOpen = true } else returnToOwner()
        }
    }
    if (confirmHistory && profile == HayalProfile.CHILD) {
        HayalDialogFocusGuard("restricted_history_clear")
        AlertDialog(onDismissRequest={confirmHistory=false},title={Text("Çocuk profili geçmişi temizlensin mi?")},
            text={Text("Yalnız bu profilin HayalOS uygulama açma geçmişi silinir. Ana kullanıcının ve Android'in kayıtları değişmez.")},
            confirmButton={TextButton(onClick={ ChildAppHistoryStore.clear(ctx);confirmHistory=false;revision++ }){Text("Temizle")}},
            dismissButton={TextButton(onClick={confirmHistory=false}){Text("Vazgeç")}})
    }
    if (pinOpen && advanced.profile == profile) {
        val (editing, gate) = rememberTvKeyboardGate()
        HayalDialogFocusGuard("restricted_owner_pin")
        AlertDialog(onDismissRequest={pinOpen=false;pin="";error=""},title={Text("Ana kullanıcıya dön")},
            text={
                Column(verticalArrangement=Arrangement.spacedBy(7.dp)) {
                    Text("Ebeveyn PIN'ini gir.")
                    OutlinedTextField(pin,{pin=it.filter(Char::isDigit).take(8)},readOnly=!editing,
                        modifier=Modifier.fillMaxWidth().then(gate),singleLine=true,label={Text("PIN")},
                        visualTransformation=androidx.compose.ui.text.input.PasswordVisualTransformation())
                    if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
                }
            },
            confirmButton={TextButton(onClick={
                if(advanced.profile==profile && advanced.verifyPin(pin))returnToOwner()
                else { error=advanced.pinFailureMessage();pin="" }
            }){Text("Onayla")}},
            dismissButton={TextButton(onClick={pinOpen=false;pin="";error=""}){Text("Vazgeç")}})
    }
}

@Composable
internal fun RestrictedAppsPage(ui: UiCtx, all: List<TvApp>, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val profile = AdvancedPrefs.get(ctx).profile
    val theme = LocalTheme.current
    var listMode by remember(profile, theme.id) { mutableStateOf(AppCenterLayoutStore.read(ctx, profile, theme.id,"list_mode",false)) }
    var query by remember(profile) { mutableStateOf("") }
    var recent by remember(profile) { mutableStateOf(false) }
    var history by remember(profile) { mutableStateOf(ChildAppHistoryStore.read(ctx)) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycle, profile) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if(event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) history = ChildAppHistoryStore.read(ctx)
        }
        lifecycle.lifecycle.addObserver(observer)
        onDispose{lifecycle.lifecycle.removeObserver(observer)}
    }
    fun permitted(app: TvApp) = LauncherProfilePolicy.mayOpenRestrictedApp(
        AdvancedPrefs.get(ctx).profile, app.pkg in ui.store.hidden, AdvancedPrefs.get(ctx).canLaunch(app.pkg))
    val candidates = all.filter(::permitted).distinctBy { it.pkg }.filter { !recent || it.pkg in history }
        .sortedWith(compareByDescending<TvApp> { if(recent)history[it.pkg]?:0L else 0L }.thenBy { it.originalLabel.lowercase(TrLocale) })
    val apps=AppSearchPolicy.rankVisible(candidates,query) {
        AppSearchPolicy.matchScore(it.originalLabel,it.pkg,it.kind.label,query,it.originalLabel)
    }
    val config = LocalConfiguration.current
    val columns = if(listMode)1 else if(config.screenWidthDp<600)2 else 4
    Column(Modifier.fillMaxSize().padding(14.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
        PageHeader("Uygulamalar • ${profile.title}","${apps.size} izinli uygulama",onBack)
        Row(horizontalArrangement=Arrangement.spacedBy(5.dp)) {
            GlassButton(if(listMode)"Izgaraya geç" else "Listeye geç",Icons.Rounded.Apps,Modifier.weight(1f)){
                if(AdvancedPrefs.get(ctx).profile==profile){
                    listMode=!listMode
                    AppCenterLayoutStore.save(ctx,profile,theme.id,"list_mode",listMode)
                }
            }
            if(profile==HayalProfile.CHILD)GlassButton(if(recent)"Tüm izinli" else "Son açtıklarım",Icons.Rounded.Dashboard,Modifier.weight(1f)){
                if(AdvancedPrefs.get(ctx).profile==profile){history=ChildAppHistoryStore.read(ctx);recent=!recent}
            }
        }
        val (editing,gate)=rememberTvKeyboardGate()
        OutlinedTextField(query,{query=it.take(100)},readOnly=!editing,modifier=Modifier.fillMaxWidth().then(gate),singleLine=true,label={Text("Uygulama ara")})
        if(apps.isEmpty())Text("Bu filtrede açılabilir uygulama bulunamadı.",color=homeMuted(theme))
        LazyVerticalGrid(GridCells.Fixed(columns),Modifier.weight(1f).fillMaxWidth().focusGroup(),verticalArrangement=Arrangement.spacedBy(6.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            items(apps,key={it.pkg}){app->
                val shape=RoundedCornerShape(12.dp)
                FocusBox(Modifier.fillMaxWidth().height(if(listMode)58.dp else 90.dp),shape,onClick={
                    if(AdvancedPrefs.get(ctx).profile==profile&&permitted(app))ui.open(app)
                }){focused->
                    Row(Modifier.fillMaxSize().clip(shape).background(hayalSurfaceBrush(theme,focused)).border(1.dp,hayalOutline(theme,focused),shape).padding(8.dp),
                        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
                        Image(app.icon,null,Modifier.size(38.dp))
                        Text(app.originalLabel,Modifier.weight(1f),color=homeInk(theme),maxLines=2,overflow=TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
internal fun RestrictedAppSheet(app:TvApp,store:Store,onDismiss:()->Unit,onOpen:()->Unit) {
    val ctx=LocalContext.current
    val profile=AdvancedPrefs.get(ctx).profile
    val eligible=LauncherProfilePolicy.mayOpenRestrictedApp(profile,app.pkg in store.hidden,AdvancedPrefs.get(ctx).canLaunch(app.pkg))
    HayalDialogFocusGuard("restricted_app_sheet")
    AlertDialog(onDismissRequest=onDismiss,title={Text(if(eligible)app.originalLabel else "Uygulama kapalı")},
        text={Text(if(eligible)"Bu profilde yalnızca uygulamayı açabilirsin." else "Bu uygulamaya bu profilde erişilemez.")},
        confirmButton={if(eligible)TextButton(onClick={
            if(AdvancedPrefs.get(ctx).profile==profile && LauncherProfilePolicy.mayOpenRestrictedApp(profile,app.pkg in store.hidden,AdvancedPrefs.get(ctx).canLaunch(app.pkg))) onOpen()
            onDismiss()
        }){Text("Aç")}},
        dismissButton={TextButton(onClick=onDismiss){Text("Kapat")}})
}
