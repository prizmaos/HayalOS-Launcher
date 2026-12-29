@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.hayalos.launcher

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.content.pm.PackageManager
import android.widget.Toast
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import androidx.compose.material3.OutlinedTextField
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.File

@Composable
internal fun PhoneEditCenterPage(onBack: () -> Unit, onOpenMedia: (String) -> Unit = {}, layoutOwnerAllowed:()->Boolean = {false}) {
    val context = LocalContext.current
    val theme = LocalTheme.current
    val approvedLayout = HayCastApprovedLayout.forTheme(theme.id)
    val configuration = LocalConfiguration.current
    val compact = configuration.screenWidthDp < 600
    val uiScope = rememberCoroutineScope()
    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            onOpenMedia(uri.toString())
        }
    }
    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull() ?: "application/octet-stream"
            if (mime.startsWith("video/") || mime.startsWith("audio/") || HayBookLibrary.isBookUri(context,uri)) onOpenMedia(uri.toString())
            else runCatching { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Dosyayı aç")) }
                .onFailure { Toast.makeText(context, "Bu dosya türünü açacak uygulama bulunamadı.", Toast.LENGTH_SHORT).show() }
        }
    }
    var connectionUrl by remember { mutableStateOf(HayTvPhoneRemote.currentConnectionUrl()) }
    var errorMessage by remember { mutableStateOf("") }
    var pairingPin by remember { mutableStateOf(HayTvPhoneRemote.currentPairingPin()) }
    var pairingRemaining by remember{mutableLongStateOf(HayTvPhoneRemote.currentPairingRemainingSeconds())}
    val discoveredDevices by HayCastDiscovery.peers.collectAsState()
    val discoveryStatus by HayCastDiscovery.status.collectAsState()
    DisposableEffect(Unit) { onDispose { HayCastDiscovery.stopScan() } }
    var pendingPairings by remember { mutableStateOf<List<HayCastPairingRequest>>(emptyList()) }
    var pairedDevices by remember { mutableStateOf(HayTvPhoneRemote.pairedDevices()) }
    var editingDevice by remember { mutableStateOf<HayCastPairedDevice?>(null) }
    var showLayoutReview by remember { mutableStateOf(false) }
    var showWatchQueue by remember{mutableStateOf(false)}
    var pointerEnabled by remember(context){mutableStateOf(HayCastPointerPrefs.enabled(context))}
    var albumQrMode by remember{mutableStateOf<String?>(null)}
    LaunchedEffect(layoutOwnerAllowed()){if(!layoutOwnerAllowed())albumQrMode=null}
    fun layoutOwner()=layoutOwnerAllowed()&&HayTvPhoneRemote.layoutOwnerAllowed(context)
    fun bookControlOwner()=layoutOwnerAllowed()&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&HayalSections.enabled(context,"book")&&HayalSections.enabled(context,"cast")
    fun resumeOwner()=layoutOwnerAllowed()&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&HayalSections.enabled(context,"player")&&HayalSections.enabled(context,"cast")
    var confirmGuestStop by remember { mutableStateOf(false) }
    var guestStopBusy by remember { mutableStateOf(false) }
    var relayUrl by remember { mutableStateOf(HayCastRelayClient.currentPairingUrl()) }
    var relayStatus by remember { mutableStateOf(HayCastRelayClient.status()) }
    var relayRunning by remember { mutableStateOf(HayCastRelayClient.isConnected()) }
    val previewPrefs=remember(context){HayCastPreviewPrefs.read(context)}
    var allowLivePreview by remember { mutableStateOf(previewPrefs.enabled) }
    var previewQuality by remember { mutableStateOf(previewPrefs.quality.toFloat()) }
    var previewInterval by remember { mutableStateOf(previewPrefs.intervalSeconds.toFloat()) }
    var bleStatus by remember { mutableStateOf(HayCastBleBridge.status()) }
    var bleRunning by remember { mutableStateOf(HayCastBleBridge.isRunning()) }
    var microphoneEnabled by remember { mutableStateOf(false) }
    var systemAudioEnabled by remember { mutableStateOf(false) }
    var captureRunning by remember { mutableStateOf(HayCastCaptureService.isRecording(context)) }
    var capturePendingUntil by remember{mutableLongStateOf(0L)}
    var captureStatus by remember { mutableStateOf(if (captureRunning) "Ekran kaydı sürüyor." else "Henüz kayıt başlatılmadı.") }
    LaunchedEffect(context){
        while(true){
            val running=HayCastCaptureService.isRecording(context)
            val now=android.os.SystemClock.elapsedRealtime()
            if(running&&!captureRunning){capturePendingUntil=0L;captureStatus="Ekran kaydı sürüyor."}
            if(!running&&captureRunning)captureStatus="Ekran kaydı durdu. Son kayıt: "+HayCastCaptureService.lastRecording(context).substringAfterLast('/')
            if(!running&&capturePendingUntil>0&&now>=capturePendingUntil){capturePendingUntil=0L;captureStatus="Kayıt başlatma doğrulanamadı. Android izinlerini kontrol et."}
            captureRunning=running
            delay(500)
        }
    }
    val microphonePermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        microphoneEnabled = granted
        if (!granted) captureStatus = "Mikrofon izni verilmedi; sessiz ekran kaydı yine kullanılabilir."
    }
    val systemAudioPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        systemAudioEnabled = granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        if (!granted) captureStatus = "Sistem sesi için ses yakalama izni verilmedi."
    }
    val projectionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data
        if (result.resultCode == android.app.Activity.RESULT_OK && data != null) {
            runCatching {
                HayCastCaptureService.start(context, result.resultCode, data, microphoneEnabled, systemAudioEnabled)
            }.onSuccess {
                capturePendingUntil=android.os.SystemClock.elapsedRealtime()+10_000L
                captureStatus = "Kayıt başlatma isteği gönderildi. Hizmetin başlaması bekleniyor."
            }.onFailure {
                captureStatus = it.message ?: "Ekran kaydı başlatılamadı."
            }
        } else {
            captureStatus = "Ekran kaydı için sistem izni verilmedi."
        }
    }
    val blePermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.all { it }) {
            bleStatus = HayCastBleBridge.start(context)
            bleRunning = HayCastBleBridge.isRunning()
        } else {
            bleStatus = "BLE için Bluetooth yayın ve bağlantı izinleri verilmedi."
        }
    }
    val pairingFocus = remember { FocusRequester() }
    val mediaFocus = remember { FocusRequester() }
    val deviceAnchor = remember { BringIntoViewRequester() }
    val castAnchor = remember { BringIntoViewRequester() }
    val relayAnchor = remember { BringIntoViewRequester() }
    val recordAnchor=remember{BringIntoViewRequester()}
    val transferAnchor=remember{BringIntoViewRequester()}
    val storage=remember(context){
        fun info(file:File,label:String):HayCastStorageInfo?=runCatching{
            val stat=android.os.StatFs(file.absolutePath)
            HayCastStorageInfo(label,(stat.totalBytes-stat.availableBytes).coerceAtLeast(0L),stat.totalBytes)
        }.getOrNull()
        listOfNotNull(info(context.filesDir,"Dahili Depolama"))+
            context.getExternalFilesDirs(null).filterNotNull().filter{runCatching{android.os.Environment.isExternalStorageRemovable(it)}.getOrDefault(false)}
                .mapNotNull{info(it,"Harici Depolama")}
    }
    fun openPicker(types:Array<String>,media:Boolean=false){
        runCatching{if(media)mediaPicker.launch(types)else documentPicker.launch(types)}
            .onFailure{Toast.makeText(context,"Android dosya seçicisi açılamadı.",Toast.LENGTH_SHORT).show()}
    }
    val pairedFocus = remember { FocusRequester() }
    var restoreDeviceFocus by remember { mutableStateOf(false) }
    LaunchedEffect(restoreDeviceFocus,pairedDevices.size) {
        if(restoreDeviceFocus) {
            restoreDeviceFocus=false
            androidx.compose.runtime.withFrameNanos { }
            if(!runCatching{pairedFocus.requestFocus()}.isSuccess) runCatching{pairingFocus.requestFocus()}
        }
    }
    val themedRelayUrl = HayCastApprovedLayout.pairingUrl(relayUrl, theme.id)
    val themedLocalUrl = HayCastApprovedLayout.pairingUrl(if(pairingRemaining>0)connectionUrl else "", theme.id)
    val primaryQrUrl=themedRelayUrl.ifBlank{themedLocalUrl}
    val albumQrUrl=when(albumQrMode){"local"->albumPairingUrl(themedLocalUrl);"relay"->albumPairingUrl(themedRelayUrl);else->""}
    val albumQrBitmap=remember(albumQrUrl){if(albumQrUrl.isBlank())null else runCatching{HayTvPhoneRemote.qrCode(albumQrUrl,420)}.getOrNull()}
    val qrBitmap = remember(primaryQrUrl) {
        if (primaryQrUrl.isBlank()) null else runCatching { HayTvPhoneRemote.qrCode(primaryQrUrl, 480) }.getOrNull()
    }
    val relayQrBitmap = remember(themedRelayUrl) {
        if (themedRelayUrl.isBlank()) null else runCatching { HayTvPhoneRemote.qrCode(themedRelayUrl, 360) }.getOrNull()
    }

    LaunchedEffect(Unit) {
        launch {
            HayTvPhoneRemote.pairingRequests.collect { request ->
                pendingPairings = (pendingPairings + request).distinctBy { it.id }
            }
        }
        while (true) {
            pairedDevices = HayTvPhoneRemote.pairedDevices()
            val currentPending = HayTvPhoneRemote.pendingPairings()
            val currentPendingIds = currentPending.map { it.id }.toSet()
            pendingPairings = (pendingPairings.filter { it.id in currentPendingIds } + currentPending).distinctBy { it.id }
            relayRunning = HayCastRelayClient.isConnected()
            relayStatus = HayTvPhoneRemote.relayStatus()
            connectionUrl = HayTvPhoneRemote.currentConnectionUrl()
            pairingPin = HayTvPhoneRemote.currentPairingPin()
            pairingRemaining=HayTvPhoneRemote.currentPairingRemainingSeconds()
            relayUrl = HayCastRelayClient.currentPairingUrl()
            delay(1200)
        }
    }

    androidx.compose.runtime.CompositionLocalProvider(LocalFocusSection provides "haycast") {
    Column(
        Modifier.fillMaxSize().background(homeBackgroundBrush(theme)).verticalScroll(rememberHayalScrollState("haycast_scroll")).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if(!compact&&PremiumHomeLayout.forWindow(theme.id,configuration.screenWidthDp.toFloat(),configuration.screenHeightDp.toFloat()).htmlReference)
            HtmlModuleHeader(theme,"haycast",Modifier.height(49.dp),onBack)
        else PageHeader("HayCast", "HayalOS  •  hayalos.tech  •  info@hayalos.tech", onBack)
        var contextualCastVoice by remember { mutableStateOf(false) }
        if(layoutOwnerAllowed()&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN){
            GlassButton("Sesli bölüm bul",Icons.Rounded.Mic,Modifier.fillMaxWidth().testTag("haycast-contextual-voice")){contextualCastVoice=true}
            if(contextualCastVoice)ContextualVoiceDialog(ContextualVoicePolicy.Area.CAST,onClose={contextualCastVoice=false},onConfirm={command->
                if(layoutOwnerAllowed()&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&HayalSections.enabled(context,"cast")){
                    when(command.target){
                        "pair"->runCatching{pairingFocus.requestFocus()}.let{}
                        "devices"->uiScope.launch{deviceAnchor.bringIntoView();runCatching{pairedFocus.requestFocus()}}.let{}
                        "cast"->uiScope.launch{castAnchor.bringIntoView()}.let{}
                        "relay"->uiScope.launch{relayAnchor.bringIntoView()}.let{}
                        "record"->uiScope.launch{recordAnchor.bringIntoView()}.let{}
                        "transfer"->uiScope.launch{transferAnchor.bringIntoView()}.let{}
                        else->Unit
                    }
                }
            })
        }else LaunchedEffect(Unit){contextualCastVoice=false}

        if(compact&&approvedLayout!=null)Row(Modifier.fillMaxWidth().focusGroup(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            // On a small phone all seven dashboard cards require scrolling. Keep direct
            // media/document actions in the first viewport without duplicating the TV grid.
            GlassButton("Video / müzik aç",Icons.Rounded.PlayArrow,Modifier.weight(1f).focusRequester(mediaFocus)){
                openPicker(arrayOf("video/*","audio/*","application/ogg","audio/flac","audio/x-wav","audio/mp4","audio/mpeg","audio/aac","audio/opus"),true)
            }
            GlassButton("Dosyalar / USB",Icons.Rounded.FolderOpen,Modifier.weight(1f)){openPicker(arrayOf("*/*"))}
        }
        if (approvedLayout != null) {
            HayCastApprovedPanel(
                layout = approvedLayout, compact = compact, localReady = connectionUrl.isNotBlank(),
                relayReady = relayRunning, deviceCount = pairedDevices.size, pairingQr = qrBitmap?.asImageBitmap(),
                onPair = { runCatching { pairingFocus.requestFocus() } },
                onMirror = { uiScope.launch { castAnchor.bringIntoView() } },
                onPwa = { uiScope.launch { relayAnchor.bringIntoView() } },
                onDevices = { uiScope.launch { deviceAnchor.bringIntoView(); runCatching { pairedFocus.requestFocus() } } },
                deviceNames=pairedDevices.map{it.deviceName},storage=storage,
                onRecord={uiScope.launch{recordAnchor.bringIntoView()}},onUsb={openPicker(arrayOf("*/*"))},
                onFiles={openPicker(arrayOf("*/*"))},onTransfer={uiScope.launch{transferAnchor.bringIntoView()}},
                onPhoto={openPicker(arrayOf("image/*"))},onVideo={openPicker(arrayOf("video/*"),true)},onMusic={openPicker(arrayOf("audio/*"),true)},onMedia={openPicker(arrayOf("video/*","audio/*","application/ogg"),true)}
            )
        } else {
        HayCastConnectionHero(theme, connectionUrl.isNotBlank(), relayRunning, pairedDevices.size)
        Row(Modifier.fillMaxWidth().focusGroup(),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
            GlassButton("Eşleştir",Icons.Rounded.QrCodeScanner,Modifier.weight(1f)) { runCatching{pairingFocus.requestFocus()} }
            GlassButton("Yansıt",Icons.Rounded.Cast,Modifier.weight(1f)) { uiScope.launch{castAnchor.bringIntoView()} }
            GlassButton("PWA",Icons.Rounded.PhoneAndroid,Modifier.weight(1f)) { uiScope.launch{relayAnchor.bringIntoView()} }
            GlassButton("Cihazlar",Icons.Rounded.Devices,Modifier.weight(1f)) { uiScope.launch{deviceAnchor.bringIntoView();runCatching{pairedFocus.requestFocus()}} }
        }
        }
        if(layoutOwnerAllowed()&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN){
            Text("FOTOĞRAF ALBÜMÜ • AYRI GİRİŞ QR",color=homeCardOutline(theme),fontSize=11.sp,fontWeight=FontWeight.Bold)
            Text("QR yalnız telefonda fotoğraf seçimini açar. Standart eşleştirme, TV'de medya izni ve açık gönderim onayı yine gerekir.",color=homeMuted(theme),fontSize=11.sp)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                OutlinedButton(enabled=themedLocalUrl.isNotBlank(),onClick={albumQrMode="local"},modifier=Modifier.weight(1f)){Text("Yerel albüm QR")}
                OutlinedButton(enabled=themedRelayUrl.isNotBlank(),onClick={albumQrMode="relay"},modifier=Modifier.weight(1f)){Text("HTTPS albüm QR")}
            }
        }
        if(layoutOwnerAllowed()&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Column(Modifier.weight(1f)){
                    Text("TV görsel imleci • isteğe bağlı",fontWeight=FontWeight.SemiBold)
                    Text("Yalnız HayalOS ön plandayken ve Android erişilebilirlik hizmeti zaten açıkken görünür. Hareket tıklama yapmaz; iki saniye hareketsizlik veya izin değişikliği imleci kaldırır.",fontSize=11.sp)
                    Text(if(com.hayalos.launcher.service.HayalRemoteAccessibilityService.connected)"Android erişilebilirlik hizmeti bağlı." else "Android erişilebilirlik hizmeti bağlı değil; imleç gösterilemez.",fontSize=10.sp)
                }
                Switch(checked=pointerEnabled,onCheckedChange={value->
                    val saved=HayTvPhoneRemote.setPointerOverlayEnabled(context,value)
                    pointerEnabled=HayCastPointerPrefs.enabled(context)
                    if(!saved)Toast.makeText(context,"İmleç ayarı kaydedilemedi veya Ana profil gerekli.",Toast.LENGTH_SHORT).show()
                })
            }
        }
        if(resumeOwner()&&HayTvPhoneRemote.watchOwnerAllowed(context)){
            OutlinedButton(onClick={showWatchQueue=true},modifier=Modifier.fillMaxWidth()){Text("Ortak izleme önerileri • TV onayı")}
        }
        if(layoutOwner()){
            OutlinedButton(onClick={showLayoutReview=true},modifier=Modifier.fillMaxWidth()){Text("Telefon yerleşim önerileri • TV onayı")}
        }
        if(approvedLayout==null)Row(Modifier.fillMaxWidth().focusGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                runCatching {
                    mediaPicker.launch(
                        arrayOf(
                            "video/*",
                            "audio/*",
                            "application/ogg",
                            "audio/flac",
                            "audio/x-wav",
                            "audio/mp4",
                            "audio/mpeg",
                            "audio/aac",
                            "audio/opus"
                        )
                    )
                }
                    .onFailure { Toast.makeText(context, "Android dosya seçicisi açılamadı.", Toast.LENGTH_SHORT).show() }
            }, modifier = Modifier.weight(1f).focusRequester(mediaFocus)) { Text("Video / müzik aç") }
            OutlinedButton(onClick = {
                runCatching { documentPicker.launch(arrayOf("*/*")) }
                    .onFailure { Toast.makeText(context, "Dosya veya USB seçicisi açılamadı.", Toast.LENGTH_SHORT).show() }
            }, modifier = Modifier.weight(1f)) { Text("Dosyalar / USB") }
        }
        if(approvedLayout==null)Text("Yerel ve USB dosyalarını Android dosya seçicisinden aç. Video ve müzik HayPlayer ile oynatılır.", color = homeMuted(LocalTheme.current), fontSize = 11.sp)
        val pairingPanel: @Composable (Modifier) -> Unit = { panelModifier ->
            Column(
                panelModifier.background(hayalSurfaceBrush(theme), premiumControlShape(theme,10.dp)).border(1.dp, hayalOutline(theme), premiumControlShape(theme,10.dp)).artFrame(theme).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("HAYCAST EŞLEŞTİRME", color = if (theme.isArtReferenceTheme()) homeInk(theme) else homeCardOutline(theme), fontSize = 11.sp, fontFamily = artTitleFont(theme), fontWeight = FontWeight.Bold)
                Text(
                    if (connectionUrl.isBlank()) "Bağlantı kapalı. QR kod oluşturmak için başlat." else if(pairingRemaining<=0)"Yerel davet süresi doldu. Mevcut onaylı cihazlar bağlı kalır; yeni cihaz için QR yenile." else "HayCast hazır. Telefon kamerasıyla QR kodu okut.",
                    color = homeInk(theme), fontSize = 17.sp, fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Telefon ve TV aynı Wi-Fi veya yerel Ethernet ağına bağlı olmalı. VPN adresleri eşleştirme için kullanılmaz. QR ve PIN 10 dakika geçerlidir. İnternet rölesi isteğe bağlıdır.",
                    color = homeMuted(theme), fontSize = 12.sp
                )
                if(connectionUrl.isNotBlank())Text(
                    if(pairingRemaining>0)"Yerel QR daveti: %02d:%02d".format(pairingRemaining/60,pairingRemaining%60) else "Yerel QR daveti sona erdi",
                    color=if(pairingRemaining>0)homeInk(theme)else Color(0xFFFFC36F),fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                if (pairingPin.isNotBlank() && connectionUrl.isNotBlank()) {
                    Text("Eşleştirme PIN’i", color = homeMuted(theme), fontSize = 11.sp)
                    Text(pairingPin, color = homeInk(theme), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text(connectionUrl.substringBefore("#").substringBefore("?").trimEnd('/').removeSuffix("/pair") + "/pair", color = homeMuted(theme), fontSize = 11.sp)
                    Text("PIN ve QR 10 dakika geçerlidir. Yerel HTTP şifrelenmez; yalnız güvendiğin özel ağda kullan. Ortak Wi-Fi ve PWA kurulumu için HTTPS rölesini tercih et.", color = homeMuted(theme), fontSize = 11.sp)
                }
                Button(onClick={
                    errorMessage=""
                    runCatching{
                        if(HayTvPhoneRemote.currentConnectionUrl().isBlank())connectionUrl=HayTvPhoneRemote.start(context).first
                        HayTvPhoneRemote.enableRelay(context)
                        relayStatus="HTTPS PWA kurulum bağlantısı hazırlanıyor…"
                    }.onFailure{errorMessage="PWA bağlantısı başlatılamadı."}
                },enabled=relayUrl.isBlank(),modifier=Modifier.fillMaxWidth()){Text("Telefon / tablet • PWA kurulum QR kodu")}
                Text(if(relayUrl.isNotBlank())"HTTPS kurulum QR hazır. Telefonda HayCast Yükle düğmesine bas." else "PWA kurulumu için HTTPS düğmesini kullan. Yerel QR sadece kumanda bağlantısıdır.",color=homeMuted(theme),fontSize=11.sp)
                if (errorMessage.isNotBlank()) Text(errorMessage, color = Color(0xFFFF9B9B), fontSize = 12.sp)
                Row(Modifier.fillMaxWidth().focusGroup(),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(modifier=Modifier.weight(1f).focusRequester(pairingFocus),onClick = {
                        errorMessage = ""
                        runCatching {
                            if(HayTvPhoneRemote.currentConnectionUrl().isBlank()){
                                HayTvPhoneRemote.configureTransferStore(context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir,context)
                                HayTvPhoneRemote.start(context).first
                            }else HayTvPhoneRemote.renewLocalInvitation(context)
                        }.onSuccess {
                            connectionUrl = it
                            pairingPin=HayTvPhoneRemote.currentPairingPin()
                            pairingRemaining=HayTvPhoneRemote.currentPairingRemainingSeconds()
                            pendingPairings=HayTvPhoneRemote.pendingPairings()
                        }.onFailure {
                            connectionUrl=HayTvPhoneRemote.currentConnectionUrl()
                            errorMessage = it.message ?: "Yerel QR oluşturulamadı."
                        }
                    }) {
                        Text(if (connectionUrl.isBlank()) "HayCast'ı Başlat" else "Yerel QR Kodunu Yenile")
                    }
                    OutlinedButton(onClick = {
                        HayTvPhoneRemote.stop()
                        HayCastRelayClient.stop()
                        relayUrl = ""
                        relayRunning = false
                        relayStatus = HayCastRelayClient.status()
                        connectionUrl = ""
                        pendingPairings = emptyList()
                        errorMessage = ""
                    }, modifier=Modifier.weight(1f),enabled = connectionUrl.isNotBlank()) {
                        Text("Bağlantıyı Kapat")
                    }
                }
            }
        }
        val pairingQr: @Composable () -> Unit = {
            Column(
                Modifier.size(if (compact) 190.dp else 220.dp).background(if(qrBitmap==null) homePanel(theme) else Color.White, RoundedCornerShape(18.dp)).border(1.dp,homeFocus(theme).copy(alpha=.55f),RoundedCornerShape(18.dp)).padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (qrBitmap != null) {
                    Image(
                        qrBitmap.asImageBitmap(),
                        contentDescription = if(relayUrl.isNotBlank())"HayCast HTTPS PWA kurulum QR kodu" else "HayCast yerel telefon eşleştirme QR kodu",
                        modifier = Modifier.size(if (compact) 160.dp else 190.dp)
                    )
                } else {
                    Text("QR", color = homeFocus(theme), fontSize = if (compact) 25.sp else 42.sp, fontWeight = FontWeight.Black)
                    Text("HayCast başlatılınca burada görünür", color = homeMuted(theme), fontSize = 10.sp)
                }
            }
        }
        if(compact)Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)){
            pairingPanel(Modifier.fillMaxWidth())
            pairingQr()
        }else Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.Top){
            pairingPanel(Modifier.weight(1f))
            pairingQr()
        }
        Column(
            Modifier.fillMaxWidth().background(hayalSurfaceBrush(theme), RoundedCornerShape(10.dp)).border(1.dp, hayalOutline(theme), RoundedCornerShape(10.dp)).artFrame(theme).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text("YEREL AĞ • CİHAZ KEŞFİ", color = homeCardOutline(theme), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("Aynı ağdaki HayCast cihazlarını ara. Bağlanmak için karşı cihazın PIN’i ve onayı gerekir.", color = homeMuted(theme), fontSize = 12.sp)
            Text(discoveryStatus, color = homeInk(theme), fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { HayCastDiscovery.scan(context) }) { Text("Cihazları ara") }
                OutlinedButton(onClick = { HayCastDiscovery.stopScan() }) { Text("Aramayı durdur") }
            }
            discoveredDevices.forEach { peer ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(peer.name, color = homeInk(theme), fontWeight = FontWeight.SemiBold)
                        Text(peer.host + ":" + peer.port, color = homeMuted(theme), fontSize = 11.sp)
                    }
                    OutlinedButton(onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(peer.pairingUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            .onFailure { errorMessage = "Eşleştirme sayfasını açacak tarayıcı bulunamadı." }
                    }) { Text("PIN ile bağlan") }
                }
            }
        }
        val castController = rememberHayalCastController()
        Column(Modifier.fillMaxWidth().bringIntoViewRequester(castAnchor)){
            HayalCastPanel(controller=castController,theme=theme)
        }
        Column(
            Modifier.fillMaxWidth().bringIntoViewRequester(relayAnchor).background(hayalSurfaceBrush(theme), RoundedCornerShape(10.dp)).border(1.dp, hayalOutline(theme), RoundedCornerShape(10.dp)).artFrame(theme).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text("GÜVENLİ HTTPS • CLOUDFLARE İNTERNET RÖLESİ", color = homeCardOutline(theme), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("TV ile telefon farklı Wi-Fi ağlarında veya mobil internetteyken de bağlantı kurabilmek için HTTPS rölesi. QR kodu 10 dakika geçerlidir; her telefon/tablet ayrı istek ve izinlerle eşleştirilir.", color = homeMuted(theme), fontSize = 11.sp, lineHeight = 17.sp)
            Text(relayStatus, color = if (relayRunning) (if (theme.light) Color(0xFF146C3A) else Color(0xFF8FE0B0)) else homeInk(theme), fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    HayTvPhoneRemote.enableRelay(context)
                    relayStatus = "HTTPS rölesi başlatılıyor…"
                }, enabled = connectionUrl.isNotBlank() && !relayRunning) { Text("HTTPS / PWA Kurulum QR Oluştur") }
                OutlinedButton(onClick = {
                    HayTvPhoneRemote.disableRelay()
                    relayUrl = ""
                    relayRunning = false
                    relayStatus = HayCastRelayClient.status()
                }, enabled = connectionUrl.isNotBlank()) { Text("Röleyi Kapat") }
            }
            if (relayUrl.isNotBlank()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (relayQrBitmap != null) Image(relayQrBitmap.asImageBitmap(), contentDescription = "HayCast HTTPS röle eşleştirme QR kodu", modifier = Modifier.size(150.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("PWA KURULUM QR KODU • HTTPS", color = homeInk(theme), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(relayUrl, color = homeMuted(theme), fontSize = 9.sp, lineHeight = 12.sp)
                        OutlinedButton(onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("HayCast HTTPS röle", themedRelayUrl))
                            Toast.makeText(context, "HTTPS bağlantısı kopyalandı.", Toast.LENGTH_SHORT).show()
                        }) { Text("HTTPS adresini kopyala") }
                    }
                }
            }
            Text("Not: Dosyalar HTTPS üzerinden parça parça aktarılır. DRM koruması, Android izinleri ve desteklenmeyen Bluetooth donanımı aşılamaz; çok yavaş ağlarda uzun aktarımlar kesilebilir.", color = homeMuted(theme), fontSize = 10.sp, lineHeight = 15.sp)
        }
        Column(
            Modifier.fillMaxWidth().background(hayalSurfaceBrush(theme), RoundedCornerShape(10.dp)).border(1.dp, hayalOutline(theme), RoundedCornerShape(10.dp)).artFrame(theme).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text("BLUETOOTH • BLE CİHAZ KEŞFİ", color = homeCardOutline(theme), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(
                "Önce HTTPS rölesini başlat, sonra telefon TV'yi BLE üzerinden keşfedebilir. Bağlantı adresi ve eşleştirme kodu yalnızca Bluetooth üzerinden şifreli eşleştirilmiş telefona verilir. BLE kumanda izni vermez; web oturumu yine TV'de ayrıca onaylanır. TV donanımı BLE peripheral yayınını desteklemelidir.",
                color = homeMuted(theme), fontSize = 11.sp, lineHeight = 17.sp
            )
            Text(bleStatus, color = if (bleRunning) (if (theme.light) Color(0xFF146C3A) else Color(0xFF8FE0B0)) else homeInk(theme), fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val needed = HayCastBleBridge.requiredRuntimePermissions()
                    if (needed.isEmpty() || HayCastBleBridge.hasPermissions(context)) {
                        bleStatus = HayCastBleBridge.start(context)
                        bleRunning = HayCastBleBridge.isRunning()
                    } else {
                        blePermissionLauncher.launch(needed)
                    }
                }) { Text(if (bleRunning) "BLE Durumunu Yenile" else "BLE Keşfini Başlat") }
                OutlinedButton(onClick = {
                    HayCastBleBridge.stop()
                    bleRunning = false
                    bleStatus = HayCastBleBridge.status()
                }, enabled = bleRunning) { Text("BLE'yi Kapat") }
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                Text("Bu Android sürümünde BLE izinleri sistem tarafından farklı yönetilir.", color = homeMuted(theme), fontSize = 10.sp)
            }
        }
        Column(
            Modifier.fillMaxWidth().bringIntoViewRequester(recordAnchor).background(hayalSurfaceBrush(theme), RoundedCornerShape(10.dp)).border(1.dp, hayalOutline(theme), RoundedCornerShape(10.dp)).artFrame(theme).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text("GERÇEK EKRAN KAYDI • MEDIAPROJECTION", color = homeCardOutline(theme), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(
                "Bu özellik Android'in kendi ekran paylaşımı onay penceresini açar. Onay verildiğinde TV ekranı MP4 olarak kaydedilir. Güvenli/DRM pencereleri Android tarafından siyah gösterilebilir.",
                color = homeMuted(theme), fontSize = 11.sp, lineHeight = 17.sp
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Mikrofon sesini videoya ekle", color = homeInk(theme), fontSize = 13.sp)
                    Text("Açarsan Android ayrıca mikrofon izni ister.", color = homeMuted(theme), fontSize = 10.sp)
                }
                Switch(checked = microphoneEnabled, onCheckedChange = { enabled ->
                    if (!enabled) {
                        microphoneEnabled = false
                    } else if (androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        microphoneEnabled = true
                    } else {
                        microphonePermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                    }
                })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Desteklenen uygulamaların sistem sesini yakala", color = homeInk(theme), fontSize = 13.sp)
                    Text("Android 10+; kaynak uygulama ses yakalamaya izin vermelidir. Ayrı WAV dosyası oluşturulur.", color = homeMuted(theme), fontSize = 10.sp)
                }
                Switch(
                    checked = systemAudioEnabled,
                    enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
                    onCheckedChange = { enabled ->
                        if (!enabled) systemAudioEnabled = false
                        else if (androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                            systemAudioEnabled = true
                        } else systemAudioPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                    }
                )
            }
            Text(captureStatus, color = if (captureRunning) (if (theme.light) Color(0xFF146C3A) else Color(0xFF8FE0B0)) else homeInk(theme), fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                    projectionLauncher.launch(manager.createScreenCaptureIntent())
                }, enabled = !captureRunning&&capturePendingUntil==0L) { Text("Ekran Kaydını Başlat") }
                OutlinedButton(onClick = {
                    HayCastCaptureService.stop(context)
                    captureStatus = "Kaydı durdurma isteği gönderildi."
                }, enabled = captureRunning) { Text("Kaydı Durdur") }
            }
            Text("Video MP4, mikrofon sesi seçilirse videoya eklenir. Desteklenen uygulamaların sistem sesi ayrı WAV dosyasına kaydedilir; DRM, telefon görüşmeleri ve ses yakalamayı engelleyen uygulamalar kaydedilemez.", color = homeMuted(theme), fontSize = 10.sp, lineHeight = 15.sp)
        }
        Column(
            Modifier.fillMaxWidth().background(hayalSurfaceBrush(theme), RoundedCornerShape(10.dp)).border(1.dp, hayalOutline(theme), RoundedCornerShape(10.dp)).artFrame(theme).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("HAYCAST GÖRÜNTÜ VE KUMANDA AYARLARI", color = homeCardOutline(theme), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text("Otomatik ekran karesi önizlemesi", color = homeInk(theme), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("WebRTC kullanılamadığında telefon panelindeki ekran karelerini otomatik yeniler.", color = homeMuted(theme), fontSize = 11.sp)
                }
                Switch(checked = allowLivePreview, onCheckedChange = { allowLivePreview = it; HayCastPreviewPrefs.setEnabled(context,it) })
            }
            Text("Görüntü kalitesi: ${previewQuality.toInt()}%", color = homeInk(theme), fontSize = 12.sp)
            Slider(value = previewQuality, onValueChange = { previewQuality = it }, onValueChangeFinished = { HayCastPreviewPrefs.setQuality(context,previewQuality.toInt()) }, valueRange = 35f..85f)
            Text("Yenileme aralığı: ${previewInterval.toInt()} sn", color = homeInk(theme), fontSize = 12.sp)
            Slider(value = previewInterval, onValueChange = { previewInterval = it }, onValueChangeFinished = { HayCastPreviewPrefs.setInterval(context,previewInterval.toInt()) }, valueRange = 1f..8f, steps = 6, enabled = allowLivePreview)
            Text("Kare kalitesi manuel ekran görüntülerini de etkiler. WebRTC canlı video ve Android ekran kaydı kendi kalite ayarlarını kullanır.",color=homeMuted(theme),fontSize=10.sp)
            Text("DRM korumalı içerikler Android tarafından gizlenebilir.", color = homeMuted(theme), fontSize = 10.sp)
        }
        if (connectionUrl.isNotBlank()) {
            Row(
                Modifier.fillMaxWidth().background(hayalSurfaceBrush(theme), RoundedCornerShape(10.dp)).border(1.dp, hayalOutline(theme), RoundedCornerShape(10.dp)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(connectionUrl.substringBefore("#").substringBefore("?"), color = homeMuted(theme), fontSize = 10.sp, lineHeight = 14.sp, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("HayCast bağlantısı", themedLocalUrl))
                    Toast.makeText(context, "Güvenli HayCast bağlantısı kopyalandı.", Toast.LENGTH_SHORT).show()
                }) { Text("Adres + QR anahtarını kopyala") }
            }
        }
        Column(
            Modifier.fillMaxWidth().background(hayalSurfaceBrush(theme), RoundedCornerShape(10.dp)).border(1.dp, hayalOutline(theme), RoundedCornerShape(10.dp)).artFrame(theme).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text("BAĞLANTI İZİNLERİ", color = homeCardOutline(theme), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(
                "Telefon QR kodunu açtığında TV'de izin onayı görünür. Temel kumanda, ekran görüntüsü, uygulamalar, Player kontrolü, içerik seçimi ve medya aktarımını ayrı ayrı açabilirsin. İzin vermediğin özellikler telefonda kullanılamaz.",
                color = homeMuted(theme), fontSize = 12.sp, lineHeight = 19.sp
            )
            Text(
                "Güvenlik: Her QR yenilemede eski erişim anahtarı iptal edilir. Bağlantıyı kapatmak aktif oturumu ve erişim izinlerini sonlandırır. Blank Studio bağlantısı bu merkezden bağımsızdır.",
                color = homeMuted(theme), fontSize = 11.sp, lineHeight = 17.sp
            )
        }
        Column(
            Modifier.fillMaxWidth().bringIntoViewRequester(deviceAnchor).background(hayalSurfaceBrush(theme), RoundedCornerShape(10.dp)).border(1.dp, hayalOutline(theme), RoundedCornerShape(10.dp)).artFrame(theme).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("EŞLEŞTİRİLMİŞ CİHAZLAR", color = homeCardOutline(theme), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            if (pairedDevices.any { it.guestMinutes > 0 } && AdvancedPrefs.get(context).profile == HayalProfile.MAIN) {
                TextButton(enabled = !guestStopBusy, onClick = { confirmGuestStop = true }) { Text(if (guestStopBusy) "Misafirler kapatılıyor…" else "Tüm misafirleri sonlandır") }
            }
            if (pairedDevices.isEmpty()) {
                Text("Henüz izin verilmiş telefon veya tablet yok.", color = homeMuted(theme), fontSize = 12.sp)
            } else {
                pairedDevices.forEachIndexed { index, device -> androidx.compose.runtime.key(device.id) {
                    Row(
                        Modifier.fillMaxWidth().background(hayalSurfaceBrush(theme), RoundedCornerShape(10.dp)).border(1.dp, hayalOutline(theme), RoundedCornerShape(10.dp)).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(device.deviceName + if (device.isRelay) " • HTTPS" else " • Yerel ağ", color = homeInk(theme), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("İzinler: " + device.scopes.sorted().joinToString(", "), color = homeMuted(theme), fontSize = 10.sp)
                            if (device.guestMinutes > 0) Text("Misafir • ${device.guestMinutes} dk • yalnız temel kumanda", color = homeMuted(theme), fontSize = 10.sp)
                            device.expiresAt?.let { expiry -> Text("Geçerlilik: " + java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).format(java.util.Date(expiry)), color = homeMuted(theme), fontSize = 10.sp) }
                            Text("Eşleşme: " + java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).format(java.util.Date(device.connectedAt)), color = homeMuted(theme), fontSize = 10.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            TextButton(enabled = device.guestMinutes == 0, modifier=if(index==0&&device.guestMinutes==0)Modifier.focusRequester(pairedFocus)else Modifier,onClick = { editingDevice = device }) { Text(if (device.guestMinutes>0) "Süreli misafir" else "İzinleri düzenle") }
                            var revoking by remember(device.id) { mutableStateOf(false) }
                            TextButton(enabled = !revoking, onClick = {
                                revoking = true
                                uiScope.launch {
                                    val revoked = withContext(Dispatchers.IO) { HayTvPhoneRemote.revokePairedDevice(device.id) }
                                    revoking = false
                                    pairedDevices = HayTvPhoneRemote.pairedDevices()
                                    restoreDeviceFocus=true
                                    Toast.makeText(context, if (revoked) "Cihaz izni kaldırıldı." else "İptal doğrulanamadı; HTTPS bağlantısını kontrol edip tekrar dene.", Toast.LENGTH_LONG).show()
                                }
                            }) { Text(if (revoking) "İptal ediliyor…" else "İzni kaldır") }
                        }
                    }
                }}
            }
            Text("Bir cihazın iznini kaldırmak yalnızca o cihazın bağlantısını kapatır; diğer eşleştirilmiş cihazlar çalışmaya devam eder.", color = homeMuted(theme), fontSize = 10.sp, lineHeight = 15.sp)
        }
        Column(Modifier.fillMaxWidth().bringIntoViewRequester(transferAnchor)){HayCastTransferPanel(context,pairedDevices,onOpenMedia)}
        Spacer(Modifier.height(4.dp))
    }

    if (confirmGuestStop) {
        HayalDialogFocusGuard("haycast_guest_stop")
        AlertDialog(
            onDismissRequest = { confirmGuestStop = false },
            title = { Text("Tüm misafirleri sonlandır") },
            text = { Text("Yalnızca süreli misafir kumandaları iptal edilir. Normal eşleşmiş cihazların izinleri korunur.") },
            confirmButton = { TextButton(onClick = {
                confirmGuestStop = false
                guestStopBusy = true
                uiScope.launch {
                    val result = withContext(Dispatchers.IO) {
                        val targets = HayTvPhoneRemote.pairedDevices().filter { it.guestMinutes > 0 }
                        val succeeded = targets.count { target ->
                            AdvancedPrefs.get(context).profile == HayalProfile.MAIN && HayTvPhoneRemote.revokePairedDevice(target.id)
                        }
                        succeeded to targets.size
                    }
                    guestStopBusy = false
                    pairedDevices = HayTvPhoneRemote.pairedDevices()
                    restoreDeviceFocus = true
                    Toast.makeText(context, "${result.first}/${result.second} misafir izni kaldırıldı.", Toast.LENGTH_LONG).show()
                }
            }) { Text("Misafirleri kapat") } },
            dismissButton = { TextButton(onClick = { confirmGuestStop = false }) { Text("Vazgeç") } }
        )
    }

    if(albumQrMode!=null&&layoutOwnerAllowed()&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN){
        AlertDialog(onDismissRequest={albumQrMode=null},title={Text(if(albumQrMode=="local")"Yerel fotoğraf albümü QR" else "HTTPS fotoğraf albümü QR")},
            text={
                Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)){
                    if(albumQrBitmap!=null)Image(albumQrBitmap.asImageBitmap(),contentDescription="Fotoğraf albümü eşleştirme QR kodu",modifier=Modifier.size(240.dp).background(Color.White,RoundedCornerShape(12.dp)).padding(8.dp))
                    else Text("Davet hazır değil veya süresi doldu. Bağlantı merkezinden QR kodunu yenileyin.")
                    Text("1. Telefonla QR okut. 2. TV'de cihazı ve medya aktarım iznini onayla. 3. Telefonda fotoğrafları seçip hedefi kontrol et ve gönder.",fontSize=13.sp)
                    Text("12 fotoğrafa kadar, tek dosya 32 MiB ve toplam 128 MiB. Albüm ekranı galerinin tamamına erişmez; yalnız telefonda seçilen dosyalar sırayla aktarılır.",fontSize=11.sp)
                    if(albumQrMode=="local")Text(if(pairingRemaining>0)"Mevcut yerel davet: %02d:%02d".format(pairingRemaining/60,pairingRemaining%60) else "Yerel davet sona erdi.",fontSize=11.sp)
                    else Text("Mevcut HTTPS daveti geçerli olmalı; gerekirse yeniden oluştur.",fontSize=11.sp)
                }
            },confirmButton={TextButton(onClick={albumQrMode=null}){Text("Kapat")}})
    }
    if(showWatchQueue){
        HayCastWatchQueuePanel(
            ownerAllowed={resumeOwner()&&HayTvPhoneRemote.watchOwnerAllowed(context)},
            pending={HayTvPhoneRemote.pendingWatchQueue(context)},
            move={id,by->HayTvPhoneRemote.moveWatchProposal(context,id,by)},
            reject={id->HayTvPhoneRemote.rejectWatchProposal(context,id)},
            select={id->HayTvPhoneRemote.selectWatchProposal(context,id)},
            onDismiss={showWatchQueue=false})
    }
    if(showLayoutReview){
        HayCastLayoutReviewPanel(
            ownerAllowed={layoutOwner()},
            pending={HayTvPhoneRemote.pendingLayoutProposals(context)},
            preview={id->HayTvPhoneRemote.previewLayoutProposal(context,id)},
            reject={id->HayTvPhoneRemote.rejectLayoutProposal(context,id)},
            confirm={preview->HayTvPhoneRemote.confirmLayoutProposal(context,preview)},
            onDismiss={showLayoutReview=false}
        )
    }
    editingDevice?.let { device ->
        var allowRemote by remember(device.id) { mutableStateOf("remote" in device.scopes) }
        var allowScreen by remember(device.id) { mutableStateOf("screen" in device.scopes) }
        var allowApps by remember(device.id) { mutableStateOf("apps" in device.scopes) }
        var allowPlayer by remember(device.id) { mutableStateOf("player" in device.scopes) }
        var allowContent by remember(device.id) { mutableStateOf("content" in device.scopes) }
        var allowMedia by remember(device.id) { mutableStateOf("media" in device.scopes) }
        var allowNotifications by remember(device.id) { mutableStateOf("notifications" in device.scopes) }
        var allowNotificationRead by remember(device.id) { mutableStateOf("notifications_read" in device.scopes) }
        var allowLayoutProposal by remember(device.id){mutableStateOf("layout_proposal" in device.scopes)}
        var allowMediaResume by remember(device.id){mutableStateOf("media_resume" in device.scopes)}
        var allowBookControl by remember(device.id){mutableStateOf("book_control" in device.scopes)}
        HayalDialogFocusGuard("haycast_edit_${device.id}")
        AlertDialog(
            onDismissRequest = { editingDevice = null },
            title = { Text("Cihaz izinlerini düzenle") },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(device.deviceName, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    listOf(
                        "remote" to ("Temel kumanda" to allowRemote),
                        "screen" to ("Ekran önizleme" to allowScreen),
                        "apps" to ("Uygulamalar" to allowApps),
                        "player" to ("Player kontrolü" to allowPlayer),
                        "content" to ("İçerik seçimi" to allowContent),
                        "media" to ("Dosya ve medya aktarımı" to allowMedia),
                        "notifications" to ("Bildirim özeti · yalnızca sayı" to allowNotifications)
                    ).forEach { (scope, entry) ->
                        val onToggle: (Boolean) -> Unit = { checked ->
                            when (scope) {
                                "remote" -> allowRemote = checked
                                "screen" -> allowScreen = checked
                                "apps" -> allowApps = checked
                                "player" -> allowPlayer = checked
                                "content" -> allowContent = checked
                                "media" -> allowMedia = checked
                                "notifications" -> allowNotifications = checked
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .toggleable(
                                    value = entry.second,
                                    role = Role.Checkbox,
                                    onValueChange = onToggle
                                )
                                .padding(horizontal = 4.dp)
                        ) {
                            Checkbox(
                                checked = entry.second,
                                onCheckedChange = null
                            )
                            Text(entry.first, fontSize = 12.sp)
                        }
                    }
                    if(!device.isRelay&&device.guestMinutes==0)NotificationReadGrantRow(allowNotificationRead){allowNotificationRead=it}
                    if(!device.isRelay&&device.guestMinutes==0&&layoutOwner())LayoutProposalGrantRow(allowLayoutProposal){allowLayoutProposal=it}
                    if(!device.isRelay&&device.guestMinutes==0&&allowMedia&&resumeOwner())MediaResumeGrantRow(allowMediaResume){allowMediaResume=it}
                    if(!device.isRelay&&device.guestMinutes==0&&allowRemote&&bookControlOwner())BookControlGrantRow(allowBookControl){allowBookControl=it}
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val scopes = buildSet {
                        if (allowRemote) add("remote")
                        if (allowScreen) add("screen")
                        if (allowApps) add("apps")
                        if (allowPlayer) add("player")
                        if (allowContent) add("content")
                        if (allowMedia) add("media")
                        if (allowNotifications) add("notifications")
                        if(allowNotificationRead&&!device.isRelay&&device.guestMinutes==0) add("notifications_read")
                        if(allowLayoutProposal&&!device.isRelay&&device.guestMinutes==0&&layoutOwner())add("layout_proposal")
                        if(allowMediaResume&&allowMedia&&!device.isRelay&&device.guestMinutes==0&&resumeOwner())add("media_resume")
                        if(allowBookControl&&allowRemote&&!device.isRelay&&device.guestMinutes==0&&bookControlOwner())add("book_control")
                    }
                    if (scopes.isEmpty()) {
                        Toast.makeText(context, "En az bir izin açık kalmalı. Cihazı tamamen kapatmak için iznini kaldır.", Toast.LENGTH_LONG).show()
                    } else {
                        uiScope.launch {
                            val updated = withContext(Dispatchers.IO) {
                                HayTvPhoneRemote.updatePairedDeviceScopes(device.id, scopes,context)
                            }
                            if (updated) {
                                pairedDevices = HayTvPhoneRemote.pairedDevices()
                                editingDevice = null
                                Toast.makeText(context, "Cihaz izinleri güncellendi.", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Cihaz izinleri güncellenemedi. HTTPS bağlantısını kontrol et.", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }) { Text("Kaydet") }
            },
            dismissButton = {
                TextButton(onClick = { editingDevice = null }) { Text("Vazgeç") }
            }
        )
    }

    pendingPairings.firstOrNull()?.let { pairing ->
        val deviceName = pairing.deviceName
        var guestMinutes by remember(pairing.id) { mutableStateOf(0) }
        var guestApproving by remember(pairing.id) { mutableStateOf(false) }
        var allowRemote by remember(pairing.id) { mutableStateOf(true) }
        var allowScreen by remember(pairing.id) { mutableStateOf(false) }
        var allowApps by remember(pairing.id) { mutableStateOf(false) }
        var allowPlayer by remember(pairing.id) { mutableStateOf(false) }
        var allowContent by remember(pairing.id) { mutableStateOf(false) }
        var allowMedia by remember(pairing.id) { mutableStateOf(false) }
        var allowNotifications by remember(pairing.id) { mutableStateOf(false) }
        var allowNotificationRead by remember(pairing.id) { mutableStateOf(false) }
        var allowLayoutProposal by remember(pairing.id){mutableStateOf(false)}
        var allowMediaResume by remember(pairing.id){mutableStateOf(false)}
        var allowBookControl by remember(pairing.id){mutableStateOf(false)}
        HayalDialogFocusGuard("haycast_pair_${pairing.id}")
        AlertDialog(
            onDismissRequest = {
                HayTvPhoneRemote.rejectPairing(pairing.id)
                pendingPairings = pendingPairings.filterNot { it.id == pairing.id }
            },
            title = { Text("HayCast cihaz bağlantı izinleri") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text("$deviceName cihazı bağlanmak istiyor. Yalnızca gerekli izinleri aç.", fontSize = 13.sp)
                    Text("Bağlantı türü", fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                    TextButton(enabled=!guestApproving,onClick={guestMinutes=0}){Text(if(guestMinutes==0) "✓ Normal izin seçimi" else "Normal izin seçimi")}
                    HayCastGuestPolicy.allowedMinutes.toList().chunked(2).forEach{ durations ->
                        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            durations.forEach{ minutes -> TextButton(enabled=!guestApproving,onClick={guestMinutes=minutes}){Text((if(guestMinutes==minutes) "✓ " else "")+"Misafir $minutes dk")} }
                        }
                    }
                    if(guestMinutes>0){
                        Text("Misafir: yön, OK, geri, ana ekran, sayı ve ses tuşları. Ekran paylaşımı, fare/dokunma, metin, dosyalar ve bildirimler kapalı. Normal TV yön tuşlarıyla görünen menülerde dolaşabilir.",fontSize=11.sp)
                        if(pairing.isRelay)Text("HTTPS misafir izni güncel röle desteği gerektirir; doğrulanmazsa normal oturum açılmaz.",fontSize=10.sp)
                    }
                    if(guestMinutes==0) listOf(
                        Triple("Temel kumanda ve metin girişi", allowRemote) { v: Boolean -> allowRemote = v },
                        Triple("TV ekran görüntüsünü paylaşma", allowScreen) { v: Boolean -> allowScreen = v },
                        Triple("Uygulamalar ve son uygulamalar", allowApps) { v: Boolean -> allowApps = v },
                        Triple("Player kontrolleri ve durum bilgisi", allowPlayer) { v: Boolean -> allowPlayer = v },
                        Triple("TV içerik listesini görme ve seçme", allowContent) { v: Boolean -> allowContent = v },
                        Triple("Telefon bağlantısı ve dosya aktarımı", allowMedia) { v: Boolean -> allowMedia = v },
                        Triple("Bildirim özeti · yalnızca sayı", allowNotifications) { v: Boolean -> allowNotifications = v }
                    ).forEach { (label, checked, onToggle) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .toggleable(
                                    value = checked,
                                    role = Role.Checkbox,
                                    onValueChange = onToggle
                                )
                                .padding(horizontal = 4.dp)
                        ) {
                            Checkbox(checked = checked, onCheckedChange = null)
                            Text(label, fontSize = 12.sp)
                        }
                    }
                    if(guestMinutes==0&&!pairing.isRelay)NotificationReadGrantRow(allowNotificationRead){allowNotificationRead=it}
                    if(guestMinutes==0&&!pairing.isRelay&&layoutOwner())LayoutProposalGrantRow(allowLayoutProposal){allowLayoutProposal=it}
                    if(guestMinutes==0&&!pairing.isRelay&&allowMedia&&resumeOwner())MediaResumeGrantRow(allowMediaResume){allowMediaResume=it}
                    if(guestMinutes==0&&!pairing.isRelay&&allowRemote&&bookControlOwner())BookControlGrantRow(allowBookControl){allowBookControl=it}
                }
            },
            confirmButton = {
                TextButton(enabled = !guestApproving, onClick = {
                    if (guestMinutes > 0) {
                        val minutes = guestMinutes
                        guestApproving = true
                        uiScope.launch {
                            val accepted = withContext(Dispatchers.IO) { HayTvPhoneRemote.approveGuestPairing(context, pairing.id, minutes) }
                            guestApproving = false
                            if (accepted) {
                                pendingPairings = pendingPairings.filterNot { it.id == pairing.id }
                                pairedDevices = HayTvPhoneRemote.pairedDevices()
                                Toast.makeText(context, "Misafir kumandası süreli olarak onaylandı.", Toast.LENGTH_SHORT).show()
                            } else Toast.makeText(context, "Misafir oturumu onaylanamadı. QR süresini, ana profili veya HTTPS röle desteğini kontrol edin.", Toast.LENGTH_LONG).show()
                        }
                        return@TextButton
                    }
                    val scopes = buildSet {
                        if (allowRemote) add("remote")
                        if (allowScreen) add("screen")
                        if (allowApps) add("apps")
                        if (allowPlayer) add("player")
                        if (allowContent) add("content")
                        if (allowMedia) add("media")
                        if (allowNotifications) add("notifications")
                        if(allowNotificationRead&&!pairing.isRelay) add("notifications_read")
                        if(allowLayoutProposal&&!pairing.isRelay&&guestMinutes==0&&layoutOwner())add("layout_proposal")
                        if(allowMediaResume&&allowMedia&&!pairing.isRelay&&guestMinutes==0&&resumeOwner())add("media_resume")
                        if(allowBookControl&&allowRemote&&!pairing.isRelay&&guestMinutes==0&&bookControlOwner())add("book_control")
                    }
                    if (scopes.isEmpty()) {
                        HayTvPhoneRemote.rejectPairing(pairing.id)
                    } else {
                        HayTvPhoneRemote.approvePairing(pairing.id, scopes,context)
                    }
                    pendingPairings = pendingPairings.filterNot { it.id == pairing.id }
                }) { Text(if (guestApproving) "Onaylanıyor…" else if (guestMinutes>0) "Misafir olarak $guestMinutes dk bağlan" else "Seçilen izinlerle bağlan") }
            },
            dismissButton = {
                TextButton(onClick = {
                    HayTvPhoneRemote.rejectPairing(pairing.id)
                    pendingPairings = pendingPairings.filterNot { it.id == pairing.id }
                }) { Text("Reddet") }
            }
        )
    }
    }
}

/** Live connection status, not a simulated casting session. */
@Composable
private fun HayCastConnectionHero(theme: AppTheme, localReady: Boolean, relayReady: Boolean, deviceCount: Int) {
    val accent = homeFocus(theme)
    val shape = premiumControlShape(theme,18.dp)
    Column(Modifier.fillMaxWidth().background(hayalSurfaceBrush(theme),shape).border(1.dp,accent.copy(alpha=.60f),shape).padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
        Text("BAĞLANTI MERKEZİ",color=accent,fontSize=11.sp,fontWeight=FontWeight.Bold)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
            androidx.compose.foundation.Canvas(Modifier.weight(1f).height(92.dp)) {
                val w=size.width; val h=size.height
                if(w<1f||h<1f)return@Canvas
                val center=androidx.compose.ui.geometry.Offset(w*.5f,h*.5f)
                drawCircle(androidx.compose.ui.graphics.Brush.radialGradient(listOf(accent.copy(alpha=.28f),Color.Transparent),center,h*.75f),h*.75f,center)
                fun device(x:Float,y:Float,ww:Float,hh:Float) {
                    val pos=androidx.compose.ui.geometry.Offset(w*x,h*y)
                    val dimensions=androidx.compose.ui.geometry.Size(w*ww,h*hh)
                    drawRoundRect(Color(0xFF111C32),pos,dimensions,androidx.compose.ui.geometry.CornerRadius(h*.055f))
                    drawRoundRect(accent,pos,dimensions,androidx.compose.ui.geometry.CornerRadius(h*.055f),style=androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
                }
                device(.29f,.15f,.42f,.56f);device(.12f,.47f,.15f,.46f);device(.73f,.53f,.22f,.31f)
                drawLine(accent,androidx.compose.ui.geometry.Offset(w*.5f,h*.71f),androidx.compose.ui.geometry.Offset(w*.5f,h*.83f),2.dp.toPx())
                drawLine(accent,androidx.compose.ui.geometry.Offset(w*.40f,h*.83f),androidx.compose.ui.geometry.Offset(w*.60f,h*.83f),2.dp.toPx())
                drawLine(accent.copy(alpha=.6f),androidx.compose.ui.geometry.Offset(w*.27f,h*.59f),androidx.compose.ui.geometry.Offset(w*.29f,h*.48f),2.dp.toPx())
                drawLine(accent.copy(alpha=.6f),androidx.compose.ui.geometry.Offset(w*.71f,h*.48f),androidx.compose.ui.geometry.Offset(w*.73f,h*.63f),2.dp.toPx())
            }
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Text(if(localReady) "Bağlantıya hazır" else "Cihazını bağla",color=homeInk(theme),fontSize=20.sp,fontWeight=FontWeight.Bold)
                Text("Ekran yansıtma • medya paylaşımı • PWA kumanda",color=homeMuted(theme),fontSize=11.sp)
                Text("Yerel ağ: "+if(localReady)"Hazır" else "Kapalı",color=if(localReady)Color(0xFF7BCFA9) else homeMuted(theme),fontSize=12.sp)
                Text("HTTPS: "+if(relayReady)"Bağlı" else "Kapalı",color=if(relayReady)Color(0xFF7BCFA9) else homeMuted(theme),fontSize=12.sp)
                Text("$deviceCount eşleştirilmiş cihaz",color=homeMuted(theme),fontSize=11.sp)
            }
        }
    }
}

