package com.hayalos.launcher

import androidx.compose.material.icons.rounded.Refresh
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object WallpaperState {
    var uri by mutableStateOf<String?>(null)
        private set
    private val requestGeneration = java.util.concurrent.atomic.AtomicLong()
    private val downloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pendingDownload: kotlinx.coroutines.Job? = null
    var credit by mutableStateOf<WallpaperCredit?>(null)
        private set
    var remoteStatus by mutableStateOf<String?>(null)
        private set
    var opacity by mutableIntStateOf(22)
        private set
    var edgeDim by mutableIntStateOf(WallpaperEdgeDimPolicy.DEFAULT)
        private set
    fun setOpacity(context: Context, value: Int) {
        opacity = value.coerceIn(10, 55)
        context.getSharedPreferences("hayalos_advanced", Context.MODE_PRIVATE).edit().putInt("wallpaper_opacity", opacity).apply()
    }
    fun setEdgeDim(context: Context, value: Int) {
        edgeDim = WallpaperEdgeDimPolicy.normalize(value)
        context.getSharedPreferences("hayalos_advanced", Context.MODE_PRIVATE).edit().putInt("wallpaper_edge_dim", edgeDim).apply()
    }

    fun load(context: Context) {
        val prefs = context.getSharedPreferences("hayalos_advanced", Context.MODE_PRIVATE)
        if (uri == null) uri = prefs.getString("wallpaper_uri", null)
        credit = WallpaperCreditPrefs.read(prefs, uri)
        opacity = prefs.getInt("wallpaper_opacity", 22).coerceIn(10, 55)
        edgeDim = WallpaperEdgeDimPolicy.normalize(prefs.getInt("wallpaper_edge_dim", WallpaperEdgeDimPolicy.DEFAULT))
    }

    fun setRemote(context: Context, item: WallpaperItem) {
        val value = item.url
        val request = requestGeneration.incrementAndGet()
        pendingDownload?.cancel()
        val context = context.applicationContext
        val profile = AdvancedPrefs.get(context).profile
        if (profile != HayalProfile.MAIN || WallpaperRemotePolicy.approved(value) == null || !WallpaperCreditPolicy.valid(item.credit)) {
            remoteStatus = "Bu arka plan seçilemedi."
            return
        }
        remoteStatus = "Arka plan indiriliyor…"
        pendingDownload = downloadScope.launch {
            val cached = WallpaperRemoteImage.save(context, value)
            withContext(Dispatchers.Main) {
                if (requestGeneration.get() != request) return@withContext
                if (AdvancedPrefs.get(context).profile != profile) {
                    remoteStatus = "Profil değişti, önceki arka plan korundu."
                    return@withContext
                }
                if (cached == null) {
                    remoteStatus = "Görsel indirilemedi veya doğrulanamadı. Önceki arka plan korundu."
                    return@withContext
                }
                val localUri = Uri.fromFile(cached).toString()
                val prefs=context.getSharedPreferences("hayalos_advanced", Context.MODE_PRIVATE)
                val editor = prefs.edit().putString("wallpaper_uri", localUri)
                WallpaperCreditPrefs.recordSelection(prefs,editor,item.credit,System.currentTimeMillis())
                if (!WallpaperCreditPrefs.write(editor, localUri, item.credit).commit()) {
                    remoteStatus = "Arka plan bilgileri kaydedilemedi."
                    return@withContext
                }
                uri = localUri
                credit = item.credit
                remoteStatus = null
            }
        }
    }

    fun set(context: Context, value: Uri?) {
        requestGeneration.incrementAndGet()
        pendingDownload?.cancel()
        remoteStatus = null
        uri = value?.toString()
        credit = null
        WallpaperCreditPrefs.clear(context.getSharedPreferences("hayalos_advanced", Context.MODE_PRIVATE).edit()
            .putString("wallpaper_uri", uri)).apply()
    }
}

@Composable
internal fun rememberWallpaperBitmap(uri:String?):ImageBitmap?=rememberWallpaperBitmap(uri,1920)