@Composable
private fun HayCastTransferPanel(context: Context, devices: List<HayCastPairedDevice>,onOpenMedia:(String)->Unit) {
    val theme = LocalTheme.current
    val scope = rememberCoroutineScope()
    val eligible = devices.filter { "media" in it.scopes }
    var selected by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("TV’den telefona dosya veya bağlantı gönder.") }
    var link by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }
    var files by remember { mutableStateOf(HayTvPhoneRemote.transferFiles()) }
    var fileCategory by remember{mutableStateOf<HayCastStorageCategory?>(null)}
    var photoRoom by remember{mutableStateOf(false)}
    var openFile by remember { mutableStateOf<File?>(null) }
    var deleteFile by remember { mutableStateOf<File?>(null) }
    var folderTargetId by remember { mutableStateOf<String?>(null) }
    var pendingFolderShare by remember { mutableStateOf<Pair<String,IptvEntry>?>(null) }
    val target = eligible.firstOrNull { it.id == selected }
    LaunchedEffect(eligible) { if (target == null) selected = eligible.firstOrNull()?.id.orEmpty() }
    LaunchedEffect(Unit) {
        while (true) {
            files = withContext(Dispatchers.IO) { HayTvPhoneRemote.transferFiles() }
            delay(1500)
        }
    }
    val sharePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && selected.isNotBlank() && job?.isActive != true) {
            val deviceId = selected
            job = scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        val resolver = context.contentResolver
                        val (name, size) = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                            require(cursor.moveToFirst() && !cursor.isNull(1)) { "Dosya boyutu belirlenemedi." }
                            cursor.getString(0) to cursor.getLong(1)
                        } ?: error("Dosya bilgisi okunamadı.")
                        val mime = resolver.getType(uri) ?: "application/octet-stream"
                        val ioContext = coroutineContext
                        resolver.openInputStream(uri)?.use { input ->
                            HayTvPhoneRemote.shareFileWithPhone(deviceId, name, mime, size, input) { sent, total ->
                                ioContext.ensureActive()
                                message = "$name • ${sent * 100 / total}%"
                            }
                        } ?: error("Dosya açılamadı.")
                    }
                    message = "${result.name.substringAfter('-')} seçili telefona hazır."
                } catch (error: kotlinx.coroutines.CancellationException) {
                    message = "Aktarım iptal edildi."
                    throw error
                } catch (error: Exception) { message = error.message ?: "Dosya aktarılamadı." }
                finally { job = null }
            }
        }
    }
    Column(
        Modifier.fillMaxWidth().background(hayalSurfaceBrush(theme), RoundedCornerShape(10.dp)).border(1.dp, hayalOutline(theme), RoundedCornerShape(10.dp)).artFrame(theme).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Text("HAYCAST • DOSYA VE İÇERİK PAYLAŞIMI", color = homeCardOutline(theme), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Text("Sadece seçili cihaz • Her dosya en fazla 512 MB. Film, müzik, resim, belge ve APK dosyaları özel alanda tutulur. Tanımadığınız dosyaları açmayın.", color = homeMuted(theme), fontSize = 12.sp)
        if (eligible.isEmpty()) Text("Önce telefona Medya aktarımı izni verin.", color = homeMuted(theme), fontSize = 12.sp)
        eligible.forEach { device ->
            OutlinedButton(enabled = job?.isActive != true, onClick = { selected = device.id }) {
                Text((if (selected == device.id) "✓ " else "") + device.deviceName + if (device.isRelay) " • HTTPS" else " • Yerel ağ")
            }
        }
        OutlinedButton(enabled = target != null && job?.isActive != true, onClick = { sharePicker.launch(arrayOf("video/*", "audio/*", "image/*", "application/pdf", "text/*", "application/vnd.android.package-archive", "application/msword", "application/vnd.ms-excel", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/vnd.openxmlformats-officedocument.presentationml.presentation", "application/octet-stream")) }) {
            Text("TV’den dosya seç ve paylaş")
        }
        OutlinedButton(enabled=target!=null&&!target.isRelay&&HayTvPhoneRemote.localFolderTransferAllowed(context,target.id)&&job?.isActive!=true,onClick={
            val current=target
            if(current!=null&&HayTvPhoneRemote.localFolderTransferAllowed(context,current.id))folderTargetId=current.id
        }){Text("İzinli yerel medya klasöründen paylaş")}
        if (job?.isActive == true) OutlinedButton(onClick = { job?.cancel() }) { Text("Aktarımı iptal et") }
        OutlinedTextField(value = link, onValueChange = { if (it.length <= 2048) link = it }, label = { Text("HTTP(S) bağlantısı") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedButton(enabled = target != null && link.isNotBlank() && job?.isActive != true, onClick = {
            val deviceId = selected; val raw = link
            job = scope.launch {
                try {
                    withContext(Dispatchers.IO) { HayTvPhoneRemote.shareLinkWithPhone(deviceId, raw) }
                    message = "Bağlantı seçili telefona hazır."; link = ""
                } catch (error: Exception) { message = error.message ?: "Bağlantı gönderilemedi." }
                finally { job = null }
            }
        }) { Text("Bağlantıyı paylaş") }
        Text(message, color = homeInk(theme), fontSize = 12.sp)
        Text("TV AKTARIM DEPOSU", color = homeCardOutline(theme), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        if(AdvancedPrefs.get(context).profile==HayalProfile.MAIN)GlassButton("Fotoğraf odası • Sunum",Icons.Rounded.Image,Modifier.fillMaxWidth()){
            if(AdvancedPrefs.get(context).profile==HayalProfile.MAIN)photoRoom=true
        }
        if (files.isEmpty()) Text("Aktarım deposu boş.", color = homeMuted(theme), fontSize = 12.sp)
        Text("Dosya türüne göre",color=homeInk(theme),fontSize=12.sp,fontWeight=FontWeight.SemiBold)
        val fileGroups=files.groupBy{HayCastStorageCategory.of(it.name)}
        val options=listOf<HayCastStorageCategory?>(null)+HayCastStorageCategory.entries.filter{it in fileGroups}
        options.chunked(3).forEach{row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
            row.forEach{category->GlassButton((category?.label?:"Tümü")+" ("+(category?.let{fileGroups[it]?.size?:0}?:files.size)+")",Icons.Rounded.Folder,Modifier.weight(1f),selected=fileCategory==category){fileCategory=category}}
            repeat(3-row.size){Spacer(Modifier.weight(1f))}
        }}
        val visibleFiles=if(fileCategory==null)files else fileGroups[fileCategory].orEmpty()
        if(files.isNotEmpty()&&visibleFiles.isEmpty())Text("Bu kategoride dosya kalmadı.",color=homeMuted(theme),fontSize=12.sp)
        visibleFiles.forEach { file ->
            Column(Modifier.fillMaxWidth().border(1.dp, hayalOutline(theme), RoundedCornerShape(8.dp)).padding(8.dp)) {
                Text(file.name.substringAfter('-') + " • " + HayCastStorageCategory.of(file.name).label + " • " + (file.length() / 1024) + " KB", color = homeInk(theme), fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { openFile = file }) { Text(if (file.extension.equals("apk", true)) "APK’yı incele / kur" else "Aç") }
                    TextButton(onClick = { deleteFile = file }) { Text("Sil") }
                    TextButton(enabled = target != null && job?.isActive != true, onClick = {
                        val deviceId = selected
                        job = scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    val ioContext = coroutineContext
                                    val detail=HayTvPhoneRemote.transferDetails(file.name)?:error("Dosya artık aktarım deposunda değil.")
                                    detail.file.inputStream().use { input ->
                                        HayTvPhoneRemote.shareFileWithPhone(deviceId, detail.name, detail.mime, detail.bytes, input) { sent, total ->
                                            ioContext.ensureActive()
                                            message = "Paylaşılıyor • ${sent * 100 / total}%"
                                        }
                                    }
                                }
                                message = "Dosya seçili telefona hazır."
                            } catch (error: kotlinx.coroutines.CancellationException) { message = "Aktarım iptal edildi."; throw error }
                            catch (error: Exception) { message = error.message ?: "Paylaşım başarısız." }
                            finally { job = null }
                        }
                    }) { Text("Telefona paylaş") }
                }
            }
        }
    }
    folderTargetId?.let{deviceId->
        if(selected==deviceId&&job?.isActive!=true&&HayTvPhoneRemote.localFolderTransferAllowed(context,deviceId)){
            HayTvLocalMediaBrowser(onDismiss={folderTargetId=null},onOpen={entry->
                folderTargetId=null
                if(selected==deviceId&&HayTvPhoneRemote.localFolderTransferAllowed(context,deviceId))
                    pendingFolderShare=deviceId to entry
                else message="Hedef cihaz veya izin değişti."
            },actionLabel="Dosyayı seç",dialogTitle="HayCast • İzinli yerel medya")
        }else LaunchedEffect(deviceId){folderTargetId=null}
    }
    pendingFolderShare?.let{(deviceId,entry)->
        val confirmedDevice=eligible.firstOrNull{it.id==deviceId&&!it.isRelay}
        if(confirmedDevice==null||selected!=deviceId||!HayTvPhoneRemote.localFolderTransferAllowed(context,deviceId)){
            LaunchedEffect(deviceId){pendingFolderShare=null;message="Hedef cihaz veya izin değişti."}
        }else{
            HayalDialogFocusGuard("haycast_local_folder_share_review")
            AlertDialog(onDismissRequest={pendingFolderShare=null},title={Text("Yerel dosyayı paylaş")},
                text={Text("“${entry.name}” seçili “${confirmedDevice.deviceName}” cihazına aktarım deposundan sunulacak. Yalnız bu dosya gönderilir; klasör içeriği veya dosya yolu paylaşılmaz.")},
                confirmButton={TextButton(enabled=job?.isActive!=true,onClick={
                    pendingFolderShare=null
                    if(selected!=deviceId||!HayTvPhoneRemote.localFolderTransferAllowed(context,deviceId))message="Cihaz veya izin değişti."
                    else job=scope.launch {
                        try{
                            val result=withContext(Dispatchers.IO){
                                require(verifyHayTvLocalMedia(context,entry)&&HayTvPhoneRemote.localFolderTransferAllowed(context,deviceId)){"Dosya veya cihaz izni değişti."}
                                val uri=android.net.Uri.parse(entry.streamUrl)
                                val resolver=context.contentResolver
                                val metadata=resolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE),null,null,null)?.use{cursor->
                                    require(cursor.moveToFirst()&&!cursor.isNull(1)){"Dosya boyutu belirlenemedi."}
                                    HayTvLocalMediaPolicy.displayName(cursor.getString(0).orEmpty()) to cursor.getLong(1)
                                }?:error("Dosya bilgileri okunamadı.")
                                require(metadata.first==entry.name&&metadata.second in 1L..HayCastFileTransferStore.DEFAULT_MAX_FILE_BYTES){"Dosya değişti veya boyut sınırı dışında."}
                                val mime=resolver.getType(uri)?.takeIf{it.isNotBlank()}?:"application/octet-stream"
                                val ioContext=coroutineContext
                                require(HayTvPhoneRemote.localFolderTransferAllowed(context,deviceId)&&mayPlayHayTvLocalMedia(context,entry)){"İzin sona erdi."}
                                resolver.openInputStream(uri)?.use{input->
                                    HayTvPhoneRemote.shareFileWithPhone(deviceId,metadata.first,mime,metadata.second,input){sent,total->
                                        ioContext.ensureActive()
                                        require(HayTvPhoneRemote.localFolderTransferAllowed(context,deviceId)&&mayPlayHayTvLocalMedia(context,entry)){"Cihaz veya dosya izni sona erdi."}
                                        message="Paylaşılıyor • ${sent*100/total}%"
                                    }
                                }?:error("Dosya okunamadı.")
                            }
                            message="${result.name.substringAfter('-')} seçili telefona hazır."
                        }catch(error:kotlinx.coroutines.CancellationException){message="Aktarım iptal edildi.";throw error}
                        catch(_:Exception){message="Dosya paylaşılamadı. Tür, boyut ve cihaz izinlerini kontrol edin."}
                        finally{job=null}
                    }
                }){Text("Paylaş")}},dismissButton={TextButton(onClick={pendingFolderShare=null}){Text("Vazgeç")}})
        }
    }
    if(photoRoom)HayCastPhotoRoomDialog(files,onDismiss={photoRoom=false})
    openFile?.let { file ->
        val details=remember(file.name){HayTvPhoneRemote.transferDetails(file.name)}
        val apk = file.extension.equals("apk", true)
        val category=HayCastStorageCategory.of(file.name)
        val playerAvailable=HayalSections.enabled(context,"player")
        val bookAvailable=HayalSections.enabled(context,"book")
        val directOwner=AdvancedPrefs.get(context).profile==HayalProfile.MAIN
        val directPlayer=directOwner&&playerAvailable&&category in setOf(HayCastStorageCategory.VIDEO,HayCastStorageCategory.AUDIO,HayCastStorageCategory.IMAGE)
        val directBook=directOwner&&bookAvailable&&file.extension.equals("pdf",true)
        fun currentFile():HayCastFileTransferStore.FileDetails{
            val current=HayTvPhoneRemote.transferDetails(file.name)?:error("Dosya artık aktarım deposunda değil.")
            require(details!=null&&current.file==details.file&&current.file.length()==details.bytes){"Dosya değişti; yeniden seç."}
            return current
        }
        HayalDialogFocusGuard("haycast_transfer_review")
        AlertDialog(onDismissRequest = { openFile = null }, title = { Text(if (apk) "APK güvenlik onayı" else "Dosya bilgileri") },
            text = { Column(Modifier.heightIn(max=320.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(7.dp)){
                if(details==null)Text("Dosya artık bulunmuyor. Listeyi yenile.")
                else{
                    Text(details.name,fontWeight=FontWeight.Bold)
                    Text(category.label+" • "+android.text.format.Formatter.formatFileSize(context,details.bytes)+" • "+details.direction,fontSize=12.sp)
                    Text("Tür: "+details.mime,fontSize=11.sp)
                    if(details.completedAt>0)Text(java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT).format(java.util.Date(details.completedAt)),fontSize=11.sp)
                    Text(if(details.verifiedSha256!=null)"Aktarımda SHA-256 doğrulandı; bu bir güvenlik taraması değildir."else"Aktarımda kayıtlı SHA-256 doğrulama bilgisi yok.",fontSize=12.sp)
                    details.verifiedSha256?.let{Text(it,fontSize=10.sp)}
                    if(apk)Text("Yalnızca kaynağına güvendiğiniz APK’yı açın. Android izin ve Package Installer onayı gerektirir; otomatik kurulum yapılmaz.",fontSize=13.sp)
                    else if(category==HayCastStorageCategory.LINK)Text("Tarayıcıya geçilir. Yalnızca güvendiğiniz bağlantıları açın.",fontSize=12.sp)
                    if(directPlayer||directBook)GlassButton(if(directPlayer)"HayPlayer içinde aç"else"HayBook içinde aç",Icons.Rounded.PlayArrow,Modifier.fillMaxWidth()){
                        openFile=null
                        runCatching{
                            val current=currentFile()
                            require(AdvancedPrefs.get(context).profile==HayalProfile.MAIN){"Ana profil gerekli."}
                            if(directPlayer)require(HayalSections.enabled(context,"player")){"HayPlayer kapalı."}
                            if(directBook)require(HayalSections.enabled(context,"book")){"HayBook kapalı."}
                            val uri=FileProvider.getUriForFile(context,context.packageName+".haycastfiles",current.file)
                            onOpenMedia(uri.toString())
                        }.onFailure{message=it.message?:"Dosya açılamadı."}
                    }
                }
            } },
            confirmButton = { TextButton(enabled=details!=null,onClick = {
                openFile = null
                runCatching {
                    val current=currentFile()
                    val selectedFile=current.file
                    if (apk && Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
                        context.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:" + context.packageName)))
                        message = "İzin verildikten sonra APK’yı tekrar seçin."
                    } else if (selectedFile.extension.equals("url", true)) {
                        require(selectedFile.length() in 1..2048)
                        val url = java.net.URI(selectedFile.readText().trim())
                        require(url.scheme in listOf("http", "https") && url.host != null && url.userInfo == null)
                        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url.toASCIIString())))
                    } else {
                        val uri = FileProvider.getUriForFile(context, context.packageName + ".haycastfiles", selectedFile)
                        val mime = if (apk) "application/vnd.android.package-archive" else android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(selectedFile.extension.lowercase()) ?: "application/octet-stream"
                        context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                    }
                }.onFailure { message = it.message ?: "Dosya açılamadı." }
            }) { Text(if(apk)"Android kurulum onayına geç"else"Dış uygulamada aç") } },
            dismissButton = { TextButton(onClick = { openFile = null }) { Text("Vazgeç") } })
    }
    deleteFile?.let { file ->
        AlertDialog(onDismissRequest = { deleteFile = null }, title = { Text("Dosya silinsin mi?") },
            text = { Text(file.name.substringAfter('-')) }, confirmButton = { TextButton(onClick = {
                deleteFile = null
                scope.launch {
                    val removed=withContext(Dispatchers.IO) { HayTvPhoneRemote.deleteReceivedMediaFile(file.name) }
                    message=if(removed)"Dosya silindi."else"Dosya bulunamadı veya silinemedi."
                    files = HayTvPhoneRemote.transferFiles()
                }
            }) { Text("Sil") } }, dismissButton = { TextButton(onClick = { deleteFile = null }) { Text("Vazgeç") } })
    }
}

class HayCastTransferFileProvider : FileProvider()

/** Independent opt-in: never silently upgrades the count-only notification scope. */
@Composable private fun NotificationReadGrantRow(checked:Boolean,onToggle:(Boolean)->Unit){
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp).toggleable(value=checked,role=Role.Checkbox,onValueChange=onToggle).padding(horizontal=4.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Checkbox(checked=checked,onCheckedChange=null)
        Column(Modifier.weight(1f)){
            Text("Bildirim okundu durumunu yönet · ayrı izin",fontSize=12.sp)
            Text("Yerel ağda yalnız geçici kimlik ve okundu bilgisi paylaşılır. İzinli cihaz bu durumu TV'de açıkça değiştirebilir; içerik, uygulama adı veya mesaj paylaşılmaz. Güvenilen özel ağda kullanın.",fontSize=10.sp)
        }
    }
}

@Composable
private fun LayoutProposalGrantRow(checked:Boolean,onToggle:(Boolean)->Unit){
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp).toggleable(value=checked,role=Role.Checkbox,onValueChange=onToggle).padding(horizontal=4.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Checkbox(checked=checked,onCheckedChange=null)
        Column(Modifier.weight(1f)){
            Text("Ana ekran yerleşim önerisi · ayrı yerel izin",fontSize=12.sp)
            Text("Telefon yalnız sabit bölüm ve boyut önerisi gönderir. Hiçbir ayar telefondan uygulanamaz; TV sahibi önizler ve fiziksel olarak onaylar.",fontSize=10.sp)
        }
    }
}