@Composable
internal fun rememberWallpaperBitmap(uri: String?, personalPreviewLimit:Int): ImageBitmap? {
    val ctx = LocalContext.current
    val theme = LocalTheme.current
    if(uri?.startsWith("hayal-photo://")==true){
        val choice=PersonalWallpaperPolicy.parse(uri)?:return null
        return PersonalWallpaperBitmap(choice,theme,personalPreviewLimit)
    }
    val bitmap by produceState<ImageBitmap?>(null, uri, theme.id) {
        value = null
        value = if (uri.isNullOrBlank()) null else withContext(Dispatchers.IO) {
            runCatching {
                val parsed = Uri.parse(uri)
                when (parsed.scheme?.lowercase()) {
                    "hayal-art" -> {
                        val art = GalleryArt.entries.firstOrNull { it.name == parsed.pathSegments.getOrNull(0) } ?: GalleryArt.HORIZON
                        val palette = GalleryPalette.entries.firstOrNull { it.name == parsed.pathSegments.getOrNull(1) } ?: GalleryPalette.THEME
                        GalleryArtRenderer.bitmap(ctx, art, palette, theme).asImageBitmap()
                    }
                    "https" -> WallpaperRemoteImage.preview(ctx, uri)?.asImageBitmap()

                    "content", "file", "android.resource" ->
                        decodeGalleryPhoto(ctx, parsed, 1920)?.asImageBitmap()
                    else -> null
                }
            }.getOrNull()
        }
    }
    return bitmap
}

/** Home sayfası arkasında, tema katmanının üstünde ve içeriklerin altında çizilir. */
@Composable
fun WallpaperLayer() {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { WallpaperState.load(ctx); WallpaperFramePrefs.refresh(ctx) }
    val image = rememberWallpaperBitmap(rememberScheduledWallpaper(ctx, WallpaperState.uri))
    if (image != null) {
        Box(Modifier.fillMaxSize()) {
            FramedWallpaper(image, WallpaperFramePrefs.current, Modifier.fillMaxSize(), WallpaperState.opacity / 100f)
            val edgeAlpha = WallpaperEdgeDimPolicy.edgeAlpha(WallpaperState.edgeDim)
            val centerAlpha = WallpaperEdgeDimPolicy.centerAlpha(WallpaperState.edgeDim)
            if (edgeAlpha > 0f) {
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = edgeAlpha),
                            0.32f to Color.Black.copy(alpha = centerAlpha),
                            0.68f to Color.Black.copy(alpha = centerAlpha),
                            1f to Color.Black.copy(alpha = edgeAlpha)
                        )
                    )
                )
            }
        }
    }
}

data class WallpaperItem(val url: String, val credit: WallpaperCredit) {
    val title get() = credit.title
    val license get() = credit.license
}
object FreeWallpaperCatalog {
    private val defaultCategories = listOf(
        "Doğa" to "nature landscape forest mountain",
        "Manzara" to "beautiful landscape sea sunset",
        "İslami" to "mosque islamic architecture",
        "Bayrak & vatan" to "Turkey flag Turkish flag",
        "Duygusal" to "sunset sky peaceful landscape",
        "Taraftar" to "football stadium supporters crowd"
    )

    fun categories(context: Context): List<Pair<String, String>> {
        val raw = RemoteContentUpdates.readText(context, "wallpaper_categories") ?: return defaultCategories
        return runCatching {
            val entries = JSONObject(raw).getJSONArray("categories")
            val remote = (0 until entries.length()).mapNotNull { index ->
                val item = entries.optJSONObject(index) ?: return@mapNotNull null
                val title = item.optString("title").trim()
                val query = item.optString("query").trim()
                if (title.isBlank() || query.isBlank()) null else title.take(32) to query.take(160)
            }.take(12)
            remote.ifEmpty { defaultCategories }
        }.getOrDefault(defaultCategories)
    }
    fun fetch(query: String): List<WallpaperItem> {
        val q = URLEncoder.encode(query, "UTF-8")
        val url = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrsearch=$q&gsrnamespace=6&gsrlimit=14&prop=imageinfo&iiprop=url%7Cextmetadata&iiurlwidth=1400&format=json"
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 8000
        connection.readTimeout = 10000
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("User-Agent", "HayalOS-Launcher/4.2 (wallpaper browser)")
        return try {
            if (connection.responseCode !in 200..299) return emptyList()
            val bytes = java.io.ByteArrayOutputStream()
            connection.inputStream.use { input -> WallpaperRemotePolicy.copyBounded(input, bytes, 512L * 1024L) }
            val root = JSONObject(bytes.toString(Charsets.UTF_8.name()))
            val pages = root.optJSONObject("query")?.optJSONObject("pages") ?: return emptyList()
            pages.keys().asSequence().mapNotNull { key ->
                val page = pages.optJSONObject(key) ?: return@mapNotNull null
                val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: return@mapNotNull null
                val meta = info.optJSONObject("extmetadata")
                val license = meta?.optJSONObject("LicenseShortName")?.optString("value").orEmpty()
                val artistRaw = meta?.optJSONObject("Artist")?.optString("value").orEmpty().take(2048)
                val artist = android.text.Html.fromHtml(artistRaw, android.text.Html.FROM_HTML_MODE_LEGACY).toString()
                    .replace(Regex("\\s+")," ").trim().take(512)
                val credit = WallpaperCreditPolicy.fromMetadata(page.optString("title"), license, artist) ?: return@mapNotNull null
                val imageUrl = info.optString("thumburl").ifBlank { info.optString("url") }
                if (WallpaperRemotePolicy.approved(imageUrl) == null) null
                else WallpaperItem(imageUrl, credit)
            }.distinctBy { it.url }.toList()
        } finally { connection.disconnect() }
    }
}