@Composable
private fun MediaResumeGrantRow(checked:Boolean,onToggle:(Boolean)->Unit){
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp).toggleable(value=checked,role=Role.Checkbox,onValueChange=onToggle).padding(horizontal=4.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Checkbox(checked=checked,onCheckedChange=null)
        Column(Modifier.weight(1f)){
            Text("Yerel medya devam konumu · ayrı izin",fontSize=12.sp)
            Text("Yalnız iki cihazda aynı dosya SHA-256 ile doğrulanır. Telefon konum önerir; TV sahibi Player'da onaylamadan video başlatılmaz veya konum değiştirilmez. Player devam özelliğini TV'de ayrıca açın.",fontSize=10.sp)
        }
    }
}

/** Fixed navigation hint only; preserves the already-issued invitation and fragment. */
private fun albumPairingUrl(raw:String):String=runCatching{
    if(raw.isBlank())return ""
    val uri=android.net.Uri.parse(raw)
    if(uri.scheme !in setOf("http","https")||uri.host.isNullOrBlank())return ""
    uri.buildUpon().appendQueryParameter("mode","album").build().toString()
}.getOrDefault("")


@Composable
private fun BookControlGrantRow(checked:Boolean,onToggle:(Boolean)->Unit){
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp).toggleable(value=checked,role=Role.Checkbox,onValueChange=onToggle).padding(horizontal=4.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Checkbox(checked=checked,onCheckedChange=null)
        Column(Modifier.weight(1f)){
            Text("HayBook PDF sunumu · ayrı yerel izin",fontSize=12.sp)
            Text("Yalnız TV'de açık PDF okuyucu: sayfa, yakınlaştırma ve geçici lazer işaretçisi. Kitap metni, dosya yolu ve görüntü telefona gönderilmez.",fontSize=10.sp)
        }
    }
}