@Composable
fun WallpaperCenterPage(ui: UiCtx, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var uri by remember { mutableStateOf(WallpaperState.uri) }
    LaunchedEffect(WallpaperState.uri) { WallpaperState.load(ctx); uri = WallpaperState.uri }
    var category by remember { mutableIntStateOf(0) }
    var selectedCredit by remember { mutableStateOf("") }
    var retry by remember { mutableIntStateOf(0) }
    var showWallpaperSchedule by remember { mutableStateOf(false) }
    var showWallpaperSources by remember { mutableStateOf(false) }
    var showSectionWallpapers by remember { mutableStateOf(false) }
    var showAtmosphere by remember { mutableStateOf(false) }
    var showSmartBackdrop by remember { mutableStateOf(false) }
    var frameTarget by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(ctx) { WallpaperFramePrefs.refresh(ctx) }
    val categories = remember { FreeWallpaperCatalog.categories(ctx) }
    var loading by remember { mutableStateOf(true) }
    var loadFailed by remember { mutableStateOf(false) }
    val wallpapers by produceState<List<WallpaperItem>>(emptyList(), category, retry) {
        loading = true
        loadFailed = false
        value = withContext(Dispatchers.IO) {
            runCatching { FreeWallpaperCatalog.fetch(categories[category].second) }
                .onFailure { loadFailed = true }
                .getOrDefault(emptyList())
        }
        loading = false
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked: Uri? ->
        if (picked != null) {
            if (runCatching { ctx.contentResolver.takePersistableUriPermission(picked, Intent.FLAG_GRANT_READ_URI_PERMISSION) }.isSuccess) {
                WallpaperState.set(ctx, picked); uri = picked.toString(); selectedCredit = "Kişisel galeri görseli"
            } else selectedCredit = "Kalıcı dosya izni alınamadı. Başka bir fotoğraf seçin."
        }
    }
    val videoTheme=ThemeAppearanceScope.currentId()
    val videoOwner=AdvancedPrefs.get(ctx).profile==HayalProfile.MAIN&&!ui.store.guestMode&&videoTheme!=null
    val videoScope=rememberCoroutineScope()
    var videoStatus by remember { mutableStateOf("") }
    var videoBusy by remember { mutableStateOf(false) }
    var showVideoEditor by remember { mutableStateOf(false) }
    val selectedVideo=remember(videoTheme,videoOwner,LocalVideoWallpaperStore.revision){
        if(videoOwner&&videoTheme!=null)LocalVideoWallpaperStore.file(ctx,videoTheme)else null
    }
    val videoPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){picked->
        if(picked!=null&&videoOwner&&videoTheme!=null&&!videoBusy){
            videoScope.launch {
                videoBusy=true
                try { videoStatus=if(LocalVideoWallpaperStore.choose(ctx,videoTheme,picked))
                    "Video seçildi; hareket kapalıyken mevcut sabit arka plan korunur."
                    else "Video okunamadı. En çok 60 saniye, 64 MB, 1080p seçin." }
                finally {videoBusy=false}
            }
        }
    }
    var paletteSelection by remember { mutableStateOf<Pair<String,WallpaperPalettePolicy.Swatch>?>(null) }
    var paletteMessage by remember { mutableStateOf("") }
    var paletteRevision by remember { mutableIntStateOf(0) }
    var pendingPaletteUndo by remember { mutableStateOf<ThemeAppearanceChangePolicy.Undo?>(null) }
    val paletteUndo=remember(videoTheme,videoOwner,paletteRevision){
        if(videoOwner&&videoTheme!=null)ThemeElementAppearancePrefs.presetUndo(ctx,videoTheme)else null
    }
    val preview = rememberWallpaperBitmap(uri)
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PageHeader("Duvar kâğıdı merkezi", "Ücretsiz Wikimedia Commons görsellerini kategoriye göre keşfet; otomatik indir ve tema arka planı yap.", onBack)
        Panel(Modifier.fillMaxWidth(), "Kategoriler") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(categories) { index, item ->
                    GlassButton(item.first, Icons.Rounded.Image, selected = category == index) { category = index }
                }
            }
        }
        Panel(Modifier.fillMaxWidth().weight(1f), "Ücretsiz arka planlar • ${categories[category].first}") {
            if (loading) {
                Text("Wikimedia Commons görselleri yükleniyor…", color = Ink.muted, fontSize = 10.sp)
            } else if (wallpapers.isEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (loadFailed) "Görseller alınamadı. İnternet bağlantısını kontrol edip yeniden dene." else "Bu kategoride şu anda uygun görsel bulunamadı.", color = Ink.muted, fontSize = 10.sp)
                    GlassButton("Yeniden dene", Icons.Rounded.Refresh) { retry++ }
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                items(wallpapers) { item ->
                    val image = rememberWallpaperBitmap(item.url)
                    FocusBox(Modifier.width(210.dp).height(126.dp), RoundedCornerShape(12.dp), onClick = {
                        WallpaperState.setRemote(ctx, item); selectedCredit = ""
                    }) {
                        Box(Modifier.fillMaxSize()) {
                            if (image != null) Image(image, contentDescription = item.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            else Text("Görsel yükleniyor…", color = Ink.muted, modifier = Modifier.align(Alignment.Center))
                            Text(item.title.removePrefix("File:"), color = Color.White, fontSize = 8.sp, maxLines = 2, modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color(0xAA000000)).padding(5.dp))
                        }
                    }
                }
            }
        }
        Panel(Modifier.fillMaxWidth(), "Seçili arka plan") {
            if (preview != null) FramedWallpaper(preview, WallpaperFramePrefs.current, Modifier.fillMaxWidth().height(115.dp).clip(RoundedCornerShape(10.dp)))
            Text(WallpaperState.remoteStatus ?: WallpaperState.credit?.let { it.title.removePrefix("File:") + " • " + it.license }
                ?: selectedCredit.ifBlank { if (uri != null) "Kayıtlı arka plan" else "Henüz arka plan seçilmedi" }, color = homeMuted(LocalTheme.current), fontSize = 11.sp, maxLines = 2)
            WallpaperState.credit?.let { credit ->
                Text("Kaynak: Wikimedia Commons • " + credit.artist.ifBlank { "Yazar bilgisi belirtilmemiş" }, color = homeMuted(LocalTheme.current), fontSize = 10.sp, maxLines = 2)
                GlassButton("Görsel kaynağını aç", Icons.Rounded.Image) {
                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(credit.page))) }
                }
            }
            if (preview != null) Text("Önizleme çözünürlüğü: ${preview.width} × ${preview.height}", color = homeMuted(LocalTheme.current), fontSize = 10.sp)
            val paletteSwatches by produceState<List<WallpaperPalettePolicy.Swatch>>(emptyList(), preview) {
                value = if (preview == null) emptyList() else withContext(Dispatchers.Default) {
                    runCatching {
                        val scaled = android.graphics.Bitmap.createScaledBitmap(preview.asAndroidBitmap(), 32, 18, true)
                        val pixels = IntArray(32 * 18)
                        scaled.getPixels(pixels, 0, 32, 0, 0, 32, 18)
                        if (scaled !== preview.asAndroidBitmap()) scaled.recycle()
                        WallpaperPalettePolicy.extract(pixels)
                    }.getOrDefault(emptyList())
                }
            }
            if (paletteSwatches.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    paletteSwatches.forEach { swatch ->
                        val ratio = String.format(java.util.Locale("tr", "TR"), "%.1f:1", swatch.contrastRatio)
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(swatch.argb))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                "${swatch.role} • ${swatch.hex} ($ratio)",
                                color = Color(swatch.foregroundArgb),
                                fontSize = 10.sp
                            )
                        }
                        if (videoOwner&&videoTheme!=null&&uri!=null&&uri==WallpaperState.uri){
                            GlassButton("${swatch.role} uygula",Icons.Rounded.Image){
                                uri?.takeIf{it==WallpaperState.uri}?.let{paletteSelection=it to swatch}
                            }
                        }
                    }
                }
            }
            if (paletteUndo!=null&&videoOwner)GlassButton("Son görünümü geri al",Icons.Rounded.Refresh){
                pendingPaletteUndo=paletteUndo
            }
            if(paletteMessage.isNotBlank())Text(paletteMessage,color=homeMuted(LocalTheme.current),fontSize=10.sp)
            if (uri != null && preview == null) Text("Önizleme hazırlanıyor; açılamıyorsa dosyayı yeniden seç.", color = homeMuted(LocalTheme.current), fontSize = 11.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(10, 22, 35, 55).forEach { value ->
                    GlassButton("Yoğunluk %$value", Icons.Rounded.Image, selected = WallpaperState.opacity == value) { WallpaperState.setOpacity(ctx, value) }
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                WallpaperEdgeDimPolicy.levels.forEach { value ->
                    GlassButton("Kenar karartma: ${WallpaperEdgeDimPolicy.label(value)}", Icons.Rounded.Image, selected = WallpaperState.edgeDim == value) { WallpaperState.setEdgeDim(ctx, value) }
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassButton("Yerel sanat", Icons.Rounded.Image) { ui.go("ambient_gallery") }
                if (AdvancedPrefs.get(ctx).profile == HayalProfile.MAIN && !ui.store.guestMode) {
                    GlassButton("Kaynak ve lisans", Icons.Rounded.Image) { showWallpaperSources=true }
                    GlassButton("Zamanlama", Icons.Rounded.Image) { showWallpaperSchedule = true }
                    GlassButton("Bölüm arka planları", Icons.Rounded.Image) { showSectionWallpapers = true }
                    GlassButton("Canlı atmosfer", Icons.Rounded.Image) { showAtmosphere = true }
                    if(videoOwner&&videoTheme!=null)GlassButton("Akıllı bulanıklık",Icons.Rounded.Image){showSmartBackdrop=true}
                    if(videoOwner&&videoTheme!=null){
                        GlassButton(if(videoBusy)"Video hazırlanıyor…" else "Yerel video seç", Icons.Rounded.PhotoLibrary){
                            if(!videoBusy)videoPicker.launch(arrayOf("video/*"))
                        }
                        if(selectedVideo!=null) GlassButton("Video aralığı ve yönü",Icons.Rounded.Image){if(!videoBusy)showVideoEditor=true}
                        if(selectedVideo!=null) GlassButton("Video kaldır", Icons.Rounded.Delete){
                            if(!videoBusy&&LocalVideoWallpaperStore.clear(ctx,videoTheme))videoStatus="Sabit arka plan geri yüklendi."
                        }
                    }
                    if (preview != null && uri != null) GlassButton("Kompozisyon", Icons.Rounded.Image) { frameTarget = uri?.takeIf { it == WallpaperState.uri } }
                }
                GlassButton("Galeriden seç", Icons.Rounded.PhotoLibrary) { picker.launch(arrayOf("image/*")) }
                GlassButton("Temaya dön", Icons.Rounded.Delete) { WallpaperState.set(ctx, null); uri = null; selectedCredit = "" }
            }
        }
        if(videoStatus.isNotBlank())Text(videoStatus,color=homeMuted(LocalTheme.current),fontSize=10.sp)
        Text("Commons kataloğunda yalnız tanınan açık lisans veya kamu malı etiketleri listelenir. Kaynak sayfasındaki kullanım koşullarını kontrol et.", color = Ink.muted, fontSize = 8.sp)
    }
    paletteSelection?.let{(requestedUri,swatch)->
        if(videoOwner&&videoTheme!=null)WallpaperPaletteReviewDialog(videoTheme,requestedUri,swatch,ui.store.guestMode,
            onResult={ok->paletteMessage=if(ok)"Seçilen bileşen renkleri kaydedildi." else "Görünüm değişti; işlem uygulanmadı.";paletteRevision++},
            onClose={paletteSelection=null})
    }
    pendingPaletteUndo?.let{undo->
        HayalDialogFocusGuard("wallpaper_palette_undo")
        androidx.compose.material3.AlertDialog(onDismissRequest={pendingPaletteUndo=null},
            title={Text("Son görünümü geri al")},
            text={Text("${undo.fields.size} görünüm değeri önceki durumuna dönecek. Bu değerler sonradan değiştiyse işlem yapılmaz.")},
            confirmButton={androidx.compose.material3.TextButton(onClick={
                val ok=videoOwner&&videoTheme!=null&&ThemeAppearanceScope.currentId()==videoTheme&&
                    ThemeElementAppearancePrefs.undoReviewedPreset(ctx,videoTheme,undo)
                paletteMessage=if(ok)"Önceki görünüm geri yüklendi."else"Geri alma kaydı değişti."
                pendingPaletteUndo=null;paletteRevision++
            }){Text("Geri al")}},dismissButton={androidx.compose.material3.TextButton(onClick={pendingPaletteUndo=null}){Text("Vazgeç")}})
    }
    if(showWallpaperSources&&AdvancedPrefs.get(ctx).profile==HayalProfile.MAIN&&!ui.store.guestMode)
        WallpaperSourceLicenseDialog(onClose={showWallpaperSources=false})
    if (showWallpaperSchedule) WallpaperScheduleDialog { showWallpaperSchedule = false }
    if (showSectionWallpapers) SectionWallpaperDialog { showSectionWallpapers = false }
    if (showAtmosphere) SceneAtmosphereDialog { showAtmosphere = false }
    if(showSmartBackdrop&&videoOwner&&videoTheme!=null)SmartBackdropDialog(videoTheme,ui.store.guestMode){showSmartBackdrop=false}
    if(showVideoEditor&&videoOwner&&videoTheme!=null)LocalVideoWallpaperEditDialog(videoTheme,ui.store.guestMode,onClose={showVideoEditor=false},onResult={ok->videoStatus=if(ok)"Video oynatma düzeni kaydedildi."else"Video düzeni kaydedilemedi."})
    LaunchedEffect(uri, frameTarget) { if (frameTarget != null && frameTarget != uri) frameTarget = null }
    val framePreview = preview
    frameTarget?.takeIf { it == uri && it == WallpaperState.uri }?.let { target ->
        if (framePreview != null) WallpaperFrameDialog(framePreview, target) { frameTarget = null }
    }
}
