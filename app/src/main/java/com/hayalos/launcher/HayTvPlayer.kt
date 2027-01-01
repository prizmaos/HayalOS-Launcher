@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])
@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.hayalos.launcher

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.app.PictureInPictureParams
import android.util.Rational
import android.util.TypedValue
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.focusable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Metadata
import androidx.media3.extractor.metadata.icy.IcyInfo
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.common.Timeline
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.io.File
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer

// UI-only theme colors; video surface and playback state are independent.
private val HayPurple: Color
    @Composable get() = homeFocus(LocalTheme.current)
private val HayPurpleBright: Color
    @Composable get() = when (LocalTheme.current.id) { "gold-parchment" -> Color(0xFFEBC88B); "watercolor" -> Color(0xFFBDDDE8); else -> homeFocus(LocalTheme.current) }
private val HayPanel: Color
    @Composable get() = hayalSurface(LocalTheme.current, video = true)
private val HayLine: Color
    @Composable get() = hayalOutline(LocalTheme.current)
private val HayTextMuted = Color(0xFFD0D1DA)

internal fun applyHayTvSubtitleAppearance(view: androidx.media3.ui.SubtitleView, textSize: Float, textColor: Int,
                                         appearance: HayTvSubtitleAppearance) {
    view.setApplyEmbeddedStyles(false)
    view.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, textSize)
    view.setBottomPaddingFraction(appearance.bottomFraction)
    val edge = when (appearance.edge) {
        "shadow" -> CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW
        "none" -> CaptionStyleCompat.EDGE_TYPE_NONE
        else -> CaptionStyleCompat.EDGE_TYPE_OUTLINE
    }
    val font = when (appearance.font) {
        "bold" -> android.graphics.Typeface.DEFAULT_BOLD
        "mono" -> android.graphics.Typeface.MONOSPACE
        else -> null
    }
    view.setStyle(CaptionStyleCompat(textColor, appearance.backgroundArgb, android.graphics.Color.TRANSPARENT,
        edge, android.graphics.Color.BLACK, font))
}

internal fun Modifier.hideHayTvKeyboardOnFocus(isTelevision: Boolean, keyboardController: SoftwareKeyboardController?): Modifier =
    onFocusChanged { if (isTelevision && it.isFocused) keyboardController?.hide() }

private data class HayCategory(val title: String, val icon: ImageVector, val count: Int = 0, val accent: Color = Color(0xFF72C9FF), val filterKey: String = title)
private data class HayTvTrackChoice(val groupIndex: Int, val trackIndex: Int, val label: String, val mediaGroup: androidx.media3.common.TrackGroup? = null, val channels:Int=-1, val format:androidx.media3.common.Format?=null,val videoCap:HayTvVideoRangePolicy.Size?=null)

private fun hayVideoRange(format:androidx.media3.common.Format):HayTvVideoRangePolicy.Range=HayTvVideoRangePolicy.range(
    format.sampleMimeType=="video/dolby-vision",when(format.colorInfo?.colorTransfer){
        C.COLOR_TRANSFER_ST2084->HayTvVideoRangePolicy.Transfer.PQ
        C.COLOR_TRANSFER_HLG->HayTvVideoRangePolicy.Transfer.HLG
        C.COLOR_TRANSFER_SDR->HayTvVideoRangePolicy.Transfer.SDR
        else->HayTvVideoRangePolicy.Transfer.UNKNOWN
    })

private fun hayTranslateCategoryTitle(raw: String): String {
    val key = raw.trim().lowercase(Locale("tr", "TR"))
    return when (key) {
        "all", "everything", "tümü" -> "Tümü"
        "favorites", "favourites", "favorite", "favoriler" -> "Favoriler"
        "news", "haber", "haberler" -> "Haber"
        "sports", "sport", "spor" -> "Spor"
        "movies", "movie", "film", "films", "cinema" -> "Film"
        "series", "tv series", "shows", "dizi" -> "Dizi"
        "documentary", "documentaries", "belgesel" -> "Belgesel"
        "kids", "children", "child", "çocuk" -> "Çocuk"
        "music", "müzik", "muzik" -> "Müzik"
        "local", "regional", "yerel" -> "Yerel"
        "economy", "business", "finance", "ekonomi" -> "Ekonomi"
        "world", "international", "dünya" -> "Dünya"
        "entertainment", "variety", "eğlence" -> "Eğlence"
        "radio", "radyo" -> "Radyo"
        "education", "educational", "eğitim" -> "Eğitim"
        "general", "national", "ulusal" -> "Ulusal"
        else -> raw.trim().replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale("tr", "TR")) else it.toString() }
    }
}

internal fun hayEpgChannelMatches(program: IptvProgram, entry: IptvEntry): Boolean {
    if (program.sourceId.isNotBlank() && entry.sourceId.isNotBlank() &&
        !program.sourceId.equals(entry.sourceId, true)) return false
    val programId = program.channelId.trim()
    if (programId.isBlank()) return false
    if (entry.epgId.isNotBlank() && programId.equals(entry.epgId.trim(), true)) return true
    if (programId.equals(entry.id.trim(), true)) return true
    fun normalize(value: String): String = value.lowercase(Locale.ROOT)
        .filter { it.isLetterOrDigit() }
    val normalizedProgram = normalize(programId)
    val normalizedName = normalize(entry.name)
    return normalizedProgram.isNotBlank() && normalizedProgram == normalizedName
}

private fun hayIsRadioEntry(entry: IptvEntry): Boolean = hayRadioKind(entry.kind,entry.group,entry.sourceId,url=entry.streamUrl)

private fun hayIsImageStream(context: android.content.Context, raw: String): Boolean {
    if (raw.isBlank()) return false
    val mime = runCatching { context.contentResolver.getType(android.net.Uri.parse(raw)) }.getOrNull().orEmpty()
    if (mime.startsWith("image/", true)) return true
    val path = runCatching { android.net.Uri.parse(raw).lastPathSegment.orEmpty().substringBefore('?').lowercase(Locale.ROOT) }.getOrDefault("")
    return listOf(".jpg", ".jpeg", ".png", ".webp", ".gif", ".bmp").any(path::endsWith)
}


private fun hayCategoryAccent(title: String): Color = when (title) {
    "Tümü" -> Color(0xFF42C7F5)
    "Favoriler", "Favori TV", "Favori Radyo" -> Color(0xFFFFC857)
    "Ulusal" -> Color(0xFF39D6A5)
    "Haber" -> Color(0xFFFF6B6B)
    "Spor" -> Color(0xFF58A6FF)
    "Film" -> Color(0xFFB58CFF)
    "Dizi" -> Color(0xFFFF8AC7)
    "Belgesel" -> Color(0xFF66D9C2)
    "Çocuk" -> Color(0xFFFFB86B)
    "Müzik" -> Color(0xFFD68CFF)
    "Yerel" -> Color(0xFF8BD17C)
    "Ekonomi" -> Color(0xFF7BC8FF)
    "Dünya" -> Color(0xFF80CBC4)
    "Eğlence" -> Color(0xFFFF9F68)
    "Radyo" -> Color(0xFFE0A8FF)
    "Eğitim" -> Color(0xFFA5D6A7)
    "Diğer" -> Color(0xFFB0BEC5)
    else -> Color(0xFFB7A0FF)
}

private fun hayCategoryIcon(title: String, mode: String): ImageVector {
    val key = title.lowercase(Locale("tr", "TR"))
    return when {
        key == "tümü" -> Icons.Rounded.GridView
        key == "favoriler" -> Icons.Rounded.Star
        key == "favori tv" -> Icons.Rounded.Tv
        key == "favori radyo" -> Icons.Rounded.Radio
        key == "ulusal" -> Icons.Rounded.Public
        key == "spor" -> Icons.Rounded.Sports
        key == "film" -> Icons.Rounded.Movie
        key == "dizi" -> Icons.Rounded.Theaters
        key == "belgesel" -> Icons.Rounded.Explore
        key == "haber" -> Icons.Rounded.Newspaper
        key == "ekonomi" -> Icons.Rounded.TrendingUp
        key == "dünya" || key == "dunya" -> Icons.Rounded.Public
        key == "eğlence" || key == "eglence" -> Icons.Rounded.EmojiEmotions
        key == "radyo" -> Icons.Rounded.Radio
        key == "eğitim" || key == "egitim" -> Icons.Rounded.School
        key == "diğer" -> Icons.Rounded.Category
        key == "çocuk" || key == "cocuk" -> Icons.Rounded.ChildCare
        key == "müzik" || key == "muzik" -> Icons.Rounded.MusicNote
        key == "yerel" -> Icons.Rounded.Place
        key.startsWith("sezon") -> Icons.Rounded.DateRange
        mode == "live" -> Icons.Rounded.LiveTv
        mode == "movie" -> Icons.Rounded.Movie
        else -> Icons.Rounded.Theaters
    }
}

object HayTvRemoteActionBus {
    @Volatile var capturingKey: Boolean = false
    private val actionFlow = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 16)
    val actions = actionFlow

    fun dispatch(action: String) {
        actionFlow.tryEmit(action)
    }
}

// One state holder per player composition. Keyed entry state stays in the
// composition so changing channels still resets recording, archive and subtitle state.
private class HayTvPlayerSession(
    val context: android.content.Context,
    initialCatalog: List<IptvEntry>?,
    initialSources: List<IptvSource>?,
    val historyProfile: String
) {
    val playerRootFocusRequester = FocusRequester()

    val topSourceFocusRequester = FocusRequester()
    val epgCloseFocusRequester = FocusRequester()
    var remoteNavigationPulse by mutableIntStateOf(0)
    val consumedPlaybackKeys = mutableSetOf<Int>()
    val channelEntryFocusRequester = FocusRequester()
    val adaptiveBrowseFocus = FocusRequester()
    val adaptiveTrayHeaderFocus = FocusRequester()
    val adaptiveToolsFocus = FocusRequester()
    val toolsFirstFocusRequester = FocusRequester()
    val libraryFirstFocusRequester = FocusRequester()
    val sourceListFocusRequester = FocusRequester()
    val sourceFormFocusRequester = FocusRequester()
    val prefs = context.getSharedPreferences("haytv_player", android.content.Context.MODE_PRIVATE)
    var bufferProfile by mutableStateOf(IptvPreferences.bufferProfile(context))
    val initialBufferProfile = bufferProfile
    var autoRecover by mutableStateOf(IptvPreferences.autoReconnect(context))

    var allEntries by mutableStateOf(initialCatalog.orEmpty())
    var channels by mutableStateOf<List<IptvEntry>>(emptyList())
    var channelIndex by mutableIntStateOf(0)
    var remotePendingEntry by mutableStateOf<IptvEntry?>(null)
    var remotePendingEntryKey by mutableStateOf("")
    var mediaMode by mutableStateOf("live")
    var selectedSeries by mutableStateOf<IptvEntry?>(null)
    var category by mutableStateOf("Tümü")
    var favorites by mutableStateOf(IptvVault.favorites(context))
    var favoriteOrderKeys by mutableStateOf(IptvVault.favoriteOrder(context))
    var hiddenCategories by mutableStateOf(prefs.getStringSet("hidden_categories", emptySet()).orEmpty().toSet())
    var categoryPins by mutableStateOf(prefs.getString("category_pins_v1", "").orEmpty())
    val categoryMemory = HayTvCategoryMemory()
    var rememberCatalogCategory by mutableStateOf(prefs.getBoolean("remember_catalog_category", false))
    var startWithFavorites by mutableStateOf(prefs.getBoolean("start_with_favorites", false))
    var sortCatalogAz by mutableStateOf(IptvPreferences.sortAz(context))
    var sleepTimerMinutes by mutableIntStateOf(0)
    var radioScreenOff by mutableStateOf(prefs.getBoolean("radio_screen_off", false))
    var sources by mutableStateOf(initialSources ?: (HAYALOS_BUILTIN_IPTV_SOURCES + HAYALOS_OPEN_FILMS + IptvVault.load(context)))

    var activeSourceId by mutableStateOf("")
    var epgSnapshot by mutableStateOf<Pair<Any, HayTvGuideReport>?>(null)
    var epgMappingRevision by mutableIntStateOf(0)
    val epgCache = linkedMapOf<IptvSource, Triple<Long, String, HayTvGuideReport>>()
    var epgRefreshSignal by mutableIntStateOf(0)
    var epgLoading by mutableStateOf(false)
    var epgError by mutableStateOf("")
    var loading by mutableStateOf(false)
    var startupRemaining by mutableIntStateOf(0)
    var controlsHideSeconds by mutableIntStateOf(prefs.getInt("controls_hide_seconds", 8).coerceIn(0, 60))
    var manualSelectionGeneration by mutableIntStateOf(0)
    var browseFocusSignal by mutableIntStateOf(0)
    var categoryDialog by mutableStateOf(false)
    var categorySearchText by mutableStateOf("")
    var sourceError by mutableStateOf("")
    var playbackError by mutableStateOf("")

    var playbackStatsDialog by mutableStateOf(false)
    var recordingsDialog by mutableStateOf(false)
    var recordVodDialog by mutableStateOf(false)
    var recordExportIds by mutableStateOf<Set<String>>(emptySet())
    var recordExportRunning by mutableStateOf(false)
    var recordDeletionRunning by mutableStateOf(false)
    var recordExportStatus by mutableStateOf("")
    var driveSelectionBusy by mutableStateOf(false)
    var driveUploadStatuses by mutableStateOf<Map<String,String>>(emptyMap())
    var recordPlanDialog by mutableStateOf(false)
    var backgroundRecordPlan by mutableStateOf(true)
    var scheduleRights by mutableStateOf(false)
    var scheduleStatus by mutableStateOf(HayTvScheduledRecording.status(context))
    var recordDuration by mutableIntStateOf(HayTvRecordingStartPolicy.MANUAL_LIMIT_MINUTES)
    var recordPlanMode by mutableStateOf("Hızlı")
    var recordTargetMode by mutableStateOf("Cihaz")
    var recordTargetUri by mutableStateOf("")
    var webDavDraftTarget by mutableStateOf("")
    var recordTargetError by mutableStateOf("")
    var recordPlanDate by mutableStateOf("")
    var recordPlans by mutableStateOf(HayTvScheduledRecording.plans(context))
    var recordStartText by mutableStateOf("")
    var recordEndText by mutableStateOf("")
    var recordPlanProgram by mutableStateOf<IptvProgram?>(null)
    var recordPlanError by mutableStateOf("")
    val recordOverlayFocus = FocusRequester()
    val recordListFocus = FocusRequester()
    val recordDeleteFocus = FocusRequester()
    var recordFocusPulse by mutableIntStateOf(0)
    var recordings by mutableStateOf<List<HayTvRecording>>(emptyList())
    var incompleteRecordings by mutableIntStateOf(0)
    var recordingDelete by mutableStateOf<HayTvRecording?>(null)
    var recordingRevision by mutableIntStateOf(0)

    var playbackStats by mutableStateOf("")
    var playbackErrorCode by mutableStateOf("")
    var seekSeconds by mutableIntStateOf(prefs.getInt("seek_seconds", 10).coerceIn(5, 60))
    var trackDialogType by mutableIntStateOf(C.TRACK_TYPE_UNKNOWN)
    var trackDialogMediaTag by mutableStateOf<Any?>(null)
    var trackDialogTitle by mutableStateOf("")
    var trackChoices by mutableStateOf<List<HayTvTrackChoice>>(emptyList())
    var highestVideoQuality by mutableStateOf(prefs.getBoolean("quality_highest",false))
    var reconnectAttempts by mutableIntStateOf(0)
    var reconnectJob by mutableStateOf<kotlinx.coroutines.Job?>(null)
    var autoPlayNewContent by mutableStateOf(IptvPreferences.autoPlay(context))
    var autoNextEpisode by mutableStateOf(IptvPreferences.autoNext(context))
    var resumeEnabled by mutableStateOf(prefs.getBoolean("resume_enabled",true))
    var playbackRequested by mutableStateOf(autoPlayNewContent)

    var sourceDialog by mutableStateOf(false)
    var sourceCenterVisible by mutableStateOf(false)
    var sourceCenterStartSection by mutableStateOf("Kaynaklar")

    var sourceCenterLoading by mutableStateOf(false)
    var sourceCenterError by mutableStateOf("")
    var editingSourceId by mutableStateOf("")
    var sourceName by mutableStateOf("HayTv Kaynağı")
    var deleteSourceId by mutableStateOf("")
    var lastDeletedSource by mutableStateOf<Pair<IptvSource, List<IptvEntry>>?>(null)
    var sourceListDialog by mutableStateOf(false)
    var searchDialog by mutableStateOf(false)
    var epgDialog by mutableStateOf(false)
    var fullGuideDialog by mutableStateOf(false)
    var favoriteMosaicDialog by mutableStateOf(false)
    var epgReminderListDialog by mutableStateOf(false)
    var epgReminderSelection by mutableStateOf<Pair<IptvEntry, IptvProgram>?>(null)
    var fullGuideSearch by mutableStateOf("")
    var guideDayOffset by mutableIntStateOf(0)
    var guideSearch by mutableStateOf("")
    var guideStatusFilter by mutableStateOf(HayTvGuideStatus.ALL)
    var guideGenre by mutableStateOf("")
    var settingsDialog by mutableStateOf(false)
    var backupDialog by mutableStateOf(false)
    var multiViewDialog by mutableStateOf(false)
    var keyCaptureAction by mutableStateOf<String?>(null)
    var remotePressMode by mutableStateOf("short")

    var remoteProfile by mutableStateOf(prefs.getString("remote_active_profile", "tv").orEmpty().takeIf { it in listOf("tv", "box", "universal", "gamepad") } ?: "tv")
    var remoteLongMs by mutableStateOf(prefs.getInt("remote_long_ms", 550).coerceIn(350, 1200))
    var remoteDoubleMs by mutableStateOf(prefs.getInt("remote_double_ms", 300).coerceIn(200, 600))
    var remoteAutoDetect by mutableStateOf(prefs.getBoolean("remote_auto_detect", false))
    var remoteJoystickEnabled by mutableStateOf(prefs.getBoolean("remote_joystick_enabled", true))
    var remoteJoystickThreshold by mutableStateOf(prefs.getFloat("remote_joystick_threshold", .60f).coerceIn(.40f, .85f))
    var remoteBackupStatus by mutableStateOf("")
    var remoteResetConfirm by mutableStateOf(false)
    var remoteTestMode by mutableStateOf(false)
    var remoteTestResult by mutableStateOf("Henüz tuşa basılmadı.")
    val remotePendingTaps = mutableMapOf<Int, kotlinx.coroutines.Job>()
    val remoteHandledLong = mutableSetOf<Int>()
    val remoteActiveKeys = mutableSetOf<Int>()
    var capturedRemoteKeyCode by mutableIntStateOf(-1)
    var remoteKeyMappings by mutableStateOf<Map<String, Int>>(runCatching {
        prefs.getString("remote_key_mappings", "").orEmpty().split(";")
            .mapNotNull { part ->
                val pair = part.split(":", limit = 2)
                val action = pair.getOrNull(0)?.takeIf { it.isNotBlank() }
                val code = pair.getOrNull(1)?.toIntOrNull()
                if (action != null && code != null && code > 0) action to code else null
            }
            .distinctBy { (key, code) -> key.substringBefore("/", "short") to code }
            .toMap()
    }.getOrDefault(emptyMap()))

    var captionDialog by mutableStateOf(false)
    var castDialog by mutableStateOf(false)
    var captionEnabled by mutableStateOf(false)
    var captionPermissionGranted by mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    var captionTarget by mutableStateOf("en")
    var captionStatus by mutableStateOf("")
    var captionPartial by mutableStateOf("")
    var captionOriginal by mutableStateOf("")
    var captionTranslated by mutableStateOf("")
    var resumeAfterMultiView by mutableStateOf(false)
    var backupPassphrase by mutableStateOf("")
    var backupStatus by mutableStateOf("")
    var infoDialog by mutableStateOf(false)
    var historyDialog by mutableStateOf(false)
    var quickZapDialog by mutableStateOf(false)
    var sceneBookmarkScope by mutableStateOf<HayTvSceneBookmarkPolicy.Scope?>(null)
    var libraryDialog by mutableStateOf(false)
    var localMediaBrowserOpen by mutableStateOf(false)
    var watchCollectionsOpen by mutableStateOf(false)
    var playQueueDialog by mutableStateOf(false)
    var discoveryDialog by mutableStateOf(false)

    var receivedMediaFiles by mutableStateOf<List<File>>(emptyList())
    var receivedMediaFilter by mutableStateOf("Tümü")
    var receivedPreviewImage by mutableStateOf<File?>(null)
    var receivedDeleteCandidate by mutableStateOf<File?>(null)
    var toolsDrawer by mutableStateOf(false)
    var pinDialog by mutableStateOf(false)
    var pinSetupDialog by mutableStateOf(false)
    var pinInput by mutableStateOf("")
    var pinError by mutableStateOf("")
    var pendingLockedEntry by mutableStateOf<IptvEntry?>(null)
    var pendingUnlockKey by mutableStateOf("")
    var authorizedUnlockKey by mutableStateOf("")
    var lockedChannelKeys by mutableStateOf(prefs.getStringSet("locked_channels", emptySet()).orEmpty().toSet())
    var recentEntryKeys by mutableStateOf(HayTvHistoryScope.recentKey(historyProfile)
        ?.let { prefs.getString(it, "").orEmpty().split("\n").filter { key -> key.isNotBlank() }.take(12) }.orEmpty())
    var sourceType by mutableStateOf("m3u")
    var sourcePortalProfile by mutableStateOf(HayTvPortalProfile())
    var portalTestReport by mutableStateOf<String?>(null)
    var sourceUrl by mutableStateOf("")
    var sourceUsername by mutableStateOf("")
    var sourcePassword by mutableStateOf("")
    var epgAddress by mutableStateOf("")
    var searchText by mutableStateOf("")

    var volume by mutableFloatStateOf(1f)
    var audioFocusGain by mutableFloatStateOf(1f)
    var nightVolumeEnabled by mutableStateOf(prefs.getBoolean("night_volume_enabled", false))
    var nightVolumeLimit by mutableIntStateOf(HayTvNightVolumePolicy.normalizeLimit(prefs.getInt("night_volume_limit", 25)))
    var aspect by mutableIntStateOf(prefs.getInt("player_aspect_mode", 0).coerceIn(0, 2))
    var muted by mutableStateOf(false)
    var playbackSpeed by mutableFloatStateOf(1f)
    var subtitleTextSize by mutableFloatStateOf(prefs.getFloat("subtitle_text_size", 18f).coerceIn(12f, 32f))
    var subtitleTextColor by mutableIntStateOf(prefs.getInt("subtitle_text_color", android.graphics.Color.WHITE))
    private fun readSubtitleAppearance() = HayTvSubtitleAppearance.normalized(
        prefs.getInt("subtitle_background_percent", 0), prefs.getString("subtitle_edge", "outline").orEmpty(),
        prefs.getInt("subtitle_bottom_percent", 8), prefs.getString("subtitle_font", "default").orEmpty()
    )
    var subtitleAppearance by mutableStateOf(readSubtitleAppearance())
    // A click may outlive the caption snapshot that rendered its selected state.
    // Persist only the fields actually requested, never rewrite the other three
    // from a captured Compose value. Reading back also keeps preview/playback in sync.
    fun changeSubtitleAppearance(background: Int? = null, edge: String? = null,
                                 bottom: Int? = null, font: String? = null) {
        val current = readSubtitleAppearance()
        val value = HayTvSubtitleAppearance.normalized(
            background ?: current.backgroundPercent, edge ?: current.edge,
            bottom ?: current.bottomPercent, font ?: current.font
        )
        val edit = prefs.edit()
        if (background != null) edit.putInt("subtitle_background_percent", value.backgroundPercent)
        if (edge != null) edit.putString("subtitle_edge", value.edge)
        if (bottom != null) edit.putInt("subtitle_bottom_percent", value.bottomPercent)
        if (font != null) edit.putString("subtitle_font", value.font)
        edit.apply()
        subtitleAppearance = readSubtitleAppearance()
    }
    var infoPanelPosition by mutableStateOf(prefs.getString("info_panel_position", "left") ?: "left")
    var infoPanelScale by mutableFloatStateOf(prefs.getFloat("info_panel_scale", 1f).coerceIn(.8f, 1.2f))
    var playerControlsLocked by mutableStateOf(false)

    var controlsVisible by mutableStateOf(false)
    var browseModeHold by mutableStateOf(false)
    var touchGesturesEnabled by mutableStateOf(prefs.getBoolean("touch_gestures",true))
    var keepVodControls by mutableStateOf(prefs.getBoolean("keep_vod_controls",false))
    var adaptiveTray by mutableStateOf("none")
    var adaptiveToolsTab by mutableIntStateOf(0)
    var adaptiveSettingsSection by mutableStateOf("general")

    var browseChannelIndex by mutableIntStateOf(0)
    var isPlaying by mutableStateOf(false)
    var youtubePlayer by mutableStateOf<YouTubePlayer?>(null)
    var youtubeIsPlaying by mutableStateOf(false)
    var youtubeCurrentSecond by mutableFloatStateOf(0f)
    var youtubePlaybackError by mutableStateOf("")

    var position by mutableLongStateOf(0L)
    var duration by mutableLongStateOf(0L)
    var radioNowPlaying by mutableStateOf("")
    var radioAlbum by mutableStateOf("")
    var radioArtist by mutableStateOf("")
    var clock by mutableStateOf("--:--")
    var lastResumeSavedBucket by mutableLongStateOf(-1L)
    var detailRecordHandled by mutableStateOf(false)
    var subtitlePickKey by mutableStateOf("")
    var unlockedPlaybackKey by mutableStateOf("")
    var selectedRadioSource by mutableStateOf<String?>(null)
    var radioReloadSignal by mutableIntStateOf(0)

    var remoteChannelDigits by mutableStateOf("")
    var remoteChannelNotice by mutableStateOf("")
    var playerClockText by mutableStateOf(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()))

    fun applyPlayerVolume(player: ExoPlayer) {
        val effective = HayTvNightVolumePolicy.output(volume, audioFocusGain, muted, nightVolumeEnabled, nightVolumeLimit)
        player.volume = effective
        youtubePlayer?.let { yt ->
            runCatching {
                if (muted || effective <= 0f) yt.mute() else yt.unMute()
                yt.setVolume((effective * 100f).toInt().coerceIn(0, 100))
            }
        }
    }

    internal fun syncPref(key: String?) {
        when (key) {
            "night_volume_enabled" -> nightVolumeEnabled = prefs.getBoolean("night_volume_enabled", false)
            "night_volume_limit" -> nightVolumeLimit = HayTvNightVolumePolicy.normalizeLimit(prefs.getInt("night_volume_limit", 25))
            "category_pins_v1" -> categoryPins = prefs.getString("category_pins_v1", "").orEmpty()
            "remember_catalog_category" -> {
                rememberCatalogCategory = prefs.getBoolean("remember_catalog_category", false)
                if (!rememberCatalogCategory) categoryMemory.clear()
            }
            "start_with_favorites" -> startWithFavorites = prefs.getBoolean("start_with_favorites", false)
            "radio_screen_off" -> radioScreenOff = prefs.getBoolean("radio_screen_off", false)
            "controls_hide_seconds" -> controlsHideSeconds = prefs.getInt("controls_hide_seconds", 8).coerceIn(0, 60)
            "seek_seconds" -> seekSeconds = prefs.getInt("seek_seconds", 10).coerceIn(5, 60)
            "player_aspect_mode" -> aspect = prefs.getInt("player_aspect_mode", 0).coerceIn(0, 2)
            "subtitle_text_size" -> subtitleTextSize = prefs.getFloat("subtitle_text_size", 18f).coerceIn(12f, 32f)
            "subtitle_text_color" -> subtitleTextColor = prefs.getInt("subtitle_text_color", android.graphics.Color.WHITE)
            "subtitle_background_percent", "subtitle_edge", "subtitle_bottom_percent", "subtitle_font" ->
                subtitleAppearance = readSubtitleAppearance()
            "info_panel_position" -> infoPanelPosition = (prefs.getString("info_panel_position", "left") ?: "left")
                .takeIf { it in listOf("left", "right", "bottom") } ?: "left"
            "info_panel_scale" -> infoPanelScale = prefs.getFloat("info_panel_scale", 1f).coerceIn(.8f, 1.2f)
            "quality_highest" -> highestVideoQuality = prefs.getBoolean("quality_highest", false)
            "resume_enabled" -> resumeEnabled=prefs.getBoolean("resume_enabled",true)
            "keep_vod_controls" -> keepVodControls=prefs.getBoolean("keep_vod_controls",false)
            "touch_gestures" -> touchGesturesEnabled=prefs.getBoolean("touch_gestures",true)
            "remote_active_profile" -> remoteProfile = prefs.getString("remote_active_profile", "tv").orEmpty()
                .takeIf { it in listOf("tv", "box", "universal", "gamepad") } ?: "tv"
            "remote_long_ms" -> remoteLongMs = prefs.getInt("remote_long_ms", 550).coerceIn(350, 1200)
            "remote_double_ms" -> remoteDoubleMs = prefs.getInt("remote_double_ms", 300).coerceIn(200, 600)
            "remote_auto_detect" -> remoteAutoDetect = prefs.getBoolean("remote_auto_detect", false)
            "remote_joystick_enabled" -> remoteJoystickEnabled = prefs.getBoolean("remote_joystick_enabled", true)
            "remote_joystick_threshold" -> remoteJoystickThreshold = prefs.getFloat("remote_joystick_threshold", .60f).coerceIn(.40f, .85f)
        }
    }

    fun updateAudioFocusGain(player: ExoPlayer, gain: Float) {
        audioFocusGain = gain.coerceIn(0f, 1f)
        runCatching { applyPlayerVolume(player) }
    }

    fun pauseForAudioFocus(player: ExoPlayer) {
        runCatching { player.playWhenReady = false; player.pause() }
        runCatching { youtubePlayer?.pause() }
        youtubeIsPlaying = false
        isPlaying = false
    }

    fun requestPlayerFocus(player: ExoPlayer, notifyOnDeny: Boolean = true): Boolean {
        updateAudioFocusGain(player, 1f)
        val granted = HayalAudioFocusCoordinator.request(
            context = context,
            owner = HayalAudioFocusCoordinator.Owner.PLAYER,
            transient = false,
            onPause = { pauseForAudioFocus(player) },
            onDuck = { gain -> updateAudioFocusGain(player, gain) }
        )
        if (!granted) {
            playbackRequested = false
            pauseForAudioFocus(player)
            if (notifyOnDeny) {
                playbackError = "Ses odağı alınamadı. Başka bir ses uygulaması etkin olabilir."
            }
        }
        return granted
    }
}

@Composable
private fun HayTvPlayerSession.PlayerAudioLifecycle(player: ExoPlayer) {
    val playerActivity = context as? Activity
    val originalScreenBrightness = remember(context) { playerActivity?.window?.attributes?.screenBrightness ?: -1f }
    val playerLifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(playerLifecycleOwner, player) {
        requestPlayerFocus(player, notifyOnDeny = false)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    // HOME tuşu, uygulama değiştirme veya ekran kapanması durumunda sesi kes.
                    HayalAudioFocusCoordinator.release(HayalAudioFocusCoordinator.Owner.PLAYER)
                    pauseForAudioFocus(player)
                    updateAudioFocusGain(player, 1f)
                }
                Lifecycle.Event.ON_START -> {
                    if (playbackRequested && player.mediaItemCount > 0 && player.playbackState != Player.STATE_ENDED) {
                        if (requestPlayerFocus(player)) {
                            runCatching {
                                if (player.playbackState == Player.STATE_IDLE) player.prepare()
                                applyPlayerVolume(player)
                                player.playWhenReady = true
                            }
                        }
                    }
                }
                else -> Unit
            }
        }
        playerLifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            playerLifecycleOwner.lifecycle.removeObserver(observer)
            HayalAudioFocusCoordinator.release(HayalAudioFocusCoordinator.Owner.PLAYER)
            runCatching { youtubePlayer?.mute(); youtubePlayer?.pause() }
            youtubeIsPlaying = false
            runCatching { player.playWhenReady = false; player.pause(); player.stop(); player.clearMediaItems() }
            runCatching {
                playerActivity?.window?.let { window ->
                    val attributes = window.attributes
                    attributes.screenBrightness = originalScreenBrightness
                    window.attributes = attributes
                }
            }
        }
    }
}

@Composable
private fun HayTvPlayerSession.CaptionLifecycle() {
    val captionEngine = remember(context) { HayTvLiveCaptionEngine(context) }
    LaunchedEffect(captionEnabled, captionPermissionGranted, captionTarget) {
        if (captionEnabled && captionPermissionGranted) {
            captionEngine.start(
                targetLanguageTag = captionTarget,
                onPartial = { captionPartial = it },
                onCaption = { captionOriginal = it; captionPartial = "" },
                onTranslation = { captionTranslated = it },
                onStatus = { captionStatus = it },
                onError = { captionStatus = it; captionEnabled = false }
            )
        } else {
            captionEngine.stop()
            captionPartial = ""
        }
    }
    DisposableEffect(captionEngine) { onDispose { captionEngine.stop() } }
}

@Composable
private fun HayTvPlayerSession.PlayerSleepTimer(player: ExoPlayer) {
    LaunchedEffect(sleepTimerMinutes) {
        val minutes = sleepTimerMinutes
        if (minutes > 0) {
            delay(minutes * 60_000L)
            playbackRequested = false
            reconnectJob?.cancel(); reconnectJob = null
            player.pause()
            sleepTimerMinutes = 0
        }
    }
}

@Composable
private fun HayTvPlayerSession.PlayerClock() {
    LaunchedEffect(Unit) {
        while (true) {
            playerClockText = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            delay(30_000L)
        }
    }
}

@Composable
private fun HayTvPlayerSession.PlayerVisibility(playerPanelOpen: Boolean,hasPlayable:Boolean,isPlayingNow:Boolean) {
    LaunchedEffect(controlsVisible) {
        if (!controlsVisible) { toolsDrawer = false; libraryDialog = false; adaptiveTray = "none" }
    }
    LaunchedEffect(hasPlayable,playerPanelOpen,controlsVisible){
        if(!hasPlayable&&!playerPanelOpen&&!controlsVisible)controlsVisible=true
    }
    LaunchedEffect(controlsVisible, browseChannelIndex, remoteNavigationPulse, playerPanelOpen, controlsHideSeconds,hasPlayable,isPlayingNow,browseModeHold,keepVodControls,mediaMode) {
        if (controlsVisible&&HayPlayerControlPolicy.canAutoHide(hasPlayable,isPlayingNow,browseModeHold||(keepVodControls&&mediaMode in setOf("movie","series")),playerPanelOpen,controlsHideSeconds)) {
            delay(controlsHideSeconds * 1000L)
            controlsVisible = false
        }
    }
}

@Composable
private fun HayTvPlayerSession.PlayerFocusEffects(
    playerPanelOpen: Boolean,
    playerModalOpen: Boolean,
    shownChannels: List<IptvEntry>,
    selectedChannelPosition: Int,
    ensureRailItemVisible: suspend (Int) -> Unit,
    railLayoutKey: String,
    recordingActive: Boolean,
    recordScheduledAt: Long
) {
    // Drawer and modal changes are the only automatic focus resets. Ordinary D-pad
    // movement must not be overridden by recomposition or the channel index changing.
    LaunchedEffect(controlsVisible, playerPanelOpen, epgDialog, toolsDrawer, libraryDialog, playerModalOpen, adaptiveTray, playerControlsLocked, shownChannels.isEmpty(), railLayoutKey) {
        if (libraryDialog) receivedMediaFiles = HayTvPhoneRemote.receivedMediaFiles()
        if (!playerModalOpen) {
            withFrameNanos { }
            when {
                epgDialog -> runCatching { epgCloseFocusRequester.requestFocus() }
                toolsDrawer -> runCatching { toolsFirstFocusRequester.requestFocus() }
                libraryDialog -> runCatching { libraryFirstFocusRequester.requestFocus() }
                !controlsVisible -> runCatching { playerRootFocusRequester.requestFocus() }
                adaptiveTray == "channels" && shownChannels.isNotEmpty() -> {
                    val index = browseChannelIndex.coerceIn(0, shownChannels.lastIndex)
                    ensureRailItemVisible(index)
                    withFrameNanos { }
                    runCatching { channelEntryFocusRequester.requestFocus() }
                }
                adaptiveTray != "none" -> runCatching { adaptiveTrayHeaderFocus.requestFocus() }
                playerControlsLocked -> runCatching { adaptiveToolsFocus.requestFocus() }
                else -> {
                    if (shownChannels.isNotEmpty()) {
                        val index = selectedChannelPosition.coerceIn(0, shownChannels.lastIndex)
                        ensureRailItemVisible(index)
                    }
                    runCatching { adaptiveBrowseFocus.requestFocus() }
                }
            }
        }
    }
    LaunchedEffect(recordFocusPulse) {
        if(recordFocusPulse>0 && (recordingActive||recordScheduledAt>0L)){withFrameNanos{};delay(50L);runCatching{recordOverlayFocus.requestFocus()}}
    }
    LaunchedEffect(controlsVisible, browseFocusSignal, adaptiveTray, toolsDrawer, libraryDialog, epgDialog, playerModalOpen, railLayoutKey) {
        if (controlsVisible && adaptiveTray == "channels" && !toolsDrawer && !libraryDialog && !epgDialog && !playerModalOpen && shownChannels.isNotEmpty() && browseFocusSignal > 0) {
            val index = browseChannelIndex.coerceIn(0, shownChannels.lastIndex)
            ensureRailItemVisible(index)
            withFrameNanos { }
            runCatching { channelEntryFocusRequester.requestFocus() }
        }
    }

}

@Composable
private fun HayTvPlayerSession.RecordingListEffect() {
    LaunchedEffect(recordingsDialog, recordingRevision) {
        if(recordingsDialog&&canManageHayTvSources(context)){
            val actual=withContext(Dispatchers.IO){HayTvRecordings.list(context).sortedWith(compareBy<HayTvRecording>({it.meta.kind},{it.meta.series},{it.meta.season.toIntOrNull()?:Int.MAX_VALUE},{it.meta.episode},{-it.created})) to HayTvRecordings.incompleteCount(context)}
            if(canManageHayTvSources(context)){recordings=actual.first;incompleteRecordings=actual.second}
            else{recordings=emptyList();incompleteRecordings=0}
        }else if(!canManageHayTvSources(context)){recordings=emptyList();incompleteRecordings=0}
    }
}

@Composable
internal fun HayTvPlayerPage(
    onBack: () -> Unit,
    initialStreamUrl: String = "",
    onOpenApps: (() -> Unit)? = null,
    onOpenHayCast: (() -> Unit)? = null,
    initialEntry: IptvEntry? = null,
    initialCatalog: List<IptvEntry>? = null,
    initialSources: List<IptvSource>? = null,
    initialPrograms: List<IptvProgram>? = null
) {
    val context = LocalContext.current
    val historyProfile = AdvancedPrefs.get(context).profile.name
    val session = remember(context, historyProfile) { HayTvPlayerSession(context, initialCatalog, initialSources, historyProfile) }
    val prefs = remember(context) {
        context.getSharedPreferences("haytv_player", android.content.Context.MODE_PRIVATE)
    }
    val themeId = LocalTheme.current.id
    val styleKey = HayTvApprovedPlayerPolicy.preferenceKey(themeId)
    val defaultStyle = HayTvApprovedPlayerPolicy.defaultStyle(themeId)
    val modeStyleKey = HayTvApprovedPlayerPolicy.modePreferenceKey(themeId, session.mediaMode)
    var styleRevision by remember(prefs, themeId) { mutableIntStateOf(0) }
    val visualStyle = remember(prefs, themeId, modeStyleKey, styleRevision) {
        HayTvApprovedPlayerPolicy.effectiveStyle(themeId, prefs.getString(styleKey, defaultStyle),
            modeStyleKey?.let { runCatching { prefs.getString(it, null) }.getOrNull() })
    }
    DisposableEffect(prefs, session, themeId, modeStyleKey) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == styleKey || key == modeStyleKey || key == null) {
                styleRevision++
            } else {
                session.syncPref(key)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    LaunchedEffect(session, visualStyle) {
        // Opening or choosing a visual style must show it; OK/fullscreen and the configured timeout can hide it.
        if (visualStyle != "classic") session.controlsVisible = true
    }
    val premium = visualStyle == "cinema" || visualStyle == "live_center"
    CompositionLocalProvider(
        LocalPlayerCinema provides premium,
        LocalLiveCenter provides (visualStyle == "live_center"),
        LocalApprovedPlayerLayout provides HayTvApprovedPlayerPolicy.resolve(themeId, visualStyle),
        LocalPlayerVisualStyle provides visualStyle,
        LocalReferenceContentMode provides session.mediaMode
    ) {
        key(historyProfile) {
            session.PlayerContent(onBack, initialStreamUrl, onOpenApps, onOpenHayCast, initialEntry,
                initialCatalog, initialSources, initialPrograms)
        }
    }
}

@Composable
private fun HayTvPlayerSession.PlayerContent(
    onBack: () -> Unit,
    initialStreamUrl: String,
    onOpenApps: (() -> Unit)?,
    onOpenHayCast: (() -> Unit)?,
    initialEntry: IptvEntry?,
    initialCatalog: List<IptvEntry>?,
    initialSources: List<IptvSource>?,
    initialPrograms: List<IptvProgram>?
) {
    // Cache only a previously observed selected live stream MIME, never another provider connection.
    val zapMimeMemory=remember(context) {
        val lowRam=runCatching { (context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager)?.isLowRamDevice==true }.getOrDefault(true)
        HayTvZapMimeMemory(capacity=if(lowRam)2 else 8)
    }
    LaunchedEffect(historyProfile) { zapMimeMemory.clear() }
    val detailPlayback=remember{HayalDetailDiscovery.consumePlayback()}
    val effectiveStreamUrl=detailPlayback?.first?:initialStreamUrl
    DisposableEffect(Unit) {
        onDispose { HayTvRemoteActionBus.capturingKey = false }
    }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val isTelevisionDevice = remember(context) { context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) }
    val scope = rememberCoroutineScope()
    val engine=rememberPlayerEngine()
    val player=engine.player
    val initialQuality=rememberHayTvInitialQuality(player)
    val localResume=rememberHayTvLocalResume(player)
    val playQueue=rememberHayTvPlayQueue(context)
    LaunchedEffect(player, nightVolumeEnabled, nightVolumeLimit) { applyPlayerVolume(player) }
    LaunchedEffect(player,highestVideoQuality){player.trackSelectionParameters=player.trackSelectionParameters.buildUpon()
        .setForceHighestSupportedBitrate(highestVideoQuality).build()}
    val playerLifecycleOwner = LocalLifecycleOwner.current
    PlayerAudioLifecycle(player)

    val recordingActions=rememberPlayerRecordingActions(scope)
    RecordingListEffect()
    val latestPlaybackRequested = rememberUpdatedState(playbackRequested)
    val remoteLongOnlyKeys = LocalRemoteLongPressKeys.current
    val receivedMediaBytes = remember(receivedMediaFiles) { receivedMediaFiles.sumOf { it.length() } }
    val filteredReceivedMediaFiles = remember(receivedMediaFiles, receivedMediaFilter) {
        receivedMediaFiles.filter { file ->
            val ext = file.extension.lowercase(Locale.ROOT)
            when (receivedMediaFilter) {
                "Video" -> ext in setOf("mp4", "m4v", "mkv", "webm", "mov", "avi", "ts", "mpeg", "mpg")
                "Ses" -> ext in setOf("mp3", "m4a", "aac", "ogg", "opus", "wav", "flac")
                "Görsel" -> ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")
                else -> true
            }
        }
    }
    fun testPortal(source: IptvSource) {
        if (!canManageHayTvSources(context)) return
        scope.launch {
            if (!canManageHayTvSources(context)) return@launch
            portalTestReport = "Portal bağlantısı kontrol ediliyor…"
            val report = try { withContext(Dispatchers.IO) { IptvRepository.portalDiagnostics(source) } }
            catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (_: Exception) { "Portal bağlantısı başarısız. Adresi, yetkili MAC/cihaz bilgilerini ve ağ bağlantısını kontrol edin." }
            if (canManageHayTvSources(context)) portalTestReport = report
        }
    }
    LaunchedEffect(Unit) { prefs.edit().remove("source_url").apply() }
    val fileActions=rememberPlayerFileActions()
    CaptionLifecycle()

    LaunchedEffect(settingsDialog) { if (!settingsDialog) adaptiveSettingsSection = "general" }
    val favoriteProfile = AdvancedPrefs.get(context).profile
    val sourceOwner = favoriteProfile == HayalProfile.MAIN && canManageHayTvSources(context)
    var recordingRetention by remember{mutableStateOf(HayTvRecordingRetentionPolicy.Policy(
        prefs.getInt("record_retention_days_v1",0).takeIf{it in HayTvRecordingRetentionPolicy.DAY_OPTIONS}?:0,
        prefs.getInt("record_retention_mib_v1",0).takeIf{it in HayTvRecordingRetentionPolicy.MIB_OPTIONS}?:0))}
    LaunchedEffect(sourceOwner,recordingsDialog){if(!sourceOwner){recordingsDialog=false;recordingDelete=null;recordings=emptyList()}}
    HayTvObserveSettingsHistory(context,historyProfile)
    var familyRevision by remember(historyProfile){mutableIntStateOf(0)}
    val familyPrefs=remember(context){HayTvFamilyAgeStore.prefs(context)}
    DisposableEffect(familyPrefs){
        val listener=android.content.SharedPreferences.OnSharedPreferenceChangeListener{_,_->familyRevision++}
        familyPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose{familyPrefs.unregisterOnSharedPreferenceChangeListener(listener)}
    }
    val familyState=remember(familyRevision){HayTvFamilyAgeStore.read(context)}
    val sourceById=remember(sources){sources.associateBy{it.id}}
    fun familyAllowed(entry:IptvEntry):Boolean=HayTvFamilyAgePolicy.allows(historyProfile,familyState,sourceById[entry.sourceId],entry)
    fun familyAllowedFresh(entry:IptvEntry):Boolean{
        val profile=AdvancedPrefs.get(context).profile.name
        return profile!="CHILD"||HayTvFamilyAgePolicy.allows(profile,HayTvFamilyAgeStore.read(context),sources.firstOrNull{it.id==entry.sourceId},entry)
    }
    fun familySelectionAllowed(entry:IptvEntry)=entry.kind=="series"||familyAllowed(entry)
    fun familyDeniedMessage()="Aile koruması: Ebeveyn değerlendirmesi yok veya yaş sınırı aşıldı."
    var logoRevision by remember{mutableIntStateOf(0)}
    val logoCache=remember(sources,logoRevision){linkedMapOf<String,String?>()}
    fun logoFor(entry:IptvEntry):String{
        if(historyProfile=="CHILD"&&!familyAllowed(entry))return ""
        val key=HayTvManualLogoStore.key(sourceById[entry.sourceId],entry)?:return hayChannelLogoUrl(entry)
        if(logoCache.size>2048)logoCache.clear()
        if(!logoCache.containsKey(key))logoCache[key]=HayTvManualLogoStore.url(context,key)
        return logoCache[key]?:hayChannelLogoUrl(entry)
    }
    val modePreset=rememberModePresetController(player,sourceOwner)
    val panelTheme=LocalTheme.current.id
    var panelRevision by remember{mutableIntStateOf(0)}
    var sourceCardRevision by remember{mutableIntStateOf(0)}
    var quickControlRevision by remember{mutableIntStateOf(0)}
    val storedQuickControls=remember(panelTheme,mediaMode,quickControlRevision){HayTvQuickControlStore.read(context,panelTheme,mediaMode)}
    var controlPreview by remember{mutableStateOf<HayTvControlPreviewPolicy.Preview?>(null)}
    var controlPreviewSeconds by remember{mutableIntStateOf(0)}
    val controlPreviewFocus=remember{FocusRequester()}
    fun currentControlScope()=HayTvControlPreviewPolicy.Scope(panelTheme,mediaMode,channels.getOrNull(channelIndex)?.let{it.sourceId+"|"+it.id}.orEmpty(),AdvancedPrefs.get(context).profile.name)
    val effectiveControlPreview=controlPreview?.takeIf{it.scope==currentControlScope()}
    val quickControls=(effectiveControlPreview?.draft as? HayTvControlPreviewPolicy.Draft.Quick)?.next?:storedQuickControls
    val currentQuickMode=rememberUpdatedState(mediaMode)
    val sourceCardStyles=remember(sources,panelTheme,sourceCardRevision){sources.associate{it.id to HayTvSourceCardStyleStore.read(context,it,panelTheme)}}
    val storedPanelPlacements=remember(panelTheme,panelRevision){HayTvPanelStudioPolicy.panels.associateWith{HayTvPanelStudioStore.read(context,panelTheme,it)}}
    val panelPlacements=(effectiveControlPreview?.draft as? HayTvControlPreviewPolicy.Draft.Panel)?.let{storedPanelPlacements+(it.kind to it.next)}?:storedPanelPlacements
    val currentPanelTheme=rememberUpdatedState(panelTheme)
    var categoryAliases by remember(favoriteProfile){mutableStateOf(HayTvCategoryAliasStore.read(context))}
    var hiddenSourceGroups by remember(favoriteProfile){mutableStateOf(HayTvSourceGroupVisibilityStore.read(context))}
    val groupFingerprints=remember(sources){sources.associate{it.id to HayTvSourceProbeHistory.key(it.id,it.type,it.address)}}
    val groupVisibilityCache=remember(hiddenSourceGroups,groupFingerprints){mutableMapOf<Triple<String,String,String>,Boolean>()}
    fun groupVisible(entry:IptvEntry,mode:String,episodeContext:Boolean):Boolean{
        if(!sourceOwner||hiddenSourceGroups.isEmpty()||episodeContext||entry.group.length>512)return true
        val fingerprint=groupFingerprints[entry.sourceId]?:return true
        val key=Triple(fingerprint,mode,HayTvSourceGroupVisibilityPolicy.normalized(entry.group))
        if(groupVisibilityCache.size>4096)groupVisibilityCache.clear()
        return groupVisibilityCache.getOrPut(key){HayTvSourceGroupVisibilityPolicy.visible(hiddenSourceGroups,fingerprint,mode,entry.group,false)}
    }
    val browseChannels=remember(channels,mediaMode,selectedSeries,hiddenSourceGroups,groupFingerprints,sourceOwner){
        channels.filter{groupVisible(it,mediaMode,selectedSeries!=null)}
    }
    var radioCountryFilter by remember(favoriteProfile,mediaMode){mutableStateOf<String?>(null)}
    var radioGenreFilter by remember(favoriteProfile,mediaMode){mutableStateOf<String?>(null)}
    val radioMetadata=remember(browseChannels,sources,mediaMode){
        if(mediaMode!="radio")emptyMap()else{
            val types=sources.associate{it.id to it.type}
            browseChannels.associate{entry->
                val type=types[entry.sourceId]?:if(entry.sourceId=="radio-browser")"radio-browser"else ""
                (entry.sourceId to entry.id) to HayTvRadioFacetPolicy.metadata(type,entry.epgId,entry.genre)
            }
        }
    }
    val radioFacetChannels=remember(browseChannels,radioMetadata,radioCountryFilter,radioGenreFilter,mediaMode){
        if(mediaMode!="radio"||(radioCountryFilter==null&&radioGenreFilter==null))browseChannels
        else browseChannels.filter{entry->
            HayTvRadioFacetPolicy.matches(radioMetadata[entry.sourceId to entry.id]?:HayTvRadioFacetPolicy.Meta(null,emptyMap()),radioCountryFilter,radioGenreFilter)
        }
    }


    LaunchedEffect(sourceCenterVisible, sourceOwner) {
        if (!sourceOwner && sourceCenterVisible) { sourceCenterVisible=false; sourceListDialog=true }
        if (!sourceCenterVisible) sourceCenterStartSection = "Kaynaklar"
    }
    LaunchedEffect(sourceOwner) {
        if (!sourceOwner) {
            sourceDialog=false; backupDialog=false; deleteSourceId=""; editingSourceId=""
            sourcePassword = ""; sourceUsername = ""; backupPassphrase = ""
            sourceUrl=""; epgAddress=""; sourceName="HayTv Kaynağı"; sourcePortalProfile=HayTvPortalProfile(); sourceError=""; sourceCenterError=""
            portalTestReport=null; backupStatus=""; lastDeletedSource=null
        }
    }
    LaunchedEffect(favoriteProfile) {
        if (favoriteProfile != HayalProfile.MAIN) categoryMemory.clear()
        guideStatusFilter = HayTvGuideStatus.ALL
        guideSearch = ""; fullGuideSearch = ""; guideGenre = ""; guideDayOffset = 0
    }
    val completionKey = "adaptive_completed_v1_" + favoriteProfile.name
    var completedEntries by remember(favoriteProfile) {
        mutableStateOf(if (favoriteProfile == HayalProfile.GUEST) emptySet<String>() else
            prefs.getStringSet(completionKey, emptySet()).orEmpty().toSet())
    }
    LaunchedEffect(favoriteProfile) {
        favorites = IptvVault.favorites(context)
        favoriteOrderKeys = IptvVault.favoriteOrder(context)
        if (favoriteProfile != HayalProfile.MAIN) {
            epgReminderSelection = null
            epgReminderListDialog = false
        }
    }
    var layoutPreview by remember(historyProfile) { mutableStateOf<HayPlayerLayoutPreviewPolicy.Preview?>(null) }
    var layoutPreviewEntry by remember(historyProfile){mutableStateOf("")}
    var layoutPreviewMode by remember(historyProfile){mutableStateOf("")}
    var layoutPreviewTheme by remember(historyProfile){mutableStateOf("")}
    var layoutPreviewTypeOnly by remember(historyProfile){mutableStateOf(false)}
    var layoutPreviewExpectedType by remember(historyProfile){mutableStateOf<HayPlayerLayoutPreviewPolicy.Layout?>(null)}
    var infoModeRevision by remember{mutableIntStateOf(0)}
    val scopedInfoLayout=remember(panelTheme,mediaMode,infoModeRevision){HayTvInfoModeStore.read(context,panelTheme,mediaMode)}
    var layoutPreviewSeconds by remember { mutableIntStateOf(0) }
    val layoutPreviewFocus=remember{FocusRequester()}
    fun commonInfoLayout()=HayPlayerLayoutPreviewPolicy.normalize(
        prefs.getString("info_panel_position","left").orEmpty(),prefs.getFloat("info_panel_scale",1f))
    fun savedInfoLayout()=HayTvInfoModeStore.read(context,panelTheme,mediaMode)?:commonInfoLayout()
    val commonInfo=remember(infoPanelPosition,infoPanelScale,infoModeRevision){commonInfoLayout()}
    val displayInfoLayout=layoutPreview?.draft?:scopedInfoLayout?:commonInfo
    fun cancelLayoutPreview() {
        if(layoutPreview==null)return
        val saved=savedInfoLayout()
        infoPanelPosition=saved.position;infoPanelScale=saved.scale
        layoutPreview=null;layoutPreviewEntry="";layoutPreviewSeconds=0
    }
    fun confirmLayoutPreview(mediaKey:String) {
        val pending=layoutPreview?:return
        if(mediaKey!=layoutPreviewEntry||layoutPreviewMode!=mediaMode||layoutPreviewTheme!=panelTheme){cancelLayoutPreview();return}
        if(!HayPlayerLayoutPreviewPolicy.mayConfirm(pending,savedInfoLayout(),android.os.SystemClock.elapsedRealtime(),
                AdvancedPrefs.get(context).profile==HayalProfile.MAIN)){cancelLayoutPreview();return}
        val ok=if(layoutPreviewTypeOnly)HayTvInfoModeStore.save(context,panelTheme,mediaMode,layoutPreviewExpectedType,pending.draft)
            else prefs.edit().putString("info_panel_position",pending.draft.position).putFloat("info_panel_scale",pending.draft.scale).commit()
        if(!ok){cancelLayoutPreview();return}
        infoModeRevision++
        layoutPreview=null;layoutPreviewEntry="";layoutPreviewSeconds=0
    }
    fun startLayoutPreview(position:String,scale:Float,mediaKey:String,typeOnly:Boolean=false) {
        if(!canManageHayTvSources(context))return
        val prior=HayTvInfoModeStore.read(context,panelTheme,mediaMode)
        if(prior!=null&&!typeOnly)return
        val pending=HayPlayerLayoutPreviewPolicy.begin(savedInfoLayout(),HayPlayerLayoutPreviewPolicy.normalize(position,scale),android.os.SystemClock.elapsedRealtime())?:return
        layoutPreviewMode=mediaMode;layoutPreviewTheme=panelTheme;layoutPreviewTypeOnly=typeOnly;layoutPreviewExpectedType=prior
        layoutPreview=pending;layoutPreviewEntry=mediaKey;layoutPreviewSeconds=15
        infoPanelPosition=pending.draft.position;infoPanelScale=pending.draft.scale
        settingsDialog=false;controlsVisible=true;adaptiveTray="none"
    }
    var nextEpisodeOffer by remember(historyProfile) { mutableStateOf<HayTvNextEpisodePolicy.Offer?>(null) }
    var backupSession by remember(historyProfile){mutableStateOf<HayTvExplicitBackupPolicy.Session?>(null)}
    var openingCrossFallback by remember{mutableStateOf(false)}
    var backupRevision by remember{mutableIntStateOf(0)}
    var nextEpisodeSeconds by remember(historyProfile) { mutableIntStateOf(0) }
    var nextEpisodeDelaySeconds by remember(historyProfile) {
        mutableIntStateOf(HayTvNextEpisodePolicy.normalizedDelay(prefs.getInt("next_episode_delay_seconds", HayTvNextEpisodePolicy.DEFAULT_SECONDS)))
    }
    val nextEpisodeCancelFocus = remember { FocusRequester() }
    var subtitleSyncDialog by remember { mutableStateOf(false) }
    LaunchedEffect(manualSelectionGeneration){playQueue.selectionChanged(manualSelectionGeneration.toLong())}
    val otherPlayerModalOpen = discoveryDialog || playQueueDialog || sourceCenterVisible || sourceListDialog || sourceDialog || searchDialog || settingsDialog ||
        pinDialog || pinSetupDialog || multiViewDialog || fullGuideDialog || favoriteMosaicDialog || epgReminderListDialog || epgReminderSelection != null || recordingsDialog || recordVodDialog || recordPlanDialog || localMediaBrowserOpen || infoDialog || historyDialog || quickZapDialog || watchCollectionsOpen || sceneBookmarkScope != null || categoryDialog || backupDialog || captionDialog || subtitleSyncDialog || playbackStatsDialog ||
        trackDialogType != C.TRACK_TYPE_UNKNOWN || recordingDelete != null || receivedPreviewImage != null || receivedDeleteCandidate != null || remotePendingEntry != null || deleteSourceId.isNotBlank() || portalTestReport != null || remoteResetConfirm
    val playerModalOpen = otherPlayerModalOpen || nextEpisodeOffer != null
    val playerPanelOpen = toolsDrawer || libraryDialog || epgDialog || playerModalOpen || adaptiveTray != "none"
    val pendingHomeOpen = remember(context) { IptvHomeContentRepository.consumePendingOpen(context) }
    val detailRecordRequest=remember(context,pendingHomeOpen){
        val request=context.getSharedPreferences("hayal_detail_record",android.content.Context.MODE_PRIVATE)
        val source=request.getString("source","").orEmpty();val item=request.getString("item","").orEmpty()
        val age=System.currentTimeMillis()-request.getLong("at",0)
        request.edit().clear().apply()
        (source to item).takeIf{age in 0L..120000L&&it==pendingHomeOpen}
    }

    val currentChannel = channels.getOrNull(channelIndex)
    val privateSaf=currentChannel?.sourceId==HAYTV_LOCAL_SAF_SOURCE
    val entryPlaybackKey = currentChannel?.let { "${it.sourceId}|${it.id}" }.orEmpty()
    val currentLogoKey=remember(currentChannel,sourceById){HayTvManualLogoStore.key(currentChannel?.let{sourceById[it.sourceId]},currentChannel)}
    val latestLogoKey=rememberUpdatedState(currentLogoKey)
    var logoPick by remember(historyProfile){mutableStateOf<Pair<String,String?>?>(null)}
    var logoMessage by remember(currentLogoKey){mutableStateOf("")}
    var logoBusy by remember{mutableStateOf(false)}
    val logoPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        val request=logoPick;logoPick=null
        if(uri!=null&&request!=null&&latestLogoKey.value==request.first&&canManageHayTvSources(context)){
            logoBusy=true
            scope.launch{
                try{
                    val png=withContext(Dispatchers.IO){HayTvManualLogoStore.image(context,uri)}
                    if(png!=null&&latestLogoKey.value==request.first&&canManageHayTvSources(context)){
                        val ok=withContext(Dispatchers.IO){HayTvManualLogoStore.save(context,request.first,request.second,png)}
                        if(ok)logoRevision++
                        logoMessage=if(ok)"Yerel kanal logosu kaydedildi." else "Logo değişti veya kaydedilemedi."
                    }else logoMessage="Geçerli bir PNG/JPEG/WebP seç; kaynak değişmemeli."
                }finally{logoBusy=false}
            }
        }
    }
    var confirmLogoReset by remember(currentLogoKey){mutableStateOf(false)}
    var armedLogoStamp by remember(currentLogoKey){mutableStateOf<String?>(null)}
    LaunchedEffect(entryPlaybackKey) {
        if(recordPlanDialog){recordPlanDialog=false;recordPlanError=""}
        recordTargetMode="Cihaz";recordTargetUri="";recordTargetError=""
        scheduleRights=false
        recordPlanProgram=null
    }
    var externalSubtitle by remember(entryPlaybackKey) { mutableStateOf<Pair<android.net.Uri, String>?>(null) }
    var subtitleResumePosition by remember(entryPlaybackKey) { mutableStateOf<Long?>(null) }
    val srtCache = remember(context) { HayTvSrtOffsetCache(context) }
    DisposableEffect(srtCache) { onDispose { srtCache.close() } }
    var adjustedSubtitleFile by remember(entryPlaybackKey, externalSubtitle) { mutableStateOf<File?>(null) }
    var srtOffsetMs by remember(entryPlaybackKey, externalSubtitle) { mutableIntStateOf(0) }
    var srtAdjustBusy by remember(entryPlaybackKey, externalSubtitle) { mutableStateOf(false) }
    var srtAdjustNotice by remember(entryPlaybackKey, externalSubtitle) { mutableStateOf("") }
    val srtSelection = remember(entryPlaybackKey, externalSubtitle) { Any() }
    val latestSrtSelection = rememberUpdatedState(srtSelection)
    val effectiveExternalSubtitle = adjustedSubtitleFile?.let {
        android.net.Uri.fromFile(it) to androidx.media3.common.MimeTypes.APPLICATION_SUBRIP
    } ?: externalSubtitle
    LaunchedEffect(srtSelection) { subtitleSyncDialog = false }
    val latestSubtitleKey = rememberUpdatedState(entryPlaybackKey)
    val externalSubtitlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && subtitlePickKey == latestSubtitleKey.value) {
            val name = runCatching { context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null } }.getOrNull().orEmpty()
            val mime = when (name.substringAfterLast(".").lowercase(Locale.ROOT)) {
                "srt" -> androidx.media3.common.MimeTypes.APPLICATION_SUBRIP
                "ass", "ssa" -> androidx.media3.common.MimeTypes.TEXT_SSA
                "vtt" -> androidx.media3.common.MimeTypes.TEXT_VTT
                "ttml", "dfxp" -> androidx.media3.common.MimeTypes.APPLICATION_TTML
                else -> context.contentResolver.getType(uri)?.takeIf { it in setOf(androidx.media3.common.MimeTypes.APPLICATION_SUBRIP, androidx.media3.common.MimeTypes.TEXT_SSA, androidx.media3.common.MimeTypes.TEXT_VTT, androidx.media3.common.MimeTypes.APPLICATION_TTML) }
            }
            if (mime == null) playbackError = "Desteklenen altyazılar: SRT, ASS, SSA, VTT, TTML."
            else {
                subtitleResumePosition = player.currentPosition.coerceAtLeast(0L)
                externalSubtitle = uri to mime
            }
        }
    }
    var archiveSelection by remember(entryPlaybackKey) { mutableStateOf<Pair<String, String>?>(null) }
    val selectedPortalSource = sources.firstOrNull { it.id == currentChannel?.sourceId }
    val needsPortalResolution = currentChannel != null && currentChannel.kind != "series" && selectedPortalSource?.type in setOf("stalker", "stremio")
    var resolvedPortalEntry by remember(entryPlaybackKey, selectedPortalSource) { mutableStateOf<IptvEntry?>(null) }
    var portalResolutionAttempt by remember(entryPlaybackKey) { mutableIntStateOf(0) }
    var portalAutoRefreshed by remember(entryPlaybackKey) { mutableStateOf(false) }
    var portalResolving by remember(entryPlaybackKey) { mutableStateOf(false) }
    val familyPermitted=(currentChannel?.let(::familyAllowed)?:true)&&
        (historyProfile!="CHILD"||archiveSelection==null||familyState.allowUnknown)
    var privateSafAllowed by remember(entryPlaybackKey){mutableStateOf(!privateSaf||currentChannel?.let{mayPlayHayTvLocalMedia(context,it)}==true)}
    val mayPlaySelectedEntry = familyPermitted&&privateSafAllowed&&(entryPlaybackKey !in lockedChannelKeys || unlockedPlaybackKey == entryPlaybackKey)
    LaunchedEffect(privateSaf,entryPlaybackKey){
        if(!privateSaf)return@LaunchedEffect
        val item=currentChannel?:return@LaunchedEffect
        while(channels.getOrNull(channelIndex)==item){
            val allowed=withContext(Dispatchers.IO){mayPlayHayTvLocalMedia(context,item)}
            privateSafAllowed=allowed
            if(!allowed){
                playbackRequested=false;player.stop();player.clearMediaItems();channels=emptyList();channelIndex=-1
                activeSourceId="";sourceError="Yerel dosya erişimi kapandı. Ana profilde klasörü yeniden seç.";controlsVisible=true
                localMediaBrowserOpen=false;return@LaunchedEffect
            }
            delay(750L)
        }
    }
    LaunchedEffect(entryPlaybackKey, selectedPortalSource, portalResolutionAttempt, mayPlaySelectedEntry) {
        val item = currentChannel ?: return@LaunchedEffect
        val source = selectedPortalSource ?: return@LaunchedEffect
        if (!needsPortalResolution || !mayPlaySelectedEntry) return@LaunchedEffect
        resolvedPortalEntry = null
        portalResolving = true
        try { resolvedPortalEntry = resolveHayTvStream(source, item) }
        catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
        catch (_: Exception) { sourceError = "Portal yayın bağlantısı alınamadı. Hesap yetkisini ve ağı kontrol edin." }
        finally { portalResolving = false }
    }
    val playableEntry = if (needsPortalResolution) resolvedPortalEntry else currentChannel
    val readyDirectoryEntry = playableEntry?.sourceId in setOf("hayalos-builtin-nexus-tr", "hayalos-builtin-radio-tr")
    val preferReadyTvCatalogOrder = playableEntry?.sourceId == "hayalos-builtin-nexus-tr" && highestVideoQuality
    val playbackUrls = remember(entryPlaybackKey, playableEntry?.streamUrl, playableEntry?.alternateUrls, readyDirectoryEntry, preferReadyTvCatalogOrder, historyProfile) {
        val urls = (listOfNotNull(playableEntry?.streamUrl?.takeIf { it.isNotBlank() }) + if(historyProfile=="CHILD")emptyList()else playableEntry?.alternateUrls.orEmpty()).distinct()
        if (readyDirectoryEntry && historyProfile=="MAIN") HayTvReadyStreamPolicy.order(urls,
            prefs.getString(HayTvReadyStreamPolicy.preferenceKey(entryPlaybackKey), null), System.currentTimeMillis(),
            prefs.getString(HayTvReadyStreamPolicy.failureKey(entryPlaybackKey), null),
            preferCatalogOrder = preferReadyTvCatalogOrder)
        else if (readyDirectoryEntry) HayTvReadyStreamPolicy.clean(urls)
        else urls
    }
    var alternateIndex by remember(entryPlaybackKey, playbackUrls) { mutableIntStateOf(0) }
    var localTimeshiftEnabled by remember(entryPlaybackKey) { mutableStateOf(false) }
    var recordingActive by remember(entryPlaybackKey) { mutableStateOf(false) }
    var recordingPaused by remember(entryPlaybackKey) { mutableStateOf(false) }
    var recordingFinishing by remember(entryPlaybackKey) { mutableStateOf(false) }
    var recordingLimit by remember(entryPlaybackKey) { mutableIntStateOf(7200) }
    var recordingElapsed by remember(entryPlaybackKey) { mutableIntStateOf(0) }
    var recordScheduledAt by remember(entryPlaybackKey) { mutableLongStateOf(0L) }
    var recordWallEnd by remember(entryPlaybackKey){mutableLongStateOf(0L)}
    var scheduleRemaining by remember(entryPlaybackKey) { mutableIntStateOf(0) }
    val recordControl = remember(entryPlaybackKey) { HayTvRecordingControl() }
    var localTimeshiftUrl by remember(entryPlaybackKey) { mutableStateOf<String?>(null) }
    val providerPlaybackUrl = playbackUrls.getOrNull(alternateIndex).orEmpty()
    val activePlaybackUrl = localTimeshiftUrl ?: archiveSelection?.first ?: providerPlaybackUrl
    var firstProgressMs by remember(entryPlaybackKey, activePlaybackUrl) { mutableLongStateOf(-1L) }
    val canAdjustSrt = favoriteProfile == HayalProfile.MAIN && mayPlaySelectedEntry && !playerControlsLocked &&
        currentChannel?.kind in setOf("movie", "episode") && archiveSelection == null &&
        externalSubtitle?.first?.scheme == "content" &&
        externalSubtitle?.second == androidx.media3.common.MimeTypes.APPLICATION_SUBRIP &&
        activePlaybackUrl.isNotBlank() && extractYouTubeVideoId(activePlaybackUrl) == null
    val latestCanAdjustSrt = rememberUpdatedState(canAdjustSrt)
    val latestSrtDialog = rememberUpdatedState(subtitleSyncDialog)
    val latestSrtStream = rememberUpdatedState(activePlaybackUrl)
    fun adjustExternalSrt(requestedMs: Int) {
        if (!canAdjustSrt || srtAdjustBusy || !subtitleSyncDialog ||
            player.currentMediaItem?.mediaId != entryPlaybackKey ||
            AdvancedPrefs.get(context).profile != HayalProfile.MAIN) return
        val desired = HayTvSyncOffsetPolicy.clampSubtitle(requestedMs)
        if (desired == srtOffsetMs) return
        val original = externalSubtitle?.first ?: return
        val selection = srtSelection
        val stream = activePlaybackUrl
        fun stillEligible() = latestSrtSelection.value === selection && latestCanAdjustSrt.value &&
            latestSrtDialog.value && latestSrtStream.value == stream &&
            AdvancedPrefs.get(context).profile == HayalProfile.MAIN &&
            player.currentMediaItem?.mediaId == entryPlaybackKey &&
            playerLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        if (!stillEligible()) return
        if (desired == 0) {
            subtitleResumePosition = player.currentPosition.coerceAtLeast(0L)
            adjustedSubtitleFile = null
            srtOffsetMs = 0
            srtAdjustNotice = "Orijinal SRT yeniden kullanılacak."
            return
        }
        srtAdjustBusy = true
        srtAdjustNotice = "SRT hazırlanıyor…"
        scope.launch {
            var temporary: File? = null
            try {
                val generated = withContext(Dispatchers.IO) { srtCache.create(original, desired) }
                temporary = generated
                if (stillEligible()) {
                    subtitleResumePosition = player.currentPosition.coerceAtLeast(0L)
                    adjustedSubtitleFile = generated
                    srtOffsetMs = desired
                    temporary = null
                    srtAdjustNotice = "Zamanlama kopyası oynatıcıya gönderildi."
                }
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (stillEligible()) srtAdjustNotice = "SRT okunamadı veya biçim/sınır desteklenmiyor. Önceki altyazı korunuyor."
            } finally {
                temporary?.let(srtCache::discard)
                srtAdjustBusy = false
            }
        }
    }
    val frameTracker = remember(entryPlaybackKey, activePlaybackUrl, effectiveExternalSubtitle, mayPlaySelectedEntry, favoriteProfile) {
        HayTvFirstFrameTracker()
    }
    var firstFrameMs by remember(frameTracker) { mutableLongStateOf(-1L) }
    var scopedPlaybackError by remember(frameTracker){mutableStateOf<Int?>(null)}
    var nativeDiagnosticSnapshot by remember(frameTracker){mutableStateOf<HayTvNativeDiagnosticSnapshot?>(null)}

    val frameStore = remember(context) { HayTvFrameSampleStore(context) }
    fun radioMetadataText(value:CharSequence?)=value?.toString()?.filterNot(Char::isISOControl)?.trim()?.take(120).orEmpty().takeUnless{it.contains("://")}.orEmpty()
    LaunchedEffect(frameTracker){radioNowPlaying="";radioAlbum="";radioArtist=""}
    DisposableEffect(player, frameTracker) {
        val listener = object : AnalyticsListener {
            private fun radioEventOwned(eventTime:AnalyticsListener.EventTime):Boolean{
                val timeline=eventTime.timeline;val index=eventTime.windowIndex
                if(index !in 0 until timeline.windowCount||!mayPlaySelectedEntry||!(mediaMode=="radio"||currentChannel?.let(::hayIsRadioEntry)==true))return false
                val tag=timeline.getWindow(index,Timeline.Window()).mediaItem.localConfiguration?.tag
                return frameTracker.owns(tag)&&frameTracker.owns(player.currentMediaItem?.localConfiguration?.tag)&&player.currentMediaItem?.mediaId==entryPlaybackKey
            }
            override fun onMetadata(eventTime:AnalyticsListener.EventTime,metadata:Metadata){
                if(!radioEventOwned(eventTime))return
                for(index in 0 until metadata.length()){
                    val icy=metadata.get(index) as? IcyInfo?:continue
                    val title=radioMetadataText(icy.title)
                    if(title.isNotBlank()){
                        if(radioNowPlaying!=title){radioAlbum="";radioArtist=""}
                        radioNowPlaying=title;break
                    }
                }
            }
            override fun onMediaMetadataChanged(eventTime:AnalyticsListener.EventTime,mediaMetadata:androidx.media3.common.MediaMetadata){
                if(!radioEventOwned(eventTime))return
                val title=radioMetadataText(mediaMetadata.title)
                if(radioNowPlaying.isBlank()&&title.isNotBlank())radioNowPlaying=title
                radioArtist=radioMetadataText(mediaMetadata.artist?:mediaMetadata.albumArtist)
                radioAlbum=radioMetadataText(mediaMetadata.albumTitle)
            }
            override fun onPlayerError(eventTime:AnalyticsListener.EventTime,error:PlaybackException){
                val timeline=eventTime.timeline
                val index=eventTime.windowIndex
                if(index !in 0 until timeline.windowCount)return
                val tag=timeline.getWindow(index,Timeline.Window()).mediaItem.localConfiguration?.tag
                if(frameTracker.owns(tag)&&frameTracker.owns(player.currentMediaItem?.localConfiguration?.tag))
                    scopedPlaybackError=error.errorCode
            }
            override fun onRenderedFirstFrame(eventTime: AnalyticsListener.EventTime, output: Any, renderTimeMs: Long) {
                val timeline = eventTime.timeline
                val index = eventTime.windowIndex
                if (index !in 0 until timeline.windowCount) return
                val eventTag = timeline.getWindow(index, Timeline.Window()).mediaItem.localConfiguration?.tag
                val currentTag = player.currentMediaItem?.localConfiguration?.tag
                frameTracker.accept(eventTag, currentTag, renderTimeMs, android.os.SystemClock.elapsedRealtime())?.let {
                    firstFrameMs = it
                }
            }
        }
        player.addAnalyticsListener(listener)
        onDispose { player.removeAnalyticsListener(listener); frameTracker.clear() }
    }
    LaunchedEffect(firstFrameMs, frameTracker) {
        if (firstFrameMs < 0 || favoriteProfile != HayalProfile.MAIN || !mayPlaySelectedEntry ||
            archiveSelection != null || localTimeshiftUrl != null ||
            !(activePlaybackUrl.startsWith("http://", true) || activePlaybackUrl.startsWith("https://", true) || activePlaybackUrl.startsWith("rtsp://", true))) return@LaunchedEffect
        val source = sources.firstOrNull { it.id == currentChannel?.sourceId } ?: return@LaunchedEffect
        if (currentChannel?.let(::hayIsRadioEntry) == true) return@LaunchedEffect
        val sample = HayTvFrameSample(System.currentTimeMillis(), firstFrameMs)
        withContext(Dispatchers.IO) { frameStore.record(source, sample) }
    }

    val localTimeshiftSource = sources.firstOrNull { it.id == currentChannel?.sourceId }
    val canLocalTimeshift = !privateSaf&&providerPlaybackUrl.isNotBlank() && currentChannel?.kind == "live" && currentChannel?.let(::hayIsRadioEntry) != true && archiveSelection == null &&
        (localTimeshiftSource?.type == "hls" || currentChannel?.versionLabel.equals("HLS", true) || providerPlaybackUrl.substringBefore('?').endsWith(".m3u8", true))
    val canVodRecord=!privateSaf&&currentChannel?.kind in setOf("movie","episode") && archiveSelection==null && providerPlaybackUrl.startsWith("https://") && (providerPlaybackUrl.substringBefore('?').endsWith(".m3u8",true)||HayTvRecordings.directExtension(providerPlaybackUrl)!=null)
    val canRecord=(canLocalTimeshift||canVodRecord)&&historyProfile!="CHILD"
    var recordingMeta by remember(entryPlaybackKey){mutableStateOf(HayRecordingMeta())}
    var localRecordId by remember(entryPlaybackKey){mutableStateOf("")}
    var localRecordTitle by remember(entryPlaybackKey){mutableStateOf("")}
    var localRecordTarget by remember(entryPlaybackKey){mutableStateOf("")}
    var webDavAddress by remember(entryPlaybackKey){mutableStateOf("")}
    var webDavUser by remember(entryPlaybackKey){mutableStateOf("")}
    var webDavPassword by remember(entryPlaybackKey){mutableStateOf("")}
    LaunchedEffect(recordPlanDialog){
        if(!recordPlanDialog){
            if(webDavDraftTarget.isNotBlank())HayTvWebDavRecording.forget(context,webDavDraftTarget)
            webDavDraftTarget="";recordTargetUri="";recordTargetMode="Cihaz"
            webDavAddress="";webDavUser="";webDavPassword=""
        }
    }
    DisposableEffect(Unit){
        onDispose{if(webDavDraftTarget.isNotBlank())HayTvWebDavRecording.forget(context,webDavDraftTarget)}
    }

    var recordSeason by remember(entryPlaybackKey){mutableStateOf(Regex("(?i)S([0-9]+)E").find(currentChannel?.name.orEmpty())?.groupValues?.get(1)?:Regex("[0-9]+").find(currentChannel?.group.orEmpty())?.value.orEmpty())}
    var recordEpisode by remember(entryPlaybackKey){mutableStateOf(currentChannel?.name.orEmpty())}
    var recordYear by remember(entryPlaybackKey){mutableStateOf(currentChannel?.releaseYear.orEmpty())}
    var recordDate by remember(entryPlaybackKey){mutableStateOf(currentChannel?.releaseDate.orEmpty())}
    var recordRights by remember(entryPlaybackKey){mutableStateOf(false)}
    fun cancelForegroundPlan(){
        if(recordScheduledAt>0L){
            if(localRecordTarget.startsWith(HayTvWebDavRecording.PREFIX))HayTvWebDavRecording.forget(context,localRecordTarget)
            localRecordTarget="";recordScheduledAt=0L;scheduleRemaining=0;recordWallEnd=0L
        }
    }
    fun beginRecording(seconds: Int) {
        if(recordingActive)return
        if(!canRecord || !mayPlaySelectedEntry || entryPlaybackKey in lockedChannelKeys){
            if(localRecordTarget.startsWith(HayTvWebDavRecording.PREFIX))HayTvWebDavRecording.forget(context,localRecordTarget)
            localRecordTarget="";recordScheduledAt=0L;scheduleRemaining=0;recordWallEnd=0L
            return
        }
        if(!HayTvRecordingBudget.canStart(context)){
            if(localRecordTarget.startsWith(HayTvWebDavRecording.PREFIX))HayTvWebDavRecording.forget(context,localRecordTarget)
            localRecordTarget="";recordScheduledAt=0L;scheduleRemaining=0;recordWallEnd=0L
            android.widget.Toast.makeText(context,"Kayıt için ayrılan boş alan yetersiz.",android.widget.Toast.LENGTH_LONG).show()
            return
        }
        recordScheduledAt=0L; scheduleRemaining=0
        localTimeshiftEnabled=false;localTimeshiftUrl=null
        recordingLimit=seconds.coerceIn(60,7200);recordingElapsed=0
        localRecordId="haytv-dvr-"+java.util.UUID.randomUUID()
        recordControl.paused=false;recordControl.stopRequested=false
        recordingPaused=false;recordingFinishing=false;recordingActive=true
    }
    fun finishRecording(){
        if(recordingActive&&!recordingFinishing){
            recordingFinishing=true;recordControl.stopRequested=true
        }
    }
    fun toggleRecordingPause(){
        if(recordingActive&&!recordingFinishing){recordingPaused=!recordingPaused;recordControl.paused=recordingPaused}
    }
    LaunchedEffect(entryPlaybackKey,canRecord,mayPlaySelectedEntry,providerPlaybackUrl,loading){
        if(!detailRecordHandled&&detailRecordRequest!=null&&currentChannel?.sourceId==detailRecordRequest.first&&currentChannel?.id==detailRecordRequest.second&&mayPlaySelectedEntry&&providerPlaybackUrl.isNotBlank()&&!loading){
            detailRecordHandled=true
            if(canRecord&&entryPlaybackKey !in lockedChannelKeys){controlsVisible=true;recordPlanMode="Hızlı";recordPlanDialog=true}
            else android.widget.Toast.makeText(context,"Bu yayın için yerel HLS kayıt desteği bulunamadı.",android.widget.Toast.LENGTH_LONG).show()
        }
    }
    LaunchedEffect(recordScheduledAt,entryPlaybackKey,canLocalTimeshift,mayPlaySelectedEntry){
        val target=recordScheduledAt
        if(target>0L){
            while(System.currentTimeMillis()<target){
                scheduleRemaining=((target-System.currentTimeMillis()+999L)/1000L).coerceIn(0L,Int.MAX_VALUE.toLong()).toInt()
                delay(500L)
            }
            val remaining=if(recordWallEnd>0L)HayTvRecordingPlanPolicy.remainingLocalSeconds(recordWallEnd,System.currentTimeMillis()) else recordingLimit
            if(canLocalTimeshift&&mayPlaySelectedEntry&&entryPlaybackKey !in lockedChannelKeys&&remaining!=null){
                beginRecording(remaining)
            }else{
                cancelForegroundPlan()
                android.widget.Toast.makeText(context,"Planlanan kayıt başlayamadı; süre veya yayın erişimi sona erdi.",android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }
    LaunchedEffect(recordingActive,recordWallEnd){
        if(recordingActive&&recordWallEnd>0L){
            while(System.currentTimeMillis()<recordWallEnd)delay(500L)
            finishRecording()
        }
        if(!recordingActive&&recordScheduledAt==0L)recordWallEnd=0L
    }
    LaunchedEffect(recordingActive,recordingPaused,recordingFinishing){
        if(recordingActive&&!recordingPaused&&!recordingFinishing){
            while(recordingElapsed<recordingLimit){delay(1000L);recordingElapsed++}
            finishRecording()
        }
    }
    LaunchedEffect(recordingActive, entryPlaybackKey, providerPlaybackUrl, archiveSelection, mayPlaySelectedEntry, entryPlaybackKey in lockedChannelKeys) {
        if (!recordingActive) return@LaunchedEffect
        if (!canRecord || !mayPlaySelectedEntry || entryPlaybackKey in lockedChannelKeys || currentChannel == null) { recordingActive = false; return@LaunchedEffect }
        val capturedId=localRecordId
        val capturedTarget=localRecordTarget
        try {
            if(canVodRecord&&HayTvRecordings.directExtension(providerPlaybackUrl)!=null){
                HayTvRecordings.saveDirect(context,providerPlaybackUrl,localTimeshiftSource,localRecordTitle.ifBlank{currentChannel.name},recordingMeta,recordControl,capturedId)
            }else HayTvLocalTimeshift(context, providerPlaybackUrl, localTimeshiftSource,
                maxWindowSeconds = recordingLimit, maxBytes = 2L * 1024 * 1024 * 1024, recordingTitle = localRecordTitle.ifBlank{currentChannel.name}, recordingControl = recordControl, recordingMeta=recordingMeta,vod=canVodRecord,recordingId=capturedId).record { }
        } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
        catch (_: Exception) { android.widget.Toast.makeText(context, "Kayıt durdu. Varsa tamamlanan bölümler Kayıtlarım bölümünde saklandı.", android.widget.Toast.LENGTH_LONG).show() }
        finally {
            // The HLS recorder may finalize a valid partial snapshot even
            // after ON_STOP/content switch. Only enqueue its explicitly chosen
            // target after the local manifest and actual media are verified.
            // NonCancellable covers only the bounded local WorkManager handoff,
            // never a cloud transfer or stream download.
            if(capturedTarget.isNotBlank())withContext(kotlinx.coroutines.NonCancellable+Dispatchers.IO){
                if(runCatching{HayTvRecordingStorage.completedFiles(context,capturedId)}.isSuccess){
                    runCatching{HayTvDriveRecording.enqueueTarget(context,capturedTarget,capturedId)}
                        .onFailure{if(HayTvDriveRecording.status(context,capturedId).isBlank())
                            HayTvDriveRecording.status(context,capturedId,"Hedef aktarımı sıraya alınamadı; yerel kayıt korundu.")}
                }
            }
            recordingActive = false; recordingPaused = false; recordingFinishing = false; recordingRevision += 1
        }
    }
    LaunchedEffect(localTimeshiftEnabled, entryPlaybackKey, providerPlaybackUrl, archiveSelection, mayPlaySelectedEntry) {
        if (!localTimeshiftEnabled || !canLocalTimeshift || !mayPlaySelectedEntry) { localTimeshiftUrl = null; return@LaunchedEffect }
        try {
            HayTvLocalTimeshift(context, providerPlaybackUrl, localTimeshiftSource).record { url -> localTimeshiftUrl = url }
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            throw cancel
        } catch (e: Exception) {
            localTimeshiftUrl = null
            localTimeshiftEnabled = false
            android.widget.Toast.makeText(context, "Yerel Timeshift başlatılamadı veya durdu: " + (e.message?.takeIf { !it.contains("://") } ?: "Yayın hatası"), android.widget.Toast.LENGTH_LONG).show()
        }
    }
    DisposableEffect(playerLifecycleOwner, entryPlaybackKey) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) { if(nextEpisodeOffer!=null){nextEpisodeOffer=null;playbackRequested=false};cancelForegroundPlan();recordWallEnd=0L; recordingActive = false; localTimeshiftEnabled = false; localTimeshiftUrl = null }
        }
        playerLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { cancelForegroundPlan();playerLifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var cinemaAmbientOptIn by remember{mutableStateOf(prefs.getBoolean("cinema_ambient_v1",false))}
    var cinemaSurface by remember(entryPlaybackKey){mutableStateOf<android.view.SurfaceView?>(null)}
    val ambientStyle=LocalPlayerVisualStyle.current in setOf("cinema","html_theater")&&mediaMode in setOf("movie","series")
    fun ambientEligible()=canManageHayTvSources(context)&&mayPlaySelectedEntry&&!privateSaf&&!playerControlsLocked&&
        !multiViewDialog&&!recordingActive&&player.currentMediaItem?.mediaId==entryPlaybackKey&&player.isPlaying&&
        player.currentMediaItem?.localConfiguration?.drmConfiguration==null&&player.videoFormat!=null&&player.videoFormat?.drmInitData==null&&
        extractYouTubeVideoId(activePlaybackUrl)==null
    val cinemaAmbient=rememberHayTvCinemaAmbient(cinemaSurface,entryPlaybackKey,
        cinemaAmbientOptIn&&ambientStyle&&isPlaying&&ambientEligible()&&runCatching{android.provider.Settings.Global.getFloat(context.contentResolver,android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,1f)>0f}.getOrDefault(false),{ambientEligible()})
    val latestLocalTimeshiftFailure = rememberUpdatedState<() -> Boolean> {
        if (localTimeshiftUrl != null) {
            localTimeshiftUrl = null
            localTimeshiftEnabled = false
            true
        } else false
    }
    val latestAlternate = rememberUpdatedState<() -> Boolean> {
        if (archiveSelection == null && !localTimeshiftEnabled && alternateIndex + 1 < playbackUrls.size) {
            alternateIndex += 1
            true
        } else false
    }
    // The lock must gate every visual surface, not only the native ExoPlayer.
    val visiblePlaybackUrl = HayTvPlaybackPresentation.visibleUrl(activePlaybackUrl, mayPlaySelectedEntry)
    val hasPlayableContent=visiblePlaybackUrl.isNotBlank()&&currentChannel?.kind!="series"&&!portalResolving
    PlayerVisibility(playerPanelOpen||layoutPreview!=null,hasPlayableContent,isPlaying)
    LaunchedEffect(layoutPreview,playerModalOpen,entryPlaybackKey,historyProfile,panelTheme,mediaMode) {
        val preview=layoutPreview?:return@LaunchedEffect
        if(playerModalOpen || entryPlaybackKey!=layoutPreviewEntry ||layoutPreviewMode!=mediaMode||layoutPreviewTheme!=panelTheme|| AdvancedPrefs.get(context).profile!=HayalProfile.MAIN){cancelLayoutPreview();return@LaunchedEffect}
        // Starting a preview closes Settings. The selected media and session remain unchanged.
        while(layoutPreview==preview){
            val left=preview.deadline-android.os.SystemClock.elapsedRealtime()
            if(left<=0 || savedInfoLayout()!=preview.baseline ||HayTvInfoModeStore.read(context,panelTheme,mediaMode)!=layoutPreviewExpectedType){cancelLayoutPreview();break}
            layoutPreviewSeconds=((left+999)/1000).toInt()
            if(!controlsVisible)controlsVisible=true
            if(playerLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED).not()){cancelLayoutPreview();break}
            delay(200)
        }
    }
    fun previewDrawerOpen(preview:HayTvControlPreviewPolicy.Preview)=when(val draft=preview.draft){
        is HayTvControlPreviewPolicy.Draft.Panel->when(draft.kind){"epg"->epgDialog;"library"->libraryDialog;else->toolsDrawer}
        is HayTvControlPreviewPolicy.Draft.Quick->toolsDrawer
    }
    fun controlBaseline(preview:HayTvControlPreviewPolicy.Preview)=when(val draft=preview.draft){
        is HayTvControlPreviewPolicy.Draft.Panel->HayTvPanelStudioStore.read(context,preview.scope.theme,draft.kind)==draft.expected
        is HayTvControlPreviewPolicy.Draft.Quick->HayTvQuickControlStore.read(context,preview.scope.theme,preview.scope.mode)==draft.expected
    }
    fun cancelControlPreview(reopen:Boolean=false){
        val preview=controlPreview?:return
        controlPreview=null;controlPreviewSeconds=0
        when(val draft=preview.draft){
            is HayTvControlPreviewPolicy.Draft.Panel->when(draft.kind){"epg"->epgDialog=false;"library"->libraryDialog=false;else->toolsDrawer=false}
            is HayTvControlPreviewPolicy.Draft.Quick->toolsDrawer=false
        }
        if(reopen&&preview.scope==currentControlScope()&&canManageHayTvSources(context)&&!playerControlsLocked)settingsDialog=true
    }
    fun previewControlDraft(draft:HayTvControlPreviewPolicy.Draft):Boolean{
        if(!canManageHayTvSources(context)||!settingsDialog||playerControlsLocked||layoutPreview!=null||controlPreview!=null||
            recordingActive||recordingFinishing||multiViewDialog||!playerLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))return false
        val pending=HayTvControlPreviewPolicy.begin(currentControlScope(),draft,android.os.SystemClock.elapsedRealtime())?:return false
        if(!controlBaseline(pending))return false
        controlPreview=pending;controlPreviewSeconds=15;settingsDialog=false;controlsVisible=true;adaptiveTray="none"
        toolsDrawer=false;libraryDialog=false;epgDialog=false
        when(draft){
            is HayTvControlPreviewPolicy.Draft.Panel->when(draft.kind){"epg"->epgDialog=true;"library"->libraryDialog=true;else->toolsDrawer=true}
            is HayTvControlPreviewPolicy.Draft.Quick->{adaptiveToolsTab=0;toolsDrawer=true}
        }
        return true
    }
    fun confirmControlPreview(){
        val preview=controlPreview?:return
        if(!HayTvControlPreviewPolicy.valid(preview,currentControlScope(),android.os.SystemClock.elapsedRealtime(),
            canManageHayTvSources(context)&&!playerControlsLocked&&!recordingActive&&!recordingFinishing&&!multiViewDialog&&
                playerLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED),controlBaseline(preview))||
            !previewDrawerOpen(preview)||playerModalOpen){cancelControlPreview(false);return}
        val ok=when(val draft=preview.draft){
            is HayTvControlPreviewPolicy.Draft.Panel->HayTvPanelStudioStore.save(context,preview.scope.theme,draft.kind,draft.expected,draft.next).also{if(it)panelRevision++}
            is HayTvControlPreviewPolicy.Draft.Quick->HayTvQuickControlStore.save(context,preview.scope.theme,preview.scope.mode,draft.expected,draft.next).also{if(it)quickControlRevision++}
        }
        cancelControlPreview(true)
        if(!ok)android.widget.Toast.makeText(context,"Ayar veya oturum değişti. Önceki düzen korundu.",android.widget.Toast.LENGTH_SHORT).show()
    }
    LaunchedEffect(controlPreview,entryPlaybackKey,historyProfile,panelTheme,mediaMode,playerModalOpen,playerControlsLocked){
        val preview=controlPreview?:return@LaunchedEffect
        while(controlPreview==preview){
            if(!HayTvControlPreviewPolicy.valid(preview,currentControlScope(),android.os.SystemClock.elapsedRealtime(),
                    canManageHayTvSources(context)&&!playerControlsLocked&&!recordingActive&&!recordingFinishing&&!multiViewDialog&&
                        playerLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED),controlBaseline(preview))||
                !previewDrawerOpen(preview)||playerModalOpen){cancelControlPreview(false);break}
            controlPreviewSeconds=((preview.deadline-android.os.SystemClock.elapsedRealtime()+999L)/1000L).toInt().coerceAtLeast(0)
            if(!controlsVisible)controlsVisible=true
            delay(200L)
        }
    }
    val youtubeVideoId = remember(visiblePlaybackUrl) {
        extractYouTubeVideoId(visiblePlaybackUrl)
    }
    val refreshMatch=rememberHayPlayerRefreshRate(context,player,entryPlaybackKey,activePlaybackUrl,
        isTelevisionDevice && historyProfile=="MAIN" && mayPlaySelectedEntry &&
            currentChannel?.kind in setOf("movie","episode") && youtubeVideoId==null &&
            archiveSelection==null && !multiViewDialog && !localTimeshiftEnabled)

    // Scene marks must target the actual current prepared native film/episode, not a stale
    // selection or another preparation. Do not expose marks over HayCast.
    fun currentScenePlayback(): HayTvSceneBookmarkPolicy.Playback? {
        if (historyProfile != "MAIN" || !HayTvSceneBookmarkStore.allowed(context) || playerControlsLocked ||
            archiveSelection != null || localTimeshiftEnabled || youtubeVideoId != null) return null
        val live = channels.getOrNull(channelIndex) ?: return null
        if(live.sourceId==HAYTV_LOCAL_SAF_SOURCE)return null
        val liveMediaId = "${live.sourceId}|${live.id}"
        if (liveMediaId != entryPlaybackKey || liveMediaId in lockedChannelKeys && unlockedPlaybackKey != liveMediaId ||
            player.currentMediaItem?.mediaId != liveMediaId ||
            player.currentMediaItem?.localConfiguration?.uri?.toString() != activePlaybackUrl ||
            player.isCurrentMediaItemLive || !player.isCurrentMediaItemSeekable ||
            player.playbackState !in setOf(Player.STATE_READY, Player.STATE_ENDED)) return null
        val mediaKey = HayTvSceneBookmarkPolicy.mediaKey(live.sourceId, live.id, live.kind) ?: return null
        val token = player.currentMediaItem?.localConfiguration?.tag ?: return null
        return HayTvSceneBookmarkPolicy.Playback(
            HayTvSceneBookmarkPolicy.Scope(mediaKey, token), player.currentPosition, player.duration
        ).takeIf { it.valid() }
    }
    // Duration is reactive; provider/entry changes dismiss the previous scope even when
    // the new native preparation has not yet populated its timeline.
    val sceneAvailable = duration > 0L && currentScenePlayback() != null
    val activeSceneScope = if (sceneAvailable) currentScenePlayback()?.scope else null
    LaunchedEffect(entryPlaybackKey, activePlaybackUrl, activeSceneScope, favoriteProfile, playerControlsLocked) {
        if (sceneBookmarkScope != null && sceneBookmarkScope != activeSceneScope) sceneBookmarkScope = null
    }
    fun openSceneBookmarks() {
        val captured = currentScenePlayback() ?: return
        sceneBookmarkScope = captured.scope
        toolsDrawer = false; infoDialog = false
    }
    fun activePlayerIsPlaying(): Boolean = if (youtubeVideoId != null) youtubeIsPlaying else player.isPlaying
    fun playActivePlayer() {
        nextEpisodeOffer = null
        if(privateSaf&&currentChannel?.let{mayPlayHayTvLocalMedia(context,it)}!=true){
            playbackRequested=false;player.stop();player.clearMediaItems();privateSafAllowed=false
            playbackError="Yerel dosya izni artık geçerli değil.";return
        }
        if(currentChannel?.let{!familyAllowedFresh(it)}==true||historyProfile=="CHILD"&&archiveSelection!=null&&!HayTvFamilyAgeStore.read(context).allowUnknown){
            playbackRequested=false;player.pause();youtubePlayer?.pause();playbackError=familyDeniedMessage();return
        }
        if (visiblePlaybackUrl.isBlank()) {
            playbackError = if(!familyPermitted)familyDeniedMessage() else if (!mayPlaySelectedEntry) "Bu içerik PIN korumasında." else "Önce bir içerik seçin."
            return
        }
        if (HayalAudioFocusCoordinator.currentOwner() != HayalAudioFocusCoordinator.Owner.PLAYER) {
            if (!requestPlayerFocus(player)) return
        }
        playbackRequested = true
        playbackError = ""
        applyPlayerVolume(player)
        if (youtubeVideoId != null) youtubePlayer?.play() else {
            if (player.playbackState==Player.STATE_ENDED && mediaMode in setOf("movie","series")) player.seekTo(0L)
            player.play()
        }
    }
    fun pauseActivePlayer() {
        nextEpisodeOffer = null
        playbackRequested = false
        reconnectJob?.cancel(); reconnectJob = null
        HayalAudioFocusCoordinator.release(HayalAudioFocusCoordinator.Owner.PLAYER)
        if (youtubeVideoId != null) { youtubePlayer?.pause(); youtubeIsPlaying = false } else player.pause()
        isPlaying = false
    }
    val nativeAudioAllowed = favoriteProfile==HayalProfile.MAIN&&mayPlaySelectedEntry&&entryPlaybackKey !in lockedChannelKeys&&
        !playerControlsLocked&&youtubeVideoId==null&&!multiViewDialog&&HayRadioMini.entry==null&&visiblePlaybackUrl.isNotBlank()
    val fullAudioStudio=rememberHayPlayerAudioStudio(player,entryPlaybackKey,nativeAudioAllowed,nightVolumeEnabled,isPlaying)
    val outputRouteSource=currentChannel?.let{entry->sources.singleOrNull{it.id==entry.sourceId}}
    val outputRouteKey=outputRouteSource?.let(::hayTvAudioRouteSourceKey).orEmpty()
    fun freshOutputRouteTag():Any?{
        val item=channels.getOrNull(channelIndex)?:return null
        val source=outputRouteSource?:return null
        val tag=player.currentMediaItem?.localConfiguration?.tag?:return null
        val key=item.sourceId+"|"+item.id
        val builtin=(HAYALOS_BUILTIN_IPTV_SOURCES+HAYALOS_OPEN_FILMS).any{it.id==source.id}
        val consent=if(builtin)HayTvSourceConsent.builtInAllowed(context,source)else HayTvSourceConsent.accepted(context,source.address,source.type)
        return tag.takeIf{nativeAudioAllowed&&sourceOwner&&!privateSaf&&canManageHayTvSources(context)&&
            AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&key==entryPlaybackKey&&key==player.currentMediaItem?.mediaId&&
            frameTracker.owns(tag)&&source.id==item.sourceId&&sources.singleOrNull{it.id==source.id}==source&&consent&&
            key !in (lockedChannelKeys+prefs.getStringSet("locked_channels",emptySet()).orEmpty())&&familyAllowedFresh(item)&&
            !playerControlsLocked&&!multiViewDialog&&HayRadioMini.entry==null&&
            playerLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)}
    }
    val outputRoute=rememberHayTvAudioRoute(player,outputRouteKey,nativeAudioAllowed&&sourceOwner&&!privateSaf&&outputRouteKey.isNotBlank(),::freshOutputRouteTag)

    var nightBrightnessOptIn by remember{mutableStateOf(prefs.getBoolean("night_window_brightness_v1",false))}
    var nightBrightnessLevel by remember{mutableFloatStateOf(HayTvNightBrightnessPolicy.normalize(prefs.getFloat("night_window_brightness_level_v1",.35f)))}
    val nightBrightnessStatus=rememberHayTvNightBrightness(context,nightVolumeEnabled&&nightBrightnessOptIn&&nativeAudioAllowed,nightBrightnessLevel)
    var fullSpectrumOptIn by remember(entryPlaybackKey){mutableStateOf(false)}
    var spectrumRequestScope by remember{mutableStateOf("")}
    val latestSpectrumScope=rememberUpdatedState(entryPlaybackKey)
    val latestSpectrumAllowed=rememberUpdatedState(nativeAudioAllowed)
    val spectrumPermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->
        if(granted&&spectrumRequestScope==latestSpectrumScope.value&&latestSpectrumAllowed.value&&
            AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&HayalSections.enabled(context,"player"))fullSpectrumOptIn=true
        else fullSpectrumOptIn=false
        spectrumRequestScope=""
    }
    val spectrumVisible=settingsDialog&&adaptiveSettingsSection=="audio"&&mediaMode=="radio"
    val fullSpectrum=rememberHaySessionSpectrum(fullAudioStudio.session,fullSpectrumOptIn&&nativeAudioAllowed,isPlaying,spectrumVisible)
    var systemMediaOptIn by remember(historyProfile){mutableStateOf(false)}
    val nativeSessionScope=entryPlaybackKey
    val nativeSessionEnabled=systemMediaOptIn&&nativeAudioAllowed&&!privateSaf
    fun currentSystemMediaAllowed():Boolean{
        val current=channels.getOrNull(channelIndex)?:return false
        val key=current.sourceId+"|"+current.id
        return systemMediaOptIn&&canManageHayTvSources(context)&&AdvancedPrefs.get(context).profile.name==historyProfile&&
            current.sourceId!=HAYTV_LOCAL_SAF_SOURCE&&key==nativeSessionScope&&key==player.currentMediaItem?.mediaId&&
            key !in (lockedChannelKeys+prefs.getStringSet("locked_channels",emptySet()).orEmpty())&&
            !playerControlsLocked&&!multiViewDialog&&HayRadioMini.entry==null&&familyAllowedFresh(current)&&
            extractYouTubeVideoId(player.currentMediaItem?.localConfiguration?.uri?.toString().orEmpty())==null&&
            playerLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
    }
    val systemSeekable=nativeSessionEnabled&&currentChannel?.kind in setOf("movie","episode")&&archiveSelection==null&&
        !recordingActive&&!recordingFinishing&&duration>0&&player.currentMediaItem?.mediaId==entryPlaybackKey&&player.isCurrentMediaItemSeekable
    HayPlayerSystemMediaSession(nativeSessionEnabled,nativeSessionScope,currentChannel?.name.orEmpty(),isPlaying,
        player.playbackState==Player.STATE_BUFFERING,position,duration,playbackSpeed,systemSeekable,
        onPlay={if(currentSystemMediaAllowed())playActivePlayer()},onPause={if(currentSystemMediaAllowed())pauseActivePlayer()},
        onSeek={requested->if(currentSystemMediaAllowed()&&systemSeekable&&player.isCurrentMediaItemSeekable&&player.duration>0L&&requested in 0L..player.duration)player.seekTo(requested)})
    LaunchedEffect(allEntries,sourceById,familyState,historyProfile) {
        val catalog=withContext(Dispatchers.Default){
            allEntries.asSequence() .filter { it.sourceId!=HAYTV_LOCAL_SAF_SOURCE&&it.kind in setOf("live", "radio", "movie", "series", "episode")&&familySelectionAllowed(it) }
                .map { HayCastRemoteItem(it.sourceId, it.id, it.name, it.kind, it.group) }.toList()
        }
        if(AdvancedPrefs.get(context).profile.name==historyProfile)HayTvPhoneRemote.updateContentCatalog(context,catalog)
    }
    fun togglePlayback() { if (playbackRequested) pauseActivePlayer() else playActivePlayer() }
    val latestPlayerPosition = rememberUpdatedState(if (youtubeVideoId != null) (youtubeCurrentSecond * 1000f).toLong() else player.currentPosition.coerceAtLeast(0L))
    val latestYoutubeId = rememberUpdatedState(youtubeVideoId)
    val latestYoutubeSecond = rememberUpdatedState(youtubeCurrentSecond)
    val latestYoutubePlaying = rememberUpdatedState(youtubeIsPlaying)
    fun openTrackPicker(type: Int, title: String) {
        if (youtubeVideoId != null) {
            android.widget.Toast.makeText(context, "YouTube akışının parça ve kalite seçimi YouTube tarafından yönetilir.", android.widget.Toast.LENGTH_LONG).show()
            return
        }
        val tag=player.currentMediaItem?.localConfiguration?.tag
        if(!mayPlaySelectedEntry||playerControlsLocked||tag==null||!frameTracker.owns(tag)||player.currentMediaItem?.mediaId!=entryPlaybackKey){
            playbackError="Etkin oynatıcı parçası henüz doğrulanamadı.";return
        }
        trackDialogMediaTag=tag
        val choices = buildList {
            add(HayTvTrackChoice(-1, -1, if(type==C.TRACK_TYPE_VIDEO)"Otomatik • ağ hızına göre" else "Otomatik"))
            if(type==C.TRACK_TYPE_VIDEO)add(HayTvTrackChoice(-3,-1,"En yüksek desteklenen kalite"))
            if (type == C.TRACK_TYPE_TEXT) add(HayTvTrackChoice(-2, -1, "Altyazıyı kapat"))
            player.currentTracks.groups.forEachIndexed { groupIndex, group ->
                if (group.type == type) {
                    for (trackIndex in 0 until group.length) {
                        if (!group.isTrackSupported(trackIndex)) continue
                        val format = group.getTrackFormat(trackIndex)
                        val label = when (type) {
                            C.TRACK_TYPE_AUDIO -> listOfNotNull(
                                format.language?.takeIf { it.isNotBlank() }?.uppercase(Locale.ROOT),
                                format.label?.takeIf { it.isNotBlank() },
                                HayTvAudioChannelPolicy.label(format.channelCount),
                                format.sampleMimeType?.takeIf{it.isNotBlank()},
                                format.sampleRate.takeIf{it>0}?.let{"$it Hz"}
                            ).joinToString(" • ").ifBlank { "Ses ${trackIndex + 1}" }
                            C.TRACK_TYPE_VIDEO -> buildString {
                                append(if (format.height > 0) "${format.height}p" else "Video ${trackIndex + 1}")
                                if (format.bitrate > 0) append(" • ${format.bitrate / 1000} kbps")
                                if(format.frameRate>0f)append(" • ${format.frameRate.toInt()} fps")
                                append(" • "+hayVideoRange(format).label+" giriş")
                            }
                            else -> format.label?.takeIf { it.isNotBlank() } ?: "Parça ${trackIndex + 1}"
                        }
                        add(HayTvTrackChoice(groupIndex, trackIndex, label, group.mediaTrackGroup,format.channelCount,format))
                    }
                }
            }
        }
        if (choices.none { it.groupIndex >= 0 } && type != C.TRACK_TYPE_TEXT) {
            playbackError = if (type == C.TRACK_TYPE_AUDIO)
                "Bu yayında henüz seçilebilir bir ses parçası bulunamadı."
            else if (type == C.TRACK_TYPE_TEXT) "Bu yayında seçilebilir altyazı bulunamadı."
            else "Bu yayında henüz desteklenen görüntü parçası bulunamadı."
            return
        }
        trackChoices = if(type==C.TRACK_TYPE_VIDEO)choices.filter{it.groupIndex<0}+choices.filter{it.groupIndex>=0}.sortedWith(compareByDescending<HayTvTrackChoice>{player.currentTracks.groups[it.groupIndex].getTrackFormat(it.trackIndex).height}.thenByDescending{player.currentTracks.groups[it.groupIndex].getTrackFormat(it.trackIndex).bitrate}) else choices
        trackDialogTitle = if(type==C.TRACK_TYPE_AUDIO)"Ses dili ve kanal düzeni" else title
        trackDialogType = type
    }
    val recentEntries = remember(allEntries, recentEntryKeys) {
        recentEntryKeys.mapNotNull { key ->
            val sourceId = key.substringBefore("|")
            val entryId = key.substringAfter("|", "")
            allEntries.firstOrNull { it.sourceId == sourceId && it.id == entryId }
        }.take(12)
    }
    fun isEntryLocked(entry: IptvEntry): Boolean = (entry.sourceId + "|" + entry.id) in lockedChannelKeys
    val currentChannelIdForRetry = rememberUpdatedState(currentChannel?.let { "${it.sourceId}|${it.id}|$activePlaybackUrl" })
    val currentChannelForTracks = rememberUpdatedState(currentChannel)
    LaunchedEffect(currentChannel?.sourceId, currentChannel?.id, activePlaybackUrl) {
        reconnectJob?.cancel()
        reconnectJob = null
        reconnectAttempts = 0
        trackDialogType = C.TRACK_TYPE_UNKNOWN
        trackDialogMediaTag=null
        trackChoices = emptyList()
    }
    val isLiveContent = currentChannel?.kind == "live" && currentChannel?.let(::hayIsRadioEntry) != true
    val guideSource = if (isLiveContent) sources.firstOrNull { it.id == currentChannel?.sourceId } else null
    val manualGuide=rememberManualEpgState(guideSource,currentChannel,sourceOwner)
    val guideEntries=remember(manualGuide.entries){manualGuide.entries.filterNot(::hayIsRadioEntry)}
    val guideMappings=manualGuide.applied
    var fallbackRevision by remember{mutableIntStateOf(0)}
    var fallbackFeedback by remember(guideSource){mutableStateOf("")}
    val fallbackEnabled=remember(guideSource,fallbackRevision,historyProfile,epgRefreshSignal){
        guideSource?.let{HayTvEpgFallbackConsent.enabled(context,it)}==true
    }
    val guideConsentAllowed=guideSource?.let{source->source.id !in HAYALOS_BUILTIN_IPTV_SOURCES.map{it.id}||HayTvSourceConsent.builtInAllowed(context,source)}==true
    // A source/playlist/override/consent/profile change hides an older snapshot immediately.
    val guideScope=remember(guideSource,guideEntries,guideMappings,historyProfile,fallbackEnabled,guideConsentAllowed){Any()}
    val guideSeedAllowed=remember(guideSource,guideEntries,guideMappings,epgMappingRevision,epgRefreshSignal,initialSources,initialCatalog,fallbackEnabled,guideConsentAllowed){
        guideSource!=null&&guideConsentAllowed&&!fallbackEnabled&&guideMappings.isEmpty()&&epgMappingRevision==0&&epgRefreshSignal==0&&
            initialSources.orEmpty().contains(guideSource)&&initialCatalog.orEmpty().filter{it.sourceId==guideSource.id&&it.kind=="live"&&!hayIsRadioEntry(it)}==guideEntries
    }
    val guideReport=epgSnapshot?.takeIf{it.first===guideScope}?.second
    val programs=guideReport?.programs?:if(guideSeedAllowed)
        initialPrograms.orEmpty().filter{it.sourceId==guideSource?.id}else emptyList()
    fun freshGuideNow():Boolean{
        val source=guideSource?:return false
        val report=epgSnapshot?.takeIf{it.first===guideScope}?.second?:return false
        return HayTvEpgDisplayFreshness.fresh(report,System.currentTimeMillis(),epgLoading)&&
            AdvancedPrefs.get(context).profile.name==historyProfile&&HayalSections.enabled(context,"player")&&
            channels.getOrNull(channelIndex)?.sourceId==source.id&&sources.singleOrNull{it.id==source.id}==source&&
            HayTvEpgFallbackConsent.enabled(context,source)==fallbackEnabled&&
            (source.id !in HAYALOS_BUILTIN_IPTV_SOURCES.map{it.id}||HayTvSourceConsent.builtInAllowed(context,source))
    }
    val guideFresh=freshGuideNow()
    val guideReportMessage=guideReport?.let{report->
        val message=report.message()
        if(report.fresh&&!guideFresh)message+" • Yenileme bekleniyor; yeni plan oluşturulamaz."else message
    }?:if(guideSeedAllowed&&programs.isNotEmpty())"Ön yüklenen rehber; güncellik henüz doğrulanmadı."
        else if(epgLoading)"Rehber alınıyor…" else "Güncel rehber henüz doğrulanmadı."
    fun changeEpgFallback(enabled:Boolean){
        val source=guideSource?:return
        if(!canManageHayTvSources(context)||channels.getOrNull(channelIndex)?.sourceId!=source.id||
            sources.singleOrNull{it.id==source.id}!=source||!HayTvEpgFallbackConsent.eligible(source)||
            HayTvEpgFallbackConsent.enabled(context,source)!=fallbackEnabled)return
        val success=HayTvEpgFallbackConsent.set(context,source,enabled)
        fallbackFeedback=if(success){if(enabled)"Ek rehber izni kaydedildi; yeniden yükleniyor."else "Ek rehber izni kaldırıldı."}else "Ek rehber izni değiştirilemedi."
        epgSnapshot=null;epgCache.remove(source);epgReminderSelection=null
        fallbackRevision++;epgRefreshSignal++
    }
    LaunchedEffect(guideScope,epgRefreshSignal){
        val source=guideSource
        epgLoading=false;epgError="";epgSnapshot=null
        if(source==null)return@LaunchedEffect
        var forceGuideRefresh=epgRefreshSignal>0
        val requestedProfile=historyProfile
        val catalogKey=withContext(Dispatchers.Default){HayTvEpgSourcePolicy.catalogKey(guideEntries,guideMappings)}
        val guideCatalogKey=HayTvEpgDisplayFreshness.cacheKey(catalogKey,requestedProfile,fallbackEnabled)
        if(epgCache[source]?.second!=guideCatalogKey)epgCache.remove(source)
        fun stillCurrent()=AdvancedPrefs.get(context).profile.name==requestedProfile&&HayalSections.enabled(context,"player")&&
            channels.getOrNull(channelIndex)?.sourceId==source.id&&sources.singleOrNull{it.id==source.id}==source&&
            HayTvEpgFallbackConsent.enabled(context,source)==fallbackEnabled&&
            (source.id !in HAYALOS_BUILTIN_IPTV_SOURCES.map{it.id}||HayTvSourceConsent.builtInAllowed(context,source))
        if(!guideConsentAllowed){
            epgCache.remove(source)
            val denied=HayTvEpgReportPolicy.failure(HayTvGuideCause.DENIED)
            epgSnapshot=guideScope to denied;epgError=denied.message();return@LaunchedEffect
        }
        while(stillCurrent()){
            val cached=epgCache[source]?.takeIf{it.second==guideCatalogKey&&HayTvEpgDisplayFreshness.fresh(it.third,System.currentTimeMillis(),false)}
            val age=cached?.let{android.os.SystemClock.elapsedRealtime()-it.first}?:Long.MAX_VALUE
            if(cached!=null)epgSnapshot=guideScope to cached.third
            if(forceGuideRefresh||age>=15L*60_000L){
                epgLoading=true
                try{
                    val force=forceGuideRefresh
                    forceGuideRefresh=false
                    val report=loadHayTvEpgReport(context,source,guideEntries,force,guideMappings)
                    if(!stillCurrent())break
                    epgSnapshot=guideScope to report
                    epgError=if(report.fresh)""else report.message()
                    epgCache.remove(source)
                    if(HayTvEpgDisplayFreshness.fresh(report,System.currentTimeMillis(),false)&&requestedProfile=="MAIN"){
                        epgCache[source]=Triple(android.os.SystemClock.elapsedRealtime(),guideCatalogKey,report)
                        while(epgCache.size>2)epgCache.remove(epgCache.keys.first())
                        val entriesSnapshot=allEntries
                        withContext(Dispatchers.IO){
                            if(stillCurrent()&&canManageHayTvSources(context))try{
                                HayTvProgramReminders.rescheduleFromGuide(context,source.id,report.programs,stillFresh={stillCurrent()&&canManageHayTvSources(context)&&HayTvEpgDisplayFreshness.fresh(report,System.currentTimeMillis(),false)}){sId,iId->
                                    if(!canManageHayTvSources(context)||!stillCurrent())null
                                    else entriesSnapshot.singleOrNull{it.sourceId==sId&&it.id==iId}
                                }
                            }catch(cancel:kotlinx.coroutines.CancellationException){throw cancel}catch(_:Exception){/* Guide freshness is independent of reminder scheduling. */}
                        }
                    }
                }catch(cancel:kotlinx.coroutines.CancellationException){throw cancel}
                catch(_:Exception){
                    if(stillCurrent()){epgCache.remove(source);val failure=HayTvEpgReportPolicy.failure(HayTvGuideCause.UNKNOWN)
                        epgSnapshot=guideScope to failure;epgError=failure.message()}
                }finally{epgLoading=false}
            }
            delay(if(epgError.isNotBlank())2*60_000L else 15*60_000L)
        }
        if(!stillCurrent()){epgCache.remove(source);epgSnapshot=null;epgLoading=false}
    }
    var epgOffsetRevision by remember { mutableIntStateOf(0) }
    val canCorrectEpg = favoriteProfile == HayalProfile.MAIN && guideSource != null && currentChannel != null
    val currentEpgOffset = remember(currentChannel?.sourceId, currentChannel?.id, canCorrectEpg, epgOffsetRevision) {
        if (canCorrectEpg) currentChannel?.let { epgOffsetFor(it) } ?: 0 else 0
    }
    val setEpgOffset: (Int) -> Unit = { requested ->
        if (canCorrectEpg) currentChannel?.let { entry ->
            val corrected = HayTvEpgOffsetPolicy.normalize(requested)
            val key = HayTvEpgOffsetPolicy.key(entry.sourceId, entry.id)
            val editor = prefs.edit()
            if (corrected == 0) editor.remove(key) else editor.putInt(key, corrected)
            editor.apply()
            epgOffsetRevision++
        }
    }
    val editableGuideTarget=manualGuide.editableTarget
    val guide=rememberPlayerGuide(programs,currentChannel,guideSource,canCorrectEpg,epgOffsetRevision,guideMappings.keys)
    LaunchedEffect(guideScope,guideFresh){if(!guideFresh)epgReminderSelection=null}

    LaunchedEffect(currentChannel?.sourceId, currentChannel?.id, currentChannel?.name, currentChannel?.kind, guide.currentProgram?.title, isPlaying, volume, muted, playerControlsLocked, audioFocusGain, nightVolumeEnabled, nightVolumeLimit,mediaMode,guide.currentProgram,guide.nextProgram,guideFresh) {
        if (HayRadioMini.entry != null) return@LaunchedEffect
        if(privateSaf){HayTvPhoneRemote.updatePlayerStatus("","","",false);return@LaunchedEffect}
        HayTvPhoneRemote.updatePlayerStatus(
            title = currentChannel?.name.orEmpty(),
            kind = currentChannel?.kind.orEmpty(),
            program = if(guideFresh)guide.currentProgram?.title.orEmpty()else "",
            playing = isPlaying,
            volumePercent = (volume * 100).toInt(),
            muted = muted,
            controlsLocked = playerControlsLocked,
            effectiveVolumePercent = (HayTvNightVolumePolicy.output(volume, audioFocusGain, muted, nightVolumeEnabled, nightVolumeLimit) * 100).toInt(),
            nightVolumeLimitPercent = if (nightVolumeEnabled) nightVolumeLimit else null,
            guide=if(guideFresh&&mediaMode=="live"&&currentChannel!=null)HayCastGuidePolicy.Snapshot(
                guide.currentProgram?.let{HayCastGuidePolicy.Program(it.title,it.startMillis,it.endMillis)},
                guide.nextProgram?.let{HayCastGuidePolicy.Program(it.title,it.startMillis,it.endMillis)}
            )else null
        )
    }

    var groupingScope by remember(historyProfile){mutableStateOf<HayTvEpisodePersonalizationPolicy.Scope?>(null)}
    var episodeOverrides by remember(historyProfile){mutableStateOf<Map<String,HayTvEpisodePersonalizationPolicy.Coordinates>>(emptyMap())}
    fun overrideFor(entry:IptvEntry)=episodeOverrides[entry.id]?.takeIf{groupingScope?.owns(entry)==true}
    fun effectiveSeason(entry:IptvEntry)=HayTvEpisodePersonalizationPolicy.season(entry,overrideFor(entry))
    fun effectiveEpisode(entry:IptvEntry)=HayTvEpisodePersonalizationPolicy.episode(entry,overrideFor(entry))
    fun effectiveGroup(entry:IptvEntry)=HayTvEpisodePersonalizationPolicy.group(entry,overrideFor(entry))
    fun orderedPersonalEpisodes(source:IptvSource?,seriesId:String,entries:List<IptvEntry>):List<IptvEntry>{
        val ownerScope=HayTvEpisodePersonalizationPolicy.scope(source,seriesId)
        groupingScope=ownerScope
        episodeOverrides=HayTvEpisodePersonalizationPolicy.resolved(ownerScope,entries,HayTvEpisodePersonalizationStore.coordinates(context,ownerScope))
        return HayTvEpisodePersonalizationPolicy.ordered(entries,episodeOverrides)
    }
    val categoryItems = remember(mediaMode, radioFacetChannels, selectedSeries, favorites, categoryAliases,groupingScope,episodeOverrides) {
        val counts = linkedMapOf<String, Int>()
        fun count(key: String) { if (key.isNotBlank()) counts[key] = (counts[key] ?: 0) + 1 }
        val liveOrder = HayTvLiveCategoryPolicy.order
        val liveMode = mediaMode == "live" || mediaMode == "radio"
        counts["Tümü"] = radioFacetChannels.size
        if (liveMode) { counts["Favori TV"] = 0; counts["Favori Radyo"] = 0 } else counts["Favoriler"] = 0
        radioFacetChannels.forEach { entry ->
            val keys = linkedSetOf<String>()
            if (IptvVault.isFavorite(favorites, entry.id, entry.sourceId)) {
                keys.add(if (!liveMode) "Favoriler" else if (hayIsRadioEntry(entry)) "Favori Radyo" else "Favori TV")
            }
            val mapped=if(overrideFor(entry)?.season!=null)null else HayTvCategoryAliasPolicy.keys(categoryAliases,entry.sourceId,mediaMode,entry.group,selectedSeries!=null)
            if(mapped!=null)keys.addAll(mapped)
            else if(liveMode)keys.addAll(HayTvLiveCategoryPolicy.catalogKeys(entry.group))
            else keys.add(effectiveGroup(entry).trim())
            if(!liveMode&&selectedSeries==null)keys.addAll(entry.genre.split(",", "|", ";", "•").map{it.trim()})
            keys.remove("Tümü")
            keys.forEach(::count)
        }
        val order = if (liveMode) (listOf("Tümü", "Favori TV", "Favori Radyo") + liveOrder.filter { it in counts } + counts.keys).distinct()
            else if (selectedSeries != null) listOf("Tümü", "Favoriler") + counts.keys.filterNot { it in setOf("Tümü", "Favoriler") }
                .sortedBy { Regex("\\d+").find(it)?.value?.toIntOrNull() ?: Int.MAX_VALUE }
            else counts.keys.toList()
        order.map { key ->
            val title = if (key in setOf("Tümü", "Favoriler", "Favori TV", "Favori Radyo")) key else hayTranslateCategoryTitle(key)
            HayCategory(title, hayCategoryIcon(title, mediaMode), counts[key] ?: 0, hayCategoryAccent(title), key)
        }
    }

    fun belongsToCategory(entry: IptvEntry, selected: String): Boolean {
        if (selected == "Tümü") return true
        if (selected == "Favoriler") return IptvVault.isFavorite(favorites, entry.id, entry.sourceId)
        if (selected == "Favori TV") return IptvVault.isFavorite(favorites, entry.id, entry.sourceId) && !hayIsRadioEntry(entry)
        if (selected == "Favori Radyo") return IptvVault.isFavorite(favorites, entry.id, entry.sourceId) && hayIsRadioEntry(entry)
        val mapped=if(overrideFor(entry)?.season!=null)null else HayTvCategoryAliasPolicy.matches(categoryAliases,entry.sourceId,mediaMode,entry.group,selectedSeries!=null,selected)
        if(mapped!=null)return mapped||(mediaMode !in setOf("live","radio")&&selectedSeries==null&&entry.genre.split(",", "|", ";", "•").any{it.trim().equals(selected,true)})
        if (mediaMode == "live" || mediaMode == "radio") {
            return HayTvLiveCategoryPolicy.matches(entry.group,selected)
        }
        return effectiveGroup(entry).equals(selected, true) || entry.genre.split(",", "|", ";", "•").any { it.trim().equals(selected, true) }
    }

    fun chooseCatalogCategory(target: String) {
        category = target
        categoryMemory.select(mediaMode, target,
            rememberCatalogCategory && favoriteProfile == HayalProfile.MAIN, selectedSeries != null)
    }

    fun restoreCatalogCategory(): Boolean {
        val restored = categoryMemory.restore(mediaMode,
            rememberCatalogCategory && favoriteProfile == HayalProfile.MAIN && selectedSeries == null,
            hiddenCategories) { key -> channels.any { groupVisible(it,mediaMode,selectedSeries!=null)&&belongsToCategory(it, key) } } ?: return false
        category = restored
        channelIndex = channels.indexOfFirst { groupVisible(it,mediaMode,selectedSeries!=null)&&belongsToCategory(it, restored)&&familySelectionAllowed(it) }
        return true
    }

    val visibleCategoryItems = remember(categoryItems, hiddenCategories, categoryPins, mediaMode, selectedSeries) {
        val visible = categoryItems.filter { it.title == "Tümü" || it.filterKey !in hiddenCategories }
        val byKey = visible.associateBy { it.filterKey }
        HayTvCategoryPinPolicy.order(visible.map { it.filterKey }, categoryPins, mediaMode, selectedSeries != null)
            .mapNotNull(byKey::get)
    }
    val filteredChannels = remember(radioFacetChannels, category, favorites, mediaMode, selectedSeries, favoriteOrderKeys,sortCatalogAz,categoryAliases,groupingScope,episodeOverrides) {
        val filtered = radioFacetChannels.filter { belongsToCategory(it, category) }
        if (category in setOf("Favoriler", "Favori TV", "Favori Radyo")) {
            val order = favoriteOrderKeys.withIndex().associate { it.value to it.index }
            filtered.sortedWith(compareBy<IptvEntry> { order[it.sourceId + "|" + it.id] ?: Int.MAX_VALUE }.thenBy { it.name.lowercase(Locale("tr", "TR")) })
        } else if(sortCatalogAz&&selectedSeries==null)filtered.sortedBy{it.name.lowercase(Locale.forLanguageTag("tr-TR"))} else filtered
    }
    val modeCounts = remember(allEntries, favorites, hiddenSourceGroups, groupFingerprints, sourceOwner) {
        val result = IntArray(6)
        allEntries.forEach { item ->
            val rootMode=when(item.kind){"live","radio"->if(hayIsRadioEntry(item))"radio"else "live";"movie"->"movie";else->"series"}
            if(!groupVisible(item,rootMode,item.kind=="episode"))return@forEach
            when (item.kind) {
                "live", "radio" -> if (hayIsRadioEntry(item)) { result[3]++; if (IptvVault.isFavorite(favorites, item.id, item.sourceId)) result[5]++ }
                    else { result[0]++; if (IptvVault.isFavorite(favorites, item.id, item.sourceId)) result[4]++ }
                "movie" -> result[2]++
                "series", "episode" -> result[1]++
            }
        }
        result
    }
    val shownChannels = remember(filteredChannels, searchText,groupingScope,episodeOverrides) {
        val search = HayTvSearchQuery(searchText)
        if (searchText.isBlank()) filteredChannels else filteredChannels.filter {
            search.entry(it.kind, it.name, effectiveGroup(it), it.genre, it.description, it.releaseYear,
                it.cast, it.director,
                if(it.kind=="episode")effectiveSeason(it) else it.seasonNumber,
                if(it.kind=="episode")effectiveEpisode(it)?:HayTvAdaptivePolicy.episode(it.portalEpisodeNumber,it.name) else it.episodeNumber)
        }
    }
    // Phone second-screen: only the active owner live rail, no URL, token or private file data.
    LaunchedEffect(shownChannels,currentChannel,guide.channelPrograms,guideFresh,historyProfile,privateSaf,localMediaBrowserOpen,
        playerModalOpen,playerControlsLocked,recordingActive,recordingFinishing,recordScheduledAt,lockedChannelKeys,mediaMode,sourceById){
        try {
            while(true){
                val active=currentChannel
                val allowed=active!=null&&active.kind=="live"&&!hayIsRadioEntry(active)&&!privateSaf&&
                    historyProfile=="MAIN"&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&canManageHayTvSources(context)&&
                    playerLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)&&
                    mediaMode=="live"&&!localMediaBrowserOpen&&!playerModalOpen&&!playerControlsLocked&&
                    !recordingActive&&!recordingFinishing&&recordScheduledAt<=0L&&
                    ("${active.sourceId}|${active.id}") !in lockedChannelKeys&&familyAllowedFresh(active)
                if(allowed&&active!=null){
                    fun permitted(entry:IptvEntry):Boolean {
                        if(entry.kind!="live"||hayIsRadioEntry(entry)||entry.sourceId==HAYTV_LOCAL_SAF_SOURCE||
                            !familyAllowedFresh(entry)||("${entry.sourceId}|${entry.id}") in lockedChannelKeys||
                            ("${entry.sourceId}|${entry.id}") in prefs.getStringSet("locked_channels",emptySet()).orEmpty())return false
                        val source=sourceById[entry.sourceId]?:return false
                        return HayTvSourceConsent.accepted(context,source.address,source.type)
                    }
                    val index=shownChannels.indexOfFirst{it.id==active.id&&it.sourceId==active.sourceId}
                    val rail=if(index<0||!permitted(active))emptyList()else {
                        val start=(index-5).coerceAtLeast(0).coerceAtMost((shownChannels.size-11).coerceAtLeast(0))
                        val window=shownChannels.drop(start).take(11).filter(::permitted).map{
                            HayCastRemoteItem(it.sourceId,it.id,it.name,it.kind,it.group)
                        }
                        HayCastSecondScreenPolicy.window(window,active.sourceId,active.id)
                    }
                    val epg=if(rail.isNotEmpty()&&freshGuideNow())HayCastSecondScreenPolicy.upcoming(
                        guide.channelPrograms.map{HayCastSecondScreenPolicy.Program(it.title,it.startMillis,it.endMillis)},System.currentTimeMillis())
                        else emptyList()
                    HayTvPhoneRemote.updateSecondScreen(if(rail.isEmpty())null else HayCastSecondScreenPolicy.Snapshot(
                        rail,epg,android.os.SystemClock.elapsedRealtime()))
                }else HayTvPhoneRemote.updateSecondScreen(null)
                delay(3000L)
            }
        } finally { HayTvPhoneRemote.updateSecondScreen(null) }
    }
    val selectedChannelPosition = remember(shownChannels, currentChannel?.id, currentChannel?.sourceId) {
        shownChannels.indexOfFirst { it.id == currentChannel?.id && it.sourceId == currentChannel?.sourceId }.coerceAtLeast(0)
    }
    LaunchedEffect(shownChannels, currentChannel?.id, currentChannel?.sourceId) {
        browseChannelIndex = selectedChannelPosition
    }
    // Keep the complete channel sequence available to D-pad focus traversal.
    // The old fixed 6/8-item window caused focus to wrap back to the first items.
    val visibleChannels = shownChannels
    val channelRailItemIds = remember(visibleChannels) { visibleChannels.map { "${it.sourceId}|${it.id}" } }
    val channelRailSection = "hayplayer_rail_${mediaMode}_${category}"
    // LazyListState owns orientation-specific remeasurement and pinned-item internals.
    // Atlas uses a vertical LazyColumn; Prism uses a horizontal LazyRow. Preserve the
    // durable logical section while giving each renderer a fresh live state on a style
    // or theme switch, so the new viewport cannot inherit a detached focus pin.
    val channelRailState = key(LocalTheme.current.id, LocalPlayerVisualStyle.current) {
        rememberHayalLazyListState(channelRailSection, itemCount = visibleChannels.size, itemIds = channelRailItemIds)
    }

    fun setMediaMode(mode: String, sourceId: String? = null) {
        backupSession=null
        nextEpisodeOffer = null
        manualSelectionGeneration += 1
        playbackRequested = autoPlayNewContent
        browseModeHold=mode in setOf("movie","series")
        adaptiveTray = "none";toolsDrawer=false;libraryDialog=false;epgDialog=false
        loading=false
        remoteNavigationPulse++
        browseFocusSignal += 1
        if (mode == "radio") {
            if(mediaMode!=mode||sourceId!=null){radioCountryFilter=null;radioGenreFilter=null}
            selectedRadioSource = sourceId; radioReloadSignal += 1
        }
        if (mediaMode != mode) searchText = ""
        if (selectedSeries != null) searchText = ""
        mediaMode = mode
        selectedSeries = null
        category = "Tümü"
        val available = if (sourceId == null) allEntries else allEntries.filter { it.sourceId == sourceId }
        channels = when (mode) {
            "live" -> available.filter { it.kind == "live" && !hayIsRadioEntry(it) }
            "radio" -> available.filter { hayIsRadioEntry(it) }
            "movie" -> available.filter { it.kind == "movie" }
            else -> available.filter { it.kind == "series" }
        }
        channelIndex = channels.indexOfFirst { groupVisible(it,mode,false)&&familySelectionAllowed(it) }
        val restoredCategory = sourceId == null && restoreCatalogCategory()
        if (!restoredCategory && mode == "live" && startWithFavorites) {
            val firstFavorite = channels.indexOfFirst { groupVisible(it,mode,false)&&familySelectionAllowed(it)&&IptvVault.isFavorite(favorites, it.id, it.sourceId) }
            if (firstFavorite >= 0) {
                channelIndex = firstFavorite
                category = "Favori TV"
            }
        }
        controlsVisible = true
    }

    val paletteBrowseRequest=QuickPaletteBrowseRequest.request
    LaunchedEffect(paletteBrowseRequest){
        val destination=QuickPaletteBrowseRequest.consume(context,paletteBrowseRequest)?:return@LaunchedEffect
        setMediaMode(destination)
        playbackRequested=false
        controlsVisible=true
        adaptiveTray="channels"
    }

    LaunchedEffect(mediaMode, selectedRadioSource, radioReloadSignal) {
        if (mediaMode == "radio") {
            val radioSource = sources.firstOrNull { it.type == "radio-browser" } ?: HAYALOS_BUILTIN_IPTV_SOURCES.last()
            // Opening a station from an imported source must never trigger the unrelated
            // built-in directory's consent screen or replace the currently selected station.
            if (!HayTvRadioDirectoryPolicy.shouldLoad(selectedRadioSource, radioSource.id,
                    channels.any { hayIsRadioEntry(it) }, pendingHomeOpen?.first == radioSource.id)) return@LaunchedEffect
            if(!HayTvSourceConsent.builtInAllowed(context,radioSource)){sourceError="Radyo dizinini kişisel kaynak olarak kullanmak için önce yayın hakkını kontrol edip onay ver.";sourceCenterVisible=true;return@LaunchedEffect}
            if (channels.any { it.sourceId == radioSource.id } && pendingHomeOpen?.first != radioSource.id) return@LaunchedEffect
            val generation=manualSelectionGeneration
            loading = true
            try {
                val directory = runCatching { loadHayTvEntries(context, radioSource, preferCache = true) }
                    .getOrDefault(emptyList())
                    .map { it.copy(sourceId = radioSource.id) }
                if (directory.isNotEmpty()) {
                    launch(Dispatchers.IO) { IptvHomeContentRepository.save(context, radioSource, directory) }
                    val merged = (allEntries.filterNot {
                        it.sourceId == "radio-browser" || it.sourceId == radioSource.id
                    } + directory).distinctBy { it.sourceId + "|" + it.id }
                    allEntries = merged
                    if(mediaMode!="radio"||manualSelectionGeneration!=generation)return@LaunchedEffect
                    activeSourceId = radioSource.id
                    sourceError = ""
                    channels = merged.filter { (selectedRadioSource == null || it.sourceId == radioSource.id) && hayIsRadioEntry(it) }
                    if (channels.isNotEmpty()) {
                        val requestedRadioId = pendingHomeOpen?.takeIf { it.first == radioSource.id }?.second
                        channelIndex = channels.indexOfFirst { it.id == requestedRadioId }.takeIf { it >= 0 } ?: channels.indexOfFirst { groupVisible(it,"radio",false) }
                    }
                } else {
                    sourceError = "Türkiye radyo kataloğu şu anda alınamadı. İnternet bağlantısını kontrol edip yeniden deneyin."
                }
            } finally {
                loading = false
            }
        }
    }

    fun importSourceFromCenter(name: String, address: String, type: String, username: String, password: String, epg: String, profile: HayTvPortalProfile) {
        if (!canManageHayTvSources(context)) return
        scope.launch {
            if (!canManageHayTvSources(context)) return@launch
            sourceCenterLoading = true
            sourceCenterError = ""
            val builtIn = HayTvSourceConsent.builtInForImport(address, type)
            if (builtIn != null) {
                if (!HayTvSourceConsent.builtInAllowed(context, builtIn)) {
                    sourceCenterVisible = true
                    sourceCenterError = "Topluluk dizinini kişisel kaynak olarak eklemek için önce kullanım onayı ver."
                    sourceCenterLoading = false
                    return@launch
                }
                sourceCenterVisible = false
                activeSourceId = builtIn.id
                if (builtIn.type == "radio-browser") {
                    val refreshed = loadHayTvEntries(context, builtIn)
                    allEntries = allEntries.filterNot { it.sourceId == builtIn.id } + refreshed
                    launch(Dispatchers.IO) { IptvHomeContentRepository.save(context, builtIn, refreshed) }
                    setMediaMode("radio", builtIn.id)
                    sourceCenterLoading = false
                    return@launch
                }
                var builtInEntries = allEntries.filter { it.sourceId == builtIn.id }
                if (builtInEntries.isEmpty() || TurkiyeCatalog.includes(builtIn)) {
                    builtInEntries = runCatching {
                        loadHayTvEntries(context, builtIn).map { it.copy(sourceId = builtIn.id) }
                    }.getOrDefault(emptyList())
                    if (builtInEntries.isNotEmpty()) {
                        allEntries = allEntries.filterNot { it.sourceId == builtIn.id } + builtInEntries
                    }
                }
                if (builtInEntries.isNotEmpty()) { IptvHomeContentRepository.save(context,builtIn,builtInEntries);setMediaMode(if(builtIn.type=="open-films")"movie" else "live", builtIn.id); sourceCenterVisible = false }
                else { sourceCenterVisible = true; sourceCenterError = "Türkiye TV kataloğu şu anda alınamadı. Daha sonra yeniden deneyin." }
                sourceCenterLoading = false
                return@launch
            }
            val source = IptvSource(
                id = "haytv-" + (type+"|"+address+"|"+username).hashCode(),
                name = name.trim().ifBlank { "HayTv Kaynağı" },
                type = type,
                address = address.trim(),
                username = username,
                password = password,
                epgUrl = epg, portalModel = profile.model, portalSerial = profile.serial,
                portalDeviceId = profile.deviceId, portalTimeZone = profile.zone
            )
            runCatching {
                require(source.address.isNotBlank()) { "Kaynak adresi boş olamaz." }
                require(source.type != "xtream" || (source.username.isNotBlank() && source.password.isNotBlank())) {
                    "Xtream kullanıcı adı ve şifresi gerekli."
                }
                val entries = loadHayTvEntries(context, source)
                require(entries.any { it.kind in setOf("live", "radio", "movie", "series", "episode") }) {
                    "Kaynakta içe aktarılabilir TV, film veya dizi içeriği bulunamadı."
                }
                val taggedEntries = entries.map { it.copy(sourceId = source.id) }
                require(canManageHayTvSources(context)) { "Kaynak yönetimi ana profile özeldir." }
                val saved = IptvVault.loadForWrite(context).filterNot { it.id == source.id } + source
                IptvVault.save(context, saved)
                IptvHomeContentRepository.save(context, source, taggedEntries)
                sources = HAYALOS_BUILTIN_IPTV_SOURCES + HAYALOS_OPEN_FILMS + saved
                activeSourceId = source.id
                allEntries = allEntries.filterNot { it.sourceId == source.id } + taggedEntries
                val initialMode = when {
                    taggedEntries.any { it.kind == "live" && !hayIsRadioEntry(it) } -> "live"
                    taggedEntries.any { hayIsRadioEntry(it) } -> "radio"
                    taggedEntries.any { it.kind == "movie" } -> "movie"
                    else -> "series"
                }
                setMediaMode(initialMode, source.id)
                sourceCenterVisible = false
            }.onFailure {
                sourceCenterError = "Kaynak içe aktarılamadı. Bağlantıyı ve formatı kontrol et; mevcut kayıtlar korundu."
            }
            sourceCenterLoading = false
        }
    }

    fun hasParentalPinConfigured(): Boolean {
        if (IptvPreferences.hasParentalPin(context)) return true
        val legacyPin = prefs.getString("parental_pin", "").orEmpty()
        if (legacyPin.isBlank()) return false
        IptvPreferences.setParentalPin(context, legacyPin)
        prefs.edit().remove("parental_pin").apply()
        return true
    }
    fun verifyParentalPin(input: String): Boolean {
        if (IptvPreferences.hasParentalPin(context)) return IptvPreferences.verifyParentalPin(context, input)
        val legacyPin = prefs.getString("parental_pin", "").orEmpty()
        if (legacyPin.isBlank() || legacyPin != input) return false
        IptvPreferences.setParentalPin(context, legacyPin)
        prefs.edit().remove("parental_pin").apply()
        return true
    }
    fun openEntry(entry: IptvEntry, resumeEpisodeId: String? = null) {
        if(!openingCrossFallback)backupSession=null
        nextEpisodeOffer = null
        manualSelectionGeneration += 1
        val entryKey = entry.sourceId + "|" + entry.id
        if(entry.sourceId==HAYTV_LOCAL_SAF_SOURCE){
            if(!mayPlayHayTvLocalMedia(context,entry)){playbackError="Yerel dosya yalnız Ana profilde geçerli izinle açılabilir.";controlsVisible=true;return}
            // Private in-memory selection only. Never add this entry to allEntries, sources, favorites or history.
            captionEnabled=false;captionDialog=false;castDialog=false;remotePendingEntry=null;remotePendingEntryKey=""
            unlockedPlaybackKey="";authorizedUnlockKey="";playbackRequested=true;selectedSeries=null;channels=listOf(entry);channelIndex=0
            activeSourceId=HAYTV_LOCAL_SAF_SOURCE;mediaMode=if(entry.kind=="radio")"radio"else "movie"
            category="Tümü";searchText="";adaptiveTray="none";browseModeHold=false;libraryDialog=false;localMediaBrowserOpen=false
            controlsVisible=false;playbackError="";sourceError="";loading=false
            return
        }
        if(entry.kind!="series"&&!familyAllowedFresh(entry)){playbackError=familyDeniedMessage();controlsVisible=true;return}
        if (entryKey in lockedChannelKeys && authorizedUnlockKey != entryKey && unlockedPlaybackKey != entryKey) {
            pendingLockedEntry = entry
            pinInput = ""
            pinError = ""
            if (!hasParentalPinConfigured()) pinSetupDialog = true else pinDialog = true
            return
        }
        if (authorizedUnlockKey == entryKey) { unlockedPlaybackKey = entryKey; authorizedUnlockKey = "" } else if (unlockedPlaybackKey != entryKey) unlockedPlaybackKey = ""
        playbackRequested = true
        recentEntryKeys = (listOf(entryKey) + recentEntryKeys.filterNot { it == entryKey }).take(12)
        if (historyProfile == AdvancedPrefs.get(context).profile.name)
            HayTvHistoryScope.recentKey(historyProfile)?.let { prefs.edit().putString(it, recentEntryKeys.joinToString("\n")).apply() }
        val source = sources.firstOrNull { it.id == entry.sourceId }
        if (activeSourceId != entry.sourceId) activeSourceId = entry.sourceId
        if (entry.kind == "series") {
            browseModeHold=true
            channels=emptyList();channelIndex=0
            val selectionGeneration = manualSelectionGeneration
            val seriesId = HayTvNextEpisodePolicy.seriesIdentity(entry.id, entry.seriesId)
            searchText = "" // Series title search must not hide the new episode list.
            mediaMode = "series"
            selectedSeries = entry.copy(seriesId = seriesId)
            category = "Tümü"
            adaptiveTray = "channels"
            controlsVisible = true
            loading = true
            scope.launch {
                sourceError = ""
                runCatching {
                    val loaded = when (source?.type) {
                        "xtream", "stalker" -> source?.let { loadHayTvEpisodes(it, entry) }.orEmpty()
                        "stremio" -> source?.let { loadHayTvStremioEpisodes(it, entry.copy(seriesId = seriesId)) }.orEmpty()
                        else -> allEntries.filter { it.kind == "episode" && it.seriesId == seriesId && it.sourceId == entry.sourceId }
                    }
                    loaded.map { it.copy(sourceId = entry.sourceId, seriesId = seriesId) }
                        .sortedWith(
                            compareBy<IptvEntry>(
                                { it.seasonNumber ?: HayTvAdaptivePolicy.season(it.group, it.name) ?: Int.MAX_VALUE },
                                { it.episodeNumber ?: HayTvAdaptivePolicy.episode("", it.name) ?: Int.MAX_VALUE },
                                { it.name.lowercase(Locale("tr", "TR")) }
                            )
                        )
                }.onSuccess { episodes ->
                    if (selectionGeneration != manualSelectionGeneration) return@onSuccess
                    if (episodes.isEmpty()) {
                        sourceError = "Bu dizi için sezon veya bölüm bulunamadı."
                        channels = emptyList()
                        channelIndex = 0
                    } else {
                        allEntries = allEntries.filterNot {
                            it.kind == "episode" && it.sourceId == entry.sourceId && it.seriesId == seriesId
                        } + episodes
                        channels = orderedPersonalEpisodes(source,seriesId,episodes)
                        channelIndex = channels.indexOfFirst { it.id == resumeEpisodeId&&familyAllowed(it) }.takeIf{it>=0}
                            ?:channels.indexOfFirst{familyAllowed(it)}
                    }
                }.onFailure { if (selectionGeneration == manualSelectionGeneration) sourceError = "Dizi bölümleri yüklenemedi." }
                if(selectionGeneration==manualSelectionGeneration)loading = false
            }
            return
        }

        browseModeHold=false
        loading=false
        val targetMode = when {
            entry.kind == "movie" -> "movie"
            entry.kind == "episode" -> "series"
            hayIsRadioEntry(entry) -> "radio"
            else -> "live"
        }
        val keepCurrentList = mediaMode == targetMode && channels.any { it.id == entry.id && it.sourceId == entry.sourceId }
        if (!keepCurrentList) searchText = ""
        mediaMode = targetMode
        if (!keepCurrentList) category = "Tümü"
        if (entry.kind == "episode") {
            if (selectedSeries?.sourceId != entry.sourceId || selectedSeries?.seriesId != entry.seriesId) {
                selectedSeries = if (entry.seriesId.isNotBlank()) allEntries.firstOrNull {
                    it.kind == "series" && it.sourceId == entry.sourceId &&
                        HayTvNextEpisodePolicy.seriesIdentity(it.id, it.seriesId) == entry.seriesId
                }?.copy(seriesId = entry.seriesId) else null
            }
            val episodeList = if (entry.seriesId.isBlank()) listOf(entry) else allEntries.filter {
                it.kind == "episode" && it.sourceId == entry.sourceId && it.seriesId == entry.seriesId
            }
            channels = orderedPersonalEpisodes(source,entry.seriesId,episodeList.ifEmpty { listOf(entry) })
        } else {
            selectedSeries = null
            if (!keepCurrentList) channels = when (targetMode) {
                "movie" -> allEntries.filter { it.kind == "movie" }
                "radio" -> allEntries.filter { hayIsRadioEntry(it) }
                else -> allEntries.filter { it.kind == "live" && !hayIsRadioEntry(it) }
            }
        }

        val index = channels.indexOfFirst { it.id == entry.id && it.sourceId == entry.sourceId }
        if (source?.type in setOf("stremio", "stalker") || entry.streamUrl.isNotBlank()) {
            if (index >= 0) channelIndex = index
            else {
                channels = channels + entry
                channelIndex = channels.lastIndex
            }
            if (entryKey == entryPlaybackKey && needsPortalResolution && resolvedPortalEntry == null && !portalResolving) portalResolutionAttempt += 1
        } else {
            sourceError = "Bu içerik için oynatılabilir yayın adresi bulunamadı."
        }
    }

    fun selectChannel(index: Int) {
        if (shownChannels.isEmpty()) return
        val safeIndex = index.coerceIn(0, shownChannels.lastIndex)
        val target = shownChannels[safeIndex]
        if(target.kind!="series"&&!familyAllowedFresh(target)){playbackError=familyDeniedMessage();controlsVisible=true;return}
        val sameItem = target.id == currentChannel?.id && target.sourceId == currentChannel?.sourceId
        browseChannelIndex = safeIndex
        if (sameItem && mayPlaySelectedEntry && target.kind!="series" && (!needsPortalResolution || resolvedPortalEntry != null || portalResolving)) {
            browseModeHold=false;adaptiveTray="none"
            if(!playbackRequested||player.playbackState==Player.STATE_ENDED){
                if(player.playbackState==Player.STATE_ENDED)player.seekTo(0L)
                playActivePlayer();controlsVisible=true
            }else controlsVisible=false
        }
        else { if (target.kind != "series") adaptiveTray = "none"; openEntry(target) }
    }

    fun moveBrowseChannel(delta: Int) {
        if (shownChannels.isEmpty()) return
        browseChannelIndex = (browseChannelIndex + delta).coerceIn(0, shownChannels.lastIndex)
        browseFocusSignal += 1
        controlsVisible = true
    }

    fun stepChannel(delta: Int) {
        val active = channels.getOrNull(channelIndex) ?: currentChannel
        val episodes = active?.kind == "episode"
        val navigationItems = if (episodes && active != null) channels.filter {
            it.kind == "episode" && it.sourceId == active.sourceId && it.seriesId == active.seriesId
        } else shownChannels
        if (navigationItems.isEmpty()) return
        val currentPosition = navigationItems.indexOfFirst { it.id == active?.id && it.sourceId == active?.sourceId }
        if (episodes && currentPosition < 0) return
        val nextPosition = if (episodes && currentPosition >= 0) (currentPosition + delta).coerceIn(0, navigationItems.lastIndex)
            else hayTvNextChannelIndex(currentPosition, delta, navigationItems.size)
        val item = navigationItems[nextPosition]
        if (item.id != active?.id || item.sourceId != active?.sourceId) openEntry(item)
        // Playback navigation must not force the overlay/menu open.
    }

    fun stepChannelPage(delta: Int) {
        if (delta == 0) return
        // Refreshes can change logos, stream addresses and EPG fields without changing the channel.
        val active = channels.getOrNull(channelIndex) ?: currentChannel
        val navigationItems = if (active?.kind == "episode") channels.filter {
            it.kind == "episode" && it.sourceId == active.sourceId && it.seriesId == active.seriesId
        } else shownChannels
        if (navigationItems.isEmpty()) return
        val currentPosition = navigationItems.indexOfFirst { it.id == active?.id && it.sourceId == active?.sourceId }
        if (active?.kind == "episode" && currentPosition < 0) return
        val item = navigationItems.getOrNull(hayTvChannelPageIndex(currentPosition, delta, navigationItems.size)) ?: return
        if (item.id != active?.id || item.sourceId != active?.sourceId) openEntry(item)
    }

    fun seekBy(delta: Long) {
        if (youtubeVideoId != null) { youtubePlayer?.seekTo((youtubeCurrentSecond + delta / 1000f).coerceAtLeast(0f)); return }
        val length = player.duration
        if (length > 0L && player.isCurrentMediaItemSeekable) {
            player.seekTo((player.currentPosition + delta).coerceIn(0L, length))
        } else if (mediaMode == "live") {
            playbackError = "Bu yayın geri/ileri sarmayı desteklemiyor."
        }
    }

    val archiveTimelineScope=remember(entryPlaybackKey,archiveSelection){Any()}
    fun seekArchive(target:Long):Boolean{
        val current=channels.getOrNull(channelIndex)?:return false
        if(archiveSelection==null||privateSaf||!mayPlaySelectedEntry||!familyAllowedFresh(current)||playerControlsLocked||
            current.sourceId+"|"+current.id in lockedChannelKeys||player.currentMediaItem?.mediaId!=entryPlaybackKey||
            player.currentMediaItem?.localConfiguration?.uri?.toString()!=activePlaybackUrl||recordingActive||
            !HayTvArchiveTimelinePolicy.valid(target,player.duration,player.isCurrentMediaItemSeekable))return false
        player.seekTo(target);return true
    }
    fun adjustVolume(delta: Float) {
        volume = (volume + delta).coerceIn(0f, 1f)
        muted = false
        applyPlayerVolume(player)
    }

    fun cycleAspectMode() {
        aspect = (aspect + 1) % 3
        prefs.edit().putInt("player_aspect_mode", aspect).apply()
    }

    fun toggleMute() {
        muted = !muted
        applyPlayerVolume(player)
    }

    fun minimizeRadioTo(onNavigate: () -> Unit): Boolean {
        val item = currentChannel ?: return false
        if(item.sourceId==HAYTV_LOCAL_SAF_SOURCE)return false
        val source = sources.firstOrNull { it.id == item.sourceId }
        if (playerControlsLocked || isEntryLocked(item) || !playbackRequested ||
            !HayRadioMini.eligible(context,item,source)) return false
        // Never let both the full player and mini player own the audio output.
        pauseActivePlayer()
        runCatching { player.stop(); player.clearMediaItems() }
        HayalAudioFocusCoordinator.release(HayalAudioFocusCoordinator.Owner.PLAYER)
        val queue = shownChannels.filter { hayIsRadioEntry(it) && !isEntryLocked(it) }
        val radioLevel = HayTvNightVolumePolicy.requestedLevel(volume, nightVolumeEnabled, nightVolumeLimit)
        if (!HayRadioMini.open(context,item,queue,sources,radioLevel,muted)) return false
        onNavigate()
        return true
    }

    fun exitPlayerPlayback() {
        if (minimizeRadioTo(onBack)) return
        pauseActivePlayer()
        runCatching { youtubePlayer?.mute(); youtubePlayer?.pause() }
        youtubeIsPlaying = false
        runCatching { player.playWhenReady = false; player.pause(); player.stop(); player.clearMediaItems() }
        onBack()
    }

    fun enterMiniPlayer() {
        if(privateSaf){playbackError="Yerel özel medya yalnız tam Player oturumunda oynatılır.";return}
        if(historyProfile=="CHILD"||!mayPlaySelectedEntry){playbackError="Aile koruması: Mini oynatıcı bu profilde kapalı.";return}
        if (currentChannel?.let(::hayIsRadioEntry) == true) {
            if (!minimizeRadioTo(onBack)) playbackError = "Bu radyo mini oynatıcıya aktarılamıyor. Kilit, kaynak izni veya yayın desteğini kontrol edin."
            return
        }
        if (android.os.Build.VERSION.SDK_INT < 26 || !context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            playbackError = "Mini oynatıcı bu cihazda desteklenmiyor."
            return
        }
        val activity = context as? Activity
        val previousControls = controlsVisible
        controlsVisible = false
        val entered = runCatching {
            val pipBuilder = PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9))
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                pipBuilder.setAutoEnterEnabled(false).setSeamlessResizeEnabled(true)
            }
            activity?.enterPictureInPictureMode(pipBuilder.build()) == true
        }.getOrDefault(false)
        if (!entered) {
            controlsVisible = previousControls
            playbackError = "Mini oynatıcı açılamadı. Cihazın PIP iznini kontrol edin."
        }
    }

    fun handlePlayerBack() {
        when {
            nextEpisodeOffer != null -> { nextEpisodeOffer = null; playbackRequested = false; controlsVisible = true }
            controlPreview!=null -> cancelControlPreview(true)
            layoutPreview!=null -> cancelLayoutPreview()
            remoteTestMode -> remoteTestMode = false
            keyCaptureAction != null -> { keyCaptureAction = null; HayTvRemoteActionBus.capturingKey = false }
            remoteResetConfirm -> remoteResetConfirm = false
            receivedDeleteCandidate != null -> receivedDeleteCandidate = null
            localMediaBrowserOpen -> localMediaBrowserOpen = false
            receivedPreviewImage != null -> receivedPreviewImage = null
            deleteSourceId.isNotBlank() -> deleteSourceId = ""
            portalTestReport != null -> portalTestReport = null
            remotePendingEntry != null -> remotePendingEntry = null
            trackDialogType != C.TRACK_TYPE_UNKNOWN -> trackDialogType = C.TRACK_TYPE_UNKNOWN
            recordPlanDialog -> recordPlanDialog = false
            recordingDelete != null -> recordingDelete = null
            recordVodDialog -> recordVodDialog=false
            recordingsDialog -> recordingsDialog = false
            epgReminderSelection != null -> epgReminderSelection = null
            epgReminderListDialog -> epgReminderListDialog = false
            favoriteMosaicDialog -> favoriteMosaicDialog = false
            fullGuideDialog -> fullGuideDialog = false
            playbackStatsDialog -> playbackStatsDialog = false
            pinDialog -> { pinDialog = false; pendingLockedEntry = null; pendingUnlockKey = "" }
            pinSetupDialog -> { pinSetupDialog = false; pendingLockedEntry = null }
            settingsDialog -> settingsDialog = false
            multiViewDialog -> { multiViewDialog = false; if (resumeAfterMultiView && canManageHayTvSources(context)) playActivePlayer(); resumeAfterMultiView = false }
            backupDialog -> backupDialog = false
            subtitleSyncDialog -> subtitleSyncDialog = false
            captionDialog -> captionDialog = false
            discoveryDialog -> discoveryDialog = false
            playQueueDialog -> playQueueDialog = false
            watchCollectionsOpen -> watchCollectionsOpen = false
            historyDialog -> historyDialog = false
            quickZapDialog -> quickZapDialog = false
            sceneBookmarkScope != null -> sceneBookmarkScope = null
            infoDialog -> infoDialog = false
            categoryDialog -> categoryDialog = false
            sourceCenterVisible -> sourceCenterVisible = false
            sourceListDialog -> sourceListDialog = false
            sourceDialog -> sourceDialog = false
            searchDialog -> searchDialog = false
            epgDialog -> epgDialog = false
            toolsDrawer -> toolsDrawer = false
            libraryDialog -> libraryDialog = false
            adaptiveTray == "modes" || adaptiveTray == "categories" -> adaptiveTray = "channels"
            adaptiveTray != "none" -> adaptiveTray = "none"
            controlsVisible -> controlsVisible = false
            selectedSeries != null -> {
                searchText = ""
                selectedSeries = null
                channels = allEntries.filter { it.kind == "series" }
                channelIndex = 0
                category = "Tümü"
                restoreCatalogCategory()
                player.pause()
                controlsVisible = true
            }
            else -> {
                // Yalnızca açık radyo, yetkili kaynakla HayalOS mini oynatıcıya taşınabilir.
                exitPlayerPlayback()
            }
        }
    }

    if (effectiveStreamUrl.startsWith("content://")) {
        LocalPlaybackDiagnostics(player, effectiveStreamUrl)
    }
    LaunchedEffect(Unit) {
        clock = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        while (true) {
            clock = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            position = if (latestYoutubeId.value != null) (latestYoutubeSecond.value * 1000f).toLong() else player.currentPosition.coerceAtLeast(0L)
            duration = player.duration.takeIf { it > 0L } ?: 0L
            isPlaying = if (latestYoutubeId.value != null) latestYoutubePlaying.value else player.isPlaying
            localResume.progress(player.currentPosition,player.duration,player.isPlaying,player.isCurrentMediaItemSeekable)
            delay(500L)
        }
    }
    LaunchedEffect(effectiveStreamUrl, initialEntry?.id, initialEntry?.sourceId, initialEntry?.streamUrl) {
        if (initialEntry != null && initialCatalog != null && initialSources != null) {
            sources = initialSources
            allEntries = (initialCatalog + initialEntry).distinctBy { it.sourceId + "|" + it.id }
            activeSourceId = initialEntry.sourceId
            sourceCenterVisible = false
            sourceError = ""
            playbackError = ""
            openEntry(initialEntry)
            loading = false
            return@LaunchedEffect
        }
        val savedSources = IptvVault.load(context)
        val allSources = (HAYALOS_BUILTIN_IPTV_SOURCES + HAYALOS_OPEN_FILMS + savedSources).distinctBy { it.id }
        val loadableSources = allSources.filter { it.type != "radio-browser" && (it.id !in HAYALOS_BUILTIN_IPTV_SOURCES.map{b->b.id} || HayTvSourceConsent.builtInAllowed(context,it)) }
        sources = allSources
        val requestedBrowseMode = pendingHomeOpen?.takeIf { it.first=="__browse_mode__" }?.second?.takeIf { it in setOf("live","movie","series","radio") }
        val requestedSourceId = pendingHomeOpen?.first?.takeUnless{it=="__browse_mode__"}
        val lastKey = HayTvHistoryScope.lastKey(historyProfile)?.let { prefs.getString(it, null) } ?: recentEntryKeys.firstOrNull()
        val preferredSource = loadableSources.firstOrNull { it.id == requestedSourceId }
            ?: loadableSources.firstOrNull { it.id == lastKey?.substringBefore("|") }
            ?: loadableSources.firstOrNull { !it.id.startsWith("hayalos-builtin-") && it.id != HAYALOS_OPEN_FILMS.id }
            ?: loadableSources.firstOrNull()
        // Harici uygulamadan paylaşılan video varsa IPTV kataloglarını bekletme;
        // doğrudan paylaşılan bağlantıyı aç ve kullanıcı isterse kaynaklara sonra döner.
        if (effectiveStreamUrl.isBlank() && loadableSources.isNotEmpty()) {
            loading = true
            val initialGeneration = manualSelectionGeneration
            val ordered = listOfNotNull(preferredSource) + loadableSources.filterNot { it.id == preferredSource?.id }
            val results = kotlinx.coroutines.channels.Channel<Pair<IptvSource, Result<List<IptvEntry>>>>(2)
            val failures = mutableListOf<String>()
            val radioSourceId = allSources.firstOrNull { it.type == "radio-browser" && HayTvSourceConsent.builtInAllowed(context,it) }?.id
            var initialOpened = false
            if (radioSourceId != null && (pendingHomeOpen?.first == radioSourceId || (pendingHomeOpen==null&&lastKey?.substringBefore("|")==radioSourceId))) {
                setMediaMode("radio", radioSourceId)
                category = "Tümü"
                initialOpened = true
                loading = false
            }
            startupRemaining = ordered.size
            coroutineScope {
                val queue = kotlinx.coroutines.channels.Channel<IptvSource>(ordered.size)
                ordered.forEach { queue.trySend(it) }
                queue.close()
                repeat(minOf(3, ordered.size)) {
                    launch(Dispatchers.IO) {
                        for (source in queue) {
                            val result = try {
                                val entries = loadHayTvEntries(context, source, preferCache = true).map { it.copy(sourceId = source.id) }
                                require(entries.isNotEmpty()) { "Kaynak boş içerik döndürdü." }
                                Result.success(entries)
                            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                            catch (e: Exception) { Result.failure<List<IptvEntry>>(e) }
                            results.send(source to result)
                        }
                    }
                }
                repeat(ordered.size) {
                    val (source, result) = results.receive()
                    startupRemaining -= 1
                    if (source !in sources) return@repeat
                    val entries = result.getOrNull()
                    if (entries == null) {
                        failures.add(source.name + ": Kaynak yüklenemedi.")
                    } else {
                        if (allEntries.none { it.sourceId == source.id }) {
                            allEntries = allEntries + entries
                            launch(Dispatchers.IO) { IptvHomeContentRepository.save(context, source, entries) }
                        }
                        if (requestedBrowseMode == null && !initialOpened && manualSelectionGeneration == initialGeneration &&
                            (source.id == preferredSource?.id || preferredSource == null || startupRemaining == 0)) {
                            val requested = pendingHomeOpen?.takeIf { it.first == source.id }?.second
                            val lastId = lastKey?.takeIf { it.substringBefore("|") == source.id }?.substringAfter("|")
                            val watchedEpisode = requested?.let { id -> HayTvWatchHistory.read(context, historyProfile).firstOrNull { it.sourceId==source.id && it.itemId==id && it.kind=="episode" } }
                            val selected = entries.firstOrNull { it.id == requested }
                                ?: watchedEpisode?.let { ep -> entries.firstOrNull { it.kind=="series" && it.seriesId==ep.seriesId } }
                                ?: entries.firstOrNull { it.id == lastId }
                            activeSourceId = source.id
                            if (selected != null) openEntry(selected, watchedEpisode?.itemId)
                            else {
                                val mode = when {
                                    entries.any { it.kind == "live" && !hayIsRadioEntry(it) } -> "live"
                                    entries.any { hayIsRadioEntry(it) } -> "radio"
                                    entries.any { it.kind == "movie" } -> "movie"
                                    else -> "series"
                                }
                                setMediaMode(mode, source.id)
                            }
                            initialOpened = true
                            loading = false
                        }
                    }
                }
            }
            results.close()
            if (requestedBrowseMode != null && manualSelectionGeneration == initialGeneration) {
                setMediaMode(requestedBrowseMode)
                playbackRequested=false
                adaptiveTray="channels"
                if(channels.isEmpty()) { sourceCenterVisible=true }
            } else if (!initialOpened && manualSelectionGeneration == initialGeneration && allEntries.isNotEmpty()) {
                val fallback = allEntries.firstOrNull { it.kind == "live" && !hayIsRadioEntry(it) } ?: allEntries.first()
                openEntry(fallback)
            }
            if (failures.isNotEmpty()) sourceError = failures.joinToString("\n")
            loading = false
        } else {
            if (requestedBrowseMode != null) {
                if (mediaMode != requestedBrowseMode) searchText = ""
                mediaMode=requestedBrowseMode
                playbackRequested=false
                sourceCenterVisible=true
            } else if (pendingHomeOpen != null) {
                sourceError = "İstenen içerik için kayıtlı kaynak bulunamadı. Önce kaynağı ekleyin."
            }
            if (effectiveStreamUrl.isBlank() && allEntries.isEmpty() && !prefs.getBoolean("source_center_welcome_shown", false)) {
                sourceCenterVisible = true
                prefs.edit().putBoolean("source_center_welcome_shown", true).apply()
            }
        }
        if (effectiveStreamUrl.startsWith("https://", true) || effectiveStreamUrl.startsWith("http://", true) || effectiveStreamUrl.startsWith("content://", true)) {
            if(historyProfile=="CHILD"&&!HayTvFamilyAgeStore.read(context).allowUnknown){
                playbackError=familyDeniedMessage();controlsVisible=true;return@LaunchedEffect
            }
            val directSharedUrl = if(extractYouTubeVideoId(effectiveStreamUrl)!=null) effectiveStreamUrl else if (
                effectiveStreamUrl.startsWith("http://", true) || effectiveStreamUrl.startsWith("https://", true)
            ) {
                withContext(Dispatchers.IO) { HayCastMediaResolver.resolve(effectiveStreamUrl) }
            } else effectiveStreamUrl
            if (directSharedUrl.isNullOrBlank()) {
                val message = "Bu sayfada açık bir video veya ses akışı bulunamadı. DRM korumalı, oturum gerektiren ya da yalnızca uygulama içinde çalışan içerikler desteklenmez."
                sourceError = message
                playbackError = message
                channels = emptyList()
                channelIndex = 0
                allEntries = allEntries.filterNot { it.sourceId == "external-share" }
                sourceCenterVisible = true
                loading = false
                controlsVisible = true
                return@LaunchedEffect
            }
            val externalEntry = IptvEntry(
                id = "shared-" + directSharedUrl.hashCode().toUInt().toString(16),
                name = detailPlayback?.second ?: android.net.Uri.parse(directSharedUrl).lastPathSegment
                    ?.substringBefore('?')?.take(72)?.ifBlank { "Paylaşılan video" } ?: "Paylaşılan video",
                streamUrl = directSharedUrl,
                group = "Paylaşılan bağlantılar",
                kind = "movie",
                sourceId = "external-share"
            )
            allEntries = allEntries.filterNot { it.sourceId == "external-share" } + externalEntry
            activeSourceId = "external-share"
            playbackRequested = true
            selectedSeries = null
            channels = listOf(externalEntry)
            channelIndex = 0
            searchText = ""
            mediaMode = "movie"
            category = "Tümü"
            sourceCenterVisible = false
            sourceError = ""
            playbackError = ""
            controlsVisible = true
        }
    }
    LaunchedEffect(currentChannel?.id, activePlaybackUrl, currentChannel?.sourceId, mayPlaySelectedEntry, effectiveExternalSubtitle) {
        initialQuality.end()
        localResume.end()
        frameTracker.clear()
        firstFrameMs = -1L
        scopedPlaybackError=null
        nativeDiagnosticSnapshot=null
        val item = currentChannel ?: run {
            player.stop(); player.clearMediaItems()
            youtubePlayer = null; youtubeIsPlaying = false; isPlaying = false
            position = 0L; duration = 0L
            return@LaunchedEffect
        }
        reconnectAttempts = 0
        val stream = activePlaybackUrl
        if (stream.isBlank() || !mayPlaySelectedEntry) {
            if(!familyPermitted){playbackRequested=false;playbackError=familyDeniedMessage()}
            player.stop()
            player.clearMediaItems()
            youtubePlayer = null
            youtubeIsPlaying = false
            return@LaunchedEffect
        }
        if (extractYouTubeVideoId(stream) != null) {
            player.stop(); player.clearMediaItems()
            youtubePlaybackError = ""; youtubeCurrentSecond = 0f
            return@LaunchedEffect
        }
        youtubePlayer = null; youtubeIsPlaying = false
        if (hayIsImageStream(context, stream)) {
            player.stop(); player.clearMediaItems(); playbackError = ""
            return@LaunchedEffect
        }
        playbackError = ""
        position = 0L
        duration = 0L
        val source = sources.firstOrNull { it.id == item.sourceId }
        val requestHeaders = linkedMapOf<String, String>()
        if (source != null) requestHeaders.putAll(IptvRepository.requestHeaders(source))
        val referer = source?.referer.orEmpty()
        if (referer.isNotBlank()) requestHeaders["Referer"] = referer
        source?.customHeaders?.lineSequence()?.forEach { line ->
            val separator = line.indexOf(':')
            if (separator > 0) {
                val headerName = line.substring(0, separator).trim()
                val headerValue = line.substring(separator + 1).trim()
                if (headerName.matches(Regex("[A-Za-z0-9-]{1,64}")) && headerValue.length <= 4096 &&
                    headerValue.none { it == 13.toChar() || it == 10.toChar() }) {
                    requestHeaders[headerName] = headerValue
                }
            }
        }
        engine.httpDataSourceFactory.setUserAgent(
            source?.userAgent?.takeIf { it.isNotBlank() } ?: "HayalOS/4.4.0 (Android TV)"
        )
        engine.httpDataSourceFactory.setDefaultRequestProperties(requestHeaders)
        val packaged = source?.let(TurkiyeCatalog::includes) == true
        val connectionRule = HayTvConnectionPolicyStore.resolveFor(
            context,
            packaged = packaged,
            isRadio = hayIsRadioEntry(item),
            sourceType = source?.type,
            streamUrl = stream,
            sourceTimeoutSeconds = source?.timeoutSeconds
        )
        engine.httpDataSourceFactory.setConnectTimeoutMs(connectionRule.connectTimeoutMs)
            .setReadTimeoutMs(connectionRule.readTimeoutMs)
        val lowerStream = stream.substringBefore('?').substringBefore('#').lowercase(Locale.ROOT)
        val explicitStreamMime = when {
            lowerStream.endsWith(".m3u8") -> androidx.media3.common.MimeTypes.APPLICATION_M3U8
            lowerStream.endsWith(".mpd") -> androidx.media3.common.MimeTypes.APPLICATION_MPD
            else -> null
        }
        val sharedMimeType = when {
            archiveSelection != null -> null
            localTimeshiftUrl != null || source?.type == "hls" || item.versionLabel.equals("HLS", true) -> androidx.media3.common.MimeTypes.APPLICATION_M3U8
            source?.type == "dash" -> androidx.media3.common.MimeTypes.APPLICATION_MPD
            stream.startsWith("content://", true) -> {
                val contentMime = runCatching { context.contentResolver.getType(android.net.Uri.parse(stream)) }.getOrNull()
                    .orEmpty().substringBefore(';').trim().lowercase(Locale.ROOT)
                when (contentMime) {
                    "application/vnd.apple.mpegurl", "application/x-mpegurl" -> androidx.media3.common.MimeTypes.APPLICATION_M3U8
                    "application/dash+xml" -> androidx.media3.common.MimeTypes.APPLICATION_MPD
                    else -> contentMime.takeIf { (it.startsWith("audio/") || it.startsWith("video/")) && !it.endsWith("/*") }
                }
            }
            explicitStreamMime != null -> explicitStreamMime
            packaged && hayIsRadioEntry(item) -> null
            runCatching { java.net.URI(lowerStream).path.orEmpty().substringAfterLast('/') }.getOrDefault("")
                .substringAfterLast('.', "").isBlank() &&
                (stream.startsWith("http://", true) || stream.startsWith("https://", true)) ->
                {
                    // A recent exact successful MIME observation avoids an extra GET on back/forward zap.
                    // Opted-in owner live sources only; no parallel stream or speculative request.
                    val eligible=source!=null&&source.type in setOf("m3u","url")&&historyProfile=="MAIN"&&
                        canManageHayTvSources(context)&&item.kind=="live"&&!hayIsRadioEntry(item)&&
                        archiveSelection==null&&localTimeshiftUrl==null&&familyAllowedFresh(item)&&
                        HayTvSourceConsent.accepted(context,source.address,source.type)
                    val cacheKey=if(eligible&&source!=null)HayTvZapMimeMemory.key(item.id,stream,source)else null
                    val now=android.os.SystemClock.elapsedRealtime()
                    cacheKey?.let{zapMimeMemory.read(it,now)} ?: withContext(Dispatchers.IO) {
                        detectIptvStreamMimeType(stream, source)
                    }.also{observed->
                        if(cacheKey!=null&&source!=null&&historyProfile=="MAIN"&&
                            AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&canManageHayTvSources(context)&&
                            channels.getOrNull(channelIndex)==item&&sources.firstOrNull{it.id==source.id}==source&&
                            familyAllowedFresh(item)&&HayTvSourceConsent.accepted(context,source.address,source.type))
                            zapMimeMemory.record(cacheKey,observed,android.os.SystemClock.elapsedRealtime())
                    }
                }
            else -> null
        }
        if(item.sourceId==HAYTV_LOCAL_SAF_SOURCE&&!verifyHayTvLocalMedia(context,item)){
            privateSafAllowed=false;player.stop();player.clearMediaItems();playbackRequested=false
            channels=emptyList();channelIndex=-1;activeSourceId="";sourceError="Yerel dosya değişti veya okunamıyor. Klasörü yeniden seç."
            controlsVisible=true;return@LaunchedEffect
        }
        if(!familyAllowedFresh(item)||historyProfile=="CHILD"&&archiveSelection!=null&&!HayTvFamilyAgeStore.read(context).allowUnknown){
            player.stop();player.clearMediaItems();playbackRequested=false;return@LaunchedEffect
        }
        val mediaItemBuilder = MediaItem.Builder().setUri(stream).setMediaId(entryPlaybackKey).apply {
            sharedMimeType?.let { setMimeType(it) }
            effectiveExternalSubtitle?.let { (uri, mime) ->
                setSubtitleConfigurations(listOf(MediaItem.SubtitleConfiguration.Builder(uri).setMimeType(mime).setSelectionFlags(C.SELECTION_FLAG_DEFAULT).build()))
            }
        }
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO).clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setMaxVideoSize(Int.MAX_VALUE,Int.MAX_VALUE)
            .setMaxVideoBitrate(Int.MAX_VALUE)
            .clearViewportSizeConstraints()
            .setForceLowestBitrate(false)
            .setForceHighestSupportedBitrate(highestVideoQuality)
            .setMaxAudioChannelCount(Int.MAX_VALUE)
            .setPreferredAudioLanguages(*IptvPreferences.preferredAudioLanguages(context).toTypedArray())
            .setPreferredTextLanguages(*IptvPreferences.preferredTextLanguages(context).toTypedArray())
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .build()
        // The previous channel may have been playing. Do not inherit its playWhenReady
        // before the new media has passed lifecycle and audio-focus checks.
        val frameToken = frameTracker.begin(android.os.SystemClock.elapsedRealtime())
        val mediaItem = mediaItemBuilder.setTag(frameToken).build()
        player.playWhenReady = false
        HayTvAudioRouteLease.resetForMedia(player)
        player.setMediaItem(mediaItem)
        initialQuality.begin(entryPlaybackKey,frameToken,source,
            eligible=historyProfile=="MAIN"&&item.kind in setOf("live","movie","episode")&&archiveSelection==null&&localTimeshiftUrl==null&&
                (stream.startsWith("http://",true)||stream.startsWith("https://",true))) {
            frameTracker.owns(frameToken)&&familyAllowedFresh(item)&&canManageHayTvSources(context)&&
                sources.firstOrNull{it.id==source?.id}==source
        }
        player.prepare()
        localResume.begin(item,entryPlaybackKey,frameToken,eligible=mayPlaySelectedEntry&&archiveSelection==null&&localTimeshiftUrl==null&&!privateSaf){
            canManageHayTvSources(context)&&frameTracker.owns(frameToken)&&channels.getOrNull(channelIndex)==item&&familyAllowedFresh(item)&&
                entryPlaybackKey !in lockedChannelKeys&&!playerControlsLocked&&!multiViewDialog&&!recordingActive&&!recordingFinishing&&
                archiveSelection==null&&localTimeshiftUrl==null
        }
        if (item.kind in setOf("movie", "episode") && archiveSelection == null) {
            val resumeAt = subtitleResumePosition ?: if (resumeEnabled&&!privateSaf)
                HayTvHistoryScope.resumeKey(historyProfile,item.sourceId,item.id)?.let { prefs.getLong(it,0L) } ?: 0L
                else 0L
            if (subtitleResumePosition != null || resumeAt > 15_000L) player.seekTo(resumeAt)
            subtitleResumePosition = null
        }
        player.setPlaybackSpeed(playbackSpeed)
        val shouldPlay = playbackRequested && playerLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        val focusGranted = shouldPlay && (HayalAudioFocusCoordinator.currentOwner() == HayalAudioFocusCoordinator.Owner.PLAYER || requestPlayerFocus(player))
        player.playWhenReady = focusGranted
    }
    var lastLocalResumeOptIn by remember{mutableStateOf(localResume.enabled)}
    LaunchedEffect(localResume.enabled){
        val changed=lastLocalResumeOptIn!=localResume.enabled
        lastLocalResumeOptIn=localResume.enabled
        if(!changed||!localResume.enabled)return@LaunchedEffect
        val item=currentChannel?:return@LaunchedEffect
        val tag=player.currentMediaItem?.localConfiguration?.tag?:return@LaunchedEffect
        if(!frameTracker.owns(tag)||player.currentMediaItem?.mediaId!=entryPlaybackKey)return@LaunchedEffect
        localResume.begin(item,entryPlaybackKey,tag,eligible=mayPlaySelectedEntry&&archiveSelection==null&&localTimeshiftUrl==null&&!privateSaf){
            canManageHayTvSources(context)&&frameTracker.owns(tag)&&channels.getOrNull(channelIndex)==item&&familyAllowedFresh(item)&&
                entryPlaybackKey !in lockedChannelKeys&&!playerControlsLocked&&!multiViewDialog&&!recordingActive&&!recordingFinishing&&
                archiveSelection==null&&localTimeshiftUrl==null
        }
    }
    LaunchedEffect(entryPlaybackKey) { lastResumeSavedBucket = -1L }
    LaunchedEffect(entryPlaybackKey,position,duration,isPlaying) {
        val item=currentChannel ?: return@LaunchedEffect
        if(item.sourceId==HAYTV_LOCAL_SAF_SOURCE||player.currentMediaItem?.mediaId != entryPlaybackKey || !mayPlaySelectedEntry || archiveSelection != null) return@LaunchedEffect
        val bucket=position/5_000L
        if(!isPlaying && lastResumeSavedBucket < 0L) return@LaunchedEffect
        if(bucket==lastResumeSavedBucket) return@LaunchedEffect
        if (historyProfile != AdvancedPrefs.get(context).profile.name) return@LaunchedEffect
        if(item.kind in setOf("movie","episode") && position>0L && duration>0L) {
            HayTvHistoryScope.resumeKey(historyProfile,item.sourceId,item.id)?.let { key ->
                if(position>=duration-minOf(30_000L,duration/20)) prefs.edit().remove(key).apply()
                else prefs.edit().putLong(key,position).apply()
            }
        }
        HayTvWatchHistory.record(context,item,selectedSeries?.name,position,duration,historyProfile)
        lastResumeSavedBucket=bucket
    }

    // Count measured primary playback intervals, not seek position or media duration.
    LaunchedEffect(entryPlaybackKey,isPlaying,historyProfile,mayPlaySelectedEntry,archiveSelection) {
        val item=currentChannel?:return@LaunchedEffect
        if(item.sourceId==HAYTV_LOCAL_SAF_SOURCE||!isPlaying||!mayPlaySelectedEntry||archiveSelection!=null||HayTvHistoryScope.statsKey(historyProfile)==null)return@LaunchedEffect
        fun current()=historyProfile==AdvancedPrefs.get(context).profile.name&&player.isPlaying&&player.currentMediaItem?.mediaId==entryPlaybackKey&&
            playerLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        while(current()){
            val started=android.os.SystemClock.elapsedRealtime()
            delay(30_000)
            if(!current())break
            val elapsed=android.os.SystemClock.elapsedRealtime()-started
            HayTvWatchStats.sample(context,historyProfile,item,elapsed)
        }
    }

    val editEpisodeSource=remember(currentChannel,sources){currentChannel?.takeIf{it.kind=="episode"}?.let{item->sources.firstOrNull{it.id==item.sourceId}}}
    val editEpisodeScope=remember(editEpisodeSource,currentChannel?.seriesId){HayTvEpisodePersonalizationPolicy.scope(editEpisodeSource,currentChannel?.seriesId.orEmpty())}
    var introRevision by remember(historyProfile){mutableIntStateOf(0)}
    val episodeIntro=remember(editEpisodeScope,currentChannel?.id,introRevision){HayTvEpisodePersonalizationStore.intro(context,editEpisodeScope,currentChannel)}
    fun freshEpisode():IptvEntry?{
        val captured=currentChannel?:return null
        val source=editEpisodeSource?:return null
        val editScope=editEpisodeScope?:return null
        val current=channels.getOrNull(channelIndex)?:return null
        if(current!=captured||!editScope.owns(current)||sources.firstOrNull{it.id==current.sourceId}!=source||
            current.sourceId+"|"+current.id in (lockedChannelKeys+prefs.getStringSet("locked_channels",emptySet()).orEmpty())||
            allEntries.singleOrNull{it.kind=="episode"&&it.sourceId==current.sourceId&&it.id==current.id&&it.seriesId==current.seriesId}!=current)return null
        return current
    }
    fun canEditEpisodeNow():Boolean=canManageHayTvSources(context)&&!playerControlsLocked&&historyProfile==AdvancedPrefs.get(context).profile.name&&freshEpisode()!=null
    fun saveEpisodeGrouping(next:HayTvEpisodePersonalizationPolicy.Coordinates):Boolean{
        val entry=freshEpisode()?:return false
        val source=editEpisodeSource?:return false
        val editScope=editEpisodeScope?:return false
        if(!canEditEpisodeNow())return false
        val expected=overrideFor(entry)
        if(!HayTvEpisodePersonalizationStore.saveCoordinates(context,editScope,entry,expected,next))return false
        val raw=allEntries.filter{editScope.owns(it)}
        val ordered=orderedPersonalEpisodes(source,entry.seriesId,raw)
        val selected=ordered.indexOfFirst{it.id==entry.id&&it.sourceId==entry.sourceId}
        if(selected>=0){channels=ordered;channelIndex=selected;category="Tümü";browseChannelIndex=selected
            nextEpisodeOffer=null;manualSelectionGeneration++}
        return true
    }
    fun introPlayable():Boolean=freshEpisode()!=null&&mayPlaySelectedEntry&&archiveSelection==null&&!recordingActive&&!recordingFinishing&&
        !playerControlsLocked&&extractYouTubeVideoId(activePlaybackUrl)==null&&player.currentMediaItem?.mediaId==entryPlaybackKey&&
        player.isCurrentMediaItemSeekable&&player.duration>10000L&&historyProfile==AdvancedPrefs.get(context).profile.name
    fun saveEpisodeIntro(next:HayTvEpisodePersonalizationPolicy.Intro?):Boolean{
        val entry=freshEpisode()?:return false
        val editScope=editEpisodeScope?:return false
        if(!canEditEpisodeNow()||!introPlayable()||(next!=null&&next.target(next.start,player.duration)==null))return false
        if(!HayTvEpisodePersonalizationStore.saveIntro(context,editScope,entry,episodeIntro,next))return false
        introRevision++;return true
    }
    val introDisplayReady=editEpisodeScope!=null&&currentChannel?.kind=="episode"&&mayPlaySelectedEntry&&archiveSelection==null&&
        !recordingActive&&!recordingFinishing&&!playerControlsLocked&&entryPlaybackKey !in lockedChannelKeys&&
        extractYouTubeVideoId(activePlaybackUrl)==null&&player.currentMediaItem?.mediaId==entryPlaybackKey&&player.isCurrentMediaItemSeekable&&duration>10000L
    val canSkipIntro=episodeIntro?.target(position,duration)!=null&&introDisplayReady
    fun skipEpisodeIntro(){
        if(!introPlayable())return
        val entry=freshEpisode()?:return
        val editScope=editEpisodeScope?:return
        val fresh=HayTvEpisodePersonalizationStore.intro(context,editScope,entry)
        if(fresh!=episodeIntro)return
        val target=fresh?.target(player.currentPosition,player.duration)?:return
        player.seekTo(target);controlsVisible=true
    }

    // Only use the currently loaded native episode list and never skip a locked next episode.
    fun episodeRef(item: IptvEntry) = HayTvNextEpisodePolicy.Ref(item.sourceId, item.seriesId, item.id)
    fun episodeOrder() = channels.filter { it.kind == "episode" }.map(::episodeRef)
    fun currentBlockedEpisodes(): Set<String> {
        val pins=lockedChannelKeys+prefs.getStringSet("locked_channels",emptySet()).orEmpty()
        if(AdvancedPrefs.get(context).profile!=HayalProfile.CHILD)return pins
        val checked=HayTvFamilyAgeStore.read(context)
        val sourceIndex=sources.associateBy{it.id}
        return pins+channels.asSequence().filter{it.kind=="episode"&&!HayTvFamilyAgePolicy.allows("CHILD",checked,sourceIndex[it.sourceId],it)}
            .map{it.sourceId+"|"+it.id}.toSet()
    }
    fun canContinueEpisode(): Boolean =
        autoNextEpisode && IptvPreferences.autoNext(context) && playbackRequested && !otherPlayerModalOpen &&
            !toolsDrawer && !libraryDialog && !epgDialog && layoutPreview == null && !playerControlsLocked &&
            archiveSelection == null && !recordingActive && !recordingFinishing &&
            playerLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
            (context as? Activity)?.isInPictureInPictureMode != true &&
            AdvancedPrefs.get(context).profile.name == historyProfile

    val latestNextEpisode = rememberUpdatedState<(HayTvNextEpisodePolicy.Offer, Boolean) -> IptvEntry?> { offer, verifyCatalog ->
        val active = channels.getOrNull(channelIndex)?.takeIf { it.kind == "episode" }
        val identity = active?.let(::episodeRef)
        val blocked = currentBlockedEpisodes()
        val ref = HayTvNextEpisodePolicy.resolve(offer, identity, episodeOrder(), manualSelectionGeneration,
            AdvancedPrefs.get(context).profile.name,
            player.playbackState == Player.STATE_ENDED && player.currentMediaItem?.mediaId == offer.ended.key,
            canContinueEpisode() && mediaMode == "series" && mayPlaySelectedEntry &&
                (offer.ended.key !in blocked || unlockedPlaybackKey == offer.ended.key),
            blocked)
        ref?.let { target ->
            // Reject a removed/refreshed source or ambiguous episode instead of replaying a stale entry.
            if (sources.none { it.id == target.source }) null else channels.singleOrNull {
                it.kind == "episode" && episodeRef(it) == target &&
                    (!verifyCatalog || allEntries.singleOrNull { live -> live.kind == "episode" && episodeRef(live) == target } == it)
            }
        }
    }
    fun finishNextEpisode(offer: HayTvNextEpisodePolicy.Offer) {
        if (nextEpisodeOffer != offer) return
        val target = latestNextEpisode.value(offer, true)
        nextEpisodeOffer = null
        if (target != null) {
            adaptiveTray = "none"
            openEntry(target)
        } else if (manualSelectionGeneration == offer.generation &&
            player.currentMediaItem?.mediaId == offer.ended.key && player.playbackState == Player.STATE_ENDED) {
            playbackRequested = false
        }
        controlsVisible = true
        remoteNavigationPulse++
    }
    fun dismissNextEpisode(offer: HayTvNextEpisodePolicy.Offer) {
        if (nextEpisodeOffer != offer) return
        nextEpisodeOffer = null
        playbackRequested = false
        controlsVisible = true
        remoteNavigationPulse++
    }
    LaunchedEffect(nextEpisodeOffer) {
        val offer = nextEpisodeOffer ?: return@LaunchedEffect
        while (nextEpisodeOffer == offer) {
            if (latestNextEpisode.value(offer, false) == null) {
                nextEpisodeOffer = null
                if (manualSelectionGeneration == offer.generation &&
                    player.currentMediaItem?.mediaId == offer.ended.key && player.playbackState == Player.STATE_ENDED)
                    playbackRequested = false
                break
            }
            nextEpisodeSeconds = HayTvNextEpisodePolicy.remaining(offer, android.os.SystemClock.elapsedRealtime())
            if (nextEpisodeSeconds == 0) {
                finishNextEpisode(offer)
                break
            }
            delay(500L)
        }
    }

    // Menü modu kullanıcı tarafından OK/Back ile kapatılır; odak gezinirken otomatik kapanmaz.
    fun freshQueueStartAllowed()=canManageHayTvSources(context)&&sourceOwner&&!privateSaf&&!playerControlsLocked&&!multiViewDialog&&
        !recordingActive&&!recordingFinishing&&!recordPlanDialog&&!recordVodDialog&&archiveSelection==null&&localTimeshiftUrl==null&&!localTimeshiftEnabled&&
        playerLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)&&(context as? Activity)?.isInPictureInPictureMode!=true
    val onEpisodeEnded = rememberUpdatedState {
        val ended = currentChannel
        val requestedBeforeEnd=playbackRequested
        if(ended?.sourceId==HAYTV_LOCAL_SAF_SOURCE){playbackRequested=false;controlsVisible=true;playQueue.stop()}
        else if(ended!=null&&mayPlaySelectedEntry&&AdvancedPrefs.get(context).profile.name==historyProfile&&archiveSelection==null&&
            player.currentMediaItem?.mediaId==entryPlaybackKey&&frameTracker.owns(player.currentMediaItem?.localConfiguration?.tag)&&
            player.playbackState==Player.STATE_ENDED&&player.duration>0L){
            val filmOrEpisode=ended.kind in setOf("movie","episode")
            val completedLocalAudio=ended.kind=="radio"&&ended.sourceId=="haycast-received"&&ended.id.startsWith("haycast_file:")
            if(filmOrEpisode){
                HayTvWatchStats.completed(context,historyProfile,ended)
                if(favoriteProfile!=HayalProfile.GUEST&&ended.sourceId !in setOf("external-share","haytv-recording")){
                    completedEntries=(listOf(entryPlaybackKey)+completedEntries.filterNot{it==entryPlaybackKey}).take(500).toSet()
                    prefs.edit().putStringSet(completionKey,completedEntries).apply()
                }
            }
            if(filmOrEpisode||completedLocalAudio){
                val queueEligible=requestedBeforeEnd&&freshQueueStartAllowed()&&familyAllowedFresh(ended)&&entryPlaybackKey !in lockedChannelKeys&&
                    !otherPlayerModalOpen&&!toolsDrawer&&!libraryDialog&&!epgDialog&&layoutPreview==null&&
                    player.isCurrentMediaItemSeekable&&player.duration in 1L..HayTvSceneBookmarkPolicy.MAX_DURATION&&player.currentPosition>=player.duration-1000L
                val queuedNext=playQueue.nextOnEnded(ended,allEntries,sources,manualSelectionGeneration.toLong(),queueEligible,::familyAllowedFresh)
                if(queuedNext!=null){
                    if(freshQueueStartAllowed()&&queuedNext.sourceId+"|"+queuedNext.id !in lockedChannelKeys&&familyAllowedFresh(queuedNext)){
                        openEntry(queuedNext)
                        return@rememberUpdatedState
                    }
                    playQueue.stop()
                }
                if(ended.kind=="episode"&&canContinueEpisode()&&nextEpisodeOffer==null){
                    val offer=HayTvNextEpisodePolicy.offer(episodeRef(ended),episodeOrder(),manualSelectionGeneration,
                        historyProfile,android.os.SystemClock.elapsedRealtime(),nextEpisodeDelaySeconds,currentBlockedEpisodes())
                    if(offer!=null&&latestNextEpisode.value(offer,true)!=null){nextEpisodeSeconds=nextEpisodeDelaySeconds;nextEpisodeOffer=offer}
                }
                if(nextEpisodeOffer==null)playbackRequested=false
                controlsVisible=true
                remoteNavigationPulse++
            }
        }
    }

    val latestNumberSelection = rememberUpdatedState<(String) -> Unit> { digits ->
        val index = (digits.toIntOrNull() ?: 0) - 1
        if (mediaMode == "live" || mediaMode == "radio") {
            val entry = shownChannels.getOrNull(index)
            if (entry != null) {
                selectChannel(index)
                remoteChannelNotice = "${index + 1}"
            } else remoteChannelNotice = "Kanal bulunamadı: $digits"
        }
    }
    LaunchedEffect(remoteChannelDigits, mediaMode) {
        if (remoteChannelDigits.isNotEmpty()) {
            val digits = remoteChannelDigits
            delay(900L)
            remoteChannelDigits = ""
            latestNumberSelection.value(digits)
        }
    }
    LaunchedEffect(remoteChannelNotice) {
        if (remoteChannelNotice.isNotEmpty()) {
            android.widget.Toast.makeText(context, remoteChannelNotice, android.widget.Toast.LENGTH_SHORT).show()
            delay(1800L)
            remoteChannelNotice = ""
        }
    }

    fun clearRemotePending() {
        remotePendingTaps.values.forEach { it.cancel() }
        remotePendingTaps.clear()
        remoteActiveKeys.clear()
        remoteHandledLong.clear()
    }

    fun changeRemoteProfile(profile: String) {
        if (profile == remoteProfile) return
        clearRemotePending()
        prefs.edit().putString("remote_profile_$remoteProfile", remoteKeyMappings.entries.joinToString(";") { "${it.key}:${it.value}" }).apply()
        remoteProfile = profile
        remoteKeyMappings = prefs.getString("remote_profile_$profile", "").orEmpty().split(";")
            .mapNotNull { part ->
                val pair = part.split(":", limit = 2)
                if (pair.size == 2) pair[1].toIntOrNull()?.let { pair[0] to it } else null
            }.toMap()
        prefs.edit().putString("remote_active_profile", profile)
            .putString("remote_key_mappings", remoteKeyMappings.entries.joinToString(";") { "${it.key}:${it.value}" }).apply()
        keyCaptureAction = null
    }

    val remoteExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            remoteBackupStatus = runCatching {
                val json = org.json.JSONObject()
                json.put("version", 1)
                json.put("active", remoteProfile)
                json.put("longMs", remoteLongMs)
                json.put("doubleMs", remoteDoubleMs)
                val profiles = org.json.JSONObject()
                listOf("tv", "box", "universal", "gamepad").forEach { profile ->
                    profiles.put(profile, if (profile == remoteProfile) remoteKeyMappings.entries.joinToString(";") { "${it.key}:${it.value}" }
                        else prefs.getString("remote_profile_$profile", "").orEmpty())
                }
                json.put("profiles", profiles)
                context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(json.toString().toByteArray(Charsets.UTF_8)) }
                    ?: error("Dosya açılamadı")
                "Kumanda profilleri dışa aktarıldı."
            }.getOrElse { "Dışa aktarma başarısız: ${it.message}" }
        }
    }
    val remoteImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            remoteBackupStatus = runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                    val output = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(4096)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        require(output.size() + count <= 65536) { "Dosya çok büyük" }
                        output.write(buffer, 0, count)
                    }
                    output.toByteArray()
                } ?: error("Dosya açılamadı")
                val json = org.json.JSONObject(String(bytes, Charsets.UTF_8))
                require(json.getInt("version") == 1) { "Desteklenmeyen profil sürümü" }
                val names = listOf("tv", "box", "universal", "gamepad")
                val allowed = setOf("play_pause", "controls", "channel_prev", "channel_next", "volume_up", "volume_down", "tools", "library", "seek_back", "seek_forward", "mini_player", "last_channel", "epg", "search", "history", "back")
                val active = json.getString("active")
                require(active in names)
                val profiles = json.getJSONObject("profiles")
                val parsed = names.associateWith { profile ->
                    val used = mutableSetOf<Pair<String, Int>>()
                    val entries = profiles.getString(profile).split(";").filter { it.isNotBlank() }
                    val mapping = linkedMapOf<String, Int>()
                    entries.forEach { entry ->
                        val parts = entry.split(":", limit = 2)
                        require(parts.size == 2)
                        val key = parts[0]
                        val mode = key.substringBefore("/", "short")
                        require(mode in setOf("short", "long", "double") && key.substringAfter("/") in allowed)
                        val code = parts[1].toInt()
                        require(code in 1..android.view.KeyEvent.getMaxKeyCode())
                        require(used.add(mode to code) && key !in mapping)
                        mapping[key] = code
                    }
                    mapping.toMap()
                }
                val longMs = json.getInt("longMs").coerceIn(350, 1200)
                val doubleMs = json.getInt("doubleMs").coerceIn(200, 600)
                clearRemotePending()
                val editor = prefs.edit()
                parsed.forEach { (profile, mapping) -> editor.putString("remote_profile_$profile", mapping.entries.joinToString(";") { "${it.key}:${it.value}" }) }
                remoteProfile = active
                remoteKeyMappings = parsed.getValue(active)
                remoteLongMs = longMs
                remoteDoubleMs = doubleMs
                editor.putString("remote_active_profile", active)
                    .putString("remote_key_mappings", remoteKeyMappings.entries.joinToString(";") { "${it.key}:${it.value}" })
                    .putInt("remote_long_ms", longMs).putInt("remote_double_ms", doubleMs).apply()
                keyCaptureAction = null
                "Kumanda profilleri geri yüklendi."
            }.getOrElse { "İçe aktarma başarısız: ${it.message ?: "Geçersiz profil"}" }
        }
    }

    LaunchedEffect(settingsDialog) {
        if (!settingsDialog) {
            remoteTestMode = false
            keyCaptureAction = null
            HayTvRemoteActionBus.capturingKey = false
        } else clearRemotePending()
    }

    fun bindRemoteKey(action: String, code: Int) {
        if (!HayTvRemoteNavigation.canAssign(code)) {
            remoteBackupStatus = "Yön, OK, Geri ve sistem tuşları yeniden atanamaz. Başka tuş seçin."
            return
        }
        val mode = action.substringBefore("/", "short")
        remoteKeyMappings = remoteKeyMappings.filterNot { (key, value) ->
            value == code && key.substringBefore("/", "short") == mode
        } + (action to code)
        prefs.edit().putString("remote_key_mappings", remoteKeyMappings.entries.joinToString(";") { "${it.key}:${it.value}" }).apply()
        keyCaptureAction = null
        HayTvRemoteActionBus.capturingKey = false
        remoteBackupStatus = "Tuş ataması kaydedildi."
    }

    fun movePlayerFocus(direction: FocusDirection): Boolean {
        remoteNavigationPulse++
        // A failed movement is an edge, not permission to change channel or seek.
        // Compose will scroll the focused row into view.
        return runCatching { focusManager.moveFocus(direction) }.getOrDefault(false)
    }

    fun openProgramOrCatalog(toggleGuide: Boolean) {
        controlsVisible = true
        toolsDrawer = false
        libraryDialog = false
        if (mediaMode == "live") {
            adaptiveTray = "none"
            epgDialog = if (toggleGuide) !epgDialog else true
        } else {
            // A TV guide is not a radio/movie/series catalog. Do not leave a hidden overlay
            // holding focus or preventing the appropriate episode/channel rail from returning.
            epgDialog = false
            adaptiveTray = "channels"
            browseModeHold = true
            browseChannelIndex = selectedChannelPosition
            browseFocusSignal++
        }
        remoteNavigationPulse++
    }

    fun dispatchRemoteAction(action: String, steps: Int = 1): Boolean {
        if (playerModalOpen) {
            val keyCode = HayTvRemoteNavigation.keyCode(action)
            if (keyCode != null) {
                if (!HayTvRemoteDialogWindows.send(keyCode) && action in setOf("back", "b")) handlePlayerBack()
                return true
            }
            return false
        }
        if (playerControlsLocked && action !in setOf("lock_controls", "ok", "select", "a", "controls", "back", "b", "menu", "start", "tools", "home", "exit")) return true
        if (playerControlsLocked && !controlsVisible && action in setOf("ok", "select", "a", "controls", "back", "b")) { controlsVisible = true; return true }
        when (action) {
            "up" -> if (controlsVisible) movePlayerFocus(FocusDirection.Up) else stepChannel(-steps)
            "down" -> if (controlsVisible) movePlayerFocus(FocusDirection.Down) else stepChannel(steps)
            "left" -> if (controlsVisible) movePlayerFocus(FocusDirection.Left) else seekBy(-seekSeconds * 1000L)
            "right" -> if (controlsVisible) movePlayerFocus(FocusDirection.Right) else seekBy(seekSeconds * 1000L)
            "ok", "select", "a" -> {
                if (!controlsVisible) {
                    controlsVisible = true
                    browseChannelIndex = selectedChannelPosition
                    if(recordingActive || recordScheduledAt>0L)recordFocusPulse++
                } else {
                    remoteNavigationPulse++
                    dispatchPhoneRemoteKey(context, android.view.KeyEvent.KEYCODE_DPAD_CENTER)
                }
            }
            "controls" -> {
                controlsVisible = !controlsVisible
                if (controlsVisible) browseChannelIndex = selectedChannelPosition
            }
            "back", "b" -> handlePlayerBack()
            "menu", "start" -> { controlsVisible = true; adaptiveTray = "none"; toolsDrawer = !toolsDrawer; libraryDialog = false; epgDialog = false }
            "tools" -> { controlsVisible = true; adaptiveTray = "none"; toolsDrawer = !toolsDrawer; libraryDialog = false; epgDialog = false }
            "library" -> { controlsVisible = true; libraryDialog = !libraryDialog; toolsDrawer = false; epgDialog = false }
            "last_channel" -> {
                val currentKey = currentChannel?.let { it.sourceId + "|" + it.id }
                val previous = recentEntryKeys.asSequence().filter { it != currentKey }
                    .mapNotNull { key -> allEntries.firstOrNull { it.sourceId + "|" + it.id == key && it.kind == currentChannel?.kind } }
                    .firstOrNull()
                if (previous != null) openEntry(previous)
            }
            "epg" -> openProgramOrCatalog(toggleGuide = true)
            "search" -> { controlsVisible = true; searchDialog = true }
            "history" -> { controlsVisible = true; historyDialog = true }
            "zap" -> { controlsVisible=true;toolsDrawer=false;libraryDialog=false;quickZapDialog=true }
            "channel_prev" -> stepChannel(-steps)
            "channel_next" -> stepChannel(steps)
            "vol_up", "volume_up" -> adjustVolume(.05f)
            "vol_down", "volume_down" -> adjustVolume(-.05f)
            "seek_back" -> seekBy(-seekSeconds * 1000L)
            "seek_forward" -> seekBy(seekSeconds * 1000L)
            "play_pause", "media_toggle" -> togglePlayback()
            "mini_player" -> enterMiniPlayer()
            "home" -> exitPlayerPlayback()
            "apps" -> { val navigate = onOpenApps ?: onBack; if (!minimizeRadioTo(navigate)) { pauseActivePlayer(); navigate() } }
            "prev", "item_prev" -> stepChannel(-steps)
            "next", "item_next" -> stepChannel(steps)
            "media_play" -> playActivePlayer()
            "media_pause" -> pauseActivePlayer()
            "media_stop" -> { pauseActivePlayer(); if (youtubeVideoId == null) player.seekToDefaultPosition() else youtubePlayer?.seekTo(0f) }
            "media_rewind" -> seekBy(-30_000L)
            "media_fast_forward" -> seekBy(30_000L)
            "mute" -> toggleMute()
            "exit" -> exitPlayerPlayback()
            "info" -> { controlsVisible = true; infoDialog = true }
            "favorite_toggle" -> currentChannel?.let {
                if(it.sourceId==HAYTV_LOCAL_SAF_SOURCE)
                    android.widget.Toast.makeText(context,"Yerel özel medya favori ve yedeklere eklenmez.",android.widget.Toast.LENGTH_SHORT).show()
                else if (favoriteProfile == HayalProfile.GUEST)
                    android.widget.Toast.makeText(context, "Misafir profilinde favoriler saklanmaz.", android.widget.Toast.LENGTH_SHORT).show()
                else favorites = IptvVault.toggleFavorite(context, it.id, it.sourceId)
            }
            "stop" -> { pauseActivePlayer(); if (youtubeVideoId == null) player.seekToDefaultPosition() else youtubePlayer?.seekTo(0f) }
            "page_next" -> stepChannelPage(1)
            "page_prev" -> stepChannelPage(-1)
            "subtitle_toggle" -> {
                val subtitleGroups = player.currentTracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
                val subtitleEnabled = subtitleGroups.any { group -> (0 until group.length).any { group.isTrackSelected(it) } }
                if (subtitleEnabled) {
                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        .build()
                    android.widget.Toast.makeText(context, "Altyazı kapatıldı", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    val choice = subtitleGroups.firstNotNullOfOrNull { group ->
                        (0 until group.length).firstOrNull { group.isTrackSupported(it) }?.let { group to it }
                    }
                    if (choice != null) {
                        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                            .addOverride(TrackSelectionOverride(choice.first.mediaTrackGroup, listOf(choice.second)))
                            .build()
                        android.widget.Toast.makeText(context, "Altyazı açıldı", android.widget.Toast.LENGTH_SHORT).show()
                    } else {
                        openTrackPicker(C.TRACK_TYPE_TEXT, "Altyazı")
                    }
                }
            }
            "audio_track" -> openTrackPicker(C.TRACK_TYPE_AUDIO, "Ses dili")
            "sleep_timer" -> { sleepTimerMinutes = when (sleepTimerMinutes) { 0 -> 15; 15 -> 30; 30 -> 60; 60 -> 90; 90 -> 120; else -> 0 }; android.widget.Toast.makeText(context, if (sleepTimerMinutes == 0) "Uyku zamanlayıcısı kapatıldı" else "Uyku zamanlayıcısı: $sleepTimerMinutes dakika", android.widget.Toast.LENGTH_SHORT).show() }
            "color_red" -> { controlsVisible = true; sourceListDialog = true }
            "color_green" -> openProgramOrCatalog(toggleGuide = false)
            "color_yellow" -> { controlsVisible = true; searchDialog = true }
            "color_blue" -> { controlsVisible = true; settingsDialog = true }
            "aspect" -> cycleAspectMode()
            "speed" -> {
                playbackSpeed = when (playbackSpeed) { .5f -> .75f; .75f -> 1f; 1f -> 1.25f; 1.25f -> 1.5f; 1.5f -> 2f; 2f -> .5f; else -> 1f }
                player.setPlaybackSpeed(playbackSpeed)
                android.widget.Toast.makeText(context, "Oynatma hızı: ${playbackSpeed}x", android.widget.Toast.LENGTH_SHORT).show()
            }
            "quality" -> openTrackPicker(C.TRACK_TYPE_VIDEO, "Görüntü kalitesi")
            "lock_controls" -> { playerControlsLocked = !playerControlsLocked; android.widget.Toast.makeText(context, if (playerControlsLocked) "Oynatıcı kontrolleri kilitlendi" else "Oynatıcı kontrolleri açıldı", android.widget.Toast.LENGTH_SHORT).show() }
            "pip" -> enterMiniPlayer()
            "sources" -> { controlsVisible = true; sourceCenterError = ""; toolsDrawer = false; libraryDialog = false; sourceCenterVisible = true }
            "settings" -> settingsDialog = true
            "quick_settings" -> { controlsVisible = true; toolsDrawer = true; libraryDialog = false }
            else -> return false
        }
        return true
    }
    val latestRemoteAction = rememberUpdatedState<(String) -> Unit> { action -> dispatchRemoteAction(action) }
    val latestJoystickAction = rememberUpdatedState<(String) -> Boolean> { direction ->
        if (!remoteJoystickEnabled) false
        else if (playerModalOpen) HayTvRemoteNavigation.keyCode(direction)?.let(HayTvRemoteDialogWindows::send) ?: false
        else if (playerControlsLocked && !controlsVisible) true
        else {
            if (remoteAutoDetect) changeRemoteProfile("gamepad")
            if (controlsVisible) {
                val focusDirection = when (direction) {
                    "up" -> androidx.compose.ui.focus.FocusDirection.Up
                    "down" -> androidx.compose.ui.focus.FocusDirection.Down
                    "left" -> androidx.compose.ui.focus.FocusDirection.Left
                    else -> androidx.compose.ui.focus.FocusDirection.Right
                }
                movePlayerFocus(focusDirection)
            } else dispatchRemoteAction(direction)
            true
        }
    }
    val joystickEnabledState = rememberUpdatedState(remoteJoystickEnabled)
    val joystickThresholdState = rememberUpdatedState(remoteJoystickThreshold)
    DisposableEffect(context) {
        val activity = context as? MainActivity
        var latched = false
        var lastDeviceId = -1
        val handler: (android.view.MotionEvent) -> Boolean = handler@{ event ->
            if (!joystickEnabledState.value) {
                latched = false
                return@handler false
            }
            if (lastDeviceId != event.deviceId) {
                lastDeviceId = event.deviceId
                latched = false
            }
            // Ignore HAT axes: many controllers already expose those as D-pad key events.
            val x = event.getAxisValue(android.view.MotionEvent.AXIS_X)
            val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y)
            val magnitude = maxOf(kotlin.math.abs(x), kotlin.math.abs(y))
            val threshold = joystickThresholdState.value
            if (magnitude <= threshold * .55f) latched = false
            if (magnitude < threshold || latched) return@handler false
            latched = true
            val direction = if (kotlin.math.abs(x) >= kotlin.math.abs(y)) {
                if (x < 0f) "left" else "right"
            } else {
                if (y < 0f) "up" else "down"
            }
            latestJoystickAction.value(direction)
        }
        activity?.hayTvJoystickHandler = handler
        onDispose {
            if (activity != null && activity.hayTvJoystickHandler === handler) activity.hayTvJoystickHandler = null
        }
    }
    val latestPhoneCommand = rememberUpdatedState<(String) -> Unit> command@{ action ->
        if(privateSaf||localMediaBrowserOpen)return@command
        remoteNavigationPulse++
        val keyCode = HayTvRemoteNavigation.keyCode(action)
        when {
            keyCode != null && HayTvRemoteDialogWindows.send(keyCode) -> Unit
            action == "back" || action == "b" -> handlePlayerBack()
            playerModalOpen -> {
                android.widget.Toast.makeText(context, "Önce açık pencereyi kapatın.", android.widget.Toast.LENGTH_SHORT).show()
            }
            action.startsWith("digit_") && !playerControlsLocked && mediaMode in setOf("live", "radio") -> {
                remoteChannelDigits = (remoteChannelDigits + action.last()).takeLast(9)
                android.widget.Toast.makeText(context, "Kanal: $remoteChannelDigits", android.widget.Toast.LENGTH_SHORT).show()
            }
            keyCode != null -> dispatchPhoneRemoteKey(context, keyCode)
            action == "x" || action == "y" -> dispatchPhoneRemoteKey(context, if (action == "x") android.view.KeyEvent.KEYCODE_BUTTON_X else android.view.KeyEvent.KEYCODE_BUTTON_Y)
            else -> if (!dispatchRemoteAction(action)) android.widget.Toast.makeText(context, "Bu komut Player tarafından desteklenmiyor.", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    LaunchedEffect(Unit) {
        HayTvPhoneRemote.playerCommands.collect { action -> latestPhoneCommand.value(action) }
    }
    LaunchedEffect(Unit) {
        HayTvPhoneRemote.contentRequests.collect { key ->
            remotePendingEntryKey = key
        }
    }
    LaunchedEffect(allEntries, remotePendingEntryKey,privateSaf,localMediaBrowserOpen) {
        if (remotePendingEntryKey.isNotBlank()) {
            val sourceId = remotePendingEntryKey.substringBefore("|")
            val entryId = remotePendingEntryKey.substringAfter("|", "")
            val entry = allEntries.firstOrNull { it.sourceId!=HAYTV_LOCAL_SAF_SOURCE&&it.sourceId == sourceId && it.id == entryId }
            if(privateSaf||localMediaBrowserOpen){remotePendingEntryKey="";return@LaunchedEffect}
            if (entry != null) {
                remotePendingEntryKey = ""
                if(entry.kind=="series"||familyAllowedFresh(entry))remotePendingEntry=entry
                else{playbackError=familyDeniedMessage();controlsVisible=true}
            }
        }
    }
    DisposableEffect(Unit) { onDispose { if (HayRadioMini.entry == null) HayTvPhoneRemote.updatePlayerStatus("", "", "", false) } }

    LaunchedEffect(Unit) {
        HayTvRemoteActionBus.actions.collect { action ->
            val mapped = when (action) { "media_next" -> "next"; "media_previous" -> "prev"; else -> action }
            latestPhoneCommand.value(mapped)
        }
    }

    val latestRecoveryEnabled = rememberUpdatedState(autoRecover)
    fun consentedBackupSources(items:List<IptvSource>):Set<String> = items.filter{source->
        HayTvSourceConsent.accepted(context,source.address,source.type)
    }.map{it.id}.toSet()
    fun freshBackupEligibility(primary:IptvEntry,primarySource:IptvSource,target:IptvEntry,targetSource:IptvSource):Boolean=
        canManageHayTvSources(context)&&HayTvExplicitBackupPolicy.eligible(primary,primarySource,target,targetSource,
            lockedChannelKeys+prefs.getStringSet("locked_channels",emptySet()).orEmpty(),consentedBackupSources(listOf(primarySource,targetSource)))
    fun returnToPrimaryBackup(){
        val session=backupSession?:return
        val active=channels.getOrNull(channelIndex)?:return
        val activeSource=sources.firstOrNull{it.id==active.sourceId}
        if(!canManageHayTvSources(context)||recordingActive||archiveSelection!=null||localTimeshiftEnabled||
            HayTvExplicitBackupPolicy.key(activeSource,active)!=session.active)return
        val entries=allEntries;val sourceIndex=sources.associateBy{it.id}
        scope.launch{
            val primary=withContext(Dispatchers.Default){HayTvExplicitBackupPolicy.resolve(
                HayTvExplicitBackupPolicy.Target(session.primary,"Ana yayın"),entries,sourceIndex)}
            val primarySource=primary?.let{p->sources.firstOrNull{it.id==p.sourceId}}
            if(backupSession==session&&channels.getOrNull(channelIndex)==active&&!playerControlsLocked&&!recordingActive&&!recordingFinishing&&recordScheduledAt==0L&&archiveSelection==null&&!localTimeshiftEnabled&&primary!=null&&primarySource!=null&&activeSource!=null&&
                allEntries.singleOrNull{it.id==primary.id&&it.sourceId==primary.sourceId}==primary&&
                freshBackupEligibility(active,activeSource,primary,primarySource))openEntry(primary)
            else playbackError="Ana yayın veya erişim artık geçerli değil."
        }
    }
    fun attemptCrossFallback(itemKey:String):Boolean{
        val failed=currentChannelForTracks.value?:return false
        val failedSource=sources.firstOrNull{it.id==failed.sourceId}?:return false
        val failedKey=HayTvExplicitBackupPolicy.key(failedSource,failed)?:return false
        if(!canManageHayTvSources(context)||historyProfile!="MAIN"||!mayPlaySelectedEntry||playerControlsLocked||
            recordingActive||recordingFinishing||recordScheduledAt>0L||archiveSelection!=null||localTimeshiftEnabled||
            channels.getOrNull(channelIndex)!=failed||!HayTvSourceConsent.accepted(context,failedSource.address,failedSource.type))return false
        val session=backupSession?.takeIf{it.active==failedKey}?:HayTvExplicitBackupPolicy.Session(failedKey,
            HayTvExplicitBackupStore.read(context,failedKey),setOf(failedKey),failedKey)
        if(session.remaining().isEmpty()||HayTvExplicitBackupStore.read(context,session.primary)!=session.chain)return false
        val entries=allEntries;val sourceIndex=sources.associateBy{it.id};val allowed=consentedBackupSources(sources)
        val blocked=lockedChannelKeys+prefs.getStringSet("locked_channels",emptySet()).orEmpty()
        playbackError="Onaylı yedek yayın kontrol ediliyor…"
        reconnectJob=scope.launch{
            try{
                delay(2000L)
                val choice=withContext(Dispatchers.Default){
                    session.remaining().firstNotNullOfOrNull{candidate->
                        val item=HayTvExplicitBackupPolicy.resolve(candidate,entries,sourceIndex)
                        val candidateSource=item?.let{sourceIndex[it.sourceId]}
                        if(item!=null&&candidateSource!=null&&HayTvExplicitBackupPolicy.eligible(failed,failedSource,item,candidateSource,blocked,allowed))
                            Triple(candidate,item,candidateSource)else null
                    }
                }
                if(currentChannelIdForRetry.value!=itemKey||channels.getOrNull(channelIndex)!=failed||!latestPlaybackRequested.value||
                    !playerLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)||playerControlsLocked||
                    recordingActive||recordingFinishing||recordScheduledAt>0L||archiveSelection!=null||localTimeshiftEnabled||
                    HayTvExplicitBackupStore.read(context,session.primary)!=session.chain)return@launch
                if(choice==null){playbackError="Onaylı, güncel yedek yayın bulunamadı.";return@launch}
                val (ref,target,targetSource)=choice
                if(sources.firstOrNull{it.id==targetSource.id}!=targetSource||
                    sources.firstOrNull{it.id==failedSource.id}!=failedSource||
                    allEntries.singleOrNull{it.id==target.id&&it.sourceId==target.sourceId}!=target||
                    !freshBackupEligibility(failed,failedSource,target,targetSource)){
                    playbackError="Yedek yayın veya erişim değişti.";return@launch
                }
                // Switch through the real source-entry path, never attach another provider URL to existing headers.
                backupSession=session.advance(ref);openingCrossFallback=true
                try{openEntry(target)}finally{openingCrossFallback=false}
                if(channels.getOrNull(channelIndex)?.let{it.sourceId==target.sourceId&&it.id==target.id}==true)
                    android.widget.Toast.makeText(context,"Onaylı yedek kaynak: "+targetSource.name,android.widget.Toast.LENGTH_LONG).show()
                else{backupSession=session.advance(ref).copy(active=failedKey);playbackError="Yedek yayın açılamadı."}
            }finally{reconnectJob=null}
        }
        return true
    }
    fun recoverPlayback() {
        val itemKey = currentChannelIdForRetry.value ?: return
        if (!latestRecoveryEnabled.value || !latestPlaybackRequested.value || currentChannelForTracks.value?.let(::familyAllowedFresh)!=true||
            !playerLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
        if (reconnectJob?.isActive == true) return
        if (currentChannelForTracks.value?.sourceId?.startsWith("hayalos-builtin-") == true) {
            if (readyDirectoryEntry && historyProfile=="MAIN" && canManageHayTvSources(context) &&
                mayPlaySelectedEntry && archiveSelection == null && !localTimeshiftEnabled && !recordingActive &&
                providerPlaybackUrl.isNotBlank() && activePlaybackUrl==providerPlaybackUrl &&
                player.currentMediaItem?.mediaId==entryPlaybackKey &&
                player.currentMediaItem?.localConfiguration?.uri?.toString()==providerPlaybackUrl &&
                frameTracker.owns(player.currentMediaItem?.localConfiguration?.tag)) {
                val failureKey=HayTvReadyStreamPolicy.failureKey(entryPlaybackKey)
                prefs.edit().putString(failureKey,HayTvReadyStreamPolicy.failureRecord(providerPlaybackUrl,
                    System.currentTimeMillis(),prefs.getString(failureKey,null))).apply()
            }
            if (latestAlternate.value()) return
        }
        val retryChannel = currentChannelForTracks.value
        val retrySource = sources.firstOrNull { it.id == retryChannel?.sourceId }
        val retryRule = HayTvConnectionPolicyStore.resolveFor(
            context,
            packaged = retrySource?.let(TurkiyeCatalog::includes) == true,
            isRadio = retryChannel?.let(::hayIsRadioEntry) == true,
            sourceType = retrySource?.type,
            streamUrl = retryChannel?.streamUrl.orEmpty(),
            sourceTimeoutSeconds = retrySource?.timeoutSeconds
        )
        if (reconnectAttempts >= retryRule.maxRetries) {
            if (latestAlternate.value()) return
            if (needsPortalResolution && !portalAutoRefreshed && archiveSelection == null && !localTimeshiftEnabled) {
                portalAutoRefreshed = true
                portalResolutionAttempt += 1
            } else if(!attemptCrossFallback(itemKey))playbackError = "Yayın kurtarılamadı. Kaynağı kontrol edin."
            return
        }
        reconnectAttempts += 1
        val attempt = reconnectAttempts
        val retryWaitMs = HayTvConnectionPolicy.retryDelayForAttempt(retryRule, attempt)
        val resumePosition = player.currentPosition.coerceAtLeast(0L)
        playbackError = "Yeniden bağlanılıyor ($attempt/${retryRule.maxRetries})…"
        reconnectJob = scope.launch {
            delay(retryWaitMs)
            if (currentChannelIdForRetry.value == itemKey && latestPlaybackRequested.value && currentChannelForTracks.value?.let(::familyAllowedFresh)==true&&playerLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) &&
                (HayalAudioFocusCoordinator.currentOwner() == HayalAudioFocusCoordinator.Owner.PLAYER || requestPlayerFocus(player))) {
                if (player.isCurrentMediaItemLive) player.seekToDefaultPosition()
                else if (player.isCurrentMediaItemSeekable) player.seekTo(resumePosition)
                player.prepare()
                player.playWhenReady = true
            }
            reconnectJob = null
        }
    }
    LaunchedEffect(playbackStatsDialog, entryPlaybackKey, visiblePlaybackUrl, youtubeVideoId, frameTracker) {
        if (!playbackStatsDialog){nativeDiagnosticSnapshot=null;return@LaunchedEffect}
        while (true) {
            if (visiblePlaybackUrl.isBlank()) {
                nativeDiagnosticSnapshot=null
                playbackStats = "Oynatılabilir içerik seçilmedi veya erişim kilitli."
                delay(1000L)
                continue
            }
            if (hayIsImageStream(context, visiblePlaybackUrl)) {
                nativeDiagnosticSnapshot=null
                playbackStats = "Kaynak: Görsel\nVideo çözünürlüğü, codec ve tampon ölçümleri uygulanmaz."
                delay(1000L)
                continue
            }
            if (youtubeVideoId != null) {
                nativeDiagnosticSnapshot=null
                playbackStats = HayTvPlaybackPresentation.embeddedMetrics(
                    youtubeIsPlaying, youtubeCurrentSecond, youtubePlaybackError.isNotBlank()
                )
                delay(1000L)
                continue
            }
            val diagnosticTag=player.currentMediaItem?.localConfiguration?.tag
            if(diagnosticTag==null||!frameTracker.owns(diagnosticTag)||player.currentMediaItem?.mediaId!=entryPlaybackKey){
                nativeDiagnosticSnapshot=null
                playbackStats="İçerik hazırlanıyor; yeni ölçüm bekleniyor."
                delay(1000L);continue
            }
            val video = player.videoFormat
            val audio = player.audioFormat
            val counters = player.videoDecoderCounters
            counters?.ensureUpdated()
            fun nativeState()=when(player.playbackState){
                Player.STATE_READY->if(player.isPlaying)"playing"else "ready"
                Player.STATE_BUFFERING->"buffering"
                Player.STATE_ENDED->"ended"
                else->"idle"
            }
            nativeDiagnosticSnapshot=HayTvNativeDiagnosticSnapshot(diagnosticTag,HayTvNativeDiagnosticPolicy.report(
                System.currentTimeMillis(),HayTvNativeDiagnosticPolicy.Observation(
                    state=nativeState(),videoMime=video?.sampleMimeType,audioMime=audio?.sampleMimeType,
                    width=video?.width,height=video?.height,fps=video?.frameRate,videoBitrate=video?.bitrate,
                    channels=audio?.channelCount,sampleRate=audio?.sampleRate,bufferMs=player.totalBufferedDuration,
                    firstFrameMs=firstFrameMs,droppedFrames=counters?.droppedBufferCount,live=player.isCurrentMediaItemLive,
                    seekable=player.isCurrentMediaItemSeekable,liveOffsetMs=player.currentLiveOffset.takeIf{it!=C.TIME_UNSET},errorCode=scopedPlaybackError
                )))
            playbackStats = buildString {
                append("Durum: ").append(when (player.playbackState) { Player.STATE_READY -> if (player.isPlaying) "Oynatılıyor" else "Hazır"; Player.STATE_BUFFERING -> "Tamponlanıyor"; Player.STATE_ENDED -> "Bitti"; else -> "Bekliyor" })
                append("\nGörüntü: ").append(video?.let { HayTvPlaybackPresentation.dimensions(it.width, it.height) } ?: "Ölçülmedi")
                append("\nVideo codec: ").append(video?.codecs ?: video?.sampleMimeType ?: "—")
                append("\nKare hızı: ").append(video?.frameRate?.takeIf { it > 0 }?.let { String.format(Locale.US, "%.2f FPS", it) } ?: "—")
                append("\nVideo bitrate: ").append(video?.bitrate?.takeIf { it > 0 }?.let { "${it / 1000} kbps" } ?: "—")
                append("\nSes: ").append(audio?.codecs ?: audio?.sampleMimeType ?: "—")
                append(" / ").append(audio?.channelCount?.takeIf { it > 0 } ?: "—").append(" kanal")
                append("\nTampon: ").append(player.totalBufferedDuration.coerceAtLeast(0L) / 1000).append(" sn")
                append("\nİlk oluşturulan video karesi: ").append(if (firstFrameMs >= 0) "$firstFrameMs ms" else "Ölçülmedi / video karesi yok")
                append("\nİlk ölçülen oynatma ilerlemesi: ").append(if (firstProgressMs >= 0) "$firstProgressMs ms" else "Ölçülmedi")
                append("\nAtlanan kare: ").append(counters?.droppedBufferCount ?: "Ölçülmedi")
                append("\nCanlı yayın: ").append(if (player.isCurrentMediaItemLive) "Evet" else "Hayır")
                append("\nSarılabilir: ").append(if (player.isCurrentMediaItemSeekable) "Evet" else "Hayır")
                val offset = player.currentLiveOffset
                if (offset != C.TIME_UNSET) append("\nCanlı yayın gecikmesi: ").append(offset / 1000).append(" sn")
                val activeSrc = currentChannel?.let { ch -> sources.firstOrNull { it.id == ch.sourceId } }
                val activeConn = HayTvConnectionPolicyStore.resolveFor(
                    context,
                    packaged = activeSrc?.let(TurkiyeCatalog::includes) == true,
                    isRadio = currentChannel?.let(::hayIsRadioEntry) == true,
                    sourceType = activeSrc?.type,
                    streamUrl = visiblePlaybackUrl,
                    sourceTimeoutSeconds = activeSrc?.timeoutSeconds
                )
                append("\nBağlantı kuralı: ").append(HayTvConnectionPolicy.summary(activeConn))
                scopedPlaybackError?.let{append("\nSon hata kodu: ").append(it)}
            }
            delay(1000L)
        }
    }
    val latestRecovery = rememberUpdatedState<() -> Unit> { recoverPlayback() }
    val latestReadyItem = rememberUpdatedState(currentChannel)
    val latestReadyPlaybackAllowed = rememberUpdatedState(mayPlaySelectedEntry)
    LaunchedEffect(player, activePlaybackUrl, entryPlaybackKey, frameTracker) {
        var bufferingSince = 0L
        var readySince = 0L
        val startedAt = android.os.SystemClock.elapsedRealtime()
        var initialPosition: Long? = null
        var lastObservedPosition: Long? = null
        var lastPositionChange = startedAt
        var successRecorded = false
        while (true) {
            delay(1000L)
            val now = android.os.SystemClock.elapsedRealtime()
            val active = playerLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) && player.playWhenReady
            if (active && player.playbackState == Player.STATE_BUFFERING) {
                readySince = 0L
                initialPosition = null
                lastObservedPosition = null
                lastPositionChange = now
                if (bufferingSince == 0L) bufferingSince = now
                if (now - bufferingSince >= 25_000L) {
                    latestRecovery.value()
                    bufferingSince = now
                }
            } else {
                bufferingSince = 0L
                if (active && player.isPlaying) {
                    if (readySince == 0L) readySince = now
                    if (now - readySince >= 30_000L) reconnectAttempts = 0
                    val item = player.currentMediaItem
                    if (item?.mediaId == entryPlaybackKey && item.localConfiguration?.uri?.toString() == activePlaybackUrl) {
                        val position = player.currentPosition
                        val previous = lastObservedPosition
                        if (previous == null || kotlin.math.abs(position - previous) >= 250L) {
                            lastObservedPosition = position
                            lastPositionChange = now
                        } else if (now - lastPositionChange >= 25_000L && archiveSelection == null && !localTimeshiftEnabled && !recordingActive) {
                            latestRecovery.value()
                            lastPositionChange = now
                        }
                        val initial = initialPosition
                        if (initial == null) initialPosition = position
                        else if (position - initial >= 1_000L) {
                            if (firstProgressMs < 0L) firstProgressMs = now - startedAt
                            if (!successRecorded && readyDirectoryEntry && historyProfile=="MAIN" &&
                                canManageHayTvSources(context) && mayPlaySelectedEntry && frameTracker.owns(item.localConfiguration?.tag) &&
                                activePlaybackUrl == providerPlaybackUrl && archiveSelection == null && !localTimeshiftEnabled &&
                                !recordingActive && now - readySince >= 3_000L &&
                                HayTvReadyStreamPolicy.renderedSuccess(currentChannel?.let(::hayIsRadioEntry)==true,firstFrameMs,
                                    player.videoSize.width,player.videoSize.height)) {
                                val at=System.currentTimeMillis()
                                val failureKey=HayTvReadyStreamPolicy.failureKey(entryPlaybackKey)
                                val remaining=HayTvReadyStreamPolicy.clearFailureForSuccess(prefs.getString(failureKey,null),activePlaybackUrl,at)
                                prefs.edit().putString(HayTvReadyStreamPolicy.preferenceKey(entryPlaybackKey),
                                    HayTvReadyStreamPolicy.successRecord(activePlaybackUrl,at))
                                    .apply { if(remaining==null)remove(failureKey) else putString(failureKey,remaining) }.apply()
                                successRecorded = true
                            }
                        }
                    }
                } else { readySince = 0L; initialPosition = null; lastObservedPosition = null; lastPositionChange = now }
            }
        }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                zapMimeMemory.clear()
                playbackErrorCode = error.errorCodeName
                playbackError = when (error.errorCode) {
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> "Ağ bağlantısı kurulamadı. İnternet ve kaynağı kontrol edin."
                    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "Yayın sunucusu isteği reddetti veya yayın bulunamadı."
                    PlaybackException.ERROR_CODE_DECODING_FAILED, PlaybackException.ERROR_CODE_DECODER_INIT_FAILED -> "Cihaz bu yayının görüntü veya ses kodlamasını çözemedi."
                    else -> "Yayın oynatılamadı. Kaynak adresini kontrol edin."
                }
                if (!latestLocalTimeshiftFailure.value()) latestRecovery.value()
            }
            override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                val entry = currentChannelForTracks.value ?: return
                fun languageLabel(format: androidx.media3.common.Format, index: Int, typeLabel: String): String {
                    val raw = format.language?.takeIf { it.isNotBlank() && !it.equals("und", true) }
                    val language = raw?.let { Locale.forLanguageTag(it).getDisplayName(Locale("tr", "TR")) }
                        ?.takeIf { it.isNotBlank() && !it.equals("und", true) }
                    return language ?: format.label?.takeIf { it.isNotBlank() } ?: "$typeLabel ${index + 1}"
                }
                val audio = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }.flatMap { group ->
                    (0 until group.length).filter { group.isTrackSupported(it) }
                        .map { index -> languageLabel(group.getTrackFormat(index), index, "Ses") }
                }.distinct()
                val subtitles = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }.flatMap { group ->
                    (0 until group.length).filter { group.isTrackSupported(it) }
                        .map { index -> languageLabel(group.getTrackFormat(index), index, "Altyazı") }
                }.distinct()
                HayTvStreamLanguageCache.save(context, entry.sourceId, entry.id, audio, subtitles)
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    playbackError = ""
                }
                if (playbackState == Player.STATE_READY && player.playWhenReady && latestReadyPlaybackAllowed.value) {
                    latestReadyItem.value?.takeIf { it.kind != "series" && it.sourceId !in setOf("external-share", "haytv-recording",HAYTV_LOCAL_SAF_SOURCE) }?.let { item ->
                        val key = item.sourceId + "|" + item.id
                        if (historyProfile == AdvancedPrefs.get(context).profile.name)
                            HayTvHistoryScope.lastKey(historyProfile)?.let { storageKey -> prefs.edit().putString(storageKey, key).apply() }
                    }
                }
                if (playbackState == Player.STATE_ENDED) onEpisodeEnded.value.invoke()
            }
        }
        player.addListener(listener)
        onDispose { reconnectJob?.cancel(); player.removeListener(listener); player.release() }
    }
    PlayerSleepTimer(player)
    BackHandler(onBack = ::handlePlayerBack)

    PlayerClock()

    val latestTouchStep = rememberUpdatedState<(Int) -> Unit> { stepChannel(it) }
    val latestTouchSeek = rememberUpdatedState<(Long) -> Unit> { seekBy(it) }
    val latestTouchVolume = rememberUpdatedState<(Float) -> Unit> { adjustVolume(it) }
    val latestTouchDuration = rememberUpdatedState(duration)
    val latestSeekInterval = rememberUpdatedState(seekSeconds * 1000L)

    BoxWithConstraints(
        Modifier.fillMaxSize().background(Color.Black)
            .focusRequester(playerRootFocusRequester)
            .onPreviewKeyEvent { event ->
                val pressedKeyCode = event.nativeKeyEvent.keyCode
                // A press which opened controls belongs to playback until its matching release.
                // Holding OK must not immediately activate a newly focused control.
                if (event.type == KeyEventType.KeyUp && consumedPlaybackKeys.remove(pressedKeyCode)) return@onPreviewKeyEvent true
                if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount > 0 &&
                    pressedKeyCode in consumedPlaybackKeys && controlsVisible) return@onPreviewKeyEvent true
                if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) consumedPlaybackKeys.remove(pressedKeyCode)
                if (event.type == KeyEventType.KeyDown && controlsVisible) remoteNavigationPulse++
                if (playerModalOpen) return@onPreviewKeyEvent false
                if (event.type == KeyEventType.KeyUp && pressedKeyCode == capturedRemoteKeyCode) {
                    capturedRemoteKeyCode = -1; HayTvRemoteActionBus.capturingKey = false
                    return@onPreviewKeyEvent true
                }
                if (event.type == KeyEventType.KeyDown && pressedKeyCode == capturedRemoteKeyCode) return@onPreviewKeyEvent true
                if (remoteAutoDetect && !controlsVisible && event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) {
                    val source = event.nativeKeyEvent.source
                    val gamepadSource = android.view.InputDevice.SOURCE_GAMEPAD
                    if (source and gamepadSource == gamepadSource) changeRemoteProfile("gamepad")
                }
                val captureAction = keyCaptureAction
                if (captureAction != null && event.type == KeyEventType.KeyDown) {
                    val reservedCodes = setOf(android.view.KeyEvent.KEYCODE_DPAD_UP, android.view.KeyEvent.KEYCODE_DPAD_DOWN, android.view.KeyEvent.KEYCODE_DPAD_LEFT, android.view.KeyEvent.KEYCODE_DPAD_RIGHT, android.view.KeyEvent.KEYCODE_BACK, android.view.KeyEvent.KEYCODE_HOME, android.view.KeyEvent.KEYCODE_POWER, android.view.KeyEvent.KEYCODE_VOLUME_UP, android.view.KeyEvent.KEYCODE_VOLUME_DOWN, android.view.KeyEvent.KEYCODE_VOLUME_MUTE, android.view.KeyEvent.KEYCODE_MENU, android.view.KeyEvent.KEYCODE_APP_SWITCH, android.view.KeyEvent.KEYCODE_TV_POWER, android.view.KeyEvent.KEYCODE_SLEEP)
                    if (pressedKeyCode <= 0 || pressedKeyCode in reservedCodes) { playbackError = "Sistem tuşları yeniden atanamaz."; return@onPreviewKeyEvent true }
                    capturedRemoteKeyCode = pressedKeyCode
                    bindRemoteKey(captureAction, pressedKeyCode)
                    return@onPreviewKeyEvent true
                }
                if (playerControlsLocked && pressedKeyCode != remoteKeyMappings["lock_controls"] && !controlsVisible) {
                    remotePendingTaps.values.forEach { it.cancel() }
                    remotePendingTaps.clear()
                    remoteActiveKeys.clear()
                    remoteHandledLong.clear()
                    if (event.type == KeyEventType.KeyDown && (event.key == Key.Back || event.key == Key.Escape || event.key == Key.Enter || event.key == Key.DirectionCenter || pressedKeyCode == android.view.KeyEvent.KEYCODE_MENU)) {
                        consumedPlaybackKeys.add(pressedKeyCode)
                        controlsVisible = true
                    }
                    return@onPreviewKeyEvent true
                }
                // Core TV navigation must work regardless of imported custom profiles.
                // When controls are open Compose owns D-pad and OK; do not intercept child clicks.
                if (pressedKeyCode in setOf(android.view.KeyEvent.KEYCODE_DPAD_UP, android.view.KeyEvent.KEYCODE_DPAD_DOWN,
                    android.view.KeyEvent.KEYCODE_DPAD_LEFT, android.view.KeyEvent.KEYCODE_DPAD_RIGHT,
                    android.view.KeyEvent.KEYCODE_DPAD_CENTER, android.view.KeyEvent.KEYCODE_ENTER,
                    android.view.KeyEvent.KEYCODE_NUMPAD_ENTER)) {
                    if (controlsVisible || playerPanelOpen) return@onPreviewKeyEvent false
                    if (event.type == KeyEventType.KeyDown) {
                        consumedPlaybackKeys.add(pressedKeyCode)
                        val action = when (pressedKeyCode) {
                            android.view.KeyEvent.KEYCODE_DPAD_UP -> "up"
                            android.view.KeyEvent.KEYCODE_DPAD_DOWN -> "down"
                            android.view.KeyEvent.KEYCODE_DPAD_LEFT -> "left"
                            android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> "right"
                            else -> "ok"
                        }
                        if (action != "ok" || event.nativeKeyEvent.repeatCount == 0) dispatchRemoteAction(action)
                    }
                    return@onPreviewKeyEvent true
                }
                if (controlsVisible && pressedKeyCode == android.view.KeyEvent.KEYCODE_BUTTON_A) {
                    if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) {
                        dispatchPhoneRemoteKey(context, android.view.KeyEvent.KEYCODE_DPAD_CENTER)
                    }
                    return@onPreviewKeyEvent true
                }
                val shortAction = remoteKeyMappings.entries.firstOrNull { it.value == pressedKeyCode && !it.key.contains("/") }?.key
                val longAction = remoteKeyMappings.entries.firstOrNull { it.value == pressedKeyCode && it.key.startsWith("long/") }?.key?.substringAfter("/")
                val doubleAction = remoteKeyMappings.entries.firstOrNull { it.value == pressedKeyCode && it.key.startsWith("double/") }?.key?.substringAfter("/")
                if (longAction != null || doubleAction != null) {
                    if (event.type == KeyEventType.KeyDown) {
                        if (event.nativeKeyEvent.repeatCount == 0) {
                            remoteActiveKeys.add(pressedKeyCode)
                            remoteHandledLong.remove(pressedKeyCode)
                        } else if (longAction != null && pressedKeyCode in remoteActiveKeys &&
                            event.nativeKeyEvent.eventTime - event.nativeKeyEvent.downTime >= remoteLongMs.toLong() &&
                            remoteHandledLong.add(pressedKeyCode)) {
                            remotePendingTaps.remove(pressedKeyCode)?.cancel()
                            dispatchRemoteAction(longAction)
                        }
                    } else if (event.type == KeyEventType.KeyUp && remoteActiveKeys.remove(pressedKeyCode)) {
                        if (!remoteHandledLong.remove(pressedKeyCode)) {
                            if (longAction != null && event.nativeKeyEvent.eventTime - event.nativeKeyEvent.downTime >= remoteLongMs.toLong()) {
                                remotePendingTaps.remove(pressedKeyCode)?.cancel()
                                dispatchRemoteAction(longAction)
                            } else if (doubleAction != null) {
                                val previousTap = remotePendingTaps.remove(pressedKeyCode)
                                if (previousTap != null) {
                                    previousTap.cancel()
                                    dispatchRemoteAction(doubleAction)
                                } else {
                                    remotePendingTaps[pressedKeyCode] = scope.launch {
                                        delay(remoteDoubleMs.toLong())
                                        remotePendingTaps.remove(pressedKeyCode)
                                        shortAction?.let { latestRemoteAction.value(it) }
                                    }
                                }
                            } else shortAction?.let { dispatchRemoteAction(it) }
                        }
                    }
                    return@onPreviewKeyEvent true
                }
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (shortAction != null) {
                    if (event.nativeKeyEvent.repeatCount == 0) dispatchRemoteAction(shortAction)
                    return@onPreviewKeyEvent true
                }
                if (pressedKeyCode in remoteLongOnlyKeys && event.nativeKeyEvent.repeatCount > 0) return@onPreviewKeyEvent true
                val repeatStep = 1 + (event.nativeKeyEvent.repeatCount / 3).coerceIn(0, 6)
                if (!controlsVisible && (mediaMode == "live" || mediaMode == "radio") &&
                    pressedKeyCode in android.view.KeyEvent.KEYCODE_0..android.view.KeyEvent.KEYCODE_9) {
                    if (event.nativeKeyEvent.repeatCount == 0) {
                        remoteChannelDigits = (remoteChannelDigits + (pressedKeyCode - android.view.KeyEvent.KEYCODE_0)).takeLast(9)
                    }
                    return@onPreviewKeyEvent true
                }
                when (event.nativeKeyEvent.keyCode) {
                    android.view.KeyEvent.KEYCODE_BUTTON_A,
                    android.view.KeyEvent.KEYCODE_BUTTON_B,
                    android.view.KeyEvent.KEYCODE_BUTTON_X,
                    android.view.KeyEvent.KEYCODE_BUTTON_Y,
                    android.view.KeyEvent.KEYCODE_BUTTON_L1,
                    android.view.KeyEvent.KEYCODE_BUTTON_R1,
                    android.view.KeyEvent.KEYCODE_BUTTON_START,
                    android.view.KeyEvent.KEYCODE_BUTTON_SELECT -> {
                        if (event.nativeKeyEvent.repeatCount == 0) {
                            dispatchRemoteAction(when (pressedKeyCode) {
                                android.view.KeyEvent.KEYCODE_BUTTON_A -> "ok"
                                android.view.KeyEvent.KEYCODE_BUTTON_B -> "back"
                                android.view.KeyEvent.KEYCODE_BUTTON_X -> "play_pause"
                                android.view.KeyEvent.KEYCODE_BUTTON_Y -> "epg"
                                android.view.KeyEvent.KEYCODE_BUTTON_L1 -> "channel_prev"
                                android.view.KeyEvent.KEYCODE_BUTTON_R1 -> "channel_next"
                                android.view.KeyEvent.KEYCODE_BUTTON_START -> "menu"
                                else -> "controls"
                            })
                        }
                        return@onPreviewKeyEvent true
                    }
                    android.view.KeyEvent.KEYCODE_PROG_RED,
                    android.view.KeyEvent.KEYCODE_PROG_GREEN,
                    android.view.KeyEvent.KEYCODE_PROG_YELLOW,
                    android.view.KeyEvent.KEYCODE_PROG_BLUE,
                    android.view.KeyEvent.KEYCODE_LAST_CHANNEL,
                    android.view.KeyEvent.KEYCODE_GUIDE -> {
                        if (event.nativeKeyEvent.repeatCount == 0) {
                            dispatchRemoteAction(when (pressedKeyCode) {
                                android.view.KeyEvent.KEYCODE_PROG_RED, android.view.KeyEvent.KEYCODE_LAST_CHANNEL -> "last_channel"
                                android.view.KeyEvent.KEYCODE_PROG_GREEN, android.view.KeyEvent.KEYCODE_GUIDE -> "epg"
                                android.view.KeyEvent.KEYCODE_PROG_YELLOW -> "search"
                                else -> "history"
                            })
                        }
                        return@onPreviewKeyEvent true
                    }
                    android.view.KeyEvent.KEYCODE_MENU -> {
                        if(event.nativeKeyEvent.repeatCount==0&&!event.nativeKeyEvent.isCanceled)dispatchRemoteAction("menu")
                        return@onPreviewKeyEvent true
                    }
                    android.view.KeyEvent.KEYCODE_INFO -> {
                        controlsVisible = true
                        infoDialog = true
                        return@onPreviewKeyEvent true
                    }
                    android.view.KeyEvent.KEYCODE_CHANNEL_UP -> {
                        stepChannel(-repeatStep)
                        return@onPreviewKeyEvent true
                    }
                    android.view.KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                        stepChannel(repeatStep)
                        return@onPreviewKeyEvent true
                    }
                }
                when (event.key) {
                    Key.DirectionLeft -> {
                        if (controlsVisible) false else dispatchRemoteAction("left", repeatStep)
                    }
                    Key.DirectionRight -> {
                        if (controlsVisible) false else dispatchRemoteAction("right", repeatStep)
                    }
                    Key.DirectionUp -> {
                        if (controlsVisible) false else dispatchRemoteAction("up", repeatStep)
                    }
                    Key.DirectionDown -> {
                        if (controlsVisible) false else dispatchRemoteAction("down", repeatStep)
                    }
                    Key.Enter, Key.DirectionCenter -> {
                        if (event.nativeKeyEvent.repeatCount > 0) true
                        else if (!controlsVisible) dispatchRemoteAction("ok") else false
                    }
                    Key.MediaNext -> { stepChannel(1); true }
                    Key.MediaPrevious -> { stepChannel(-1); true }
                    Key.MediaPlayPause -> { togglePlayback(); true }
                    Key.MediaPlay -> { playActivePlayer(); true }
                    Key.MediaPause -> { pauseActivePlayer(); true }
                    Key.MediaFastForward -> { if (mediaMode != "live" && mediaMode != "radio") seekBy(30_000L); true }
                    Key.MediaRewind -> { if (mediaMode != "live" && mediaMode != "radio") seekBy(-30_000L); true }
                    Key.Back, Key.Escape -> {
                        handlePlayerBack()
                        true
                    }
                    else -> false
                }
            }
            .focusable(enabled = !controlsVisible && !playerPanelOpen)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type == PointerEventType.Move && event.changes.any {
                                it.type == androidx.compose.ui.input.pointer.PointerType.Mouse && !it.pressed
                            }) { controlsVisible = true; remoteNavigationPulse++ }
                    }
                }
            }

    ) {
        val playerMaxWidth = maxWidth
        val playerMaxHeight = maxHeight
        val playerDisplayClass=LocalDisplayScale.current.scaleClass
        val playerCalibration=DisplaySafeAreaPrefs.read(context,playerDisplayClass)
        val playerSafeEnabled=DisplaySafeAreaPrefs.playerControlsEnabled(context,playerDisplayClass)
        val playerSafeControlScale=DisplaySafeAreaPolicy.playerControlScale(playerDisplayClass,playerSafeEnabled,playerCalibration)
        val playerSafeInsetX=playerMaxWidth*(1f-playerSafeControlScale)/2f
        val playerSafeInsetY=playerMaxHeight*(1f-playerSafeControlScale)/2f
        val compactPortrait = maxHeight > maxWidth
        val uiScale = (minOf(maxWidth / 360.dp, maxHeight / 200.dp)).coerceIn(.55f, 1.15f)
        val wide = maxWidth >= 720.dp && !compactPortrait && maxWidth / maxHeight >= 1.35f
        val epgPlacement=panelPlacements["epg"]?:HayTvPanelStudioPolicy.Placement()
        val toolsPlacement=panelPlacements["tools"]?:HayTvPanelStudioPolicy.Placement()
        val libraryPlacement=panelPlacements["library"]?:HayTvPanelStudioPolicy.Placement()
        fun drawerWidth(base:androidx.compose.ui.unit.Dp,placement:HayTvPanelStudioPolicy.Placement)=
            HayTvPanelStudioPolicy.width(base.value,(playerMaxWidth-playerSafeInsetX*2).value,placement).dp
        val epgCorners=if(epgPlacement.left)RoundedCornerShape(topEnd=12.dp,bottomEnd=12.dp)else RoundedCornerShape(topStart=12.dp,bottomStart=12.dp)
        val libraryCorners=if(libraryPlacement.left)RoundedCornerShape(topEnd=20.dp,bottomEnd=20.dp)else RoundedCornerShape(topStart=20.dp,bottomStart=20.dp)
        val topBarHeight = (maxHeight * 0.035f).coerceIn(25.dp, 34.dp) * uiScale
        val channelStripHeight = (maxHeight * 0.105f).coerceIn(55.dp, 80.dp) * uiScale
        val channelLogoSize = (channelStripHeight * .54f).coerceAtLeast(18.dp).coerceAtMost(42.dp)
        val imageStream = visiblePlaybackUrl.isNotBlank() && hayIsImageStream(context, visiblePlaybackUrl)
        val fixedApproved = LocalApprovedPlayerLayout.current
        val compactApprovedStyle = if (!HayTvApprovedPlayerPolicy.canUseWidePanels(maxWidth.value,maxHeight.value,true,false)) when(fixedApproved) {
            HayTvApprovedPlayerLayout.NOVA -> "atlas"
            HayTvApprovedPlayerLayout.MOSAIC -> "signature"
            HayTvApprovedPlayerLayout.IVORY -> "prism"
            null -> null
        } else null
        val contextLayout = HayTvAdaptiveLayout.fromKey(compactApprovedStyle ?: LocalPlayerVisualStyle.current)
        val contentKind = HayTvAdaptivePolicy.kind(mediaMode, currentChannel?.kind, currentChannel?.let(::hayIsRadioEntry) == true, archiveSelection != null)
        val contextWide = contextLayout != null && controlsVisible && !playerPanelOpen &&
            HayTvApprovedPlayerPolicy.canUseAdaptivePanels(maxWidth.value, maxHeight.value, adaptiveTray == "none", playerControlsLocked)
        val contextRail = contextLayout?.railFor(contentKind).orEmpty()
        val referenceGeometry=HayTvReferenceGeometry.resolve(contextLayout,contentKind,playerMaxWidth.value)
        val signatureColumns=contextWide&&referenceGeometry.mode==HayTvReferencePanelMode.SIGNATURE_COLUMNS
        val htmlRight=contextWide&&referenceGeometry.mode==HayTvReferencePanelMode.HTML_RIGHT
        val htmlTheater=contextWide&&referenceGeometry.mode==HayTvReferencePanelMode.HTML_THEATER
        val contentTv=contextWide&&referenceGeometry.mode==HayTvReferencePanelMode.CONTENT_TV
        val contentFilm=contextWide&&referenceGeometry.mode==HayTvReferencePanelMode.CONTENT_FILM
        val contentSeries=contextWide&&referenceGeometry.mode==HayTvReferencePanelMode.CONTENT_SERIES
        val approvedHtmlTheme=PremiumHomeLayout.forWindow(LocalTheme.current.id,maxWidth.value,maxHeight.value).htmlReference
        // Dock the new HUD layouts at the calibrated usable edges. Approved HTML
        // windows retain their intentional 34/1280 outer gutter and panel spacing.
        val edgeDocked = contextWide && !approvedHtmlTheme
        val horizontal = if(edgeDocked) 0.dp else maxWidth * (if(approvedHtmlTheme)34f/1280f else 0.02f)
        val panelGap = if(approvedHtmlTheme) (playerMaxWidth * (13f/1280f)).coerceIn(4.dp,14.dp) else 6.dp
        val adaptiveFooterOuterPadding = if(edgeDocked) 0.dp else 10.dp
        val channelCardWidth = if (wide) ((maxWidth - horizontal * 2 - 60.dp) / 10f).coerceIn(72.dp, 108.dp) else (maxWidth * .18f).coerceIn(64.dp, 104.dp)
        val htmlPrism=contextWide&&approvedHtmlTheme&&contextLayout==HayTvAdaptiveLayout.PRISM
        val referenceSingleHeader=contextWide&&(htmlRight||htmlTheater||htmlPrism||contentKind==HayTvAdaptiveKind.TV&&referenceGeometry.mode in setOf(HayTvReferencePanelMode.ATLAS,HayTvReferencePanelMode.SIGNATURE_COLUMNS))
        val referenceAtlas=referenceSingleHeader&&referenceGeometry.mode==HayTvReferencePanelMode.ATLAS
        val atlasRailWidth=(playerMaxWidth*referenceGeometry.listFraction).coerceIn(160.dp,340.dp)
        val referenceShellHeight=if(approvedHtmlTheme&&referenceSingleHeader)(playerMaxHeight*(79f/720f)).coerceIn(35.dp,70.dp)else 0.dp
        val referenceModeHeight=if(approvedHtmlTheme&&referenceSingleHeader)(playerMaxHeight*(40f/720f)).coerceIn(30.dp,44.dp)else (playerMaxHeight*.095f).coerceIn(43.dp,62.dp)
        val referenceHeaderHeight=if(referenceSingleHeader)referenceShellHeight+referenceModeHeight else 118.dp
        val referenceFooterHeight=if(approvedHtmlTheme)(playerMaxHeight*(81f/720f)).coerceIn(58.dp,81.dp)else 58.dp
        val density=LocalDensity.current
        // The actual laid-out bottom stack (including categories and poster rail)
        // is the geometry authority. It is independent of side-panel/video size.
        // Keep separate measurements for each topology, content mode and window.
        var adaptiveFooterHeightPx by remember(contextLayout,contentKind,contextWide,playerMaxWidth,playerMaxHeight,density){mutableIntStateOf(0)}
        var adaptiveHeaderHeightPx by remember(contextLayout,contentKind,contextWide,playerMaxWidth,playerMaxHeight,density){mutableIntStateOf(0)}
        val fallbackFooterStack=when {
            contextRail=="bottom" && contextLayout==HayTvAdaptiveLayout.PRISM -> HayTvPrismGeometry.bottomReserve(playerMaxHeight.value,contentKind in setOf(HayTvAdaptiveKind.FILM,HayTvAdaptiveKind.SERIES)).dp
            contextRail=="bottom" && contentKind==HayTvAdaptiveKind.FILM -> 218.dp
            contentKind in setOf(HayTvAdaptiveKind.FILM,HayTvAdaptiveKind.SERIES) -> 100.dp
            else -> referenceFooterHeight+adaptiveFooterOuterPadding
        }
        val adaptiveDockBottomReserve=(if(adaptiveFooterHeightPx>0)with(density){adaptiveFooterHeightPx.toDp()}else fallbackFooterStack)+panelGap
        fun framedInsetX(value: androidx.compose.ui.unit.Dp)=playerSafeInsetX+value*playerSafeControlScale
        fun framedInsetY(value: androidx.compose.ui.unit.Dp)=playerSafeInsetY+value*playerSafeControlScale
        val referenceWidth=(playerMaxWidth-horizontal*2-12.dp).coerceAtLeast(1.dp)
        val signatureListWidth=referenceWidth*referenceGeometry.listFraction
        val signatureInfoWidth=referenceWidth*referenceGeometry.infoFraction
        val theaterCategoryWidth=referenceWidth*referenceGeometry.categoryFraction
        // Signature is a true middle grid; narrower devices retain one safe vertical list.
        val contextualGrid = signatureColumns || contextWide && contextLayout == HayTvAdaptiveLayout.SIGNATURE && maxWidth >= 760.dp
        val contextGridSection = channelRailSection + "_signature"
        val gridState = if (contextualGrid) rememberHayalLazyGridState(contextGridSection, itemCount = visibleChannels.size, itemIds = channelRailItemIds) else null
        val activeRailSection = if (contextualGrid) contextGridSection else channelRailSection
        suspend fun ensureRailItemVisible(index: Int) {
            if (contextualGrid && gridState != null) {
                if (gridState.layoutInfo.visibleItemsInfo.none { it.index == index }) gridState.scrollToItem(index)
            } else if (channelRailState.layoutInfo.visibleItemsInfo.none { it.index == index }) channelRailState.scrollToItem(index)
        }
        PlayerFocusEffects(playerPanelOpen, playerModalOpen, shownChannels, selectedChannelPosition,
            { ensureRailItemVisible(it) }, if (contextualGrid) "signature_grid" else contextRail, recordingActive, recordScheduledAt)
        val frameLayout = LocalApprovedPlayerLayout.current
        val frameActive = frameLayout != null && controlsVisible && !epgDialog && !toolsDrawer &&
            !libraryDialog && !sourceCenterVisible && !playerModalOpen && HayTvApprovedPlayerPolicy.canUseWidePanels(
                maxWidth.value, maxHeight.value, adaptiveTray == "none", playerControlsLocked)
        val frameSideWidth = (maxWidth * .23f).coerceIn(150.dp, 230.dp)
        val frameSeekVisible = mediaMode !in setOf("live", "radio") && duration > 0L
        val frameTop = when (frameLayout) {
            HayTvApprovedPlayerLayout.NOVA -> 68.dp
            HayTvApprovedPlayerLayout.MOSAIC -> 138.dp
            HayTvApprovedPlayerLayout.IVORY -> if (frameSeekVisible) 219.dp else 188.dp
            null -> 154.dp
        }
        val frameBottom = when (frameLayout) {
            HayTvApprovedPlayerLayout.NOVA -> if (frameSeekVisible) 188.dp else 158.dp
            HayTvApprovedPlayerLayout.MOSAIC -> if (frameSeekVisible) 192.dp else 176.dp
            HayTvApprovedPlayerLayout.IVORY -> 72.dp
            null -> 0.dp
        }
        // Keep one live playback surface mounted. Only its available rectangle changes while
        // the theme's controls are visible; hiding controls restores edge-to-edge playback.
        val videoViewport = if(signatureColumns) Modifier.fillMaxSize().padding(
            start=framedInsetX(horizontal),end=framedInsetX(horizontal+signatureListWidth+signatureInfoWidth+panelGap*2),
            top=framedInsetY(referenceHeaderHeight+panelGap),bottom=framedInsetY(adaptiveDockBottomReserve)
        ).clip(RoundedCornerShape(10.dp))
        else if(htmlRight||htmlTheater) Modifier.fillMaxSize().padding(
            start=framedInsetX(horizontal+if(htmlTheater)theaterCategoryWidth+panelGap else 0.dp),
            end=framedInsetX(horizontal+signatureListWidth+panelGap),top=framedInsetY(referenceHeaderHeight+panelGap),bottom=framedInsetY(adaptiveDockBottomReserve)
        ).clip(RoundedCornerShape(10.dp))
        else if(referenceAtlas)Modifier.fillMaxSize().padding(start=framedInsetX(horizontal+atlasRailWidth+panelGap),end=framedInsetX(horizontal),top=framedInsetY(referenceHeaderHeight+panelGap),bottom=framedInsetY(adaptiveDockBottomReserve))
            .clip(RoundedCornerShape(10.dp))
        else if(htmlPrism)Modifier.fillMaxSize().padding(start=framedInsetX(horizontal),end=framedInsetX(horizontal),top=framedInsetY(referenceHeaderHeight+panelGap),bottom=framedInsetY(adaptiveDockBottomReserve))
            .clip(RoundedCornerShape(10.dp))
        else if (frameActive) Modifier.fillMaxSize().padding(
            start = horizontal + if (frameLayout == HayTvApprovedPlayerLayout.IVORY) frameSideWidth + 8.dp else 0.dp,
            end = horizontal + frameSideWidth + 8.dp,
            top = frameTop, bottom = frameBottom
        ).clip(RoundedCornerShape(10.dp)) else Modifier.fillMaxSize()

        // Only the presentation layer carries the layout marker. Reusing a tagged
        // modifier would shadow the independent touch-target semantics on Compose.
        val videoFrameTag = when {
            signatureColumns -> "hayplayer_signature_video"
            htmlRight || htmlTheater || htmlPrism -> "hayplayer_html_video"
            referenceAtlas -> "hayplayer_atlas_video"
            else -> null
        }

        HayTvUiSection {
        if (frameActive) {
            val backdrop = when (frameLayout) {
                HayTvApprovedPlayerLayout.NOVA -> Brush.verticalGradient(listOf(Color(0xFF0D1727), Color(0xFF151E2D)))
                HayTvApprovedPlayerLayout.MOSAIC -> Brush.verticalGradient(listOf(Color(0xFF061C16), Color(0xFF0B281F)))
                HayTvApprovedPlayerLayout.IVORY -> Brush.verticalGradient(listOf(Color(0xFFFFF8EE), Color(0xFFEFE1CF)))
                null -> Brush.verticalGradient(listOf(Color.Black, Color.Black))
            }
            Box(Modifier.fillMaxSize().background(backdrop))
            SectionWallpaperLayer("haytv")
            SceneAtmosphereLayer("haytv")
        }
        if (youtubeVideoId != null) {
            YouTubeStreamSurface(
                videoId = youtubeVideoId,
                autoPlay = playbackRequested,
                muted = HayTvNightVolumePolicy.output(volume, audioFocusGain, muted, nightVolumeEnabled, nightVolumeLimit) <= 0f,
                onPlayerReady = { active ->
                    youtubePlayer = active
                    applyPlayerVolume(player)
                    if (playbackRequested &&
                        HayalAudioFocusCoordinator.currentOwner() != HayalAudioFocusCoordinator.Owner.PLAYER &&
                        !requestPlayerFocus(player)
                    ) {
                        runCatching { active.pause() }
                    }
                },
                onPlayerError = { message -> youtubePlaybackError = "YouTube oynatma hatası: $message" },
                onTap = { remoteNavigationPulse++;controlsVisible=HayPlayerControlPolicy.onVideoTap(controlsVisible,playerControlsLocked,hasPlayableContent);if(!controlsVisible)browseModeHold=false },
                onPlayingChanged = { playing ->
                    if (playing && HayalAudioFocusCoordinator.currentOwner() != HayalAudioFocusCoordinator.Owner.PLAYER && !requestPlayerFocus(player)) {
                        runCatching { youtubePlayer?.pause() }
                        youtubeIsPlaying = false
                        isPlaying = false
                    } else {
                        youtubeIsPlaying = playing
                        isPlaying = playing
                        if (playing) applyPlayerVolume(player)
                    }
                },
                onCurrentSecond = { second -> youtubeCurrentSecond = second; position = (second * 1000f).toLong() },
                surfaceModifier = videoViewport
            )
            if (youtubePlaybackError.isNotBlank()) {
                Text(
                    youtubePlaybackError,
                    color = Color.White,
                    modifier = Modifier.align(Alignment.TopCenter).padding(14.dp)
                        .clip(RoundedCornerShape(9.dp)).background(Color(0xDD251C1C))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        } else {
        AndroidView(
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    this.player = player
                    useController = false
                    isFocusable = false
                    isFocusableInTouchMode = false
                    descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setKeepContentOnPlayerReset(false)
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                }
            },
            update = { view ->
                if (view.player !== player) view.player = player
                val desiredResize = when (aspect) {
                    1 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    2 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
                if (view.resizeMode != desiredResize) {
                    view.resizeMode = desiredResize
                    view.requestLayout()
                }
                view.subtitleView?.let{subtitle->
                    applyHayTvSubtitleAppearance(subtitle,subtitleTextSize,subtitleTextColor,subtitleAppearance)
                    val (px,py)=HayTvSubtitleInsetPolicy.padding(subtitle.width,subtitle.height,playerSafeControlScale)
                    if(subtitle.paddingLeft!=px||subtitle.paddingRight!=px||subtitle.paddingTop!=py||subtitle.paddingBottom!=py)subtitle.setPadding(px,py,px,py)
                }
                val surface=view.videoSurfaceView as? android.view.SurfaceView
                if(cinemaSurface!==surface)cinemaSurface=surface
            },
            modifier = videoViewport.focusProperties { canFocus = false }.then(
                if (imageStream || contentKind == HayTvAdaptiveKind.RADIO) Modifier.alpha(0f) else Modifier
            )
        )
        }
        cinemaAmbient.color?.let{color->
            // A small local edge glow from a real coarse color, never the captured frame itself.
            val tint=color.copy(alpha=.28f)
            Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(14.dp).background(Brush.verticalGradient(listOf(tint,Color.Transparent))))
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(14.dp).background(Brush.verticalGradient(listOf(Color.Transparent,tint))))
            Box(Modifier.align(Alignment.CenterStart).fillMaxHeight().width(14.dp).background(Brush.horizontalGradient(listOf(tint,Color.Transparent))))
            Box(Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(14.dp).background(Brush.horizontalGradient(listOf(Color.Transparent,tint))))
        }
        if (imageStream) {
            AsyncImage(
                model = visiblePlaybackUrl,
                contentDescription = currentChannel?.name ?: "Paylaşılan görsel",
                contentScale = ContentScale.Fit,
                modifier = videoViewport
            )
        }
        Box(videoViewport.then(videoFrameTag?.let { Modifier.testTag(it) } ?: Modifier).background(Brush.verticalGradient(
            0f to Color(0x99060910), .20f to Color.Transparent,
            .58f to Color.Transparent, .76f to Color(0x55060910), 1f to Color(0xE6090B10)
        )))
        Box(videoViewport.background(Brush.horizontalGradient(
            0f to Color(0x30000000), .35f to Color.Transparent, .85f to Color.Transparent, 1f to Color(0x44000000)
        )))

        // Compose owns gestures above the native PlayerView/WebView. Native surface touch
        // dispatch can consume taps before a parent recognizer; controls and dialogs drawn
        // later still receive their own input. Full-screen always has this hit target.
        if(!playerPanelOpen)Box(videoViewport.testTag("hayplayer-video-gesture-surface")
            .pointerInput(mediaMode, controlsVisible, playerControlsLocked,touchGesturesEnabled) {
                // Menüler açıkken raf ve düğmeler kendi dokunma hareketlerini yönetir.
                if (playerControlsLocked || controlsVisible || !touchGesturesEnabled) return@pointerInput
                var dragX = 0f
                var dragY = 0f
                var dragStartX = 0f
                detectDragGestures(
                    onDragStart = { start ->
                        dragX = 0f
                        dragY = 0f
                        dragStartX = start.x
                    },
                    onDrag = { change, amount ->
                        dragX += amount.x
                        dragY += amount.y
                        change.consume()
                    },
                    onDragEnd = {
                        val threshold = 36.dp.toPx()
                        if (maxOf(kotlin.math.abs(dragX), kotlin.math.abs(dragY)) <= threshold) return@detectDragGestures
                        if (kotlin.math.abs(dragX) > kotlin.math.abs(dragY)) {
                            if (mediaMode == "live" || mediaMode == "radio") {
                                latestTouchStep.value(if (dragX > 0f) -1 else 1)
                            } else {
                                val ratio = (kotlin.math.abs(dragX) / size.width.coerceAtLeast(1)).coerceIn(.03f, .35f)
                                val videoDuration = latestTouchDuration.value
                                val jump = if (videoDuration > 0L) (videoDuration * ratio).toLong() else 10_000L
                                latestTouchSeek.value(if (dragX > 0f) jump else -jump)
                            }
                        } else {
                            val fraction = dragStartX / size.width.coerceAtLeast(1)
                            when {
                                fraction < .33f -> {
                                    (context as? Activity)?.window?.let { window ->
                                        val current = window.attributes.screenBrightness.takeIf { it >= 0f } ?: .5f
                                        val attributes = window.attributes
                                        attributes.screenBrightness = (current - dragY / size.height.coerceAtLeast(1) * .8f).coerceIn(.05f, 1f)
                                        window.attributes = attributes
                                    }
                                }
                                fraction > .67f -> latestTouchVolume.value(-dragY / size.height.coerceAtLeast(1) * 1.2f)
                                else -> latestTouchStep.value(if (dragY < 0f) 1 else -1)
                            }
                        }
                    }
                )
            }
            .pointerInput(playerControlsLocked,hasPlayableContent,touchGesturesEnabled) {
                detectTapGestures(
                    onTap = { remoteNavigationPulse++;controlsVisible=HayPlayerControlPolicy.onVideoTap(controlsVisible,playerControlsLocked,hasPlayableContent);if(!controlsVisible)browseModeHold=false },
                    onDoubleTap = { offset ->
                        if (!playerControlsLocked&&touchGesturesEnabled) {
                            latestTouchSeek.value(if (offset.x < size.width / 2f) -latestSeekInterval.value else latestSeekInterval.value)
                            controlsVisible = true
                        }
                    },
                    onLongPress = { controlsVisible = true; if (!playerControlsLocked&&touchGesturesEnabled) { toolsDrawer = true; libraryDialog = false; epgDialog = false } }
                )
            }        )

        // Radio is audio, not an empty black video surface. Preserve the real ExoPlayer
        // session and render a theme-aware station stage with an explicit mini-player action.
        if (contentKind == HayTvAdaptiveKind.RADIO && currentChannel != null && !radioScreenOff &&
            !playerModalOpen && !toolsDrawer && !libraryDialog && !sourceCenterVisible && adaptiveTray == "none") {
            HayTvRadioStationStage(
                currentChannel?.name.orEmpty(),currentChannel?.let(::logoFor).orEmpty(),
                isPlaying,playbackRequested,controlsVisible,contextWide,compactPortrait,playerMaxHeight,
                onMinimize={enterMiniPlayer()}
            )
        }
        if(controlPreview!=null&&!playerModalOpen){
            LaunchedEffect(controlPreview){withFrameNanos{};delay(160);runCatching{controlPreviewFocus.requestFocus()}}
            Column(Modifier.align(Alignment.TopCenter).padding(top=playerSafeInsetY+8.dp).zIndex(24f).widthIn(max=350.dp)
                .clip(RoundedCornerShape(14.dp)).background(Color(0xF0101722)).border(1.dp,playerAccent(),RoundedCornerShape(14.dp)).padding(10.dp),
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)){
                Text("Gerçek panel önizlemesi • $controlPreviewSeconds sn",color=Color.White,fontWeight=FontWeight.Bold,fontSize=12.sp)
                Text("Kaydetmeden ayar değişmez. Geri / süre dolumu taslağı bırakır.",color=Color(0xFFCCD6E3),fontSize=10.sp)
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    HayTvTextButton(modifier=Modifier.focusRequester(controlPreviewFocus),onClick={confirmControlPreview()}){Text("Kaydet")}
                    HayTvTextButton(onClick={cancelControlPreview(true)}){Text("Vazgeç")}
                }
            }
        }
        if(layoutPreview!=null && !playerModalOpen) {
            LaunchedEffect(layoutPreview){withFrameNanos{};delay(120);runCatching{layoutPreviewFocus.requestFocus()}}
            Column(Modifier.align(Alignment.Center).zIndex(12f).widthIn(max=360.dp).clip(RoundedCornerShape(14.dp))
                .background(Color(0xEC101722)).border(1.dp,playerAccent(),RoundedCornerShape(14.dp)).padding(10.dp),
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)) {
                Text("Bilgi kartı önizlemesi • $layoutPreviewSeconds sn",color=Color.White,fontWeight=FontWeight.Bold,fontSize=13.sp)
                Text("Video durmaz. Seçimi onaylamazsan önceki ayarlar korunur.",color=Color(0xFFCCD6E3),fontSize=10.sp)
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    HayTvTextButton(modifier=Modifier.focusRequester(layoutPreviewFocus),onClick={confirmLayoutPreview(entryPlaybackKey)}){Text("Kaydet")}
                    HayTvTextButton(onClick={cancelLayoutPreview()}){Text("Vazgeç")}
                }
            }
        }
        if((recordingActive||recordScheduledAt>0L)&&!playerModalOpen&&!toolsDrawer&&!libraryDialog&&!epgDialog){
            Row(Modifier.align(Alignment.TopEnd).padding(end=8.dp+playerSafeInsetX,top=playerSafeInsetY+if(controlsVisible)topBarHeight+8.dp else 8.dp).zIndex(8f).clip(RoundedCornerShape(8.dp)).background(Color(0xE61A1111)).border(1.dp,Color(0xFFB65C4F),RoundedCornerShape(8.dp)).padding(4.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
                val seconds=if(recordScheduledAt>0L)scheduleRemaining else recordingElapsed
                Text((if(recordScheduledAt>0L)"BAŞLANGIÇ " else if(recordingFinishing)"KAYDEDİLİYOR " else if(recordingPaused)"DURAKLATILDI " else "● KAYIT ")+String.format(Locale.ROOT,"%02d:%02d",seconds/60,seconds%60),color=Color(0xFFFFA498),fontSize=10.sp)
                if(recordScheduledAt>0L)HayPlayerKey(Icons.Rounded.Close,"İptal",26.dp,Modifier.focusRequester(recordOverlayFocus)){cancelForegroundPlan()}
                else{
                    HayPlayerKey(if(recordingPaused)Icons.Rounded.PlayArrow else Icons.Rounded.Pause,if(recordingPaused)"Devam et" else "Duraklat",26.dp,Modifier.focusRequester(recordOverlayFocus),enabled=!recordingFinishing){toggleRecordingPause()}
                    HayPlayerKey(Icons.Rounded.Stop,"Sonlandır",26.dp,enabled=!recordingFinishing){finishRecording()}
                }
            }
        }
        if (controlsVisible && playbackError.isNotBlank() && !toolsDrawer && !libraryDialog && !sourceCenterVisible) {
            Text(playbackError, color = Color(0xFFFFB4A9), fontSize = 11.sp,
                modifier = Modifier.align(Alignment.Center).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(.72f)).padding(8.dp))
        }
        if (currentChannel == null && !loading && startupRemaining == 0 && controlsVisible &&
            !toolsDrawer && !libraryDialog && !sourceCenterVisible && !playerModalOpen && adaptiveTray == "none") {
            Column(
                Modifier.align(Alignment.Center).fillMaxWidth(.84f).widthIn(max = 400.dp)
                    .clip(RoundedCornerShape(14.dp)).background(Color(0xDD101720)).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("İçerik seçilmedi", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Text("Bir yayın, film, dizi veya radyo seçin; kaynaklarınızı da buradan ekleyebilirsiniz.",
                    color = HayTextMuted, fontSize = 12.sp, textAlign = TextAlign.Center)
                HayPlayerKey(Icons.Rounded.GridView, "İçerikleri aç", 40.dp, Modifier.fillMaxWidth(),
                    focusIdentity = "empty_content_browse") { adaptiveTray = "channels" }
                HayPlayerKey(Icons.Rounded.PlaylistAdd, "Kaynak merkezi", 40.dp, Modifier.fillMaxWidth(),
                    focusIdentity = "empty_content_sources") { sourceCenterError = ""; sourceCenterVisible = true }
            }
        }
        if (startupRemaining > 0 && controlsVisible) Text("Kaynaklar yükleniyor: $startupRemaining", color = HayTextMuted, fontSize = 10.sp, modifier = Modifier.align(Alignment.TopCenter).padding(top = topBarHeight * 1.8f+playerSafeInsetY))
        }
        HayTvUiSection {
        if (controlsVisible && !epgDialog && !toolsDrawer && !libraryDialog && !playerModalOpen) {
            // Apply only to the navigation/catalog/transport overlay; video remains in its original layer.
            Box(Modifier.fillMaxSize().then(if(playerSafeControlScale<1f)Modifier.graphicsLayer{
                scaleX=playerSafeControlScale;scaleY=playerSafeControlScale
            }else Modifier).testTag("hayplayer_control_dock_area")) {
            val modeLabel = when {
                category == "Favori TV" -> "Favori TV"
                category == "Favori Radyo" -> "Favori Radyo"
                mediaMode == "movie" -> "Film"
                mediaMode == "series" -> "Dizi"
                mediaMode == "radio" -> "Radyo"
                else -> "TV"
            }
            val compactControls = playerMaxWidth < 760.dp
            val narrowCompactControls = playerMaxWidth < 430.dp
            val keyHeight = if (wide) 40.dp else if (playerMaxWidth < 380.dp) 28.dp else 32.dp
            val infoCardHeight = (if (wide) 39.dp else 40.dp) * displayInfoLayout.scale
            val infoCardWidth = if (wide) ((playerMaxWidth * .29f).coerceIn(220.dp, 390.dp) * 1.25f * displayInfoLayout.scale).coerceAtMost(playerMaxWidth * .56f) else minOf(playerMaxWidth * .55f, 240.dp * displayInfoLayout.scale)
            val useCenter = LocalLiveCenter.current
            val approvedLayout = LocalApprovedPlayerLayout.current
            val approvedWide = frameActive
            val novaPanel = approvedWide && approvedLayout == HayTvApprovedPlayerLayout.NOVA
            val mosaicPanel = approvedWide && approvedLayout == HayTvApprovedPlayerLayout.MOSAIC
            val ivoryPanel = approvedWide && approvedLayout == HayTvApprovedPlayerLayout.IVORY
            val expandedGuide = contextWide || approvedWide || (LocalPlayerCinema.current && wide && playerMaxWidth >= 760.dp &&
                playerMaxHeight >= 500.dp && adaptiveTray == "none" && !playerControlsLocked && (!useCenter || playerMaxHeight >= 520.dp))
            val cinemaLayout = expandedGuide && !useCenter && !mosaicPanel && (!contextWide || contextRail != "bottom")
            val bottomInfo = !expandedGuide && displayInfoLayout.position == "bottom" && adaptiveTray == "none"
            // Reserve the bottom playback and seek controls, and keep the central video visible.
            val seekVisible = if (contextLayout != null) HayTvAdaptivePolicy.canSeek(contentKind,
                player.isCurrentMediaItemSeekable, duration, youtubeVideoId != null) && duration > 0L
                else mediaMode !in setOf("live", "radio") && duration > 0L
            val atlasNavigation = contextWide && referenceGeometry.mode==HayTvReferencePanelMode.ATLAS && contentKind == HayTvAdaptiveKind.TV
            val measuredHeaderHeight=with(density){adaptiveHeaderHeightPx.toDp()}
            val contextRibbonTop = if(adaptiveHeaderHeightPx>0)measuredHeaderHeight+panelGap else if(compactControls)52.dp else 64.dp
            val cinemaPanelTop = when {
                referenceSingleHeader -> referenceHeaderHeight+panelGap
                contentFilm || contentSeries || (contextWide && contextLayout==HayTvAdaptiveLayout.PRISM) -> contextRibbonTop
                contextWide -> contextRibbonTop+40.dp+panelGap // actual mode ribbon: 30dp row + 2×5dp internal padding
                approvedWide -> frameTop
                else -> 178.dp
            }
            val cinemaPanelBottom = when {
                contextWide -> adaptiveDockBottomReserve
                ivoryPanel -> 16.dp // sidebars extend beside the bottom center info card
                novaPanel || mosaicPanel -> frameBottom
                seekVisible -> 150.dp
                else -> 120.dp
            }
            val cinemaPanelHeight = (playerMaxHeight - cinemaPanelTop - cinemaPanelBottom - (if (useCenter && !contextWide) 52.dp else 0.dp)).coerceAtLeast(if(contextWide) 0.dp else 100.dp)
            val prismModeHeight = cinemaPanelHeight
            val cinemaPanelWidth = when {
                signatureColumns||htmlRight||htmlTheater -> signatureListWidth
                referenceAtlas -> atlasRailWidth
                contentTv -> (referenceWidth*(referenceGeometry.categoryFraction+referenceGeometry.listFraction)).coerceAtLeast(208.dp)
                contextWide -> (playerMaxWidth * referenceGeometry.listFraction).coerceIn(160.dp, if (contextualGrid) 470.dp else 340.dp)
                else -> (playerMaxWidth * .23f).coerceIn(150.dp, 230.dp)
            }
            val rightInfo = !expandedGuide && displayInfoLayout.position == "right"
            val actualEntryName = currentChannel?.takeIf { mayPlaySelectedEntry }?.name.orEmpty()
            val infoTitle = if (contextLayout != null) {
                actualEntryName.ifBlank { contentKind.label }
            } else (currentChannel?.name ?: "HayPlayer") + " · " + modeLabel
            val infoSubtitle = if (mediaMode == "live") "Şimdi: " + (guide.currentProgram?.title ?: "Program bilgisi yok") + " • Sonra: " + (guide.nextProgram?.title ?: "Program bilgisi yok") else "Seçili içerik"
            val infoLogo = currentChannel?.let(::logoFor).orEmpty()
            HayTvUiSection { // Player navigation and information
            if(referenceSingleHeader){
                if(referenceShellHeight>0.dp)HtmlModuleHeader(LocalTheme.current,"haytv",Modifier.align(Alignment.TopCenter).height(referenceShellHeight),onBack)
                ReferencePlayerHeader(
                    Modifier.align(Alignment.TopCenter).padding(top=referenceShellHeight).testTag("hayplayer_layout_${contextLayout?.key}"),
                    contextLayout?.label.orEmpty(),mediaMode,category,referenceModeHeight,
                    onMode={target->if(mediaMode!=target || target=="series"&&selectedSeries!=null)setMediaMode(target);browseChannelIndex=0;browseFocusSignal++},
                    onFavorites={target->setMediaMode(target);chooseCatalogCategory(if(target=="live")"Favori TV" else "Favori Radyo");browseChannelIndex=0;browseFocusSignal++},
                    onSources={sourceCenterError="";sourceCenterVisible=true},
                    onAdd={sourceUrl="";sourceCenterError="";sourceCenterStartSection="Kaynak ekle";sourceCenterVisible=true},
                    onSearch={searchDialog=true},onSettings={settingsDialog=true}
                )
                if(actualEntryName.isNotEmpty())ReferencePlayerVideoTitle(
                    Modifier.align(Alignment.TopStart).padding(start=horizontal+when{referenceAtlas->atlasRailWidth+panelGap+8.dp;htmlTheater->theaterCategoryWidth+panelGap+8.dp;else->8.dp},top=referenceHeaderHeight+panelGap+8.dp)
                        .widthIn(max=(referenceWidth-when{referenceAtlas->atlasRailWidth;signatureColumns->signatureListWidth+signatureInfoWidth+panelGap*2;htmlTheater->signatureListWidth+theaterCategoryWidth+panelGap*2;htmlRight->signatureListWidth+panelGap;else->0.dp}-28.dp).coerceAtLeast(100.dp))
                        .testTag("hayplayer_reference_video_title"),
                    actualEntryName,guide.currentProgram?.title.orEmpty(),contentKind.label
                )
            }else Row(Modifier.align(Alignment.TopCenter).fillMaxWidth()
                .then(if (contextLayout != null) Modifier.testTag("hayplayer_layout_${contextLayout.key}") else Modifier)
                .then(if(contextWide)Modifier.onSizeChanged{if(adaptiveHeaderHeightPx!=it.height)adaptiveHeaderHeightPx=it.height}else Modifier)
                .padding(horizontal = horizontal, vertical = if(edgeDocked) 0.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (!expandedGuide && !bottomInfo && !rightInfo) {
                    PlayerInfoCard(infoTitle, infoSubtitle, infoLogo, wide, displayInfoLayout.scale, infoCardWidth, infoCardHeight) { infoDialog = true }
                }
                if(contentFilm || contentSeries){
                    Column(Modifier.weight(1f).testTag("hayplayer_reference_vod_title"),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                        Text(if(contentSeries)"HayalOS  ›  HayPlayer · Dizi" else "HayalOS  ›  HayPlayer · Film",color=playerAccent(),fontSize=11.sp,fontWeight=FontWeight.Bold)
                        Text(infoTitle,color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Black,maxLines=1,overflow=TextOverflow.Ellipsis)
                        val entry=currentChannel?.takeIf{mayPlaySelectedEntry}
                        val metadata=listOfNotNull(entry?.let{if(it.kind=="episode")effectiveSeason(it) else it.seasonNumber}?.let{"Sezon $it"},entry?.let{if(it.kind=="episode")effectiveEpisode(it) else it.episodeNumber}?.let{"Bölüm $it"},entry?.releaseYear?.takeIf{it.isNotBlank()},entry?.imdbRating?.takeIf{it.isNotBlank()&&it!="null"}?.let{"IMDb $it"},duration.takeIf{it>0L}?.let{timeLabel(it)}).joinToString("  ·  ")
                        if(metadata.isNotBlank())Text(metadata,color=playerAccent(),fontSize=11.sp,maxLines=1)
                    }
                    HayPlayerKey(Icons.Rounded.GridView,"Tür",keyHeight,description="İçerik türü seç"){adaptiveTray="modes"}
                } else if (expandedGuide) {
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                        Text(if (contextWide) "HAYPLAYER  /  " + contextLayout?.label.orEmpty().uppercase(Locale.ROOT) + "  •  " + contentKind.label.uppercase(Locale.ROOT) else if (approvedWide) "HAYPLAYER  /  " + approvedLayout?.title.orEmpty().uppercase(Locale.ROOT) else if (useCenter) "HAYPLAYER  /  CANLI MERKEZ" else "HAYPLAYER  /  CINEMA",color=playerAccent(),fontSize=11.sp,fontWeight=FontWeight.Bold,letterSpacing=1.sp)
                        Text(infoTitle,color=if (ivoryPanel) playerPanelInk() else Color.White,fontSize=14.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                } else if (!rightInfo) Spacer(Modifier.weight(1f))
                HayPlayerKey(Icons.Rounded.PlaylistAdd, if (compactControls) "" else "Kaynaklar", keyHeight, Modifier.focusRequester(topSourceFocusRequester), description = "Kaynaklar") { sourceCenterError = ""; sourceCenterVisible = true }
                if (mediaMode == "live" && !approvedWide && !contextWide) HayPlayerKey(Icons.Rounded.CalendarMonth, "EPG", keyHeight) { epgDialog = true }
                if (contextWide) {
                    HayPlayerKey(Icons.Rounded.Add, "Ekle", keyHeight, description = "Kaynak ekle") {
                        sourceUrl = ""; sourceCenterError = ""; sourceCenterStartSection = "Kaynak ekle"; sourceCenterVisible = true
                    }
                    HayPlayerKey(Icons.Rounded.Search, "Ara", keyHeight, description = "İçerik ara") { searchDialog = true }
                }
                HayPlayerKey(Icons.Rounded.Tune, if(compactControls)"" else "Ayarlar", keyHeight, description = "Player ayarları") { settingsDialog = true }
                if(!contextWide)HayPlayerKey(Icons.Rounded.Fullscreen, "", keyHeight, enabled=hasPlayableContent, description = "Tam ekran / kontrolleri gizle") { browseModeHold=false;controlsVisible = false }
                if (rightInfo) {
                    Spacer(Modifier.weight(1f))
                    PlayerInfoCard(infoTitle, infoSubtitle, infoLogo, wide, displayInfoLayout.scale, infoCardWidth, infoCardHeight) { infoDialog = true }
                }
            }
            if (expandedGuide && !referenceSingleHeader && !ivoryPanel && !novaPanel && !contentFilm && !contentSeries && !(contextWide && contextLayout == HayTvAdaptiveLayout.PRISM)) {
                PremiumPlayerRibbon(
                    Modifier.align(Alignment.TopCenter).padding(start = horizontal, end = horizontal, top = if(contextWide) contextRibbonTop else 64.dp),
                    mediaMode, category, emptyList(),
                    onMode = { target ->
                        if (mediaMode != target) setMediaMode(target)
                        else if (target == "series" && selectedSeries != null) {
                            searchText = ""; selectedSeries = null; channels = allEntries.filter { it.kind == "series" }
                            channelIndex = 0; category = "Tümü"; restoreCatalogCategory(); player.pause()
                        }
                        browseChannelIndex = 0; browseFocusSignal++
                    },
                    onCategory = { target ->
                        chooseCatalogCategory(target); browseChannelIndex = 0; browseFocusSignal++
                    },
                    onBrowse = { browseChannelIndex = selectedChannelPosition; adaptiveTray = "channels"; browseFocusSignal++ },
                    onFavoriteMode = if (contextWide) { target: String ->
                        if (mediaMode != target) setMediaMode(target)
                        chooseCatalogCategory(if (target == "live") "Favori TV" else "Favori Radyo")
                        browseChannelIndex = 0; browseFocusSignal++
                    } else null,
                    categoryHeading = if (contextWide && !atlasNavigation && !contentTv && !signatureColumns && !contentFilm) when (contentKind) {
                        HayTvAdaptiveKind.TV -> "TV kategorileri"
                        HayTvAdaptiveKind.FILM -> "Film kategorileri"
                        HayTvAdaptiveKind.SERIES -> if (currentChannel?.kind == "episode") "Sezonlar" else "Dizi kategorileri"
                        HayTvAdaptiveKind.RADIO -> "Radyo kategorileri"
                    } else ""
                )
            }
            if(contentSeries && currentChannel?.kind!="episode" && visibleCategoryItems.isNotEmpty()) {
                // The right-hand series rail owns its actual width; the category
                // strip fits only in the remaining video column, with one gap.
                val seriesCategoryWidth=(playerMaxWidth-horizontal*2-cinemaPanelWidth-panelGap).coerceAtLeast(0.dp)
                Row(Modifier.align(Alignment.TopStart).padding(start=horizontal,top=cinemaPanelTop)
                    .width(seriesCategoryWidth).testTag("hayplayer_series_top_categories").horizontalScroll(rememberScrollState()).focusGroup(),
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    Text("Dizi Kategorileri",color=playerAccent(),fontSize=11.sp,fontWeight=FontWeight.Bold)
                    visibleCategoryItems.forEach{item->key(item.filterKey){HayPlayerKey(null,item.title,26.dp,selected=category==item.filterKey,focusIdentity="ref_series_category_${item.filterKey}"){chooseCatalogCategory(item.filterKey);browseChannelIndex=0;browseFocusSignal++}}}
                }
            }
            if (!contextWide) Text(if (mediaMode == "live") "● CANLI" else if (mediaMode == "radio") "♫ RADYO" else "▶ MEDYA",
                color = Color.White, fontSize = 9.sp, modifier = Modifier.align(if (rightInfo) Alignment.TopEnd else Alignment.TopStart)
                    .padding(start = horizontal, end = horizontal, top = if (ivoryPanel) cinemaPanelTop - 22.dp else if (novaPanel) frameTop + 5.dp else if (approvedWide) frameTop else if (expandedGuide) 154.dp else if (bottomInfo) 16.dp else 14.dp + infoCardHeight)
                    .clip(RoundedCornerShape(5.dp)).background(Color(0x99101C2A)).padding(horizontal = 6.dp, vertical = 2.dp))
            // Exactly one list owns the shared rail state and durable focus keys.
            // Classic and expanded chooser remain horizontal; the wide Cinema overlay uses a vertical list.
            }
            val prismPosterRail=contextWide&&contextLayout==HayTvAdaptiveLayout.PRISM
            val vodPosterRail = contextWide && contextRail == "bottom" && contentKind == HayTvAdaptiveKind.FILM
            val slimHeight=if(prismPosterRail)HayTvPrismGeometry.railHeight(playerMaxHeight.value).dp else if(vodPosterRail)74.dp else if(wide)39.dp else 36.dp
            val slimCardWidth=if(prismPosterRail)(playerMaxWidth*.115f).coerceIn(82.dp,175.dp) else if(vodPosterRail)78.dp else if(wide)72.dp else 62.dp
            val slimLogoHeight = if (vodPosterRail) 42.dp else if (wide) 20.dp else 17.dp
            val channelCard: @Composable (Int, IptvEntry, Boolean, Boolean) -> Unit = { absoluteIndex, entry, slim, vertical ->
                    val selected = entry.id == currentChannel?.id && entry.sourceId == currentChannel?.sourceId
                    var remoteFocused by remember(entry.sourceId, entry.id) { mutableStateOf(false) }
                    val itemBringIntoView = remember(entry.sourceId, entry.id) { BringIntoViewRequester() }
                    val durableId = "${entry.sourceId}|${entry.id}"
                    val durableKey = buildStableFocusKey("ch", entry.id, durableId)
                    val cardRequester = rememberHayalFocusRequester(
                        section = activeRailSection,
                        key = durableKey,
                        contentId = durableId,
                        index = absoluteIndex,
                        enabled = !playerControlsLocked,
                        isFocusedProvider = { remoteFocused }
                    )
                    val cardStyle=sourceCardStyles[entry.sourceId]?:HayTvSourceCardStylePolicy.Style()
                    val cardShape = RoundedCornerShape(cardStyle.radius(if(vertical)10 else 7).dp)
                    val panelInk = playerPanelInk()
                    val panelMuted = playerPanelMuted()
                    val panelFocus = if (approvedLayout == HayTvApprovedPlayerLayout.IVORY) Color(0xFF780D2C) else Color.White
                    val cardModifier = Modifier.focusRequester(cardRequester)
                        .then(if (absoluteIndex == browseChannelIndex) Modifier.focusRequester(channelEntryFocusRequester) else Modifier)
                        .bringIntoViewRequester(itemBringIntoView)
                        .onFocusChanged { state ->
                            remoteFocused = state.isFocused
                            if (state.isFocused) {
                                browseChannelIndex = absoluteIndex
                                HayalFocusHub.rememberItem(activeRailSection, durableKey, absoluteIndex, durableId)
                                scope.launch { delay(60); runCatching { itemBringIntoView.bringIntoView() } }
                            } else {
                                HayalFocusHub.reportFocusLost(activeRailSection, durableKey)
                            }
                        }
                        .then(if (vertical) Modifier.fillMaxWidth().height(when { referenceAtlas -> (playerMaxHeight*.056f).coerceIn(27.dp,38.dp); contentTv -> (playerMaxHeight*.075f).coerceIn(34.dp,48.dp); contextWide -> 48.dp; else -> 44.dp })
                              else Modifier.width(if (slim) slimCardWidth else channelCardWidth).fillMaxHeight())
                        .clip(cardShape)
                        .background(if (slim || vertical) hayPlayerGlassBrush(selected || remoteFocused) else hayPlayerKeyBrush(selected || remoteFocused))
                        .border(if (remoteFocused) 2.dp else if (selected) 1.8.dp else 1.dp,
                            if (remoteFocused) panelFocus else if (selected) playerAccent() else Color(0x8053677C), cardShape)
                        .clickable(enabled = !playerControlsLocked) { selectChannel(absoluteIndex) }
                        .testTag("hayplayer_channel_${entry.id}")
                        .padding(if (contextualGrid && vertical) 3.dp else if (vertical) 5.dp else if (slim) 1.dp else 2.dp)
                    val logo: @Composable () -> Unit = {
                        Box(Modifier.width(if (contextualGrid && vertical) 28.dp else if (vertical) 34.dp else if (slim && vodPosterRail) 48.dp else if (slim) slimLogoHeight * 1.6f else channelLogoSize * .85f)
                            .height(if (contextualGrid && vertical) 22.dp else if (vertical) 25.dp else if (slim) slimLogoHeight else channelLogoSize * .85f)
                            .clip(RoundedCornerShape(4.dp)).background(Color.White.copy(.08f)), contentAlignment = Alignment.Center) {
                            if (logoFor(entry).isNotBlank()) AsyncImage(model = logoFor(entry), contentDescription = entry.name, contentScale = if (entry.kind == "live") ContentScale.Fit else ContentScale.Crop, modifier = Modifier.fillMaxSize(cardStyle.logoScale).clip(RoundedCornerShape(7.dp)).padding(2.dp))
                            else Text(entry.name.trim().take(2).uppercase(Locale("tr", "TR")), color = panelInk, fontSize = if (wide) 13.sp else 10.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, maxLines = 1)
                        }
                    }
                    if(prismPosterRail&&slim&&!vertical){
                        Box(cardModifier){
                            Box(Modifier.fillMaxSize().testTag("hayplayer_prism_card")){
                                if(logoFor(entry).isNotBlank())AsyncImage(logoFor(entry),entry.name,Modifier.fillMaxWidth(.82f*cardStyle.logoScale).fillMaxHeight(.68f*cardStyle.logoScale).align(Alignment.TopCenter).padding(3.dp),contentScale=if(entry.kind=="live")ContentScale.Fit else ContentScale.Crop)
                                else Text(entry.name.take(2).uppercase(Locale.ROOT),color=panelInk,fontSize=23.sp,fontWeight=FontWeight.Bold,modifier=Modifier.align(Alignment.Center))
                                Text(entry.name,color=Color.White,fontSize=11.sp*cardStyle.fontScale,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis,
                                    modifier=Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color(0xD9120A1D)).padding(4.dp))
                            }
                        }
                    }else if (vertical) {
                        val entryIsFav = IptvVault.isFavorite(favorites, entry.id, entry.sourceId)
                        Row(cardModifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val episodeNumber = if (contextLayout != null && entry.kind == "episode") effectiveEpisode(entry) else null
                            val rowNumber = if (contextLayout != null && entry.kind in setOf("episode","series","movie")) episodeNumber?.toString().orEmpty() else "${absoluteIndex + 1}"
                            if (rowNumber.isNotEmpty() && !contextualGrid) Text(rowNumber, color = if (selected || remoteFocused) playerAccent() else panelMuted,
                                fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.widthIn(min = 18.dp),
                                textAlign = TextAlign.End, maxLines = 1)
                            logo()
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(entry.name, color = panelInk, fontSize = 11.sp*cardStyle.fontScale, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if(cardStyle.group||selected||(contextLayout!=null&&entry.kind=="episode"&&"${entry.sourceId}|${entry.id}" in completedEntries))Text(when {
                                    contextLayout != null && entry.kind == "episode" && "${entry.sourceId}|${entry.id}" in completedEntries -> "✓ Tamamlandı"
                                    selected -> "Seçili"
                                    else -> effectiveGroup(entry).ifBlank { modeLabel }
                                }, color = if (selected) playerAccent() else panelMuted, fontSize = 8.sp*cardStyle.fontScale, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (!contextualGrid || entryIsFav) Icon(
                                if (entryIsFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = if (entryIsFav) "Favori" else null,
                                tint = if (entryIsFav) Color(0xFFFF6B9E) else panelMuted.copy(alpha = 0.75f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    } else {
                        Column(cardModifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            logo()
                            Text(entry.name, color = panelInk, fontSize = (if (slim) 8.sp else if (wide) 10.sp else 8.sp)*cardStyle.fontScale, lineHeight = (if (slim) 9.sp else 12.sp)*cardStyle.fontScale,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                        }
                    }
            }
            val selectInlineCategory: (String) -> Unit = { target ->
                chooseCatalogCategory(target); browseChannelIndex = 0; browseFocusSignal++
            }
            val channelRail: @Composable (Boolean) -> Unit = { slim ->
                val railHeight = if (slim) slimHeight else channelStripHeight
                CompositionLocalProvider(LocalFocusSection provides channelRailSection) {
                    LazyRow(Modifier.fillMaxWidth().height(railHeight).focusRestorer().focusGroup().padding(vertical = if (slim) 1.dp else 3.dp),
                        state = channelRailState, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        itemsIndexed(visibleChannels, key = { _, entry -> "${entry.sourceId}|${entry.id}" }) { absoluteIndex, entry ->
                            channelCard(absoluteIndex, entry, slim, false)
                        }
                    }
                }
            }
            val channelRailVertical: @Composable (Modifier) -> Unit = { modifier ->
                CompositionLocalProvider(LocalFocusSection provides channelRailSection) {
                    LazyColumn(modifier.focusRestorer().focusGroup(), state = channelRailState,
                        verticalArrangement = Arrangement.spacedBy(if(referenceAtlas)3.dp else 5.dp)) {
                        itemsIndexed(visibleChannels, key = { _, entry -> "${entry.sourceId}|${entry.id}" }) { absoluteIndex, entry ->
                            channelCard(absoluteIndex, entry, false, true)
                        }
                    }
                }
            }
            HayTvUiSection { // Player catalog and guide
            if (contextWide) {
                val shape = RoundedCornerShape(14.dp)
                val panelWidth = cinemaPanelWidth
                val panelShell = Modifier.clip(shape).background(hayPlayerPanelBrush())
                    .border(1.dp, playerAccent().copy(alpha = .65f), shape).padding(8.dp)
                val listSide = if (contextRail == "left") Alignment.TopStart else Alignment.TopEnd
                if(htmlTheater)Column(Modifier.align(Alignment.TopStart).padding(start=horizontal,top=cinemaPanelTop)
                    .width(theaterCategoryWidth).height(cinemaPanelHeight).then(panelShell).verticalScroll(rememberScrollState()).focusGroup()
                    .testTag("hayplayer_html_theater_categories"),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    Text("KATEGORİLER",color=playerAccent(),fontSize=11.sp,fontWeight=FontWeight.Bold)
                    visibleCategoryItems.forEach{item->key(item.filterKey){
                        HayPlayerKey(null,item.title,30.dp,Modifier.fillMaxWidth().testTag("hayplayer_inline_category_${item.filterKey}"),selected=category==item.filterKey,focusIdentity="theater_category_${item.filterKey}"){selectInlineCategory(item.filterKey)}
                    }}
                }
                if (contextRail != "bottom") {
                    Column(Modifier.align(listSide)
                        .padding(start = if (contextRail == "left") horizontal else 0.dp, end = if(signatureColumns) horizontal+signatureInfoWidth+panelGap else if (contextRail == "right") horizontal else 0.dp, top = cinemaPanelTop)
                        .width(panelWidth).height(cinemaPanelHeight).testTag("hayplayer_context_${contextLayout?.key}_rail").then(panelShell),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val heading = when (contentKind) {
                            HayTvAdaptiveKind.TV -> "KANALLAR"
                            HayTvAdaptiveKind.FILM -> "FİLMLER"
                            HayTvAdaptiveKind.SERIES -> if (currentChannel?.kind == "episode") "SEZON / BÖLÜM" else "DİZİLER"
                            HayTvAdaptiveKind.RADIO -> "İSTASYONLAR"
                        }
                        Text("$heading · ${visibleChannels.size}", color = playerAccent(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        if(atlasNavigation || signatureColumns){
                            HayPlayerKey(Icons.Rounded.Search,"Kanal ara",26.dp,Modifier.fillMaxWidth(),description="Kanal ara",focusIdentity="atlas_channel_search"){searchDialog=true}
                        }
                        if(!contentTv && !htmlTheater && !contentSeries && !(contentKind == HayTvAdaptiveKind.SERIES && currentChannel?.kind == "episode")) {
                            ReferenceInlineCategories(visibleCategoryItems,category,if(signatureColumns)"signature" else if(atlasNavigation)"atlas" else "side",selectInlineCategory)
                        }
                        if (contentKind == HayTvAdaptiveKind.SERIES && currentChannel?.kind == "episode") {
                            selectedSeries?.name?.let { Text(it, color = playerPanelInk(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            val seasonGroups = remember(channels, visibleCategoryItems,episodeOverrides,groupingScope) {
                                channels.filter { it.kind == "episode" && effectiveSeason(it) != null }
                                    .map { effectiveGroup(it) }.toSet()
                            }
                            val seasons = visibleCategoryItems.filter { it.filterKey in seasonGroups }
                            if (seasons.isNotEmpty()) Row(Modifier.fillMaxWidth().testTag("hayplayer_context_series_seasons")
                                .horizontalScroll(rememberScrollState()).focusGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                HayPlayerKey(null, "Tümü", 28.dp, selected = category == "Tümü") { chooseCatalogCategory("Tümü"); browseChannelIndex = 0; browseFocusSignal++ }
                                seasons.forEach { item -> key(item.filterKey) {
                                    HayPlayerKey(null, item.title, 28.dp, selected = category == item.filterKey,
                                        focusIdentity = "adaptive_season_${item.filterKey}") { chooseCatalogCategory(item.filterKey); browseChannelIndex = 0; browseFocusSignal++ }
                                } }
                            }
                        }
                        if(contentTv) {
                            Row(Modifier.weight(1f).fillMaxWidth().testTag("hayplayer_content_tv_separate_categories"),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                Column(Modifier.width((referenceWidth*referenceGeometry.categoryFraction).coerceIn(62.dp,105.dp)).fillMaxHeight().testTag("hayplayer_inline_categories_content_tv").verticalScroll(rememberScrollState()).focusGroup(),verticalArrangement=Arrangement.spacedBy(3.dp)){
                                    visibleCategoryItems.forEach{item -> key(item.filterKey){
                                        HayPlayerKey(null,item.title,30.dp,Modifier.fillMaxWidth().testTag("hayplayer_inline_category_${item.filterKey}"),selected=category==item.filterKey,focusIdentity="content_tv_category_${item.filterKey}"){selectInlineCategory(item.filterKey)}
                                    }}
                                }
                                if(visibleChannels.isEmpty())Text(if(loading)"Yükleniyor…" else if (searchText.isNotBlank()) "Aramana uygun içerik bulunamadı." else "İçerik yok",Modifier.weight(1f),color=playerPanelMuted(),fontSize=11.sp)
                                else channelRailVertical(Modifier.weight(1f).fillMaxHeight())
                            }
                        } else if (visibleChannels.isEmpty()) Text(if (loading) "İçerikler yükleniyor…" else if (searchText.isNotBlank()) "Aramana uygun içerik bulunamadı." else "Bu kategoride içerik yok.", color = playerPanelMuted(), fontSize = 11.sp)
                        else if (contextualGrid && gridState != null) CompositionLocalProvider(LocalFocusSection provides activeRailSection) {
                            LazyVerticalGrid(GridCells.Fixed(2), Modifier.weight(1f).fillMaxWidth().testTag("hayplayer_context_signature_grid").focusRestorer().focusGroup(),
                                state = gridState, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                itemsIndexed(visibleChannels, key = { _, entry -> "${entry.sourceId}|${entry.id}" }) { index, entry ->
                                    channelCard(index, entry, false, true)
                                }
                            }
                        } else channelRailVertical(Modifier.weight(1f).fillMaxWidth())
                    }
                }
                if (contextRail == "bottom" && contextLayout == HayTvAdaptiveLayout.PRISM && !htmlPrism) {
                    Column(Modifier.align(Alignment.TopEnd).padding(top = cinemaPanelTop, end = horizontal)
                        .width((playerMaxWidth*.135f).coerceIn(120.dp,210.dp)).heightIn(max = prismModeHeight).testTag("hayplayer_context_prism_modes").then(panelShell).verticalScroll(rememberScrollState()).focusGroup(),
                        verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("İÇERİK TÜRÜ", color = playerAccent(), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        listOf("TV" to "live", "Film" to "movie", "Dizi" to "series", "Radyo" to "radio", "Favori TV" to "live", "Favori Radyo" to "radio").forEach { (label, target) ->
                            HayPlayerKey(null, label, 29.dp, Modifier.fillMaxWidth(), selected = label == modeLabel,
                                focusIdentity = "prism_mode_$label") {
                                if (mediaMode != target || target == "series" && selectedSeries != null) setMediaMode(target)
                                if (label.startsWith("Favori")) chooseCatalogCategory(label)
                                browseChannelIndex = 0; browseFocusSignal++
                            }
                        }
                        // Categories are inline directly above the Prism channel carousel.
                    }
                }
                val infoSide = when{
                    atlasNavigation||contentFilm -> Alignment.BottomEnd
                    htmlTheater||htmlPrism -> Alignment.BottomEnd
                    htmlRight -> Alignment.BottomStart
                    contentSeries -> Alignment.BottomStart
                    signatureColumns||contentTv||contextRail=="left" -> Alignment.TopEnd
                    else -> Alignment.TopStart
                }
                val metadataEntry = currentChannel?.takeIf { mayPlaySelectedEntry }
                val watchedMetadata = if (favoriteProfile == HayalProfile.MAIN && contentKind == HayTvAdaptiveKind.FILM)
                    remember(entryPlaybackKey,historyProfile) { HayTvWatchHistory.read(context,historyProfile) } else emptyList()
                val continueFilms = remember(watchedMetadata, allEntries, lockedChannelKeys) {
                    watchedMetadata.asSequence().filter { it.kind == "movie" && it.durationMs > 0L && it.positionMs in 1L until it.durationMs }
                        .mapNotNull { watched -> allEntries.firstOrNull { it.kind == "movie" && it.sourceId == watched.sourceId && it.id == watched.itemId && !isEntryLocked(it) }?.let { it to watched } }
                        .take(3).toList()
                }
                Column(Modifier.align(infoSide)
                    .padding(start = if (infoSide == Alignment.TopStart || infoSide==Alignment.BottomStart) horizontal+if(htmlTheater)theaterCategoryWidth+panelGap else 0.dp else 0.dp, end = if (infoSide == Alignment.TopEnd || infoSide==Alignment.BottomEnd) horizontal+if(htmlTheater)signatureListWidth+panelGap else 0.dp else 0.dp, top = if(infoSide==Alignment.BottomStart||infoSide==Alignment.BottomEnd) 0.dp else cinemaPanelTop, bottom=if(infoSide==Alignment.BottomStart||infoSide==Alignment.BottomEnd)cinemaPanelBottom else 0.dp)
                    .width(if(signatureColumns)signatureInfoWidth else (playerMaxWidth * referenceGeometry.infoFraction).coerceIn(150.dp, 320.dp)).heightIn(max = cinemaPanelHeight).testTag("hayplayer_context_${contentKind.name.lowercase()}_info").then(panelShell)
                    .verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    val compactGuide = contentKind==HayTvAdaptiveKind.TV && !signatureColumns
                    if(!compactGuide){
                        Text(contentKind.label.uppercase(Locale.ROOT), color = playerAccent(), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = .8.sp)
                        Text(metadataEntry?.name ?: "İçerik seçilmedi", color = playerPanelInk(), fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    when (contentKind) {
                        HayTvAdaptiveKind.TV -> {
                            if(compactGuide){
                                ReferenceCompactLiveGuide(metadataEntry?.name.orEmpty(),guide.currentProgram,guide.nextProgram,guide.guideNow,
                                    archiveSelection?.second.orEmpty(),mayPlaySelectedEntry){epgDialog=true}
                            } else {
                            if(signatureColumns){
                                Text("PROGRAM REHBERİ",Modifier.testTag("hayplayer_signature_epg_column"),color=playerAccent(),fontSize=11.sp,fontWeight=FontWeight.Bold)
                                guide.channelPrograms.filter { mayPlaySelectedEntry && it.endMillis>guide.guideNow }.take(6).forEach { program ->
                                    val active=program.startMillis<=guide.guideNow&&program.endMillis>guide.guideNow
                                    Row(Modifier.fillMaxWidth().background(if(active) playerAccent().copy(alpha=.16f) else Color.Transparent,RoundedCornerShape(5.dp)).padding(4.dp),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                                        Text(SimpleDateFormat("HH:mm",Locale.getDefault()).format(Date(program.startMillis)),color=playerAccent(),fontSize=10.sp)
                                        Text(program.title,Modifier.weight(1f),color=playerPanelInk(),fontSize=11.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                                    }
                                }
                            }
                            val showProgram = mayPlaySelectedEntry
                            if (archiveSelection != null) Text("Arşiv • " + archiveSelection?.second.orEmpty(), color = playerPanelMuted(), fontSize = 11.sp)
                            else if (showProgram) Text("CANLI", color = playerAccent(), fontSize = 10.sp)
                            if (showProgram) listOf("ŞİMDİ" to guide.currentProgram, "SONRA" to guide.nextProgram).forEach { (label, program) ->
                                Text(label, color = playerAccent(), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text(program?.title ?: "Program bilgisi yok", color = playerPanelInk(), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                program?.let {
                                    Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it.startMillis)) + " – " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it.endMillis)),
                                        color = playerPanelMuted(), fontSize = 10.sp)
                                    if (label == "ŞİMDİ") LinearProgressIndicator(progress = { ((guide.guideNow - it.startMillis).toDouble() / (it.endMillis - it.startMillis).coerceAtLeast(1L)).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(4.dp), color = playerAccent())
                                }
                            }
                            HayPlayerKey(Icons.Rounded.CalendarMonth, "Yayın akışı", 30.dp, Modifier.fillMaxWidth().testTag("hayplayer_context_tv_epg"), enabled = mayPlaySelectedEntry) { epgDialog = true }
                            }
                        }
                        HayTvAdaptiveKind.FILM, HayTvAdaptiveKind.SERIES -> {
                            metadataEntry?.let { entry ->
                                val season = effectiveSeason(entry)
                                val episode = effectiveEpisode(entry)
                                val episodeLabel = if (entry.kind == "episode") listOfNotNull(season?.let { "Sezon $it" }, episode?.let { "Bölüm $it" }).joinToString(" · ") else ""
                                val video = player.videoFormat?.height?.takeIf { it > 0 && player.currentMediaItem?.mediaId == entryPlaybackKey }?.let { "${it}p" }.orEmpty()
                                val tags = listOf(episodeLabel, entry.releaseYear, entry.genre.ifBlank { entry.group }, video,
                                    entry.imdbRating.takeIf { it.isNotBlank() && it != "null" }?.let { "IMDb $it" }.orEmpty()).filter { it.isNotBlank() }
                                if (tags.isNotEmpty()) Text(tags.joinToString(" · "), color = playerAccent(), fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (entry.description.isNotBlank()) Text(entry.description, color = playerPanelMuted(), fontSize = 11.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                if (entry.kind == "episode" && entry.seriesId.isNotBlank()) {
                                    val episodes = channels.filter { it.kind == "episode" && it.sourceId == entry.sourceId && it.seriesId == entry.seriesId }
                                    val nextIndex = HayTvAdaptivePolicy.nextEpisodeIndex(episodes.indexOfFirst { it.id == entry.id }, episodes.size)
                                    nextIndex?.let { index ->
                                        val next = episodes[index]
                                        Text("Sonraki: ${next.name}",Modifier.fillMaxWidth().testTag("hayplayer_context_series_next"),color=playerPanelMuted(),fontSize=11.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                                    }
                                    if (selectedSeries != null) HayPlayerKey(Icons.Rounded.Theaters, "Dizi kataloğu", 30.dp, Modifier.fillMaxWidth()) { setMediaMode("series"); adaptiveTray = "channels" }
                                }
                            }
                            if (continueFilms.isNotEmpty()) {
                                Text("İZLEMEYE DEVAM", modifier = Modifier.testTag("hayplayer_context_film_continue"), color = playerAccent(), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                continueFilms.forEach { (entry, watched) ->
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        if (logoFor(entry).isNotBlank()) AsyncImage(model = logoFor(entry), contentDescription = null,
                                            contentScale = ContentScale.Crop, modifier = Modifier.width(36.dp).height(43.dp).clip(RoundedCornerShape(5.dp)))
                                        Column(Modifier.weight(1f)) {
                                            HayPlayerKey(Icons.Rounded.PlayArrow, entry.name, 30.dp, Modifier.fillMaxWidth(), description = "İzlemeye devam: ${entry.name}") { openEntry(entry) }
                                            LinearProgressIndicator(progress = { (watched.positionMs.toFloat() / watched.durationMs).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(3.dp), color = playerAccent())
                                        }
                                    }
                                }
                            }
                            if (sceneAvailable) HayPlayerKey(Icons.Rounded.Bookmark, "Sahne işaretleri", 30.dp, Modifier.fillMaxWidth().testTag("hayplayer_scene_marks_open")) { openSceneBookmarks() }
                            HayPlayerKey(Icons.Rounded.Info, "İçerik bilgisi", 30.dp, Modifier.fillMaxWidth(), enabled = metadataEntry != null) { infoDialog = true }
                        }
                        HayTvAdaptiveKind.RADIO -> {
                            if (radioNowPlaying.isNotBlank()) Text(radioNowPlaying, color = playerPanelMuted(), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if(radioArtist.isNotBlank()||radioAlbum.isNotBlank())Text(listOf(radioArtist,radioAlbum).filter{it.isNotBlank()}.joinToString(" • "),color=playerPanelMuted(),fontSize=11.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
                            Text("Canlı radyo için istasyon seçin; geri sarma yalnızca desteklenen video yayınlarında kullanılır.", color = playerPanelMuted(), fontSize = 10.sp)
                        }
                    }
                }
                LaunchedEffect(browseFocusSignal, activeRailSection, visibleChannels.isEmpty(), channelRailState, gridState) {
                    if (browseFocusSignal > 0 && visibleChannels.isNotEmpty()) {
                        ensureRailItemVisible(browseChannelIndex.coerceIn(0, visibleChannels.lastIndex))
                        withFrameNanos { }
                        runCatching { channelEntryFocusRequester.requestFocus() }
                    }
                }
            } else if (expandedGuide) {
                val shape = RoundedCornerShape(13.dp)
                val panelModifier = Modifier.width(cinemaPanelWidth).height(cinemaPanelHeight)
                    .clip(shape).background(hayPlayerPanelBrush())
                    .border(1.dp, playerAccent().copy(alpha = .48f), shape).padding(7.dp)
                if (novaPanel || ivoryPanel) {
                    val side = if (novaPanel) Alignment.TopEnd else Alignment.TopStart
                    Column(Modifier.align(side).testTag(if (novaPanel) "hayplayer_nova_channels" else "hayplayer_ivory_channels")
                        .padding(start = if (ivoryPanel) horizontal else 0.dp,
                        end = if (novaPanel) horizontal else 0.dp, top = cinemaPanelTop).then(panelModifier),
                        verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (novaPanel) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                HayPlayerKey(Icons.Rounded.ExpandMore, modeLabel, 30.dp, Modifier.weight(1f),
                                    focusIdentity = "nova_modes") { adaptiveTray = "modes" }
                                HayPlayerKey(Icons.Rounded.Search, "", 30.dp, description = "Kanal ara",
                                    focusIdentity = "nova_search") { searchDialog = true }
                            }
                            ReferenceInlineCategories(visibleCategoryItems,category,"nova",selectInlineCategory)
                        }
                        if (ivoryPanel) {
                            Text("KATEGORİLER", color = playerAccent(), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            listOf(listOf("live" to "TV", "movie" to "Film"), listOf("series" to "Dizi", "radio" to "Radyo")).forEach { pair ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    pair.forEach { (target, label) ->
                                        HayPlayerKey(null, label, 30.dp, Modifier.weight(1f), selected = mediaMode == target,
                                            focusIdentity = "ivory_mode_$target") {
                                            if (mediaMode != target) setMediaMode(target)
                                            else if (target == "series" && selectedSeries != null) {
                                                searchText = ""; selectedSeries = null; channels = allEntries.filter { it.kind == "series" }
                                                channelIndex = 0; category = "Tümü"; restoreCatalogCategory(); player.pause()
                                            }
                                            browseChannelIndex = 0; browseFocusSignal++
                                        }
                                    }
                                }
                            }
                            ReferenceInlineCategories(visibleCategoryItems,category,"ivory",selectInlineCategory)
                        }
                        Text("$modeLabel · ${visibleChannels.size} içerik", color = playerAccent(), fontSize = 11.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (visibleChannels.isEmpty()) {
                            Text(if (loading) "İçerikler yükleniyor…" else if (searchText.isNotBlank()) "Aramana uygun içerik bulunamadı." else "Bu kategoride içerik yok.", color = playerPanelMuted(), fontSize = 11.sp)
                        } else channelRailVertical(Modifier.weight(1f).fillMaxWidth())
                    }
                } else if (mosaicPanel) {
                    Column(Modifier.align(Alignment.TopEnd).testTag("hayplayer_mosaic_actions")
                        .padding(end = horizontal, top = cinemaPanelTop).then(panelModifier)
                        .verticalScroll(rememberScrollState()).focusGroup(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("YAYIN ARAÇLARI", color = playerAccent(), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        HayPlayerKey(Icons.Rounded.FiberManualRecord, if (recordingActive) "Kayıt" else "Kaydet", 36.dp, Modifier.fillMaxWidth(),
                            enabled = canRecord && entryPlaybackKey !in lockedChannelKeys && mayPlaySelectedEntry && !recordingActive,
                            focusIdentity = "mosaic_record") {
                            recordPlanMode = "Hızlı"; scheduleRights = false; recordTargetMode = "Cihaz"; recordTargetUri = ""; recordPlanDialog = true
                        }
                        HayPlayerKey(Icons.Rounded.CalendarMonth, "Yayın akışı", 36.dp, Modifier.fillMaxWidth(),
                            enabled = mediaMode == "live", focusIdentity = "mosaic_epg") { epgDialog = true }
                        HayPlayerKey(Icons.Rounded.PictureInPictureAlt, "Mini ekran", 36.dp, Modifier.fillMaxWidth(),
                            enabled = visiblePlaybackUrl.isNotBlank(), focusIdentity = "mosaic_pip") { dispatchRemoteAction("pip") }
                        HayPlayerKey(Icons.Rounded.HighQuality, "Kalite", 36.dp, Modifier.fillMaxWidth(),
                            enabled = visiblePlaybackUrl.isNotBlank(), focusIdentity = "mosaic_quality") { openTrackPicker(C.TRACK_TYPE_VIDEO, "Görüntü kalitesi") }
                        guide.currentProgram?.let { program ->
                            Text("ŞİMDİ", color = playerAccent(), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(program.title, color = playerPanelInk(), fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                } else if (useCenter) {
                    Column(Modifier.align(Alignment.TopStart).padding(start = horizontal, top = cinemaPanelTop)
                        .width(130.dp).height(cinemaPanelHeight).clip(shape).background(hayPlayerPanelBrush())
                        .verticalScroll(rememberScrollState()).padding(6.dp).focusGroup(),
                        verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        HayPlayerKey(Icons.Rounded.GridView, "İçerik", 32.dp, Modifier.fillMaxWidth()) {
                            browseChannelIndex = selectedChannelPosition
                            adaptiveTray = "channels"
                            browseFocusSignal++
                        }
                        HayPlayerKey(Icons.Rounded.Search, "Ara", 32.dp, Modifier.fillMaxWidth()) { searchDialog = true }
                        HayPlayerKey(Icons.Rounded.Settings, "Araçlar", 32.dp, Modifier.fillMaxWidth()) { adaptiveToolsTab = 0; toolsDrawer = true }
                        HayPlayerKey(Icons.Rounded.PlaylistAdd, "Kaynaklar", 32.dp, Modifier.fillMaxWidth()) { dispatchRemoteAction("sources") }
                        HayPlayerKey(Icons.Rounded.Fullscreen, "Tam ekran", 32.dp, Modifier.fillMaxWidth()) { controlsVisible = false }
                    }
                } else Column(Modifier.align(Alignment.TopStart).padding(start = horizontal, top = cinemaPanelTop).then(panelModifier),
                    verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("$modeLabel · ${visibleChannels.size} içerik", color = playerAccent(), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    ReferenceInlineCategories(visibleCategoryItems,category,"side",selectInlineCategory)
                    if (visibleChannels.isEmpty()) {
                        Text(if (loading) "İçerikler yükleniyor…" else if (searchText.isNotBlank()) "Aramana uygun içerik bulunamadı." else "Bu kategoride içerik yok.", color = HayTextMuted, fontSize = 11.sp)
                    } else {
                        channelRailVertical(Modifier.weight(1f).fillMaxWidth())
                    }
                }
                if (mediaMode == "live" && !novaPanel && !mosaicPanel) {
                    Column(Modifier.align(Alignment.TopEnd).then(if (ivoryPanel) Modifier.testTag("hayplayer_ivory_epg") else Modifier)
                        .padding(end = horizontal, top = cinemaPanelTop).then(panelModifier),
                        verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("YAYIN AKIŞI", color = playerAccent(), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = .8.sp)
                        if (guide.currentProgram == null && guide.nextProgram == null) {
                            Text(if (epgLoading) "Program rehberi yükleniyor…" else "Program bilgisi bulunamadı.", color = playerPanelMuted(), fontSize = 11.sp)
                        }
                        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            guide.currentProgram?.let { program ->
                                Text("ŞİMDİ", color = if (ivoryPanel) playerAccent() else Color(0xFF75DDBA), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text(program.title, color = playerPanelInk(), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(program.startMillis)) + " – " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(program.endMillis)), color = playerPanelMuted(), fontSize = 10.sp)
                                val progress = ((guide.guideNow - program.startMillis).toDouble() / (program.endMillis - program.startMillis).coerceAtLeast(1L)).toFloat().coerceIn(0f, 1f)
                                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(3.dp), color = playerAccent())
                            }
                            guide.nextProgram?.let { program ->
                                Divider(color = Color.White.copy(.12f))
                                Text("SONRA · " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(program.startMillis)), color = playerAccent(), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text(program.title, color = playerPanelInk(), fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (!ivoryPanel && canRecord && entryPlaybackKey !in lockedChannelKeys && mayPlaySelectedEntry) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                HayPlayerKey(Icons.Rounded.CalendarMonth, "Akış", 28.dp, Modifier.weight(1f), focusIdentity = "cinema_epg") { epgDialog = true }
                                HayPlayerKey(Icons.Rounded.FiberManualRecord, "Kaydet", 28.dp, Modifier.weight(1f), selected = recordingActive, focusIdentity = "cinema_record") {
                                    recordPlanMode = "Hızlı"; scheduleRights = false; recordTargetMode = "Cihaz"; recordTargetUri = ""; recordPlanDialog = true
                                }
                            }
                        } else if (!ivoryPanel) {
                            HayPlayerKey(Icons.Rounded.CalendarMonth, "Tüm yayın akışı", 28.dp, Modifier.fillMaxWidth(), focusIdentity = "cinema_epg") { epgDialog = true }
                        }
                    }
                }
                LaunchedEffect(browseFocusSignal, channelRailSection, visibleChannels.isEmpty(), channelRailState) {
                    if (browseFocusSignal > 0 && visibleChannels.isNotEmpty()) {
                        val index = browseChannelIndex.coerceIn(0, visibleChannels.lastIndex)
                        if (channelRailState.layoutInfo.visibleItemsInfo.none { it.index == index }) channelRailState.scrollToItem(index)
                        withFrameNanos { }
                        runCatching { channelEntryFocusRequester.requestFocus() }
                    }
                }
            }
            }
            HayTvUiSection { // Player transport
            if (ivoryPanel) {
                Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .padding(start = horizontal + frameSideWidth + 8.dp, end = horizontal + frameSideWidth + 8.dp, bottom = 16.dp)
                    .clip(RoundedCornerShape(10.dp)).background(hayPlayerPanelBrush())
                    .border(1.dp, playerAccent().copy(alpha = .45f), RoundedCornerShape(10.dp)).padding(7.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(guide.currentProgram?.title ?: currentChannel?.name ?: "İçerik seçilmedi",
                            color = playerPanelInk(), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (mediaMode == "live") currentChannel?.name.orEmpty() else modeLabel,
                            color = playerPanelMuted(), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (mediaMode == "live") HayPlayerKey(Icons.Rounded.CalendarMonth, "EPG", 34.dp,
                        focusIdentity = "ivory_bottom_epg") { epgDialog = true }
                    HayPlayerKey(Icons.Rounded.FiberManualRecord, "Kayıtlar", 34.dp,
                        focusIdentity = "ivory_recordings") { recordingsDialog = true }
                }
            }
            if (adaptiveTray == "none") {
                val nowNextStrip: @Composable (Boolean) -> Unit = { nova ->
                        Row(Modifier.fillMaxWidth().testTag(if (nova) "hayplayer_nova_epg" else "hayplayer_mosaic_epg").clip(RoundedCornerShape(10.dp)).background(hayPlayerPanelBrush())
                            .border(1.dp, playerAccent().copy(alpha = .45f), RoundedCornerShape(10.dp)).padding(7.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text("ŞİMDİ" + (guide.currentProgram?.let { " · " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it.startMillis)) } ?: ""),
                                    color = playerAccent(), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text(guide.currentProgram?.title ?: "Program bilgisi yok", color = playerPanelInk(), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                                guide.currentProgram?.let { p ->
                                    val progress = ((guide.guideNow - p.startMillis).toDouble() / (p.endMillis - p.startMillis).coerceAtLeast(1L)).toFloat().coerceIn(0f, 1f)
                                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(3.dp), color = playerAccent())
                                }
                            }
                            Column(Modifier.weight(1f)) {
                                Text("SONRA" + (guide.nextProgram?.let { " · " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it.startMillis)) } ?: ""),
                                    color = playerAccent(), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text(guide.nextProgram?.title ?: "Program bilgisi yok", color = playerPanelInk(), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                            }
                            if (nova) HayPlayerKey(Icons.Rounded.CalendarMonth, "EPG", 34.dp, focusIdentity = "nova_bottom_epg") { epgDialog = true }
                            else HayPlayerKey(Icons.Rounded.Info, "Program bilgisi", 34.dp, focusIdentity = "mosaic_program_info") { infoDialog = true }
                            if (nova) HayPlayerKey(Icons.Rounded.FiberManualRecord, "Kaydet", 34.dp,
                                enabled = canRecord && mayPlaySelectedEntry && entryPlaybackKey !in lockedChannelKeys && !recordingActive,
                                focusIdentity = "nova_bottom_record") {
                                recordPlanMode = "Hızlı"; scheduleRights = false; recordTargetMode = "Cihaz"; recordTargetUri = ""; recordPlanDialog = true
                            }
                        }
                    }
                Column(Modifier.align(if (ivoryPanel) Alignment.TopCenter else Alignment.BottomCenter).fillMaxWidth()
                    .then(if (ivoryPanel) Modifier.testTag("hayplayer_ivory_top_controls") else Modifier)
                    .then(if(contextWide)Modifier.onSizeChanged{if(adaptiveFooterHeightPx!=it.height)adaptiveFooterHeightPx=it.height}else Modifier)
                    .padding(start = horizontal, end = horizontal, top = if (ivoryPanel) 64.dp else if(contextWide) 0.dp else 10.dp, bottom = if(contextWide)adaptiveFooterOuterPadding else 10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (mosaicPanel && mediaMode == "live") nowNextStrip(false)
                    if (bottomInfo) {
                        PlayerInfoCard(infoTitle, infoSubtitle, infoLogo, wide, displayInfoLayout.scale, infoCardWidth, infoCardHeight) { infoDialog = true }
                    }
                    if (!cinemaLayout && !playerControlsLocked) {
                        if(contentFilm) Box(Modifier.fillMaxWidth().testTag("hayplayer_content_film_categories")) {
                            ReferenceInlineCategories(visibleCategoryItems,category,"film",selectInlineCategory)
                        } else ReferenceInlineCategories(visibleCategoryItems,category,if(contextWide && contextLayout==HayTvAdaptiveLayout.PRISM) "prism" else if(mosaicPanel) "mosaic" else "bottom",selectInlineCategory)
                    }
                    if (!cinemaLayout && !playerControlsLocked && visibleChannels.isEmpty()) {
                        Text(if(loading) "İçerikler yükleniyor…" else if (searchText.isNotBlank()) "Aramana uygun içerik bulunamadı." else "Bu kategoride içerik yok.", color=playerPanelMuted(),fontSize=11.sp,modifier=Modifier.padding(horizontal=6.dp))
                    }
                    if (!cinemaLayout && !playerControlsLocked && visibleChannels.isNotEmpty()) {
                        Box(Modifier.fillMaxWidth().then(if (contextWide) Modifier.testTag("hayplayer_context_${contextLayout?.key}_rail") else if (mosaicPanel) Modifier.testTag("hayplayer_mosaic_carousel") else Modifier)
                            .clip(RoundedCornerShape(8.dp)).background(hayPlayerGlassBrush())
                            .border(1.dp, Color(0x557E94A8), RoundedCornerShape(8.dp)).padding(horizontal = 4.dp, vertical = 2.dp)) {
                            channelRail(true)
                        }
                    }
                    if(contextWide&&contentKind==HayTvAdaptiveKind.TV){
                        val supportsMultiview=allEntries.asSequence().filter{it.kind=="live"&&!hayIsRadioEntry(it)&&it.streamUrl.isNotBlank()&&!isEntryLocked(it)}.take(2).count()>=2
                        val transportActions=listOf(
                            ReferencePlayerAction(Icons.Rounded.SkipPrevious,"Önceki"){stepChannel(-1)},
                            ReferencePlayerAction(if(isPlaying)Icons.Rounded.Pause else Icons.Rounded.PlayArrow,if(isPlaying)"Duraklat" else "Oynat",selected=true){togglePlayback()},
                            ReferencePlayerAction(Icons.Rounded.SkipNext,"Sonraki"){stepChannel(1)}
                        )
                        val utilityActions=listOf(
                            ReferencePlayerAction(Icons.Rounded.FiberManualRecord,"Kaydet",enabled=canRecord&&!recordingActive&&mayPlaySelectedEntry&&entryPlaybackKey !in lockedChannelKeys){recordPlanMode="Hızlı";scheduleRights=false;recordTargetMode="Cihaz";recordTargetUri="";recordPlanDialog=true},
                            ReferencePlayerAction(Icons.Rounded.Star,"Favori",selected=currentChannel?.let{IptvVault.isFavorite(favorites,it.id,it.sourceId)}==true){dispatchRemoteAction("favorite_toggle")},
                            ReferencePlayerAction(Icons.Rounded.PictureInPictureAlt,"PiP"){dispatchRemoteAction("pip")},
                            ReferencePlayerAction(Icons.Rounded.GridView,"Çoklu",enabled=supportsMultiview&&sourceOwner){resumeAfterMultiView=activePlayerIsPlaying();pauseActivePlayer();multiViewDialog=true}
                        )
                        val displayActions=listOf(
                            ReferencePlayerAction(Icons.Rounded.Tv,"Oran"){cycleAspectMode()},
                            ReferencePlayerAction(Icons.Rounded.Speed,"Hız"){dispatchRemoteAction("speed")},
                            ReferencePlayerAction(Icons.Rounded.HighQuality,"Kalite"){openTrackPicker(C.TRACK_TYPE_VIDEO,"Görüntü kalitesi")},
                            ReferencePlayerAction(Icons.Rounded.Audiotrack,"Ses"){openTrackPicker(C.TRACK_TYPE_AUDIO,"Ses dili")},
                            ReferencePlayerAction(Icons.Rounded.ClosedCaption,"Altyazı"){openTrackPicker(C.TRACK_TYPE_TEXT,"Altyazı")},
                            ReferencePlayerAction(if(muted)Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,"Sessiz",selected=muted){toggleMute()},
                            ReferencePlayerAction(Icons.Rounded.CalendarMonth,"EPG"){epgDialog=true},
                            ReferencePlayerAction(Icons.Rounded.Settings,"Araçlar"){adaptiveToolsTab=0;toolsDrawer=true;libraryDialog=false;epgDialog=false}
                        )
                        val timeShiftAction=if(canLocalTimeshift||localTimeshiftEnabled)listOf(ReferencePlayerAction(Icons.Rounded.History,"Zaman",selected=localTimeshiftEnabled,enabled=!recordingActive&&mayPlaySelectedEntry){if(localTimeshiftEnabled){localTimeshiftEnabled=false;localTimeshiftUrl=null}else localTimeshiftEnabled=true})else emptyList()
                        ReferencePlayerTvFooter(
                            prioritizeReferenceUtilities((if(contextLayout==HayTvAdaptiveLayout.PRISM)utilityActions+transportActions else transportActions+utilityActions)+timeShiftAction+displayActions,storedQuickControls),
                            volume,muted,onVolume={adjustVolume(it-volume)},onFullscreen={if(hasPlayableContent){browseModeHold=false;controlsVisible=false}},layout=contextLayout, height=referenceFooterHeight
                        )
                    } else if(contextWide&&contentKind in setOf(HayTvAdaptiveKind.FILM,HayTvAdaptiveKind.SERIES)) {
                        val seriesFooter=contentKind==HayTvAdaptiveKind.SERIES
                        val episodeRange=if(seriesFooter&&currentChannel?.kind=="episode") {
                            channels.filter{it.kind=="episode"&&it.sourceId==currentChannel?.sourceId&&it.seriesId==currentChannel?.seriesId}
                        }else emptyList()
                        val episodeAt=episodeRange.indexOfFirst{it.id==currentChannel?.id}
                        val itemName=if(seriesFooter)"Bölüm" else "Film"
                        val canSeekHere=seekVisible
                        val lead=listOf(
                            ReferencePlayerAction(Icons.Rounded.Star,"Favori",selected=currentChannel?.let{IptvVault.isFavorite(favorites,it.id,it.sourceId)}==true){dispatchRemoteAction("favorite_toggle")},
                            ReferencePlayerAction(Icons.Rounded.Speed,"Hız"){dispatchRemoteAction("speed")},
                            ReferencePlayerAction(Icons.Rounded.ClosedCaption,"Altyazı"){openTrackPicker(C.TRACK_TYPE_TEXT,"Altyazı")},
                            ReferencePlayerAction(Icons.Rounded.Audiotrack,"Ses"){openTrackPicker(C.TRACK_TYPE_AUDIO,"Ses dili")},
                            ReferencePlayerAction(Icons.Rounded.HighQuality,"Görüntü"){openTrackPicker(C.TRACK_TYPE_VIDEO,"Görüntü kalitesi")}
                        )
                        val transport=listOf(
                            ReferencePlayerAction(Icons.Rounded.SkipPrevious,"Önceki $itemName",enabled=episodeRange.isEmpty()||episodeAt>0){stepChannel(-1)},
                            ReferencePlayerAction(Icons.Rounded.Replay10,"$seekSeconds sn geri",enabled=canSeekHere){seekBy(-seekSeconds*1000L)},
                            ReferencePlayerAction(if(isPlaying)Icons.Rounded.Pause else Icons.Rounded.PlayArrow,if(isPlaying)"Duraklat" else "Oynat",selected=true){togglePlayback()},
                            ReferencePlayerAction(Icons.Rounded.Forward10,"$seekSeconds sn ileri",enabled=canSeekHere){seekBy(seekSeconds*1000L)},
                            ReferencePlayerAction(Icons.Rounded.SkipNext,"Sonraki $itemName",enabled=episodeRange.isEmpty()||episodeAt in 0 until episodeRange.lastIndex){stepChannel(1)}
                        )
                        val following=listOf(
                            ReferencePlayerAction(Icons.Rounded.Tv,"Oran"){cycleAspectMode()},
                            ReferencePlayerAction(if(muted)Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,"Sessiz",selected=muted){toggleMute()},
                            ReferencePlayerAction(Icons.Rounded.PictureInPictureAlt,"PiP"){dispatchRemoteAction("pip")},
                            ReferencePlayerAction(Icons.Rounded.GridView,"İçerikler"){browseChannelIndex=selectedChannelPosition;adaptiveTray="channels"},
                            ReferencePlayerAction(Icons.Rounded.Lock,"Kilitle"){dispatchRemoteAction("lock_controls")},
                            ReferencePlayerAction(Icons.Rounded.Settings,"Araçlar"){adaptiveToolsTab=0;toolsDrawer=true;libraryDialog=false;epgDialog=false},
                            ReferencePlayerAction(Icons.Rounded.Fullscreen,"Tam ekran",enabled=hasPlayableContent){browseModeHold=false;controlsVisible=false}
                        )+(if(canVodRecord)listOf(ReferencePlayerAction(Icons.Rounded.FiberManualRecord,"Kaydet",enabled=canRecord&&!recordingActive&&mayPlaySelectedEntry&&entryPlaybackKey !in lockedChannelKeys){recordPlanMode="Hızlı";scheduleRights=false;recordTargetMode="Cihaz";recordTargetUri="";recordPlanDialog=true})else emptyList())
                        ReferenceVodFooter(seriesFooter,position,duration,canSeekHere,prioritizeReferenceUtilities(lead,storedQuickControls),transport,prioritizeReferenceUtilities(following,storedQuickControls),
                            volume,muted,{seekBy((duration*it).toLong()-position)},{adjustVolume(it-volume)})
                    }else Column(Modifier.fillMaxWidth().then(if (contextLayout != null) Modifier.testTag("hayplayer_context_${contentKind.name.lowercase()}_controls") else Modifier)
                        .shadow(5.dp, RoundedCornerShape(13.dp)).clip(RoundedCornerShape(13.dp)).background(hayPlayerPanelBrush())
                        .border(1.dp, Color(0xFF52677B), RoundedCornerShape(13.dp)).padding(if (wide) 10.dp else 6.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (seekVisible) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(timeLabel(position), color = playerPanelMuted(), fontSize = 10.sp)
                            HayTvSlider(value = (position.toFloat() / duration).coerceIn(0f, 1f), onValueChange = { seekBy((duration * it).toLong() - position) },
                                modifier = Modifier.weight(1f).height(26.dp).testTag("hayplayer_context_seek"), enabled = !playerControlsLocked,
                                colors = SliderDefaults.colors(thumbColor = playerAccent(), activeTrackColor = playerAccent(), inactiveTrackColor = Color(0xFF101923)))
                            Text(timeLabel(duration), color = playerPanelMuted(), fontSize = 10.sp)
                        }
                    }
                    val transport: @Composable () -> Unit = {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            val itemLabel = if (contextLayout != null) contentKind.itemLabel else "içerik"
                            val episodePosition = if (contextLayout != null && currentChannel?.kind == "episode")
                                remember(channels, entryPlaybackKey) {
                                    val episodes = channels.filter { it.kind == "episode" && it.sourceId == currentChannel?.sourceId && it.seriesId == currentChannel?.seriesId }
                                    episodes.indexOfFirst { it.id == currentChannel?.id } to episodes.lastIndex
                                } else null
                            HayPlayerKey(Icons.Rounded.SkipPrevious, "", keyHeight, Modifier.testTag("hayplayer_context_previous"), enabled = !playerControlsLocked && (episodePosition == null || episodePosition.first > 0), description = "Önceki $itemLabel") { stepChannel(-1) }
                            if (contextLayout == null || HayTvAdaptivePolicy.canSeek(contentKind, player.isCurrentMediaItemSeekable, duration, youtubeVideoId != null))
                                HayPlayerKey(Icons.Rounded.Replay10, "", keyHeight, enabled = !playerControlsLocked, description = "$seekSeconds saniye geri") { seekBy(-seekSeconds * 1000L) }
                            HayPlayerKey(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "", keyHeight, selected = true, enabled = !playerControlsLocked, description = "Oynat / duraklat") { togglePlayback() }
                            if (contextLayout == null || HayTvAdaptivePolicy.canSeek(contentKind, player.isCurrentMediaItemSeekable, duration, youtubeVideoId != null))
                                HayPlayerKey(Icons.Rounded.Forward10, "", keyHeight, enabled = !playerControlsLocked, description = "$seekSeconds saniye ileri") { seekBy(seekSeconds * 1000L) }
                            HayPlayerKey(Icons.Rounded.SkipNext, "", keyHeight, Modifier.testTag("hayplayer_context_next"), enabled = !playerControlsLocked && (episodePosition == null || episodePosition.first in 0 until episodePosition.second), description = "Sonraki $itemLabel") { stepChannel(1) }
                        }
                    }
                    val sound: @Composable (Modifier) -> Unit = { modifier ->
                        Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            HayPlayerKey(if (muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp, "", keyHeight, enabled = !playerControlsLocked, description = "Sessize al / sesi aç") { toggleMute() }
                            HayPlayerKey(Icons.Rounded.Remove, "", keyHeight, enabled = !playerControlsLocked, description = "Sesi azalt") { adjustVolume(-.05f) }
                            HayTvSlider(value = if (muted) 0f else volume.coerceIn(0f, 1f), onValueChange = { adjustVolume(it - volume) }, modifier = Modifier.weight(1f).height(28.dp),
                                enabled = !playerControlsLocked, colors = SliderDefaults.colors(thumbColor = playerAccent(), activeTrackColor = playerAccent(), inactiveTrackColor = Color(0xFF0B1420)))
                            HayPlayerKey(Icons.Rounded.Add, "", keyHeight, enabled = !playerControlsLocked, description = "Sesi artır") { adjustVolume(.05f) }
                            Text("${if (muted) 0 else (volume * 100).toInt()}%", color = playerAccent(), fontSize = 10.sp, modifier = Modifier.widthIn(min = 29.dp))
                        }
                    }
                    val browseKey: @Composable () -> Unit = {
                        HayPlayerKey(Icons.Rounded.GridView, if (compactControls) "İçerik" else "$modeLabel / İçerik", keyHeight, Modifier.focusRequester(adaptiveBrowseFocus),
                            selected = true, enabled = !playerControlsLocked, description = "İçerik seç") { browseChannelIndex = selectedChannelPosition; adaptiveTray = "channels" }
                    }
                    if (expandedGuide && !mosaicPanel && (!contextWide||contentKind==HayTvAdaptiveKind.RADIO)) {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).focusGroup(),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                            if (ivoryPanel || contextWide && contentKind == HayTvAdaptiveKind.TV || contextWide && canVodRecord) HayPlayerKey(Icons.Rounded.FiberManualRecord, "Kaydet", 28.dp,
                                enabled = canRecord && entryPlaybackKey !in lockedChannelKeys && mayPlaySelectedEntry && !recordingActive,
                                focusIdentity = "ivory_top_record") {
                                recordPlanMode = "Hızlı"; scheduleRights = false; recordTargetMode = "Cihaz"; recordTargetUri = ""; recordPlanDialog = true
                            }
                            HayPlayerKey(null,"Bilgi",28.dp,focusIdentity="cinema_info") { infoDialog=true }
                            HayPlayerKey(Icons.Rounded.Star,"Favori",28.dp,selected=currentChannel?.let { IptvVault.isFavorite(favorites,it.id,it.sourceId) } == true) { dispatchRemoteAction("favorite_toggle") }
                            if (contextLayout == null || contentKind != HayTvAdaptiveKind.RADIO) HayPlayerKey(Icons.Rounded.ClosedCaption,"Altyazı",28.dp) { openTrackPicker(C.TRACK_TYPE_TEXT,"Altyazı") }
                            HayPlayerKey(Icons.Rounded.Audiotrack,"Ses dili",28.dp) { openTrackPicker(C.TRACK_TYPE_AUDIO,"Ses dili") }
                            if (contextLayout == null || contentKind != HayTvAdaptiveKind.RADIO) HayPlayerKey(Icons.Rounded.HighQuality,"Kalite",28.dp) { openTrackPicker(C.TRACK_TYPE_VIDEO,"Görüntü kalitesi") }
                            if (contextLayout == null || contentKind in setOf(HayTvAdaptiveKind.FILM, HayTvAdaptiveKind.SERIES)) HayPlayerKey(Icons.Rounded.Speed,"Hız",28.dp) { dispatchRemoteAction("speed") }
                            if (contextLayout == null || contentKind != HayTvAdaptiveKind.RADIO) HayPlayerKey(Icons.Rounded.Tv,"Oran",28.dp) { cycleAspectMode() }
                            HayPlayerKey(Icons.Rounded.PictureInPictureAlt, if (contentKind == HayTvAdaptiveKind.RADIO) "Mini radyo" else "PIP", 28.dp) { dispatchRemoteAction("pip") }
                            if (contextWide && contentKind == HayTvAdaptiveKind.TV) {
                                val supportsMultiview = remember(allEntries, lockedChannelKeys,historyProfile) {
                                    sourceOwner&&allEntries.asSequence().filter { it.kind == "live" && !hayIsRadioEntry(it) && it.streamUrl.isNotBlank() && !isEntryLocked(it) }.take(2).count() >= 2
                                }
                                HayPlayerKey(Icons.Rounded.GridView, "Çoklu ekran", 28.dp, enabled = supportsMultiview) {
                                    resumeAfterMultiView = activePlayerIsPlaying(); pauseActivePlayer(); multiViewDialog = true
                                }
                                if ((canLocalTimeshift || localTimeshiftEnabled) && !recordingActive)
                                    HayPlayerKey(Icons.Rounded.History, if (localTimeshiftEnabled) "Zaman kaydırmayı durdur" else "Zaman kaydır", 28.dp,
                                        enabled = mayPlaySelectedEntry) {
                                        if (localTimeshiftEnabled) { localTimeshiftUrl = null; localTimeshiftEnabled = false }
                                        else localTimeshiftEnabled = true
                                    }
                                if (archiveSelection != null || player.isCurrentMediaItemLive && player.isCurrentMediaItemSeekable)
                                    HayPlayerKey(Icons.Rounded.LiveTv, "Canlıya dön", 28.dp) {
                                        if (archiveSelection != null) archiveSelection = null else player.seekToDefaultPosition()
                                    }
                            }
                            HayPlayerKey(Icons.Rounded.Search,"Ara",28.dp) { searchDialog=true }
                            HayPlayerKey(Icons.Rounded.Lock,"Kilitle",28.dp) { dispatchRemoteAction("lock_controls") }
                        }
                    }
                    val toolsKey: @Composable () -> Unit = {
                        HayPlayerKey(if (playerControlsLocked) Icons.Rounded.Lock else Icons.Rounded.Settings, if (compactControls) "" else "Araçlar", keyHeight, Modifier.focusRequester(adaptiveToolsFocus), description = "Araçlar") {
                            adaptiveToolsTab = 0; toolsDrawer = true; libraryDialog = false; epgDialog = false
                        }
                    }
                    if (compactControls) {
                        if (narrowCompactControls) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) { browseKey(); toolsKey() }
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { transport() }
                        } else {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) { browseKey(); transport(); toolsKey() }
                        }
                        sound(Modifier.fillMaxWidth())
                    } else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        browseKey(); Box(Modifier.width(1.dp).height(keyHeight).background(Color(0xFF415365))); transport()
                        Box(Modifier.width(1.dp).height(keyHeight).background(Color(0xFF415365))); sound(Modifier.weight(1f))
                        Box(Modifier.width(1.dp).height(keyHeight).background(Color(0xFF415365))); toolsKey()
                    }
                    }
                    if (novaPanel && mediaMode == "live") nowNextStrip(true)
                }
            } else {
                // Expanded chooser replaces either rail; never compose two lists with the same state.
                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = horizontal, vertical = 10.dp)
                    .shadow(5.dp, RoundedCornerShape(13.dp)).clip(RoundedCornerShape(13.dp)).background(hayPlayerPanelBrush())
                    .border(1.dp, Color(0xFF52677B), RoundedCornerShape(13.dp)).padding(if (wide) 10.dp else 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        HayPlayerKey(Icons.Rounded.ExpandMore, modeLabel, keyHeight, Modifier.focusRequester(adaptiveTrayHeaderFocus), selected = adaptiveTray == "modes") { adaptiveTray = if (adaptiveTray == "modes") "channels" else "modes" }
                        HayPlayerKey(Icons.Rounded.ExpandMore, category.take(if (compactControls) 10 else 18), keyHeight, selected = adaptiveTray == "categories") { adaptiveTray = if (adaptiveTray == "categories") "channels" else "categories" }
                        Text(when (adaptiveTray) { "modes" -> "İÇERİK TÜRÜ"; "categories" -> "KATEGORİLER"; else -> "${shownChannels.size} İÇERİK" },
                            modifier = Modifier.weight(1f), color = playerAccent(), fontSize = if (wide) 12.sp else 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        HayPlayerKey(Icons.Rounded.Search, if (wide) "Ara" else "", keyHeight, description = "Ara") { searchDialog = true }
                        HayPlayerKey(Icons.Rounded.Close, "", keyHeight, description = "Listeyi kapat") { adaptiveTray = "none" }
                    }
                    when (adaptiveTray) {
                        "modes" -> {
                            val options = listOf("TV" to "live", "Film" to "movie", "Dizi" to "series", "Radyo" to "radio", "Favori TV" to "live", "Favori Radyo" to "radio")
                            val icons = listOf(Icons.Rounded.LiveTv, Icons.Rounded.Movie, Icons.Rounded.Theaters, Icons.Rounded.Radio, Icons.Rounded.Star, Icons.Rounded.Star)
                            val indices = listOf(0, 2, 1, 3, 4, 5)
                            options.indices.chunked(3).forEach { row ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    row.forEach { index ->
                                        val (label, target) = options[index]
                                        HayPlayerKey(icons[index], label + " · " + modeCounts[indices[index]], keyHeight, Modifier.weight(1f), selected = label.equals(modeLabel, true)) {
                                            if (target == "series" && selectedSeries != null) {
                                                channels = allEntries.filter { it.kind == "series" }; searchText = ""; selectedSeries = null; channelIndex = 0; category = "Tümü"; restoreCatalogCategory(); player.pause()
                                            } else setMediaMode(target)
                                            if (index >= 4) chooseCatalogCategory(label)
                                            browseChannelIndex = 0; adaptiveTray = "channels"; browseFocusSignal++
                                        }
                                    }
                                }
                            }
                        }
                        "categories" -> LazyColumn(Modifier.fillMaxWidth().heightIn(max = playerMaxHeight * .24f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(visibleCategoryItems.chunked(3)) { row ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    row.forEach { item ->
                                        HayPlayerKey(item.icon, item.title + " · " + item.count, keyHeight, Modifier.weight(1f), selected = category == item.filterKey) {
                                            chooseCatalogCategory(item.filterKey); browseChannelIndex = 0; adaptiveTray = "channels"; browseFocusSignal++
                                        }
                                    }
                                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                        else -> if (visibleChannels.isEmpty()) Text(if (loading) "İçerikler yükleniyor…" else if (searchText.isNotBlank()) "Aramana uygun içerik bulunamadı." else "Bu kategoride içerik yok.", color = playerPanelMuted(), modifier = Modifier.padding(8.dp))
                        else channelRail(false)
                    }
                }
            }
            }
            } // control-only safe area
        }

        }

        HayTvUiSection {
        nextEpisodeOffer?.let { offer ->
            val target = channels.singleOrNull { it.kind == "episode" && episodeRef(it) == offer.next }
            if (target != null) HayTvAlertDialog(
                dialogId = "haytv_next_episode",
                onDismissRequest = { dismissNextEpisode(offer) },
                title = { Text("Sonraki bölüm") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(target.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val episodeBadge=listOfNotNull(effectiveSeason(target)?.let{"Sezon $it"},effectiveEpisode(target)?.let{"Bölüm $it"}).joinToString(" • ")
                        if(episodeBadge.isNotBlank())Text(episodeBadge,fontSize=12.sp)
                        if(target.description.isNotBlank())Text(target.description.take(240),fontSize=11.sp,maxLines=3,overflow=TextOverflow.Ellipsis)
                        Text("$nextEpisodeSeconds saniye sonra otomatik oynatılacak.")
                        LaunchedEffect(offer) { withFrameNanos {}; runCatching { nextEpisodeCancelFocus.requestFocus() } }
                    }
                },
                confirmButton = { HayTvTextButton(onClick = { finishNextEpisode(offer) }) { Text("Şimdi izle") } },
                dismissButton = { HayTvTextButton(modifier = Modifier.focusRequester(nextEpisodeCancelFocus),
                    onClick = { dismissNextEpisode(offer) }) { Text("İptal") } }
            )
        }
        if (sourceListDialog) HayTvAlertDialog(
            utilitySurface = true, onDismissRequest = { sourceListDialog = false }, containerColor = HayPanel,
            title = { Text("Kaynak seç", color = Color.White) },
            text = {
                LaunchedEffect(Unit) { withFrameNanos { }; runCatching { sourceListFocusRequester.requestFocus() } }
                Column(
                    modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Kayıtlı kaynaklar",color=HayTvUtilityAccent,fontSize=14.sp,fontWeight=FontWeight.Bold)
                    if (!sourceOwner) Text("Bu profilde yalnızca mevcut kaynak seçilebilir. Kaynak yönetimi ana profile özeldir.", color = HayTvUtilityMuted)
                    if (sources.isEmpty()) Text("Henüz kayıtlı kaynak yok.", color = HayTextMuted)
                    if (loading) CircularProgressIndicator(color = HayPurple)
                    if (sourceError.isNotBlank()) Text(sourceError, color = Color(0xFFFF9A9A))
                    sources.forEach { item ->
                        val isBuiltInSource = item.id.startsWith("hayalos-builtin-") || item.id==HAYALOS_OPEN_FILMS.id
                        var sourceRowFocused by remember(item.id) { mutableStateOf(false) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                        HayTvTextButton(onClick = {
                            scope.launch {
                                if (!canManageHayTvSources(context) && item.id.startsWith("hayalos-builtin-") &&
                                    !HayTvSourceConsent.builtInAllowed(context,item)) {
                                    sourceError="Bu kaynak için ana profil kullanım onayı gerekiyor.";return@launch
                                }
                                loading = true; sourceError = ""
                                runCatching {
                                    val entries = loadHayTvEntries(context, item)
                                    launch(Dispatchers.IO) { IptvHomeContentRepository.save(context, item, entries) }
                                    val loaded = entries.map { it.copy(sourceId = item.id) }
                                    require(loaded.any { it.kind in setOf("live", "radio", "movie", "series", "episode") }) {
                                        "Bu kaynakta TV, film veya dizi içeriği bulunamadı."
                                    }
                                    allEntries = allEntries.filterNot { it.sourceId == item.id } + loaded
                                    activeSourceId = item.id
                                    val initialMode = when {
                                        loaded.all { hayIsRadioEntry(it) } -> "radio"
                                        loaded.any { it.kind == "live" && !hayIsRadioEntry(it) } -> "live"
                                        loaded.any { hayIsRadioEntry(it) } -> "radio"
                                        loaded.any { it.kind == "movie" } -> "movie"
                                        else -> "series"
                                    }
                                    setMediaMode(initialMode, item.id)
                                }.onFailure { sourceError = "Kaynak açılamadı. Bağlantıyı kontrol edin." }
                                loading = false
                                if (sourceError.isBlank()) sourceListDialog = false
                            }
                        }, modifier = Modifier.weight(1f)
                            .then(if (item == sources.firstOrNull()) Modifier.focusRequester(sourceListFocusRequester) else Modifier)
                            .onFocusChanged { sourceRowFocused = it.isFocused }
                            .border(if (sourceRowFocused) 1.5.dp else 1.dp, if (sourceRowFocused) HayPurpleBright else Color.Transparent, RoundedCornerShape(9.dp)), enabled = !loading) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(item.name + if (item.id == activeSourceId) " • ETKİN" else "", color = Color.White)
                                Text(when (item.type) { "nexus" -> "TV • JSON / XMLTV"; "radio-browser" -> "RADYO • API"; "xtream" -> "Xtream"; else -> item.type.uppercase() }, color = HayTextMuted, fontSize = 11.sp)
                            }
                        }
                        if (!isBuiltInSource && sourceOwner) {
                        HayTvIconButton(onClick = {
                            if (!canManageHayTvSources(context)) return@HayTvIconButton
                            editingSourceId = item.id
                            sourceName = item.name
                            sourceType = item.type
                            sourcePortalProfile = HayTvPortalProfile(item.portalModel, item.portalSerial, item.portalDeviceId, item.portalTimeZone)
                            sourceUrl = item.address
                            sourceUsername = item.username
                            sourcePassword = item.password
                            epgAddress = item.epgUrl
                            sourceError = ""
                            sourceListDialog = false
                            sourceDialog = true
                        }, enabled = !loading) {
                            Icon(Icons.Rounded.Settings, "Kaynağı düzenle", tint = HayTextMuted)
                        }
                        HayTvIconButton(onClick = { if (canManageHayTvSources(context)) deleteSourceId = item.id }, enabled = !loading) {
                            Icon(Icons.Rounded.Delete, "Kaynağı sil", tint = Color(0xFFFF8A8A))
                        }
                        }
                        if (sourceOwner) HayTvIconButton(onClick = {
                            if (!canManageHayTvSources(context)) return@HayTvIconButton
                            scope.launch {
                                loading = true
                                sourceError = ""
                                runCatching {
                                    val entries = loadHayTvEntries(context, item)
                                    require(entries.isNotEmpty()) { "Kaynak boş içerik döndürdü." }
                                    launch(Dispatchers.IO) { IptvHomeContentRepository.save(context, item, entries) }
                                    allEntries = allEntries.filterNot { it.sourceId == item.id } +
                                        entries.map { it.copy(sourceId = item.id) }
                                    if (item.id == activeSourceId) setMediaMode(mediaMode)
                                }.onFailure { sourceError = item.name + ": " + (it.message ?: "Yenilenemedi.") }
                                loading = false
                            }
                        }, enabled = !loading) {
                            Icon(Icons.Rounded.Refresh, "Kaynağı yenile", tint = HayPurpleBright)
                        }
                        }
                    }
                }
            },
            confirmButton = { if (sourceOwner) HayTvTextButton(onClick = {
                if (!canManageHayTvSources(context)) return@HayTvTextButton
                editingSourceId = ""
                sourceName = "HayTv Kaynağı"
                sourceType = "m3u"
                sourceUrl = ""
                sourceUsername = ""
                sourcePassword = ""
                epgAddress = ""
                sourceError = ""
                sourceListDialog = false
                sourceCenterError = ""
                sourceCenterVisible = true
            }, modifier = if (sources.isEmpty()) Modifier.focusRequester(sourceListFocusRequester) else Modifier) { Text("Kaynak ekle") } },
            dismissButton = { HayTvTextButton(onClick = { sourceListDialog = false }) { Text("Kapat") } }
        )
        if (sourceCenterVisible && sourceOwner) {
            HayTvSourceCenter(
                onClose = { sourceCenterVisible = false },
                initialSection = sourceCenterStartSection,
                onImport = ::importSourceFromCenter,
                onPortalTest = ::testPortal,
                onPickFile = {
                    sourceUrl = ""
                    fileActions.choosePlaylist(arrayOf("application/*", "text/*", "application/zip"))
                },
                selectedFileUri = sourceUrl,
                savedSources = sources,
                activeSourceId = activeSourceId,
                loading = sourceCenterLoading,
                error = sourceCenterError,
                onSelectSource = { item ->
                    scope.launch {
                        sourceCenterLoading = true
                        sourceCenterError = ""
                        runCatching {
                            val entries = loadHayTvEntries(context, item)
                            launch(Dispatchers.IO) { IptvHomeContentRepository.save(context, item, entries) }
                            val loaded = entries.map { it.copy(sourceId = item.id) }
                            require(loaded.any { it.kind in setOf("live", "radio", "movie", "series", "episode") }) {
                                "Bu kaynakta TV, film veya dizi içeriği bulunamadı."
                            }
                            allEntries = allEntries.filterNot { it.sourceId == item.id } + loaded
                            activeSourceId = item.id
                            val initialMode = when {
                                loaded.any { it.kind == "live" && !hayIsRadioEntry(it) } -> "live"
                                loaded.any { hayIsRadioEntry(it) } -> "radio"
                                loaded.any { it.kind == "movie" } -> "movie"
                                else -> "series"
                            }
                            setMediaMode(initialMode, item.id)
                            sourceCenterVisible = false
                        }.onFailure { sourceCenterError = "Kaynak açılamadı. Bağlantı ve hesap bilgilerini kontrol et." }
                        sourceCenterLoading = false
                    }
                },
                onEditSource = { item ->
                    if (canManageHayTvSources(context)) {
                    editingSourceId = item.id
                    sourceName = item.name
                    sourceType = item.type
                            sourcePortalProfile = HayTvPortalProfile(item.portalModel, item.portalSerial, item.portalDeviceId, item.portalTimeZone)
                    sourceUrl = item.address
                    sourceUsername = item.username
                    sourcePassword = item.password
                    epgAddress = item.epgUrl
                    sourceCenterVisible = false
                    sourceDialog = true
                    }
                },
                onDeleteSource = { item -> if (canManageHayTvSources(context)) deleteSourceId = item.id },
                onRefreshSource = { item ->
                    scope.launch {
                        if (!canManageHayTvSources(context)) return@launch
                        sourceCenterLoading = true
                        sourceCenterError = ""
                        try {
                            val entries = loadHayTvEntries(context, item, preferCache = false)
                            require(entries.isNotEmpty())
                            require(canManageHayTvSources(context))
                            withContext(Dispatchers.IO) { IptvHomeContentRepository.save(context, item, entries) }
                            allEntries = allEntries.filterNot { it.sourceId == item.id } + entries.map { it.copy(sourceId = item.id) }
                            if (item.id == activeSourceId) setMediaMode(mediaMode)
                        } catch (cancel: kotlinx.coroutines.CancellationException) {
                            throw cancel
                        } catch (_: Exception) {
                            sourceCenterError = "Katalog yenilenemedi. Mevcut içerikler korundu."
                        } finally { sourceCenterLoading = false }
                    }
                },
                onOpenBackup = { sourceCenterVisible = false; backupStatus = ""; backupDialog = true },
                deletedSourceName = lastDeletedSource?.first?.name.orEmpty(),
                onUndoDelete = {
                    val removed = lastDeletedSource
                    if (removed != null && canManageHayTvSources(context)) scope.launch {
                        sourceCenterLoading = true
                        sourceCenterError = ""
                        try {
                            val restored = withContext(Dispatchers.IO) {
                                require(canManageHayTvSources(context))
                                IptvVault.restoreDeletedSource(context, removed.first).also {
                                    if (removed.second.isNotEmpty()) IptvHomeContentRepository.save(context, removed.first, removed.second)
                                }
                            }
                            sources = HAYALOS_BUILTIN_IPTV_SOURCES + HAYALOS_OPEN_FILMS + restored
                            allEntries = allEntries.filterNot { it.sourceId == removed.first.id } + removed.second
                            lastDeletedSource = null
                            if (activeSourceId.isBlank()) activeSourceId = removed.first.id
                        } catch (cancel: kotlinx.coroutines.CancellationException) {
                            throw cancel
                        } catch (_: Exception) {
                            sourceCenterError = "Kaynak geri alınamadı; mevcut kayıtlar korundu."
                        } finally { sourceCenterLoading = false }
                    }
                }
            )
        }
        portalTestReport?.takeIf { sourceOwner }?.let { report ->
            HayTvAlertDialog(onDismissRequest = { portalTestReport = null }, title = { Text("Portal bağlantı teşhisi") }, text = { Text(report) }, confirmButton = { HayTvTextButton(onClick = { portalTestReport = null }) { Text("Kapat") } })
        }
        if (sourceDialog && sourceOwner) HayTvAlertDialog(
            utilitySurface = true, onDismissRequest = { sourceDialog = false }, containerColor = HayPanel,
            modifier = Modifier.fillMaxWidth(.92f),
            title = { Text("Kaynak ekle", color = Color.White) },
            text = {
                LaunchedEffect(Unit) { withFrameNanos { }; runCatching { sourceFormFocusRequester.requestFocus() } }
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Kaynağını tanımla ve bağlantı bilgilerini gir.", color = HayTvUtilityMuted, fontSize = 12.sp)
                    Text("Kaynak bilgileri",color=HayTvUtilityAccent,fontSize=14.sp,fontWeight=FontWeight.Bold)
                    HayalGatedTextField(
                        value = sourceName, onValueChange = { sourceName = it },
                        modifier = Modifier.fillMaxWidth().focusRequester(sourceFormFocusRequester), label = { Text("Kaynak adı") }, singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedLabelColor = HayPurpleBright, unfocusedLabelColor = HayTextMuted, cursorColor = HayPurpleBright)
                    )
                    Text("Kaynak türü",color=HayTvUtilityAccent,fontSize=14.sp,fontWeight=FontWeight.Bold)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("m3u" to "M3U", "xtream" to "Xtream", "url" to "Tekil URL", "hls" to "HLS", "dash" to "DASH", "rtsp" to "RTSP", "json" to "JSON", "txt" to "TXT", "archive" to "ZIP", "file" to "Dosya", "stremio" to "Stremio", "stalker" to "Stalker / MAC", "enigma2" to "Enigma2", "tvheadend" to "TVHeadend", "nexus" to "Nexus")
                            .forEach { (value, label) ->
                                FilterChip(modifier = Modifier.hayTvFocusOutline(), selected = sourceType == value, onClick = { sourceType = value; sourceError = "" }, label = { Text(label) })
                            }
                    }
                    if (sourceType == "file") {
                        HayTvTextButton(onClick = { fileActions.choosePlaylist(arrayOf("application/*", "text/*", "application/zip")) }) {
                            Text(if (sourceUrl.startsWith("content://")) "Dosya seçildi • Değiştir" else "M3U / JSON / TXT / ZIP dosyası seç")
                        }
                        if (sourceUrl.startsWith("content://")) Text(sourceUrl.substringAfterLast('/'), color = HayTextMuted, fontSize = 11.sp)
                    } else {
                        HayalGatedTextField(
                            value = sourceUrl,
                            modifier = Modifier.fillMaxWidth(),
                            onValueChange = { sourceUrl = it; sourceError = "" },
                            label = { Text(when (sourceType) {
                                "xtream" -> "Xtream sunucu adresi"
                                "url" -> "Yayın adresi"
                                "json" -> "JSON URL veya JSON içeriği"
                                "stremio" -> "Stremio manifest adresi"
                                else -> "M3U liste adresi"
                            }) },
                            minLines = if (sourceType in setOf("json", "m3u", "txt")) 3 else 1,
                            maxLines = if (sourceType in setOf("json", "m3u", "txt")) 8 else 1,
                            singleLine = sourceType !in setOf("json", "m3u", "txt"),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedLabelColor = HayPurpleBright, unfocusedLabelColor = HayTextMuted, cursorColor = HayPurpleBright)
                        )
                    }
                    if (sourceType in setOf("xtream", "stalker", "enigma2", "tvheadend")) {
                        HayalGatedTextField(value = sourceUsername, onValueChange = { sourceUsername = it }, modifier = Modifier.fillMaxWidth(), label = { Text(if (sourceType == "stalker") "Yetkili MAC adresi" else "Kullanıcı adı") }, singleLine = true)
                        HayalGatedTextField(value = sourcePassword, onValueChange = { sourcePassword = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Şifre") }, singleLine = true, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                    }
                    if (sourceType == "stalker") {
                        HayTvPortalProfileFields(sourcePortalProfile, { sourcePortalProfile = it }, isTelevisionDevice, keyboardController)
                        HayTvTextButton(onClick = { testPortal(IptvSource(id = editingSourceId.ifBlank { "portal-test" }, name = sourceName, type = "stalker", address = sourceUrl.trim(), username = sourceUsername.trim(), epgUrl = epgAddress.trim(), portalModel = sourcePortalProfile.model, portalSerial = sourcePortalProfile.serial, portalDeviceId = sourcePortalProfile.deviceId, portalTimeZone = sourcePortalProfile.zone)) }, enabled = !loading && sourceUrl.isNotBlank() && sourceUsername.isNotBlank()) { Text("Portal bağlantısını test et") }
                    }
                    HorizontalDivider(color=Color(0xFF405367))
                    Text("Program rehberi (isteğe bağlı)",color=HayTvUtilityAccent,fontSize=14.sp,fontWeight=FontWeight.Bold)
                    HayalGatedTextField(value = epgAddress, onValueChange = { epgAddress = it }, modifier = Modifier.fillMaxWidth(), label = { Text("EPG / XMLTV adresi (isteğe bağlı)") }, singleLine = true)
                    if (loading) CircularProgressIndicator(color = HayPurple)
                    if (sourceError.isNotBlank()) Text(sourceError, color = Color(0xFFFF9A9A), fontSize = 12.sp)
                }
            },
            confirmButton = {
                HayTvTextButton(onClick = {
                    val address = sourceUrl.trim()
                    val uri = runCatching { android.net.Uri.parse(address) }.getOrNull()
                    val isValidAddress = when (sourceType) {
                        "file" -> address.startsWith("content://")
                        "rtsp" -> uri?.scheme.equals("rtsp", true) && !uri?.host.isNullOrBlank()
                        "m3u", "txt" -> address.startsWith("#EXTM3U", true) || address.startsWith("#EXTINF", true) || (sourceType == "txt" && address.contains('\n')) || !address.isBlank()
                        "json" -> (address.startsWith("http://", true) || address.startsWith("https://", true) ||
                            address.trimStart().startsWith("{") || address.trimStart().startsWith("["))
                        else -> uri != null && uri.scheme in listOf("http", "https") && !uri.host.isNullOrBlank()
                    }
                    if (isValidAddress && !loading && canManageHayTvSources(context)) {
                        scope.launch {
                            if (!canManageHayTvSources(context)) return@launch
                            loading = true; sourceError = ""
                            val source = IptvSource(
                                id = editingSourceId.ifBlank { "haytv-" + (address + sourceUsername).hashCode() },
                                name = sourceName.trim().ifBlank { "HayTv Kaynağı" },
                                type = sourceType, address = address, username = sourceUsername.trim(),
                                password = sourcePassword, epgUrl = epgAddress.trim(),
                                userAgent = sources.firstOrNull { it.id == editingSourceId }?.userAgent.orEmpty(),
                                referer = sources.firstOrNull { it.id == editingSourceId }?.referer.orEmpty(),
                                customHeaders = sources.firstOrNull { it.id == editingSourceId }?.customHeaders.orEmpty(),
                                timeoutSeconds = sources.firstOrNull { it.id == editingSourceId }?.timeoutSeconds ?: 20,
                                portalModel = sourcePortalProfile.model, portalSerial = sourcePortalProfile.serial,
                                portalDeviceId = sourcePortalProfile.deviceId, portalTimeZone = sourcePortalProfile.zone
                            )
                            runCatching {
                                require(source.type != "xtream" || (source.username.isNotBlank() && source.password.isNotBlank())) { "Xtream kullanıcı adı ve şifresi gerekli." }
                                val entries = loadHayTvEntries(context, source)
                                require(entries.any { it.kind in setOf("live", "radio", "movie", "series", "episode") }) {
                                    "Kaynakta TV, film veya dizi içeriği bulunamadı."
                                }
                                require(canManageHayTvSources(context)) { "Kaynak yönetimi ana profile özeldir." }
                                val saved = IptvVault.loadForWrite(context).filterNot { it.id == source.id } + source
                                IptvVault.save(context, saved)
                                IptvHomeContentRepository.save(context, source, entries)
                                sources = HAYALOS_BUILTIN_IPTV_SOURCES + HAYALOS_OPEN_FILMS + saved; activeSourceId = source.id
                                editingSourceId = ""
                                allEntries = allEntries.filterNot { it.sourceId == source.id } +
                                    entries.map { it.copy(sourceId = source.id) }
                                val initialMode = when {
                                    entries.any { it.kind == "live" && !hayIsRadioEntry(it) } -> "live"
                                    entries.any { hayIsRadioEntry(it) } -> "radio"
                                    entries.any { it.kind == "movie" } -> "movie"
                                    else -> "series"
                                }
                                setMediaMode(initialMode, source.id)
                                sourceDialog = false
                            }.onFailure { if(canManageHayTvSources(context))sourceError = "Kaynak içe aktarılamadı. Bağlantıyı ve formatı kontrol edin." }
                            loading = false
                        }
                    } else if (!loading) sourceError = if (sourceType == "file") "Önce desteklenen bir liste dosyası seçin." else "Geçerli bir http:// veya https:// adresi ya da JSON içeriği girin."
                }) { Text(if (loading) "Yükleniyor…" else "Kaydet ve içe aktar") }
            },
            dismissButton = { HayTvTextButton(onClick = { sourceDialog = false }) { Text("Kapat") } }
        )
        if (deleteSourceId.isNotBlank() && sourceOwner) {
            val target = sources.firstOrNull { it.id == deleteSourceId }
            HayTvAlertDialog(
                onDismissRequest = { deleteSourceId = "" },
                containerColor = HayPanel,
                title = { Text("Kaynağı sil?", color = Color.White) },
                text = { Text((target?.name ?: "Bu kaynak") + " ve ana ekran içerikleri kaldırılacak. Player açık kaldığı sürece son silinen kişisel kaynağı Kaynak Merkezi içinden geri alabilirsin; kalıcı yedek için şifreli yedeği kullan.", color = HayTextMuted) },
                confirmButton = {
                    HayTvTextButton(onClick = {
                        if (!canManageHayTvSources(context)) { deleteSourceId="";return@HayTvTextButton }
                        val remaining = sources.filterNot { it.id == deleteSourceId }
                        val removed = runCatching {
                            IptvVault.save(context, remaining)
                        }.onFailure {
                            sourceCenterError = it.message ?: "Kayıtlar korunuyor; kaynak silinemedi."
                            sourceCenterVisible = true
                        }.isSuccess
                        if (!removed) {
                            deleteSourceId = ""
                            return@HayTvTextButton
                        }
                        if (target != null && !HayTvSourceHealthPolicy.isReady(target.id, target.type)) {
                            lastDeletedSource = target to allEntries.filter { it.sourceId == target.id }
                        }
                        IptvHomeContentRepository.removeSource(context, deleteSourceId)
                        sources = remaining
                        allEntries = allEntries.filterNot { it.sourceId == deleteSourceId }
                        if (activeSourceId == deleteSourceId) {
                            val nextSource = remaining.firstOrNull()
                            activeSourceId = nextSource?.id.orEmpty()
                            if (allEntries.isNotEmpty()) setMediaMode(mediaMode)
                            else {
                                channels = emptyList()
                                player.stop()
                            }
                        }
                        deleteSourceId = ""
                    }) { Text("Sil", color = Color(0xFFFF8A8A)) }
                },
                dismissButton = { HayTvTextButton(onClick = { deleteSourceId = "" }) { Text("Vazgeç") } }
            )
        }

        }

        HayTvUiSection {
        if(recordVodDialog)HayTvAlertDialog(utilitySurface=true,onDismissRequest={recordVodDialog=false},title={Text("Film / dizi kaydı")},text={
            Column(Modifier.heightIn(max=340.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
                Text(currentChannel?.name.orEmpty())
                if(currentChannel?.kind=="episode"){
                    Text("Dizi: "+selectedSeries?.name.orEmpty())
                    OutlinedTextField(recordSeason,{recordSeason=it.take(20)},label={Text("Sezon numarası")},singleLine=true)
                    OutlinedTextField(recordEpisode,{recordEpisode=it.take(160)},label={Text("Bölüm adı / numarası")},singleLine=true)
                }
                OutlinedTextField(recordYear,{recordYear=it.take(4)},label={Text("Yapım / sezon yılı")},singleLine=true)
                OutlinedTextField(recordDate,{recordDate=it.take(20)},label={Text("Yayın tarihi")},singleLine=true)
                Text("Yalnızca kayıt ve kopyalama iznin bulunan, şifresiz MPEG-TS HLS veya doğrudan HTTPS video dosyalarını kaydet. DRM, YouTube ve korumalı akışlar desteklenmez. En fazla 2 saat / 2 GB.",fontSize=11.sp,color=HayTextMuted)
                HayPlayerKey(null,if(recordRights)"✓ Kayıt hakkım var" else "Kayıt hakkım var",36.dp,Modifier.fillMaxWidth(),selected=recordRights){recordRights=!recordRights}
            }
        },confirmButton={HayTvTextButton(enabled=recordRights&&(currentChannel?.kind!="episode"||recordSeason.isNotBlank()&&recordEpisode.isNotBlank()),onClick={
            recordingMeta=HayRecordingMeta(currentChannel?.kind.orEmpty(),selectedSeries?.name.orEmpty(),recordSeason,recordEpisode,recordYear,recordDate)
            recordVodDialog=false;beginRecording(7200);recordFocusPulse++
        }){Text("Kaydet")}},dismissButton={HayTvTextButton(onClick={recordVodDialog=false}){Text("Vazgeç")}})
        if(recordPlanDialog)HayTvAlertDialog(utilitySurface=true,onDismissRequest={recordPlanDialog=false;recordPlanError="";scheduleRights=false;recordPlanProgram=null},title={Text("Kayıt merkezi • "+(currentChannel?.name.orEmpty()))},text={
            LaunchedEffect(Unit){
                val defaults=HayTvRecordingPlanPolicy.defaults(System.currentTimeMillis())
                recordPlanDate=defaults.date;recordStartText=defaults.start;recordEndText=defaults.end
                recordDuration=HayTvRecordingStartPolicy.MANUAL_LIMIT_MINUTES
            }
            LaunchedEffect(Unit){
                while(true){HayTvScheduledRecording.reconcile(context);recordPlans=HayTvScheduledRecording.plans(context);scheduleStatus=HayTvScheduledRecording.status(context);delay(2000L)}
            }
            Column(Modifier.heightIn(max=440.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(9.dp)){
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF24364A)).padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    Text(if(recordingActive)"Kayıt sürüyor" else "Kayıt hazır",fontWeight=FontWeight.Bold,color=playerPanelInk())
                    Text(currentChannel?.name.orEmpty(),fontSize=13.sp,color=playerPanelMuted())
                    Text(scheduleStatus,fontSize=11.sp,color=playerPanelMuted())
                }
                Text("1 · Kayıt zamanı",color=HayTvUtilityAccent,fontSize=14.sp,fontWeight=FontWeight.Bold)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    (if(canLocalTimeshift)listOf("Hızlı","Saat","EPG")else listOf("Hızlı","Saat")).forEach{mode->HayPlayerKey(null,if(mode=="Hızlı")"Şimdi kaydet" else if(mode=="Saat")"Saat / tarih" else "EPG seç",32.dp,Modifier.weight(1f),selected=recordPlanMode==mode){recordPlanMode=mode;recordPlanError="";if(mode=="Hızlı")recordDuration=HayTvRecordingStartPolicy.MANUAL_LIMIT_MINUTES}}
                }
                when(recordPlanMode){
                    "Saat"->{
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                            HayPlayerKey(null,"Bugün",30.dp,Modifier.weight(1f),selected=recordPlanDate==HayTvRecordingPlanPolicy.relativeDate(System.currentTimeMillis(),0)){recordPlanDate=HayTvRecordingPlanPolicy.relativeDate(System.currentTimeMillis(),0)}
                            HayPlayerKey(null,"Yarın",30.dp,Modifier.weight(1f),selected=recordPlanDate==HayTvRecordingPlanPolicy.relativeDate(System.currentTimeMillis(),1)){recordPlanDate=HayTvRecordingPlanPolicy.relativeDate(System.currentTimeMillis(),1)}
                        }
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                            HayalGatedTextField(recordStartText,{recordStartText=it.filter{c->c.isDigit()||c==':'}.take(5)},modifier=Modifier.weight(1f),label={Text("Başlangıç HH:mm")},singleLine=true)
                            HayalGatedTextField(recordEndText,{recordEndText=it.filter{c->c.isDigit()||c==':'}.take(5)},modifier=Modifier.weight(1f),label={Text("Bitiş HH:mm")},singleLine=true)
                        }
                        HayalGatedTextField(recordPlanDate,{recordPlanDate=it.filter{c->c.isDigit()||c=='-'}.take(10)},modifier=Modifier.fillMaxWidth(),label={Text("Tarih YYYY-MM-DD")},singleLine=true)
                        Text("Bitiş saati başlangıçtan önceyse ertesi güne geçer. Saat değişimlerinde belirsiz veya geçersiz saat kabul edilmez.",color=HayTextMuted,fontSize=11.sp)
                    }
                    "EPG"->{
                        val available=if(guideFresh)guide.channelPrograms.filter{it.endMillis>System.currentTimeMillis()}.take(80)else emptyList()
                        if(!guideFresh)Text("EPG güncelliği doğrulanmadı; saat veya hemen kayıt seçin.",color=HayTextMuted,fontSize=11.sp)
                        if(available.isEmpty())Text("Bu kanalda kayıt planlanabilecek EPG programı yok.",color=HayTextMuted,fontSize=12.sp)
                        available.forEach{p->
                            val fmt=SimpleDateFormat("dd MMM HH:mm",Locale.getDefault())
                            HayPlayerKey(null,fmt.format(Date(p.startMillis))+" – "+fmt.format(Date(p.endMillis))+" • "+p.title,36.dp,Modifier.fillMaxWidth(),selected=recordPlanProgram==p){if(freshGuideNow()){recordPlanProgram=p;recordPlanError=""}}
                        }
                    }
                    else->{
                        Text("Süre seçmeden kayda başla",color=HayPurpleBright,fontWeight=FontWeight.Bold)
                        Text("Başlangıç: hemen. İstediğin anda durdur ve kaydet. Güvenlik sınırı 2 saat / 2048 MB.",color=HayTextMuted,fontSize=11.sp)
                        val autoStop=recordDuration!=HayTvRecordingStartPolicy.MANUAL_LIMIT_MINUTES
                        HayPlayerKey(null,if(autoStop)"Otomatik durdurma: Açık" else "Otomatik durdurma: Kapalı (isteğe bağlı)",36.dp,Modifier.fillMaxWidth(),selected=autoStop){
                            recordDuration=if(autoStop)HayTvRecordingStartPolicy.MANUAL_LIMIT_MINUTES else 30
                        }
                        if(autoStop)HayTvRecordingStartPolicy.durations.filter{it!=HayTvRecordingStartPolicy.MANUAL_LIMIT_MINUTES}.chunked(4).forEach{row->
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                                row.forEach{m->HayPlayerKey(null,"$m dk sonra durdur",32.dp,Modifier.weight(1f),selected=recordDuration==m){recordDuration=m}}
                            }
                        }
                    }
                }
                if(currentChannel?.kind=="episode"){
                    Text("Dizi: "+selectedSeries?.name.orEmpty(),color=HayTextMuted)
                    HayalGatedTextField(recordSeason,{recordSeason=it.take(20)},label={Text("Sezon")},singleLine=true,modifier=Modifier.fillMaxWidth())
                    HayalGatedTextField(recordEpisode,{recordEpisode=it.take(160)},label={Text("Bölüm adı / numarası")},singleLine=true,modifier=Modifier.fillMaxWidth())
                }
                HorizontalDivider(color=Color(0xFF405367))
                Text("2 · Kayıt hedefi",color=HayTvUtilityAccent,fontSize=14.sp,fontWeight=FontWeight.Bold)
                listOf(listOf("Cihaz","USB"),listOf("Bulut","Bulut klasörü"),listOf("Sunucu")).forEach{targets->
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                        targets.forEach{target->
                            HayPlayerKey(null,when(target){"Bulut"->"Google Drive";"Bulut klasörü"->"Diğer bulut servisleri";else->target},34.dp,Modifier.weight(1f),
                                selected=recordTargetMode==target,enabled=target !in setOf("Bulut klasörü","Sunucu")||canManageHayTvSources(context)){
                                if(webDavDraftTarget.isNotBlank()){HayTvWebDavRecording.forget(context,webDavDraftTarget);webDavDraftTarget=""}
                                recordTargetMode=target;recordTargetUri="";recordTargetError=""
                                if(target=="Bulut")recordingActions.chooseDrive() else if(target in setOf("USB","Bulut klasörü"))runCatching{recordingActions.pickTarget()}.onFailure{recordTargetError="Android klasör seçici açılamadı."}
                            }
                        }
                    }
                }
                if(recordTargetMode=="Sunucu"){
                    Text("HTTPS WebDAV • Nextcloud, NAS veya kendi sunucun",color=HayTextMuted,fontSize=12.sp)
                    if(recordTargetUri.startsWith(HayTvWebDavRecording.PREFIX)){
                        Text("Sunucu hedefi hazır. Kayıt tamamlanınca ayrı klasöre gönderilir ve dosyalar doğrulanır.",color=HayTextMuted,fontSize=11.sp)
                        HayPlayerKey(null,"Hedefi değiştir",34.dp,Modifier.fillMaxWidth()){HayTvWebDavRecording.forget(context,webDavDraftTarget);webDavDraftTarget="";recordTargetUri=""}
                    }else{
                        OutlinedTextField(webDavAddress,{webDavAddress=it.take(2048)},label={Text("HTTPS WebDAV klasör adresi")},singleLine=true,modifier=Modifier.fillMaxWidth())
                        OutlinedTextField(webDavUser,{webDavUser=it.take(256)},label={Text("Kullanıcı adı (isteğe bağlı)")},singleLine=true,modifier=Modifier.fillMaxWidth())
                        OutlinedTextField(webDavPassword,{webDavPassword=it.take(1024)},label={Text("Parola / uygulama parolası")},singleLine=true,visualTransformation=androidx.compose.ui.text.input.PasswordVisualTransformation(),modifier=Modifier.fillMaxWidth())
                        HayPlayerKey(null,"Sunucu hedefini Kaydet",36.dp,Modifier.fillMaxWidth(),enabled=canManageHayTvSources(context)&&HayTvWebDavRecording.endpoint(webDavAddress)!=null){
                            val result=runCatching{HayTvWebDavRecording.save(context,webDavAddress,webDavUser,webDavPassword)}
                            if(result.isSuccess){recordTargetUri=result.getOrThrow();webDavDraftTarget=recordTargetUri;webDavPassword="";webDavUser="";webDavAddress="";recordTargetError=""}
                            else recordTargetError="Sunucu hedefi kaydedilemedi. HTTPS adresini ve giriş bilgilerini kontrol et."
                        }
                        Text("Parola yalnızca bu cihazda şifreli saklanır. Sunucu bağlantısı kayıt aktarılırken doğrulanır; yerel kayıt silinmez.",color=HayTextMuted,fontSize=11.sp)
                    }
                }else if(recordTargetMode!="Cihaz"){
                    HayPlayerKey(Icons.Rounded.FolderOpen,if(recordTargetMode=="Bulut"){if(recordTargetUri.isBlank())"Google Drive hesabı seç" else "Google Drive hesabı seçildi • değiştir"}else if(recordTargetUri.isBlank())"Hedef klasör seç" else "Hedef klasör seçildi • değiştir",36.dp,Modifier.fillMaxWidth()){
                        if(recordTargetMode=="Bulut")recordingActions.chooseDrive() else runCatching{recordingActions.pickTarget()}.onFailure{recordTargetError="Android klasör seçici açılamadı."}
                    }
                    if(recordTargetMode=="Bulut"&&recordTargetUri.startsWith(HayTvDriveRecording.PREFIX))Text("Hesap: "+recordTargetUri.removePrefix(HayTvDriveRecording.PREFIX),fontSize=11.sp,color=HayTextMuted)
                    Text("Kayıt önce cihazda hazırlanır; bitince hedefe aktarılır. Google Drive doğrudan hesap bağlantısıdır. Diğer bulut servisleri, Android yazılabilir klasör sağlayıcısı sunuyorsa OneDrive, Dropbox veya ağ klasörlerini kullanır. Yerel kopya korunur.",fontSize=11.sp,color=HayTextMuted)
                }
                if(recordTargetError.isNotBlank())Text(recordTargetError,color=Color(0xFFFFA099),fontSize=11.sp)
                HorizontalDivider(color=Color(0xFF405367))
                Text("3 · Kayıt koşulları",color=HayTvUtilityAccent,fontSize=14.sp,fontWeight=FontWeight.Bold)
                if(recordPlanMode!="Hızlı")HayPlayerKey(null,if(backgroundRecordPlan)"Arka plan kaydı: Açık" else "Arka plan kaydı: Kapalı",36.dp,Modifier.fillMaxWidth(),selected=backgroundRecordPlan){backgroundRecordPlan=!backgroundRecordPlan}
                HayPlayerKey(null,if(scheduleRights)"Kayıt hakkım var ✓" else "Kayıt hakkım olduğunu onaylıyorum",36.dp,Modifier.fillMaxWidth(),selected=scheduleRights){scheduleRights=!scheduleRights}
                Text(if(HayTvRecordingStartPolicy.background(recordPlanMode,backgroundRecordPlan))"En fazla 20 plan, aynı anda 4 arka plan kaydı. Android uyku, ağ ve pil kısıtları başlangıcı geciktirebilir." else if(recordPlanMode=="Hızlı")"Kayıt hemen başlar; Player açık ve aynı içerik seçiliyken sürer." else "Seçilen saatte başlar; Player açık ve aynı içerik seçili olmalıdır.",fontSize=11.sp,color=HayTextMuted)
                Text("Yalnız kayıt izni bulunan şifresiz yayınlar. Kayıt başına sınır: 2 saat / 2048 MB.",fontSize=11.sp,color=HayTextMuted)
                Text(HayTvPlaybackPresentation.recordingCapacityLabel(context.filesDir.usableSpace),fontSize=11.sp,color=HayTextMuted)
                HayTvRecordingBudgetPanel(context)
                if (HayTvRecordings.directExtension(providerPlaybackUrl) != null)
                    Text("Doğrudan video dosyası, tamamen alınırsa kaydedilir; erken durdurulan veya eksik dosya saklanmaz.",fontSize=11.sp,color=HayTextMuted)
                if(recordPlanError.isNotBlank())Text(recordPlanError,color=Color(0xFFFFA099),fontSize=12.sp)
                HayTvForegroundRecordingPanel(localRecordTitle,recordScheduledAt,recordWallEnd,recordingActive,recordingPaused,recordingFinishing,
                    if(recordScheduledAt>0L)scheduleRemaining else recordingElapsed,{cancelForegroundPlan()},{toggleRecordingPause()},{finishRecording()})
                HayTvRecordingPlanPanel(recordPlans.take(20),false){plan->
                    val requested=HayTvScheduledRecording.cancel(context,plan.id,plan)
                    recordPlans=HayTvScheduledRecording.plans(context);scheduleStatus=HayTvScheduledRecording.status(context);requested
                }
            }
        },confirmButton={HayTvTextButton(onClick={
            val now=System.currentTimeMillis()
            if(recordPlanMode=="EPG"&&!freshGuideNow()){recordPlanError="EPG güncelliği doğrulanmadı. Saat veya hemen kayıt seçin.";return@HayTvTextButton}
            val requested=when(recordPlanMode){
                "EPG"->recordPlanProgram?.takeIf{freshGuideNow()&&it in guide.channelPrograms&&it.endMillis>now}?.let{HayTvRecordingPlanPolicy.Window(it.startMillis.coerceAtLeast(now),it.endMillis)}
                "Saat"->HayTvRecordingPlanPolicy.clockWindow(recordPlanDate,recordStartText,recordEndText)
                else->HayTvRecordingStartPolicy.quickEnd(now,recordDuration)?.let{HayTvRecordingPlanPolicy.Window(now,it)}
            }
            val window=HayTvRecordingPlanPolicy.validated(requested?.start,requested?.end,now)
            val actualStart=window?.start;val end=window?.end
            if(actualStart==null||end==null){recordPlanError=HayTvRecordingPlanPolicy.Rejection.TIME.label}
            else if(!scheduleRights){recordPlanError="Kayıt hakkını onaylamalısın."}
            else if(actualStart<=now+1000L&&!HayTvRecordingBudget.canStart(context)){recordPlanError="Kayıt için ayrılması gereken boş alan yetersiz."}
            else if(!canRecord||entryPlaybackKey in lockedChannelKeys||!mayPlaySelectedEntry){recordPlanError="Bu yayın kayıt için uygun değil."}
            else if(driveSelectionBusy){recordPlanError="Google hesap yetkilendirmesinin tamamlanmasını bekle."}
            else if(recordTargetMode in setOf("Sunucu","Bulut klasörü")&&!canManageHayTvSources(context)){recordPlanError="Bu hedef yalnızca ana kullanıcıya açık."}
            else if(recordTargetMode!="Cihaz"&&recordTargetUri.isBlank()){recordPlanError="Kayıt hedefini seç veya sunucu bilgilerini kaydet."}
            else if(currentChannel?.kind=="episode"&&(recordSeason.isBlank()||recordEpisode.isBlank())){recordPlanError="Sezon ve bölüm bilgisi gerekli."}
            else if(HayTvRecordingStartPolicy.background(recordPlanMode,backgroundRecordPlan)){
                val channel=currentChannel
                if(channel==null||localTimeshiftSource==null||localTimeshiftSource.type in setOf("stalker","stremio")||channel.sourceId in setOf("external-share","haycast-received","haytv-recording")||channel.sourceId.isBlank()){recordPlanError="Bu kaynak arka plan kaydı için uygun değil. Şimdi kaydet ve arka planı kapat seçeneğini kullan."}
                else if(HayTvScheduledRecording.schedule(context,channel.sourceId,channel.id,
                    if(recordPlanMode=="EPG")recordPlanProgram?.title?:channel.name else if(recordPlanMode=="Hızlı"&&guideFresh&&channel.kind=="live")guide.currentProgram?.title?:channel.name else channel.name,actualStart,end,
                    HayRecordingMeta(channel.kind,selectedSeries?.name.orEmpty(),recordSeason,recordEpisode,recordYear,recordDate,channel.name),channel.seriesId,recordTargetUri,recordTargetMode)){
                    scheduleStatus=HayTvScheduledRecording.status(context);recordPlans=HayTvScheduledRecording.plans(context)
                    webDavDraftTarget="";recordTargetUri="";recordPlanDialog=false;toolsDrawer=false;scheduleRights=false;recordPlanProgram=null
                    android.widget.Toast.makeText(context,"Arka plan kayıt planı Android işine gönderildi.",android.widget.Toast.LENGTH_LONG).show()
                }else recordPlanError=HayTvScheduledRecording.rejection(context,channel.sourceId,channel.id,actualStart,end)?.label
                    ?:"Plan oluşturulamadı; Android kayıt işi veya hedefi kontrol et."
            }
            else if(recordingActive||recordScheduledAt>0L){recordPlanError="Mevcut yerel kayıt devam ediyor. Ek kayıt için arka plan kaydını seç."}
            else if(canVodRecord&&actualStart>now+1000L){recordPlanError="Film/dizi zamanlı kaydı için arka plan seçeneği gerekli."}
            else{
                localRecordTitle=if(recordPlanMode=="EPG")recordPlanProgram?.title.orEmpty() else if(recordPlanMode=="Hızlı"&&guideFresh&&currentChannel?.kind=="live")guide.currentProgram?.title?:currentChannel?.name.orEmpty() else currentChannel?.name.orEmpty()
                recordingMeta=HayRecordingMeta(currentChannel?.kind.orEmpty(),selectedSeries?.name.orEmpty(),recordSeason,recordEpisode,recordYear,recordDate,currentChannel?.name.orEmpty())
                localRecordTarget=recordTargetUri
                webDavDraftTarget="";recordTargetUri=""
                recordPlanError="";recordPlanDialog=false;toolsDrawer=false;controlsVisible=true;scheduleRights=false;recordPlanProgram=null
                recordingLimit=((end-actualStart)/1000L).toInt()
                recordWallEnd=if(recordPlanMode=="Hızlı")0L else end
                if(recordPlanMode=="Hızlı"||actualStart<=now+1000L)beginRecording(recordingLimit)else{recordScheduledAt=actualStart;scheduleRemaining=((actualStart-now+999L)/1000L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()}
                recordFocusPulse++
            }
        }){Text(if(recordPlanMode=="Hızlı")"Şimdi başlat" else "Kaydı planla")}},dismissButton={HayTvTextButton(onClick={recordPlanDialog=false;recordPlanError="";scheduleRights=false;recordPlanProgram=null}){Text("Vazgeç")}})
        if (recordingsDialog&&sourceOwner) HayTvAlertDialog(utilitySurface=true,onDismissRequest = { recordingsDialog = false }, title = { Text("Kayıtlarım") }, text = {
            LaunchedEffect(recordings.size,recordingDelete){if(recordings.isNotEmpty()&&recordingDelete==null){withFrameNanos{};runCatching{recordListFocus.requestFocus()}}}
            LaunchedEffect(Unit){
                while(true){HayTvScheduledRecording.reconcile(context);val next=HayTvScheduledRecording.status(context);val plans=HayTvScheduledRecording.plans(context);if(next!=scheduleStatus||plans!=recordPlans){scheduleStatus=next;recordPlans=plans;recordingRevision++};driveUploadStatuses=recordings.associate{it.id to HayTvDriveRecording.status(context,it.id)};delay(2000L)}
            }
            LazyColumn(Modifier.heightIn(max = 360.dp).focusGroup(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                item {
                    Text("Planlı ve devam eden kayıtlar",color=HayTvUtilityAccent,fontSize=15.sp,fontWeight=FontWeight.Bold)
                    Text(scheduleStatus,fontSize=12.sp,color=HayTvUtilityMuted)
                    if(incompleteRecordings>0&&!recordingActive&&!recordingFinishing&&!HayTvScheduledRecording.active(context))Text("$incompleteRecordings tamamlanmamış yerel kayıt klasörü korunuyor; tamamlanmış kayıt olarak aktarılmıyor.",fontSize=11.sp,color=HayTextMuted)
                    HayTvForegroundRecordingPanel(localRecordTitle,recordScheduledAt,recordWallEnd,recordingActive,recordingPaused,recordingFinishing,
                        if(recordScheduledAt>0L)scheduleRemaining else recordingElapsed,{cancelForegroundPlan()},{toggleRecordingPause()},{finishRecording()})
                    HayTvRecordingRetentionPanel(recordingRetention,recordings,
                        setOfNotNull(currentChannel?.takeIf{it.sourceId=="haytv-recording"}?.id),
                        recordingActive||recordingFinishing||recordExportRunning||recordDeletionRunning||driveSelectionBusy||HayTvScheduledRecording.active(context),System.currentTimeMillis(),
                        onPolicy={next->if(canManageHayTvSources(context)&&next.valid()){
                            if(prefs.edit().putInt("record_retention_days_v1",next.days).putInt("record_retention_mib_v1",next.maximumMiB).commit())recordingRetention=next
                        }},onReview={record->if(canManageHayTvSources(context)&&!recordExportRunning&&!recordDeletionRunning)recordingDelete=record})
                    HayTvRecordingPlanPanel(recordPlans.take(25),true){plan->
                        val requested=HayTvScheduledRecording.cancel(context,plan.id,plan)
                        recordPlans=HayTvScheduledRecording.plans(context);scheduleStatus=HayTvScheduledRecording.status(context);requested
                    }
                }
                item { HorizontalDivider(color=Color(0xFF405367)); Text("Tamamlanan kayıtlar",color=HayTvUtilityAccent,fontSize=15.sp,fontWeight=FontWeight.Bold); Text("Kayıtları ZIP olarak yedekleyebilir veya Google Drive hesabına aktarabilirsin.",fontSize=11.sp);if(recordExportStatus.isNotBlank())Text(recordExportStatus,fontSize=11.sp);HayPlayerKey(Icons.Rounded.Storage,"Tüm kayıtları yedekle",36.dp,Modifier.fillMaxWidth(),enabled=recordings.isNotEmpty()&&!recordDeletionRunning&&!recordExportRunning){if(canManageHayTvSources(context)){recordExportIds=recordings.map{it.id}.toSet();recordingActions.export("HayalOS-kayitlar.zip")}} }
                if (recordings.isEmpty()) item { Text("Henüz tamamlanmış kayıt yok.") }
                itemsIndexed(recordings, key = { _,record -> record.id }) { index,record ->
                    if(index==0||recordings[index-1].meta.kind!=record.meta.kind||recordings[index-1].meta.series!=record.meta.series||recordings[index-1].meta.season!=record.meta.season)Text(when(record.meta.kind){"episode"->"Diziler / "+record.meta.series+" / Sezon "+record.meta.season;"movie"->"Filmler";else->"TV kayıtları"},color=HayPurpleBright,fontSize=12.sp,fontWeight=FontWeight.Bold)
                    val recordingEvidence=listOf(record.meta.quality,record.meta.completion).filter{it.isNotBlank()}.joinToString(" • ")
                    if(recordingEvidence.isNotBlank())Text(recordingEvidence,fontSize=10.sp,color=HayTextMuted,maxLines=2)
                    Row(Modifier.fillMaxWidth().focusGroup(),verticalAlignment = Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        HayPlayerKey(Icons.Rounded.PlayArrow,(if(record.meta.kind=="episode")record.meta.series+" • Sezon "+record.meta.season+" • "+record.meta.episode else record.title)+" • "+listOf(record.meta.year,record.meta.date).filter{it.isNotBlank()}.joinToString(" / ")+" • "+(record.bytes/1024/1024)+" MB",38.dp,Modifier.weight(1f).then(if(index==0)Modifier.focusRequester(recordListFocus)else Modifier)){
                            if(!canManageHayTvSources(context)||recordDeletionRunning)return@HayPlayerKey
                            val entry = IptvEntry(id = record.id, name = record.title, streamUrl = record.uri, group = "Kayıtlarım", kind = "movie", sourceId = "haytv-recording", versionLabel = if(record.uri.endsWith(".m3u8"))"HLS" else record.uri.substringAfterLast('.').uppercase())
                            allEntries = allEntries.filterNot { it.sourceId == "haytv-recording" && it.id == record.id } + entry
                            recordingsDialog = false; openEntry(entry)
                        }
                    }
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        HayPlayerKey(Icons.Rounded.Storage,"Yedekle",34.dp,Modifier.weight(1f),enabled=!recordDeletionRunning&&!recordExportRunning){if(canManageHayTvSources(context)){recordExportIds=setOf(record.id);recordingActions.export("HayalOS-"+record.id+".zip")}}
                        HayPlayerKey(Icons.Rounded.Delete,"Sil",34.dp,Modifier.weight(1f),enabled=!recordDeletionRunning&&!recordExportRunning&&!recordingActive&&!recordingFinishing){if(canManageHayTvSources(context))recordingDelete=record}
                    }
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        HayPlayerKey(Icons.Rounded.Storage,"Drive’a aktar",32.dp,Modifier.weight(1f),enabled=!driveSelectionBusy&&!recordDeletionRunning&&!recordExportRunning){if(canManageHayTvSources(context))recordingActions.chooseDrive(record.id)}
                        HayPlayerKey(Icons.Rounded.FolderOpen,"Klasöre aktar",32.dp,Modifier.weight(1f),enabled=!driveSelectionBusy&&!recordDeletionRunning&&!recordExportRunning){if(canManageHayTvSources(context))recordingActions.chooseFolder(record.id)}
                    }
                    if(HayTvDriveRecording.pendingTarget(context,record.id)!=null){
                        HayPlayerKey(null,"Son hedefe yeniden dene",32.dp,Modifier.fillMaxWidth(),enabled=!driveSelectionBusy&&!recordDeletionRunning&&!recordExportRunning){recordingActions.retryTarget(record.id)}
                    }
                    if(!driveUploadStatuses[record.id].isNullOrBlank())Text(driveUploadStatuses[record.id].orEmpty(),fontSize=11.sp,color=HayTvUtilityMuted,modifier=Modifier.fillMaxWidth())
                    HorizontalDivider(color=Color(0xFF405367),modifier=Modifier.padding(vertical=5.dp))
                }
            }
        }, confirmButton = { HayTvTextButton(onClick = { recordingsDialog = false }) { Text("Kapat") } })
        recordingDelete?.takeIf{sourceOwner}?.let { record -> HayTvAlertDialog(utilitySurface=true,onDismissRequest = { recordingDelete = null }, title = { Text("Kayıt silinsin mi?") }, text = { Text(record.title) }, confirmButton = {
            LaunchedEffect(record.id){withFrameNanos{};runCatching{recordDeleteFocus.requestFocus()}}
            HayTvTextButton(modifier=Modifier.focusRequester(recordDeleteFocus),enabled=!recordDeletionRunning&&!recordExportRunning,onClick = {
                recordingDelete=null
                if(!canManageHayTvSources(context)||recordDeletionRunning||recordExportRunning||recordingActive||recordingFinishing||driveSelectionBusy)return@HayTvTextButton
                recordDeletionRunning=true
                scope.launch{
                    try{
                        val safe=withContext(Dispatchers.IO){
                            canManageHayTvSources(context)&&!HayTvScheduledRecording.active(context)&&
                                HayTvRecordings.list(context).singleOrNull{it.id==record.id}==record&&
                                runCatching{androidx.work.WorkManager.getInstance(context).getWorkInfosForUniqueWork("haytv-drive-"+record.id)
                                    .get(5,java.util.concurrent.TimeUnit.SECONDS).all{it.state.isFinished}}.getOrDefault(false)
                        }
                        if(!safe||!canManageHayTvSources(context)||recordExportRunning||recordingActive||recordingFinishing||driveSelectionBusy){
                            android.widget.Toast.makeText(context,"Kayıt değişti veya aktarım sürüyor. Silme yapılmadı.",android.widget.Toast.LENGTH_SHORT).show();return@launch
                        }
                        if(currentChannel?.sourceId=="haytv-recording"&&currentChannel?.id==record.id){playbackRequested=false;player.stop();player.clearMediaItems();channels=emptyList();channelIndex=-1;activeSourceId=""}
                        val removed=withContext(Dispatchers.IO){canManageHayTvSources(context)&&HayTvRecordings.list(context).singleOrNull{it.id==record.id}==record&&HayTvRecordings.delete(context,record.id)}
                        if(removed){allEntries=allEntries.filterNot{it.sourceId=="haytv-recording"&&it.id==record.id};recordings=recordings.filterNot{it.id==record.id};recordingRevision++}
                        else android.widget.Toast.makeText(context,"Kayıt silinemedi.",android.widget.Toast.LENGTH_SHORT).show()
                    }finally{recordDeletionRunning=false}
                }
            }) { Text("Sil") }
        }, dismissButton = { HayTvTextButton(onClick = { recordingDelete = null }) { Text("Vazgeç") } }) }
        if(quickZapDialog){
            val zapItems=remember(allEntries,recentEntryKeys,favorites,favoriteOrderKeys,sources,lockedChannelKeys,familyState){
                val eligible=allEntries.filter{entry->
                    entry.kind in setOf("live","radio")&&entry.streamUrl.isNotBlank()&&!isEntryLocked(entry)&&familyAllowed(entry)&&
                        sourceById[entry.sourceId]?.let{source->source.id !in HAYALOS_BUILTIN_IPTV_SOURCES.map{it.id}||HayTvSourceConsent.builtInAllowed(context,source)}==true&&
                        groupVisible(entry,if(hayIsRadioEntry(entry))"radio" else "live",false)
                }
                val favoriteKeys=HayTvGuidePolicy.orderFavoriteKeys(eligible.filter{IptvVault.isFavorite(favorites,it.id,it.sourceId)}.map{it.sourceId+"|"+it.id},favoriteOrderKeys)
                HayTvQuickControlPolicy.zap(eligible,recentEntryKeys,favoriteKeys)
            }
            HayTvAlertDialog(onDismissRequest={quickZapDialog=false},title={Text("Hızlı zap")},text={
                HayTvQuickZapContent(zapItems,currentChannel,sources.associate{it.id to it.name},::logoFor){item->
                    val fresh=allEntries.singleOrNull{it.sourceId==item.sourceId&&it.id==item.id&&it.kind==item.kind}
                    val source=sources.firstOrNull{it.id==item.sourceId}
                    if(fresh==item&&source!=null&&!isEntryLocked(item)&&familyAllowedFresh(item)&&
                        (source.id !in HAYALOS_BUILTIN_IPTV_SOURCES.map{it.id}||HayTvSourceConsent.builtInAllowed(context,source))){
                        quickZapDialog=false;openEntry(item)
                    }else playbackError="Yayın, kaynak veya erişim değişti."
                }
            },confirmButton={HayTvTextButton(onClick={quickZapDialog=false}){Text("Kapat")}})
        }
        if (favoriteMosaicDialog) {
            val candidates = allEntries.filter { entry ->
                entry.kind in setOf("live", "radio") && entry.streamUrl.isNotBlank() && !isEntryLocked(entry) && familyAllowed(entry) &&
                    IptvVault.isFavorite(favorites, entry.id, entry.sourceId) &&
                    sources.firstOrNull { it.id == entry.sourceId }?.let { source ->
                        HAYALOS_BUILTIN_IPTV_SOURCES.none { it.id == source.id } || HayTvSourceConsent.builtInAllowed(context, source)
                    } == true
            }.sortedBy { it.name.lowercase(Locale("tr", "TR")) }
            val byKey = candidates.associateBy { it.sourceId + "|" + it.id }
            val ordered = HayTvGuidePolicy.orderFavoriteKeys(candidates.map { it.sourceId + "|" + it.id }, favoriteOrderKeys).mapNotNull(byKey::get)
            HayTvFavoriteMosaic(ordered, currentChannel, onSelect = { entry -> favoriteMosaicDialog = false; openEntry(entry) },
                onDismiss = { favoriteMosaicDialog = false })
        }
        if (epgReminderListDialog && favoriteProfile == HayalProfile.MAIN)
            HayTvReminderListDialog(onDismiss = { epgReminderListDialog = false })
        epgReminderSelection?.takeIf { favoriteProfile == HayalProfile.MAIN&&guideFresh&&canManageHayTvSources(context) }?.let { (entry, program) ->
            HayTvReminderEditDialog(entry,program,onDismiss={epgReminderSelection=null},onSaved={
                epgReminderSelection=null
                android.widget.Toast.makeText(context,"Program hatırlatıcısı planlandı.",android.widget.Toast.LENGTH_LONG).show()
            },stillFresh={
                freshGuideNow()&&canManageHayTvSources(context)&&!isEntryLocked(entry)&&familyAllowedFresh(entry)&&
                    program.startMillis>System.currentTimeMillis()&&hayEpgChannelMatches(program,entry)&&
                    allEntries.singleOrNull{it.sourceId==entry.sourceId&&it.id==entry.id}==entry&&
                    (currentChannel==entry&&program in guide.channelPrograms||guide.fullGuideEntries.any{(channel,schedule)->channel==entry&&program in schedule})
            })
        }
        if (fullGuideDialog) HayTvAlertDialog(
            onDismissRequest = { fullGuideDialog = false }, title = { Text("Tüm kanal programları") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HayTvTextButton(enabled = guideDayOffset > -7, onClick = { guideDayOffset = (guideDayOffset - 1).coerceAtLeast(-7) }) { Text("‹") }
                    Text(SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(guide.guideDayStart)), modifier = Modifier.weight(1f))
                    HayTvTextButton(enabled = guideDayOffset < 7, onClick = { guideDayOffset = (guideDayOffset + 1).coerceAtMost(7) }) { Text("›") }
                }
                HayalGatedTextField(value = fullGuideSearch, onValueChange = { fullGuideSearch = it.take(100) }, label = { Text("Kanal / program ara") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if(favoriteProfile==HayalProfile.MAIN){
                    HayTvEpgCoveragePanel(guideSource?.id.orEmpty(),allEntries,programs,lockedChannelKeys,epgLoading,epgError.isNotBlank(),guideMappings.keys,reportMessage=guideReportMessage)
                    if(guideSource?.let(HayTvEpgFallbackConsent::eligible)==true)HayTvEpgFallbackConsentRow(fallbackEnabled,fallbackFeedback,::changeEpgFallback)
                }else Text(guideReportMessage,fontSize=11.sp,color=HayTextMuted)
                HayTvGuideStatusBar(guideStatusFilter, "full") { guideStatusFilter = it }
                HayTvGuideGenreBar(guideGenre, guide.fullGenres, "full") { guideGenre = it }
                HayTvTextButton(onClick = { guideDayOffset = 0; guideSearch = ""; fullGuideSearch = ""; guideGenre = ""; guideStatusFilter = HayTvGuideStatus.ALL }) { Text("Bugün · Filtreleri temizle") }
                if (guide.fullGuideEntries.isEmpty()) {
                    Text(if (epgLoading) "Program rehberi yükleniyor…" else epgError.ifBlank { "Bu tarih ve filtrede eşleşen program yok." })
                    if (!epgLoading && guideSource != null && (epgError.isNotBlank() || (fullGuideSearch.isBlank() && guideGenre.isBlank() && guideStatusFilter == HayTvGuideStatus.ALL))) {
                        HayTvTextButton(onClick = { guideSource?.let { epgCache.remove(it) }; epgRefreshSignal += 1 }) { Text("EPG'yi yenile") }
                    }
                }
                else Text("${guide.fullGuideEntries.size} kanal • ${guide.fullGuideEntries.sumOf { it.second.size }} program", color = HayTextMuted, fontSize = 11.sp)
                LazyColumn(Modifier.heightIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    items(guide.fullGuideEntries) { (entry, schedule) ->
                        Column(Modifier.fillMaxWidth()) {
                            HayTvTextButton(onClick = { fullGuideDialog = false; epgDialog = true; openEntry(entry) }) { Text(entry.name, fontWeight = FontWeight.Bold) }
                            schedule.forEach { program ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(program.startMillis)) + "  " + program.title + program.category.trim().take(40).let { if (it.isBlank()) "" else " • $it" }, color = HayTextMuted, fontSize = 11.sp, modifier = Modifier.weight(1f).padding(start = 10.dp, bottom = 3.dp))
                                    if (favoriteProfile == HayalProfile.MAIN && guideFresh && !isEntryLocked(entry) &&
                                        program.startMillis > guide.guideNow && hayEpgChannelMatches(program, entry)) {
                                        HayTvTextButton(onClick = {
                                            if(freshGuideNow()&&canManageHayTvSources(context)&&!isEntryLocked(entry)){fullGuideDialog=false;epgReminderSelection=entry to program}
                                        }) { Text("Hatırlat", fontSize = 11.sp) }
                                    }
                                }
                            }
                        }
                    }
                }
            } }, confirmButton = { HayTvTextButton(onClick = { fullGuideDialog = false }) { Text("Kapat") } }
        )
        if (playbackStatsDialog) HayTvAlertDialog(onDismissRequest = { playbackStatsDialog = false }, title = { Text("Yayın istatistikleri") }, text = {
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
                Text(playbackStats)
                if (favoriteProfile == HayalProfile.MAIN) {
                    val savedSync = remember(currentChannel?.sourceId, currentChannel?.id, playbackStatsDialog) {
                        HayTvSyncOffsetStore.read(context, currentChannel?.sourceId.orEmpty(), currentChannel?.id.orEmpty())
                    }
                    if (savedSync.subtitleMs != 0 || savedSync.audioMs != 0) {
                        Text(
                            "Kayıtlı zamanlama kalibrasyonu • Altyazı: ${HayTvSyncOffsetPolicy.format(savedSync.subtitleMs)} • Ses: ${HayTvSyncOffsetPolicy.format(savedSync.audioMs)}",
                            fontSize = 12.sp
                        )
                    }
                }
                HayTvNativeDiagnosticExportPanel(nativeDiagnosticSnapshot){tag->
                    mayPlaySelectedEntry&&visiblePlaybackUrl.isNotBlank()&&canManageHayTvSources(context)&&frameTracker.owns(tag)&&
                        player.currentMediaItem?.localConfiguration?.tag===tag&&player.currentMediaItem?.mediaId==entryPlaybackKey
                }
            }
        }, confirmButton = { HayTvTextButton(onClick = { playbackStatsDialog = false }) { Text("Kapat") } })
        if (categoryDialog) HayTvAlertDialog(
            onDismissRequest = { categoryDialog = false },
            title = { Text(if (selectedSeries != null) "Sezon seç" else "Kategori bul ve seç") },
            text = {
                val categoryResults = remember(visibleCategoryItems, categorySearchText) {
                    val byKey = visibleCategoryItems.associateBy { it.filterKey }
                    HayTvCategorySearch.keys(visibleCategoryItems.map { it.filterKey to it.title }, categorySearchText)
                        .mapNotNull(byKey::get)
                }
                Column(Modifier.testTag("hayplayer-category-search-dialog"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if(mediaMode=="radio")HayTvRadioFacetPanel(radioMetadata.values.toList(),radioCountryFilter,radioGenreFilter,
                        changeCountry={radioCountryFilter=it;category="Tümü";categorySearchText="";browseChannelIndex=0},
                        changeTag={radioGenreFilter=it;category="Tümü";categorySearchText="";browseChannelIndex=0})
                    HayalGatedTextField(value = categorySearchText, onValueChange = { categorySearchText = it.take(100) },
                        modifier = Modifier.fillMaxWidth().testTag("hayplayer-category-search-input"),
                        label = { Text("Kategori veya sezon adı") }, singleLine = true)
                    Text("${categoryResults.size} / ${visibleCategoryItems.size} kategori • Bir kategori seçince içerik araması temizlenir.",
                        color = playerPanelMuted(), fontSize = 11.sp)
                    if (categoryResults.isEmpty()) Text("Aramana uygun kategori yok.", color = playerPanelMuted(), fontSize = 12.sp)
                    else LazyColumn(Modifier.fillMaxWidth().heightIn(max = if(mediaMode=="radio")160.dp else 270.dp).testTag("hayplayer-category-search-results"),
                        verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        items(categoryResults, key = { it.filterKey }) { item ->
                            HayTvTextButton(onClick = {
                                chooseCatalogCategory(item.filterKey); categoryDialog = false; searchText = ""
                                browseChannelIndex = 0; browseFocusSignal += 1
                            }, modifier = Modifier.fillMaxWidth().testTag("hayplayer-category-search-select_${item.filterKey}")) {
                                Text((if (category == item.filterKey) "✓  " else "") + item.title + " • " + item.count)
                            }
                        }
                    }
                }
            }, dismissButton = { HayTvTextButton(onClick = { categorySearchText = "" }) { Text("Temizle") } },
            confirmButton = { HayTvTextButton(onClick = { categoryDialog = false }) { Text("Kapat") } }
        )
        var contextualPlayerVoice by remember { mutableStateOf(false) }
        if (searchDialog) HayTvAlertDialog(
            onDismissRequest = { searchDialog = false }, containerColor = HayPanel,
            title = { Text(when (mediaMode) { "live" -> "Kanal ara"; "radio" -> "Radyo ara"; "movie" -> "Film ara"; else -> if (selectedSeries == null) "Dizi ara" else "Bölüm ara" }, color = Color.White) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HayalGatedTextField(value = searchText, onValueChange = { searchText = it.take(100) }, modifier = Modifier.fillMaxWidth(),
                    label = { Text(when (mediaMode) { "movie", "series" -> if (selectedSeries == null) "Ad, tür, yıl, oyuncu" else "Ad, sezon, bölüm"; "radio" -> "İstasyon, tür, ülke"; else -> "Kanal adı, kategori" }) }, singleLine = true)
                HayTvTextButton(onClick={contextualPlayerVoice=true},
                    modifier=Modifier.fillMaxWidth().testTag("hayplayer-contextual-voice")) { Text("Mikrofonla ara") }
                Text(if (searchText.isNotBlank() && shownChannels.isEmpty()) "Aramana uygun içerik bulunamadı." else "${shownChannels.size} içerik • $category", color = playerPanelMuted(), fontSize = 12.sp)
                if(mediaMode=="radio"&&(radioCountryFilter!=null||radioGenreFilter!=null)){
                    Text("Ülke / tür filtresi etkin",color=playerPanelMuted(),fontSize=11.sp)
                    HayTvTextButton(onClick={radioCountryFilter=null;radioGenreFilter=null;category="Tümü"}){Text("Radyo filtrelerini temizle")}
                }
                HayTvTextButton(onClick = { searchDialog = false; categorySearchText = ""; categoryDialog = true },
                    modifier = Modifier.fillMaxWidth().testTag("hayplayer-open-category-search")) {
                    Text(if (selectedSeries != null) "Sezon bul ve seç" else "Kategori bul ve seç")
                }
            } },
            dismissButton = { HayTvTextButton(onClick = { searchText = "" }) { Text("Temizle") } },
            confirmButton = { HayTvTextButton(onClick = { searchDialog = false }) { Text("Tamam") } }
        )
        if(contextualPlayerVoice&&searchDialog) ContextualVoiceDialog(ContextualVoicePolicy.Area.PLAYER,
            onClose={contextualPlayerVoice=false},onConfirm={command->
                if(HayalSections.enabled(context,"player")){
                    searchText=command.query;browseChannelIndex=0;browseFocusSignal+=1
                }
            })
        LaunchedEffect(searchDialog){if(!searchDialog)contextualPlayerVoice=false}
        if (epgDialog && mediaMode == "live") {
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier.fillMaxSize()
                        .background(Color.Black.copy(alpha = .08f))
                        .focusProperties { canFocus = false }
                        .clickable { epgDialog = false }
                )
                Column(
                    Modifier.align(if(epgPlacement.left)Alignment.CenterStart else Alignment.CenterEnd)
                        .padding(horizontal=playerSafeInsetX,vertical=playerSafeInsetY).fillMaxHeight()
                        .width(drawerWidth(if (wide) (playerMaxWidth * .30f).coerceIn(215.dp, 340.dp) else minOf(playerMaxWidth * .74f, 255.dp),epgPlacement))
                        .padding(top = 5.dp, bottom = 5.dp)
                        .clip(epgCorners)
                        .background(if (LocalApprovedPlayerLayout.current == HayTvApprovedPlayerLayout.IVORY)
                            Brush.verticalGradient(listOf(Color(0xEC243141), Color(0xED111B28))) else hayPlayerGlassBrush())
                        .border(1.dp, Color(0x667E94A8), epgCorners)
                        .padding(horizontal = 9.dp, vertical = 7.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("YAYIN AKIŞI", color = Color.White, fontSize = if (wide) 12.sp else 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                            Text(currentChannel?.name ?: "Kanal seçilmedi", color = HayPlayerGold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        HayPlayerKey(Icons.Rounded.Close, "", 27.dp, Modifier.focusRequester(epgCloseFocusRequester), description = "EPG kapat") { epgDialog = false }
                    }
                    val upcomingPrograms = guide.selectedDayPrograms
                    LazyColumn(Modifier.weight(1f).fillMaxWidth().focusGroup(),
                        verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Divider(color = Color.White.copy(.16f))
                    Spacer(Modifier.height(4.dp))
                    if (guide.currentProgram != null) {
                        Text("ŞİMDİ YAYINDA", color = Color(0xFF75DDBA), fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = .8.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(guide.currentProgram.title, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(guide.currentProgram.startMillis))} – ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(guide.currentProgram.endMillis))}",
                            color = HayTextMuted, fontSize = 10.sp
                        )
                        val progress = ((guide.guideNow - guide.currentProgram.startMillis).toDouble() / (guide.currentProgram.endMillis - guide.currentProgram.startMillis).coerceAtLeast(1L)).toFloat().coerceIn(0f, 1f)
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(3.dp), color = HayPlayerGold)
                    } else {
                        Text("Şu anda yayın bilgisi yok.", color = HayTextMuted, fontSize = 11.sp)
                    }
                    if (guide.nextProgram != null) {
                        Spacer(Modifier.height(4.dp))
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(.06f)).padding(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.SkipNext, null, tint = HayPlayerGold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text("SIRADAKİ", color = HayPlayerGold, fontSize = 8.sp, fontWeight = FontWeight.Black)
                                Text(guide.nextProgram.title, color = Color.White, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Divider(color = Color.White.copy(.12f))
                    Spacer(Modifier.height(4.dp))
                    Text("PROGRAM AKIŞI", color = HayTextMuted, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = .8.sp)
                    Spacer(Modifier.height(3.dp))
                    archiveSelection?.let{archive->HayTvArchiveTimelinePanel(archiveTimelineScope,archive.second,position,duration,
                        player.isCurrentMediaItemSeekable&&player.currentMediaItem?.mediaId==entryPlaybackKey,{seekArchive(it)},{archiveSelection=null})}
                    if (canCorrectEpg) HayTvEpgCorrectionBar(currentEpgOffset, setEpgOffset)
                    if(editableGuideTarget!=null&&guideSource!=null)
                        HayTvEpgManualMappingEditor(manualGuide.sourceScope,editableGuideTarget,
                            manualGuide.saved[editableGuideTarget],manualGuide.save)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HayPlayerKey(Icons.Rounded.ChevronLeft, "", 25.dp, enabled = guideDayOffset > -7, description = "Önceki gün") { guideDayOffset = (guideDayOffset - 1).coerceAtLeast(-7) }
                        Text(SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(guide.guideDayStart)), color = Color.White, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        HayPlayerKey(Icons.Rounded.ChevronRight, "", 25.dp, enabled = guideDayOffset < 7, description = "Sonraki gün") { guideDayOffset = (guideDayOffset + 1).coerceAtMost(7) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HayPlayerKey(null, "Bugün", 25.dp) { guideDayOffset = 0; guideSearch = ""; guideStatusFilter = HayTvGuideStatus.ALL; guideGenre = ""; fullGuideSearch = "" }
                        HayPlayerKey(null, "Tüm kanallar", 25.dp) { fullGuideDialog = true }
                        if (favoriteProfile == HayalProfile.MAIN)
                            HayPlayerKey(Icons.Rounded.Notifications, "", 25.dp, description = "Hatırlatıcılar") { epgReminderListDialog = true }
                    }
                    if(favoriteProfile==HayalProfile.MAIN){
                        HayTvEpgCoveragePanel(guideSource?.id.orEmpty(),allEntries,programs,lockedChannelKeys,epgLoading,epgError.isNotBlank(),guideMappings.keys,reportMessage=guideReportMessage)
                        if(guideSource?.let(HayTvEpgFallbackConsent::eligible)==true)HayTvEpgFallbackConsentRow(fallbackEnabled,fallbackFeedback,::changeEpgFallback)
                    }else Text(guideReportMessage,fontSize=11.sp,color=HayTextMuted)
                    HayTvGuideStatusBar(guideStatusFilter, "single") { guideStatusFilter = it }
                    HayTvGuideGenreBar(guideGenre, guide.singleGenres, "single") { guideGenre = it }
                    HayalGatedTextField(value = guideSearch, onValueChange = { guideSearch = it.take(100) }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Program ara", fontSize = 10.sp) })

                            }
                        }
                    if (upcomingPrograms.isEmpty()) item {
                        Text(if (epgLoading) "Program rehberi yükleniyor…" else epgError.ifBlank { if (guideSearch.isNotBlank() || guideGenre.isNotBlank() || guideStatusFilter != HayTvGuideStatus.ALL) "Bu tarih ve filtrede eşleşen program yok." else "Bu kanal için EPG programı bulunamadı." }, color = HayTextMuted, fontSize = 11.sp)
                        if (!epgLoading && (epgError.isNotBlank() || (guideSearch.isBlank() && guideGenre.isBlank() && guideStatusFilter == HayTvGuideStatus.ALL))) HayTvTextButton(onClick = { guideSource?.let { epgCache.remove(it) }; epgRefreshSignal += 1 }) { Text("EPG'yi yenile") }
                    } else {

                            items(upcomingPrograms) { program ->
                                val archiveUrl = currentChannel?.takeIf{historyProfile!="CHILD"||familyState.allowUnknown}?.let { hayTvArchiveUrl(it, program, guide.guideNow, guideSource) }
                                var programFocused by remember(program.channelId, program.startMillis) { mutableStateOf(false) }
                                Row(
                                    Modifier.fillMaxWidth()
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(
                                            when {
                                                programFocused -> Color(0x556A573B)
                                                program == guide.currentProgram -> Color(0x222FBD91)
                                                else -> Color.Transparent
                                            }
                                        )
                                        .border(
                                            if (programFocused) 1.dp else 0.dp,
                                            if (programFocused) Color.White else Color.Transparent,
                                            RoundedCornerShape(9.dp)
                                        )
                                        .onFocusChanged { programFocused = it.isFocused }
                                        .then(if (archiveUrl != null) Modifier.clickable { recordingActive = false; localTimeshiftEnabled = false; localTimeshiftUrl = null; archiveSelection = archiveUrl to program.title; epgDialog = false; controlsVisible = false } else if(guideFresh&&program.endMillis>System.currentTimeMillis()&&canLocalTimeshift&&canRecord)Modifier.clickable {if(freshGuideNow()){recordPlanProgram=program;recordPlanMode="EPG";recordPlanError="";scheduleRights=false;recordTargetMode="Cihaz";recordTargetUri="";epgDialog=false;recordPlanDialog=true}}else Modifier.focusable())
                                        .padding(horizontal = 5.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(program.startMillis)),
                                        color = if (program == guide.currentProgram) Color(0xFF75DDBA) else HayPlayerGold,
                                        fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                        modifier = Modifier.width(36.dp)
                                    )
                                    Box(
                                        Modifier.width(2.dp).height(19.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(if (program == guide.currentProgram) Color(0xFF75DDBA) else Color.White.copy(.14f))
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        program.title + program.category.trim().take(40).let { if (it.isBlank()) "" else " • $it" } + if (archiveUrl != null) " • Arşiv" else if(program.endMillis>System.currentTimeMillis()&&canLocalTimeshift)" • Kayıt planla" else "",
                                        color = if (program == guide.currentProgram) Color.White else HayTextMuted,
                                        fontSize = 11.sp, fontWeight = if (program == guide.currentProgram) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    val reminderEntry = currentChannel
                                    if (favoriteProfile == HayalProfile.MAIN && guideFresh && reminderEntry != null && !isEntryLocked(reminderEntry) &&
                                        program.startMillis > guide.guideNow && hayEpgChannelMatches(program, reminderEntry)) {
                                        HayTvIconButton(onClick = { if(freshGuideNow()&&canManageHayTvSources(context)&&!isEntryLocked(reminderEntry))epgReminderSelection = reminderEntry to program }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Rounded.Notifications, contentDescription = "Programı hatırlat: " + program.title, tint = HayPlayerGold, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                    }
                    }
                }
            }
        }

        }

        HayTvUiSection {
        if (controlsVisible && toolsDrawer) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .40f)).focusProperties { canFocus = false }.clickable { toolsDrawer = false })
                Column(Modifier.align(if(toolsPlacement.left)Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal=playerSafeInsetX,vertical=playerSafeInsetY).fillMaxHeight().width(drawerWidth(minOf(playerMaxWidth * .86f, if (wide) 410.dp else 345.dp),toolsPlacement))
                    .padding(7.dp).shadow(9.dp, RoundedCornerShape(13.dp)).clip(RoundedCornerShape(13.dp))
                    .background(if (LocalApprovedPlayerLayout.current == HayTvApprovedPlayerLayout.IVORY)
                        Brush.verticalGradient(listOf(Color(0xF5233345), Color(0xFA111B28))) else hayPlayerPanelBrush())
                    .border(1.dp, Color(0xFF64788D), RoundedCornerShape(13.dp)).padding(10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("Player araçları", modifier = Modifier.weight(1f), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        HayPlayerKey(Icons.Rounded.Close, "", 32.dp, Modifier.focusRequester(toolsFirstFocusRequester), description = "Kapat") { toolsDrawer = false }
                    }
                    Spacer(Modifier.height(8.dp))
                    HayTvQuickControlPanel(quickControls,mediaMode,player.isCurrentMediaItemSeekable&&duration>0L,mayPlaySelectedEntry&&hasPlayableContent,playerControlsLocked||controlPreview!=null){
                        if(controlPreview==null){toolsDrawer=false;dispatchRemoteAction(it)}
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).focusGroup(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf("Görüntü", "Yayın", "Kütüphane", "Sistem").forEachIndexed { index, title ->
                            HayPlayerKey(null, title, 30.dp, selected = adaptiveToolsTab == index) { adaptiveToolsTab = index }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    key(adaptiveToolsTab) {
                        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            val actions = mutableListOf<Triple<ImageVector, String, () -> Unit>>()
                            fun ToolAction(icon: ImageVector, title: String, subtitle: String = "", action: () -> Unit) {
                                actions.add(Triple(icon, title, action))
                            }
                            when (adaptiveToolsTab) {
                                0 -> {
                                    val visualTools = listOf<Triple<ImageVector, String, () -> Unit>>(
                                        Triple(Icons.Rounded.Star, if (currentChannel?.let { IptvVault.isFavorite(favorites, it.id, it.sourceId) } == true) "Favoriden çıkar" else "Favoriye ekle", { dispatchRemoteAction("favorite_toggle"); Unit }),
                                        Triple(Icons.Rounded.Tv, "Ekran oranı", { cycleAspectMode() }),
                                        Triple(Icons.Rounded.ClosedCaption, "Altyazı", { openTrackPicker(C.TRACK_TYPE_TEXT, "Altyazı") }),
                                        Triple(Icons.Rounded.Audiotrack, "Ses dili", { openTrackPicker(C.TRACK_TYPE_AUDIO, "Ses dili") }),
                                        Triple(Icons.Rounded.HighQuality, "Kalite", { openTrackPicker(C.TRACK_TYPE_VIDEO, "Görüntü kalitesi") }),
                                        Triple(Icons.Rounded.Speed, "${playbackSpeed}x Hız", { dispatchRemoteAction("speed"); Unit }),
                                        Triple(Icons.Rounded.PictureInPictureAlt, "Mini ekran", { dispatchRemoteAction("pip"); Unit }),
                                        Triple(Icons.Rounded.GridView, "Çoklu ekran", {
                                            val liveEntries = allEntries.filter { it.kind == "live" && !hayIsRadioEntry(it) && it.streamUrl.isNotBlank() && !isEntryLocked(it) }
                                            if (sourceOwner&&liveEntries.size >= 2) { resumeAfterMultiView = activePlayerIsPlaying(); pauseActivePlayer(); multiViewDialog = true }
                                            else playbackError = "Çoklu ekran için en az iki kilitsiz canlı kanal gerekli."
                                        }),
                                        Triple(if (playerControlsLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock, if (playerControlsLocked) "Kilidi aç" else "Kontrol kilidi", { dispatchRemoteAction("lock_controls"); Unit })
                                    )
                                    visualTools.chunked(3).forEach { row ->
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                            row.forEach { (icon, label, action) ->
                                                HayPlayerToolTile(icon, label, "", Modifier.weight(1f), enabled = !playerControlsLocked || label == "Kilidi aç") {
                                                    if (label == "Kilidi aç" || label == "Kontrol kilidi" || label.contains("Hız") || label == "Ekran oranı" || label.startsWith("Favori")) action()
                                                    else { toolsDrawer = false; action() }
                                                }
                                            }
                                        }
                                    }
                                }
                                1 -> if (playerControlsLocked) Text("Önce kontrol kilidini açın.", color = HayTextMuted) else {
                        if (needsPortalResolution) {
                            ToolAction(Icons.Rounded.Refresh, "Portal yayınını yenile", "Yetkili sağlayıcıdan yeni yayın bağlantısı al") { portalAutoRefreshed = false; portalResolutionAttempt += 1 }
                        }
                        if ((canRecord && entryPlaybackKey !in lockedChannelKeys) || recordingActive) {
                            ToolAction(Icons.Rounded.FiberManualRecord, if (recordingActive) "Kayıt kontrolleri" else "Yayını kaydet", "İzinli şifresiz HLS • 2 saat / 2 GB") {
                                if(!recordingActive){scheduleRights=false;recordPlanMode="Hızlı";recordTargetMode="Cihaz";recordTargetUri="";recordPlanDialog=true}
                                toolsDrawer=false;controlsVisible=true;recordFocusPulse++
                            }
                            if(canRecord)ToolAction(Icons.Rounded.Schedule,"Zamanlı / EPG kaydı","Başlangıç, bitiş ve hedef klasörü"){recordPlanMode="Saat";scheduleRights=false;recordTargetMode="Cihaz";recordTargetUri="";recordPlanDialog=true}
                            if(recordScheduledAt>0L)ToolAction(Icons.Rounded.Close,"Planlanan kaydı iptal et"){cancelForegroundPlan()}
                        }
                        if ((canLocalTimeshift || localTimeshiftEnabled) && !recordingActive) {
                            ToolAction(Icons.Rounded.History, if (localTimeshiftEnabled) "Yerel Timeshift durdur" else "Yerel Timeshift başlat", if (localTimeshiftEnabled && localTimeshiftUrl == null) "Tampon hazırlanıyor" else "Şifresiz HLS • En fazla 10 dakika / 128 MB") {
                                if (localTimeshiftEnabled) { localTimeshiftUrl = null; localTimeshiftEnabled = false } else localTimeshiftEnabled = true
                            }
                        }
                        if (archiveSelection != null || player.isCurrentMediaItemLive && player.isCurrentMediaItemSeekable) {
                            ToolAction(Icons.Rounded.LiveTv, "Canlı yayına dön", "Arşivden veya canlı yayın tamponundan çık") {
                                if (archiveSelection != null) archiveSelection = null else player.seekToDefaultPosition()
                            }
                        }
                        if (archiveSelection == null && !localTimeshiftEnabled && alternateIndex + 1 < playbackUrls.size) {
                            ToolAction(Icons.Rounded.PlayArrow, "Alternatif yayın", "Sağlayıcının sunduğu diğer akış") { latestAlternate.value() }
                        }
                        if(sourceOwner&&backupSession!=null)ToolAction(Icons.Rounded.Restore,"Ana yayına dön","Onaylı yedek zincirinden çık"){returnToPrimaryBackup()}
                        ToolAction(Icons.Rounded.Info, "Yayın istatistikleri", "Codec, çözünürlük, FPS, tampon ve hata kodu") { playbackStatsDialog = true }
                        if (currentChannel?.kind in setOf("movie", "episode")) {
                            ToolAction(Icons.Rounded.Subtitles, "Harici altyazı ekle", "SRT, ASS, SSA, VTT, TTML") { subtitlePickKey = entryPlaybackKey; externalSubtitlePicker.launch(arrayOf("*/*")) }
                            if (externalSubtitle != null) ToolAction(Icons.Rounded.Close, "Harici altyazıyı kaldır", "Mevcut konumu koru") { subtitleResumePosition = player.currentPosition.coerceAtLeast(0L); externalSubtitle = null }
                            if (canAdjustSrt) ToolAction(Icons.Rounded.Subtitles, "SRT zamanlama düzeltmesi", HayTvSyncOffsetPolicy.format(srtOffsetMs)) { subtitleSyncDialog = true }
                        }
                        ToolAction(Icons.Rounded.Subtitles, "Canlı altyazı ve çeviri", "İsteğe bağlı konuşma tanıma") { captionDialog = true }

                                }
                                2 -> if (playerControlsLocked) Text("Önce kontrol kilidini açın.", color = HayTextMuted) else {
                                    ToolAction(Icons.Rounded.List, "Kütüphanem", "Dosyalar, devam et, kataloglar, kaynaklar") { libraryDialog = true }
                                    ToolAction(Icons.Rounded.History, "İzleme geçmişi") { historyDialog = true }
                                    ToolAction(Icons.Rounded.FlashOn,"Hızlı zap","Son izlenen TV / radyo ve favoriler"){quickZapDialog=true}
                                    if (sceneAvailable) ToolAction(Icons.Rounded.Bookmark, "Sahne işaretleri", "Bu film veya bölüm") { openSceneBookmarks() }
                                    if(canSkipIntro)ToolAction(Icons.Rounded.SkipNext,"Girişi atla","Kendi işaretlediğin bölüm aralığı"){skipEpisodeIntro()}
                                    ToolAction(Icons.Rounded.Folder, "Kayıtlarım") { recordingsDialog = true }
                                    ToolAction(Icons.Rounded.GridView, "Favori mozaiği", "TV ve radyo logoları") { favoriteMosaicDialog = true }
                                    if (favoriteProfile == HayalProfile.MAIN)
                                        ToolAction(Icons.Rounded.Notifications, "Program hatırlatıcıları", "Planla ve iptal et") { epgReminderListDialog = true }
                                    ToolAction(Icons.Rounded.FileDownload, "Gelen dosyalar") { libraryDialog = true }
                                }
                                else -> if (playerControlsLocked) Text("Önce kontrol kilidini açın.", color = HayTextMuted) else {
                        if(sourceOwner) ToolAction(Icons.Rounded.Save, "Kaynak ve favori yedekleme", "Şifreli dışa aktar / geri yükle") { backupStatus = ""; backupDialog = true }
                        ToolAction(Icons.Rounded.Cast, "Google Cast / Chromecast", "Cihaz seç ve yayını gönder") {
                            if(historyProfile=="CHILD")playbackError="Aile koruması: Harici ekrana aktarım çocuk profilinde kapalı."
                            else if(privateSaf)playbackError="Yerel özel medya ağ üzerinden aktarılmaz."
                            else if (visiblePlaybackUrl.isNotBlank()) castDialog = true
                            else playbackError = "Önce erişim izni olan bir içerik seçin."
                        }
                        ToolAction(Icons.Rounded.Cast, "HayCast bağlantı ve izinleri", "Telefon ve tablet kontrolü") { val navigate=onOpenHayCast?:onBack; if(!minimizeRadioTo(navigate))navigate() }
                        ToolAction(Icons.Rounded.Settings, "Player ayarları", "Oynatma ve görünüm seçenekleri") { settingsDialog = true }
                                    ToolAction(Icons.Rounded.Settings, "Kumanda ayarları") { adaptiveSettingsSection = "remote"; settingsDialog = true }
                                    ToolAction(Icons.Rounded.Star, "Favori sırası") { adaptiveSettingsSection = "favorites"; settingsDialog = true }
                                    ToolAction(Icons.Rounded.Lock, "Ebeveyn PIN") { pinInput = ""; pinError = ""; pinSetupDialog = true }
                                    ToolAction(Icons.Rounded.Search, "Ara", "Kanal, film, dizi, radyo") { searchDialog = true }
                                    ToolAction(Icons.Rounded.Timer, "Uyku zamanlayıcısı", if (sleepTimerMinutes == 0) "Kapalı" else "$sleepTimerMinutes dakika") { adaptiveSettingsSection = "sleep"; settingsDialog = true }
                                }
                            }
                            if(adaptiveToolsTab==1&&!playerControlsLocked)archiveSelection?.let{archive->
                                HayTvArchiveTimelinePanel(archiveTimelineScope,archive.second,position,duration,
                                    player.isCurrentMediaItemSeekable&&player.currentMediaItem?.mediaId==entryPlaybackKey,{seekArchive(it)},{archiveSelection=null;toolsDrawer=false})
                            }
                            if(adaptiveToolsTab==2&&sourceOwner&&editEpisodeScope!=null&&currentChannel?.kind=="episode"&&entryPlaybackKey !in lockedChannelKeys&&!playerControlsLocked){
                                val entry=currentChannel
                                HayTvEpisodeGroupingEditor(editEpisodeScope.key+"|"+entry.id,entry,overrideFor(entry)){saveEpisodeGrouping(it)}
                                if(introDisplayReady)HayTvIntroEditor(editEpisodeScope.key+"|"+entry.id,episodeIntro,position,duration){saveEpisodeIntro(it)}
                            }
                            actions.chunked(3).forEach { row ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    row.forEach { (icon, label, action) -> HayPlayerToolTile(icon, label, "", Modifier.weight(1f)) { toolsDrawer = false; action() } }
                                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (controlsVisible && libraryDialog) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.48f)).focusProperties { canFocus = false }.clickable { libraryDialog = false })
                Column(
                    Modifier.align(if(libraryPlacement.left)Alignment.CenterStart else Alignment.CenterEnd)
                        .padding(horizontal=playerSafeInsetX,vertical=playerSafeInsetY).fillMaxHeight()
                        .width(drawerWidth(minOf(playerMaxWidth * .90f, (if (wide) 390.dp else 310.dp) * uiScale),libraryPlacement))
                        .clip(libraryCorners)
                        .background(Brush.linearGradient(listOf(Color(0xF02B1D45), Color(0xF00D1320), Color(0xF01B1630))))
                        .border(1.2.dp, HayPurpleBright.copy(.48f), libraryCorners)
                        .shadow(18.dp, libraryCorners)
                        .padding(horizontal = 15.dp, vertical = 14.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("KÜTÜPHANEM", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Black, letterSpacing = .8.sp)
                            Text("İçeriklerin ve kayıtlı kaynakların", color = HayTextMuted, fontSize = 10.sp)
                        }
                        HayTvIconButton(onClick = { libraryDialog = false }, modifier = Modifier.focusRequester(libraryFirstFocusRequester)) { Icon(Icons.Rounded.Close, "Kapat", tint = Color.White) }
                    }
                    Divider(color = Color.White.copy(.12f))
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if(sourceOwner)HayTvTextButton(modifier=Modifier.fillMaxWidth(),onClick={
                            if(canManageHayTvSources(context)&&!playerControlsLocked){libraryDialog=false;discoveryDialog=true}
                        }){Text("Akıllı keşif • kurallarım",color=HayPurpleBright)}
                        if(sourceOwner)HayTvTextButton(modifier=Modifier.fillMaxWidth(),onClick={
                            if(canManageHayTvSources(context)&&!playerControlsLocked){libraryDialog=false;playQueueDialog=true}
                        }){Text("Film ve bölüm sıram",color=HayPurpleBright)}
                        if (sourceOwner) HayTvTextButton(onClick = {
                            if (canManageHayTvSources(context)) { libraryDialog = false; watchCollectionsOpen = true }
                        }, modifier = Modifier.fillMaxWidth()) { Text("İzleme koleksiyonlarım", color = HayPurpleBright) }
                        if(sourceOwner)HayTvTextButton(modifier=Modifier.fillMaxWidth(),onClick={
                            if(mayBrowseHayTvLocalMedia(context)&&!playerControlsLocked){localMediaBrowserOpen=true;libraryDialog=false}
                        }){Text("Yerel video / ses klasörü",color=HayPurpleBright)}
                        Text("HAYCAST İLE GELEN DOSYALAR", color = HayPurpleBright, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        val storageLimit = HayCastFileTransferStore.MAX_STORED_BYTES.toFloat()
                        Text("Depolama  •  ${"%.1f".format(Locale.getDefault(), receivedMediaBytes / (1024f * 1024f))} MB / 1024 MB", color = HayTextMuted, fontSize = 10.sp)
                        Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(.10f))) {
                            Box(Modifier.fillMaxWidth((receivedMediaBytes.toFloat() / storageLimit).coerceIn(0f, 1f)).fillMaxHeight()
                                .background(Brush.horizontalGradient(listOf(HayPurple, HayPurpleBright))))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            listOf("Tümü", "Video", "Ses", "Görsel").forEach { filter ->
                                HayTvTextButton(
                                    onClick = { receivedMediaFilter = filter },
                                    contentPadding = PaddingValues(horizontal = 7.dp, vertical = 0.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(filter, color = if (receivedMediaFilter == filter) HayPurpleBright else HayTextMuted,
                                        fontSize = 9.sp, fontWeight = if (receivedMediaFilter == filter) FontWeight.Bold else FontWeight.Normal)
                                }
                            }
                        }
                        if (receivedMediaFiles.isEmpty()) {
                            Text("Telefonundan aktardığın medya dosyaları burada görünür.", color = HayTextMuted, fontSize = 11.sp)
                        } else if (filteredReceivedMediaFiles.isEmpty()) {
                            Text("Bu kategoride dosya yok.", color = HayTextMuted, fontSize = 11.sp)
                        } else {
                            filteredReceivedMediaFiles.forEach { file ->
                                val extension = file.extension.lowercase(Locale.ROOT)
                                val isImageFile = extension in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")
                                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (isImageFile) {
                                        AsyncImage(
                                            model = file,
                                            contentDescription = file.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(width = 58.dp, height = 42.dp).clip(RoundedCornerShape(7.dp))
                                        )
                                     } else {
                                         val isAudioFile = extension in setOf("mp3", "m4a", "aac", "ogg", "opus", "wav", "flac")
                                         Box(Modifier.size(width = 58.dp, height = 42.dp).clip(RoundedCornerShape(7.dp))
                                             .background(Color.White.copy(.08f)), contentAlignment = Alignment.Center) {
                                             Text(if (isAudioFile) "♫" else "▶",
                                                 color = HayPurpleBright, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                         }
                                     }
                                     HayTvTextButton(
                                         onClick = {
                                             if (isImageFile) {
                                                 receivedPreviewImage = file
                                             } else {
                                                 val isAudioFile = extension in setOf("mp3", "m4a", "aac", "ogg", "opus", "wav", "flac")
                                                 libraryDialog = false
                                                 val displayTitle = file.name.substringAfter('-', file.name)
                                                 val localEntry = IptvEntry(
                                                     id = "haycast_file:${file.name}",
                                                     name = displayTitle,
                                                     streamUrl = android.net.Uri.fromFile(file).toString(),
                                                     group = "HayCast Gelenler",
                                                     kind = if (isAudioFile) "radio" else "movie",
                                                     sourceId = "haycast-received"
                                                 )
                                                 openEntry(localEntry)
                                                 controlsVisible = false
                                             }
                                         },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(Modifier.fillMaxWidth()) {
                                            Text(file.name.substringAfter('-', file.name), color = Color.White, maxLines = 1)
                                            Text("${(file.length() / (1024 * 1024)).coerceAtLeast(1)} MB • Oynatmak için seç", color = HayTextMuted, fontSize = 9.sp)
                                        }
                                    }
                                    HayTvTextButton(onClick = { receivedDeleteCandidate = file }) {
                                        Text("Sil", color = Color(0xFFFF9A9A), fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            Text("${filteredReceivedMediaFiles.size} dosya", color = HayTextMuted, fontSize = 9.sp,
                                modifier = Modifier.align(Alignment.CenterVertically))
                            HayTvTextButton(onClick = { receivedMediaFiles = HayTvPhoneRemote.receivedMediaFiles() }) {
                                Text("Listeyi yenile", color = HayPurpleBright, fontSize = 10.sp)
                            }
                        }
                        Divider(color = Color.White.copy(.12f))
                        HayTvTextButton(onClick = { libraryDialog = false; recordingsDialog = true }, modifier = Modifier.fillMaxWidth()) { Text("Kayıtlarım", color = HayPurpleBright) }
                        Text("İZLEMEYE DEVAM ET", color = HayPurpleBright, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        val continueItems = recentEntries.filter { it.kind == "movie" || it.kind == "episode" }
                        if (continueItems.isEmpty()) Text("Henüz devam eden film veya dizi yok.", color = HayTextMuted, fontSize = 11.sp)
                        continueItems.forEach { entry ->
                            HayTvTextButton(onClick = { libraryDialog = false; openEntry(entry) }, modifier = Modifier.fillMaxWidth()) {
                                Text(entry.name + "  •  Devam et", color = Color.White, modifier = Modifier.fillMaxWidth(), maxLines = 1)
                            }
                        }
                        Divider(color = Color.White.copy(.12f))
                        Text("FİLM VE DİZİ KATALOGLARI", color = HayPurpleBright, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        val catalogSnapshot = allEntries
                        val catalogSources = sourceById
                        val catalogProfile = historyProfile
                        val catalogFamily = familyState
                        val catalogLocks = lockedChannelKeys
                        val catalogHidden = hiddenSourceGroups
                        val catalogFingerprints = groupFingerprints
                        val catalogOwner = sourceOwner
                        val builtinIds = remember { HAYALOS_BUILTIN_IPTV_SOURCES.map { it.id }.toSet() }
                        val approvedBuiltins = sources.filter { it.id in builtinIds && HayTvSourceConsent.builtInAllowed(context,it) }.map { it.id }.toSet()
                        var catalogKind by remember(catalogProfile) { mutableStateOf("all") }
                        val catalogPageSize = remember(context){
                            val low=(context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as? android.app.ActivityManager)?.isLowRamDevice?:true
                            HayTvDiscoveryPolicy.pageSize(low)
                        }
                        val catalogScope = remember(catalogSnapshot,catalogSources,catalogProfile,catalogFamily,catalogLocks,
                            catalogHidden,catalogFingerprints,catalogOwner,approvedBuiltins,catalogKind){Any()}
                        var catalogIndex by remember(catalogScope){mutableStateOf<HayTvDiscoveryPolicy.CatalogIndex?>(null)}
                        var catalogPage by remember(catalogScope){mutableIntStateOf(0)}
                        val selectedKind = catalogKind
                        LaunchedEffect(catalogScope){
                            val prepared=withContext(Dispatchers.Default){
                                val scanContext=kotlin.coroutines.coroutineContext
                                HayTvDiscoveryPolicy.catalogIndex(catalogSnapshot,eligible={entry->
                                    (entry.kind=="movie"||entry.kind=="series")&&(selectedKind=="all"||entry.kind==selectedKind)&&
                                        (entry.sourceId !in builtinIds||entry.sourceId in approvedBuiltins)&&
                                        (catalogProfile!="CHILD"||(entry.sourceId+"|"+entry.id !in catalogLocks&&
                                            HayTvFamilyAgePolicy.allows(catalogProfile,catalogFamily,catalogSources[entry.sourceId],entry)))&&
                                        (!catalogOwner||catalogHidden.isEmpty()||entry.group.length>512||
                                            catalogFingerprints[entry.sourceId]?.let{fingerprint->
                                                HayTvSourceGroupVisibilityPolicy.visible(catalogHidden,fingerprint,entry.kind,entry.group,false)
                                            }!=false)
                                },identity={it.sourceId to it.id},checkpoint={scanContext.ensureActive()})
                            }
                            catalogIndex=prepared
                        }
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                            listOf("all" to "Tümü","movie" to "Film","series" to "Dizi").forEach{(kind,label)->
                                HayTvTextButton(onClick={catalogKind=kind},modifier=Modifier.weight(1f)){
                                    Text(if(catalogKind==kind)"✓ $label" else label,maxLines=1)
                                }
                            }
                        }
                        val prepared = catalogIndex
                        if(prepared==null){
                            Text("Katalog hazırlanıyor…",color=HayTextMuted,fontSize=11.sp)
                        }else{
                            if(prepared.size==0)Text("Katalog içeriği bulunamadı. Kaynak ekleyin veya seçin.",color=HayTextMuted,fontSize=11.sp)
                            val catalogPages=((prepared.size.toLong()+catalogPageSize-1)/catalogPageSize).toInt().coerceAtLeast(1)
                            val safePage=catalogPage.coerceIn(0,catalogPages-1)
                            Text("${prepared.size} içerik • Sayfa ${safePage+1}/$catalogPages",color=HayTextMuted,fontSize=11.sp)
                            Row {
                                HayTvTextButton(onClick={catalogPage=(safePage-1).coerceAtLeast(0)},enabled=safePage>0){Text("Önceki")}
                                HayTvTextButton(onClick={catalogPage=(safePage+1).coerceAtMost(catalogPages-1)},enabled=safePage<catalogPages-1){Text("Sonraki")}
                            }
                            prepared.page(safePage,catalogPageSize).forEach { position ->
                                val entry=catalogSnapshot[position]
                                HayTvTextButton(onClick={
                                    val freshSource=sources.firstOrNull{it.id==entry.sourceId}
                                    val freshProfile=AdvancedPrefs.get(context).profile.name
                                    val allowed=allEntries===catalogSnapshot&&freshProfile==catalogProfile&&
                                        catalogKind==selectedKind&&!playerControlsLocked&&
                                        (entry.sourceId !in builtinIds||freshSource?.let{HayTvSourceConsent.builtInAllowed(context,it)}==true)&&
                                        (freshProfile!="CHILD"||(!isEntryLocked(entry)&&familyAllowedFresh(entry)))&&
                                        groupVisible(entry,entry.kind,false)
                                    if(allowed){libraryDialog=false;openEntry(entry)}
                                    else android.widget.Toast.makeText(context,"Katalog veya izin değişti. Listeyi yeniden açın.",android.widget.Toast.LENGTH_SHORT).show()
                                },modifier=Modifier.fillMaxWidth()){
                                    Text((if(entry.kind=="series")"Dizi • " else "Film • ")+entry.name,color=Color.White,modifier=Modifier.fillMaxWidth(),maxLines=1)
                                }
                            }
                        }
                        Divider(color = Color.White.copy(.12f))
                        Text("KAYNAKLAR", color = HayPurpleBright, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        if (sources.isEmpty()) Text("Henüz kayıtlı kaynak yok.", color = HayTextMuted, fontSize = 11.sp)
                        sources.forEach { source ->
                            HayTvTextButton(onClick = {
                                activeSourceId = source.id
                                channels = when (mediaMode) {
                                    "movie" -> allEntries.filter { it.sourceId == source.id && it.kind == "movie" }
                                    "series" -> allEntries.filter { it.sourceId == source.id && it.kind == "series" }
                                    "radio" -> allEntries.filter { it.sourceId == source.id && hayIsRadioEntry(it) }
                                    else -> allEntries.filter { it.sourceId == source.id && it.kind == "live" && !hayIsRadioEntry(it) }
                                }
                                category = "Tümü"
                                channelIndex = 0
                                libraryDialog = false
                            }, modifier = Modifier.fillMaxWidth()) {
                                Text(source.name + if (source.id == activeSourceId) "  •  Seçili" else "", color = Color.White, modifier = Modifier.fillMaxWidth(), maxLines = 1)
                            }
                        }
                    }
                    Divider(color = Color.White.copy(.12f))
                    HayTvTextButton(onClick = { libraryDialog = false; sourceListDialog = true }, modifier = Modifier.fillMaxWidth()) { Text("Kaynakları yönet", color = HayPurpleBright) }
                    HayTvTextButton(onClick = { libraryDialog = false; historyDialog = true }, modifier = Modifier.fillMaxWidth()) { Text("İzleme geçmişi", color = HayPurpleBright) }
                }
            }
        }

        }

        HayTvUiSection {
        receivedPreviewImage?.let { previewFile ->
            HayTvAlertDialog(
                onDismissRequest = { receivedPreviewImage = null },
                containerColor = HayPanel,
                title = { Text(previewFile.name.substringAfter('-', previewFile.name), color = Color.White, maxLines = 1) },
                text = {
                    AsyncImage(
                        model = previewFile,
                        contentDescription = previewFile.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)
                    )
                },
                confirmButton = { HayTvTextButton(onClick = { receivedPreviewImage = null }) { Text("Kapat") } }
            )
        }
        receivedDeleteCandidate?.let { candidate ->
            HayTvAlertDialog(
                onDismissRequest = { receivedDeleteCandidate = null },
                containerColor = HayPanel,
                title = { Text("Dosya silinsin mi?", color = Color.White) },
                text = { Text(candidate.name.substringAfter('-', candidate.name), color = HayTextMuted) },
                confirmButton = {
                    HayTvTextButton(onClick = {
                        val storedName = candidate.name.substringAfter('-', candidate.name)
                        runCatching { HayTvPhoneRemote.deleteReceivedMediaFile(storedName) }
                        receivedMediaFiles = HayTvPhoneRemote.receivedMediaFiles()
                        receivedDeleteCandidate = null
                    }) { Text("Sil", color = Color(0xFFFF9A9A)) }
                },
                dismissButton = { HayTvTextButton(onClick = { receivedDeleteCandidate = null }) { Text("Vazgeç") } }
            )
        }
        if (historyDialog) HayTvAlertDialog(
            onDismissRequest = { historyDialog = false }, containerColor = HayPanel,
            title = { Text("Son izlenenler", color = Color.White) },
            text = { Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                var statsDays by remember(historyProfile){mutableIntStateOf(7)}
                var statsRevision by remember(historyProfile){mutableIntStateOf(0)}
                var askStatsClear by remember(historyProfile){mutableStateOf(false)}
                val stats=remember(historyProfile,statsDays,statsRevision){HayTvWatchStats.summary(context,historyProfile,statsDays)}
                if(HayTvHistoryScope.statsKey(historyProfile)!=null){
                    Text("İzleme istatistikleri • yalnız bu profil",color=HayPurpleBright,fontWeight=FontWeight.Bold,fontSize=14.sp)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                        HayTvTextButton(onClick={statsDays=7;askStatsClear=false},modifier=Modifier.weight(1f)){Text(if(statsDays==7)"✓ 7 gün" else "7 gün")}
                        HayTvTextButton(onClick={statsDays=30;askStatsClear=false},modifier=Modifier.weight(1f)){Text(if(statsDays==30)"✓ 30 gün" else "30 gün")}
                        HayTvTextButton(onClick={statsRevision++;askStatsClear=false},modifier=Modifier.weight(1f)){Text("Yenile")}
                    }
                    if(stats==null)Text("İstatistik kaydı okunamadı veya bu profil için erişilemiyor.",color=HayTextMuted,fontSize=11.sp)
                    else {
                        fun time(ms:Long):String{val sec=ms/1000;return "${sec/3600} sa ${sec/60%60} dk ${sec%60} sn"}
                        Text("Ölçülen toplam: ${time(stats.totalMs)}",color=Color.White,fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                        listOf("live" to "Canlı TV","movie" to "Film","episode" to "Dizi","radio" to "Radyo").forEach{(kind,label)->Text("$label: ${time(stats.durations[kind]?:0L)}",color=HayTextMuted,fontSize=11.sp)}
                        Text("Günlük benzersiz tamamlama toplamı: ${stats.completedMovies} film • ${stats.completedEpisodes} bölüm"+if(stats.bounded)" (kayıt sınırına ulaştı)"else "",color=Color.White,fontSize=11.sp)
                        Text("Bu değerler yeni, gerçek ana oynatım örneklerinden oluşur; eski geçmişten tahmin edilmez. Kısa kesintiler ve 30 saniyeden kısa oynatımlar sayılmayabilir.",color=HayTextMuted,fontSize=10.sp)
                    }
                    if(askStatsClear)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                        HayTvTextButton(onClick={if(HayTvWatchStats.clear(context,historyProfile))statsRevision++;askStatsClear=false},modifier=Modifier.weight(1f)){Text("İstatistikleri sil")}
                        HayTvTextButton(onClick={askStatsClear=false},modifier=Modifier.weight(1f)){Text("Vazgeç")}
                    }else HayTvTextButton(onClick={askStatsClear=true},modifier=Modifier.fillMaxWidth()){Text("Yalnız istatistikleri temizle")}
                    HorizontalDivider(color=HayTextMuted.copy(alpha=.25f))
                }
                if (recentEntries.isEmpty()) Text("Henüz izleme geçmişi yok.", color = HayTextMuted)
                recentEntries.forEachIndexed { index, entry ->
                    HayTvTextButton(onClick = { historyDialog = false; openEntry(entry) }) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("${index + 1}.", color = HayPurpleBright, modifier = Modifier.width(28.dp))
                            Column(Modifier.weight(1f)) {
                                Text(entry.name, color = Color.White, maxLines = 1)
                                Text(entry.group.ifBlank { entry.kind.uppercase() }, color = HayTextMuted, fontSize = 10.sp)
                            }
                            if (entry.kind != "live") Text("Devam et", color = HayPurpleBright, fontSize = 10.sp)
                        }
                    }
                }
            } },
            confirmButton = { HayTvTextButton(onClick = {
                recentEntryKeys = emptyList()
                if (historyProfile == AdvancedPrefs.get(context).profile.name) {
                    HayTvWatchHistory.clear(context,historyProfile)
                    val editor = prefs.edit()
                    HayTvHistoryScope.recentKey(historyProfile)?.let(editor::remove)
                    HayTvHistoryScope.lastKey(historyProfile)?.let(editor::remove)
                    editor.apply()
                }
            }) { Text("Son izlenenleri temizle") } },
            dismissButton = { HayTvTextButton(onClick = { historyDialog = false }) { Text("Kapat") } }
        )
        if (pinSetupDialog) {
            var currentPinInput by remember { mutableStateOf("") }
            val changeExistingPin = hasParentalPinConfigured()
            HayTvAlertDialog(
            onDismissRequest = { pinSetupDialog = false; pendingLockedEntry = null; pinInput = "" },
            containerColor = HayPanel,
            title = { Text(if (changeExistingPin) "Ebeveyn PIN'ini değiştir" else "Ebeveyn PIN'i oluştur", color = Color.White) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("Kilitli kanallar için 4-8 haneli PIN belirle.", color = HayTextMuted)
                if (changeExistingPin) HayalGatedTextField(
                    value = currentPinInput, onValueChange = { currentPinInput = it.filter(Char::isDigit).take(8) },
                    label = { Text("Mevcut PIN") }, singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword))
                HayalGatedTextField(value = pinInput, onValueChange = { pinInput = it.filter(Char::isDigit).take(8) }, modifier = Modifier, label = { Text("Yeni PIN") }, singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword))
                if (pinError.isNotBlank()) Text(pinError, color = Color(0xFFFF8A8A))
            } },
            confirmButton = { HayTvTextButton(onClick = {
                if (pinInput.length in 4..8) {
                    if (!HayTvPlaybackPresentation.pinChangeAllowed(hasParentalPinConfigured(), currentPinInput, ::verifyParentalPin)) {
                        currentPinInput = ""
                        pinError = "Mevcut PIN yanlış."
                        return@HayTvTextButton
                    }
                    IptvPreferences.setParentalPin(context, pinInput)
                    if (changeExistingPin) {
                        unlockedPlaybackKey = ""
                        authorizedUnlockKey = ""
                    }
                    prefs.edit().remove("parental_pin").apply()
                    pinSetupDialog = false
                    pinInput = ""
                    pendingLockedEntry?.let { pending ->
                        authorizedUnlockKey = pending.sourceId + "|" + pending.id
                        pendingLockedEntry = null
                        openEntry(pending)
                    }
                } else pinError = "PIN 4-8 haneli olmalı."
            }) { Text("Kaydet") } },
            dismissButton = { HayTvTextButton(onClick = { pinSetupDialog = false; pendingLockedEntry = null; pinInput = "" }) { Text("Vazgeç") } }
            )
        }
        if (pinDialog) HayTvAlertDialog(
            onDismissRequest = { pinDialog = false; pendingLockedEntry = null; pendingUnlockKey = ""; pinInput = "" },
            containerColor = HayPanel,
            title = { Text("Ebeveyn kilidi", color = Color.White) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("Bu kanal PIN korumasında.", color = HayTextMuted)
                HayalGatedTextField(value = pinInput, onValueChange = { pinInput = it.filter(Char::isDigit).take(8) }, modifier = Modifier, label = { Text("PIN") }, singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword))
                if (pinError.isNotBlank()) Text(pinError, color = Color(0xFFFF8A8A))
            } },
            confirmButton = { HayTvTextButton(onClick = {
                if (verifyParentalPin(pinInput)) {
                    pinDialog = false
                    if (pendingUnlockKey.isNotBlank()) {
                        lockedChannelKeys = lockedChannelKeys - pendingUnlockKey
                        prefs.edit().putStringSet("locked_channels", lockedChannelKeys).apply()
                        pendingUnlockKey = ""
                    }
                    pendingLockedEntry?.let { pending ->
                        authorizedUnlockKey = pending.sourceId + "|" + pending.id
                        pendingLockedEntry = null
                        openEntry(pending)
                    }
                    pinInput = ""
                } else pinError = "PIN yanlış."
            }) { Text("Aç") } },
            dismissButton = { HayTvTextButton(onClick = { pinDialog = false; pendingLockedEntry = null; pendingUnlockKey = ""; pinInput = "" }) { Text("Vazgeç") } }
        )
        if (trackDialogType != C.TRACK_TYPE_UNKNOWN) HayTvAlertDialog(
            onDismissRequest = { trackDialogType = C.TRACK_TYPE_UNKNOWN },
            containerColor = HayPanel,
            title = { Text(trackDialogTitle, color = Color.White) },
            text = {
                Column(
                    Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if(trackDialogType==C.TRACK_TYPE_VIDEO){
                        val format=player.videoFormat
                        Text(if(format!=null&&format.height>0)"Aktif: "+format.width+" × "+format.height+" • "+(if(format.bitrate>0)(format.bitrate/1000).toString()+" kbps" else "bitrate bilinmiyor") else "Aktif çözünürlük henüz ölçülemedi.",fontSize=12.sp,color=HayTextMuted)
                        Text("Yalnız kaynağın sunduğu ve Player\u0027ın destekli bildirdiği kaliteler. HDR/SDR etiketleri giriş biçimidir; ekran çıktısı garantisi değildir. En yüksek seçim yavaş ağda takılabilir.",fontSize=11.sp,color=HayTextMuted)
                        Text("Ekran HDR bildirimi: "+readDisplayCapabilities(context).hdrLabels.joinToString(", ").ifBlank{"Yok / okunamadı"},fontSize=11.sp,color=HayTextMuted)
                    }
                    var audioFilter by remember(trackDialogType,trackDialogMediaTag){mutableStateOf<HayTvAudioChannelPolicy.Layout?>(null)}
                    var videoFilter by remember(trackDialogType,trackDialogMediaTag){mutableStateOf<HayTvVideoRangePolicy.Range?>(null)}
                    var dialogTracks by remember(trackDialogType,trackDialogMediaTag){mutableStateOf(player.currentTracks)}
                    DisposableEffect(player,trackDialogType,trackDialogMediaTag){
                        val listener=object:Player.Listener{
                            override fun onTracksChanged(tracks:androidx.media3.common.Tracks){dialogTracks=tracks}
                        }
                        player.addListener(listener)
                        dialogTracks=player.currentTracks
                        onDispose{player.removeListener(listener)}
                    }
                    fun supportedAudioChannelCounts(tracks:androidx.media3.common.Tracks)=tracks.groups.asSequence()
                        .filter{it.type==C.TRACK_TYPE_AUDIO}.flatMap{group->(0 until group.length).asSequence()
                            .filter{group.isTrackSupported(it)}.map{group.getTrackFormat(it).channelCount}}.toList()
                    fun supportedVideoSizes(tracks:androidx.media3.common.Tracks)=tracks.groups.asSequence().filter{it.type==C.TRACK_TYPE_VIDEO}.flatMap{group->
                        (0 until group.length).asSequence().filter{group.isTrackSupported(it)}.map{group.getTrackFormat(it).let{f->HayTvVideoRangePolicy.Size(f.width,f.height)}}}.toList()
                    val liveCounts=supportedAudioChannelCounts(dialogTracks)
                    val displayCaps=readDisplayCapabilities(context)
                    val displayed=if(trackDialogType==C.TRACK_TYPE_AUDIO){
                        val selectedFormats=dialogTracks.groups.filter{it.type==C.TRACK_TYPE_AUDIO}
                            .flatMap{group->(0 until group.length).filter{group.isTrackSelected(it)}.map{group.getTrackFormat(it)}}
                        Text(selectedFormats.firstOrNull()?.let{format->
                            "Seçili akış: "+HayTvAudioChannelPolicy.label(format.channelCount)+
                                (format.sampleMimeType?.let{" • $it"}.orEmpty())
                        }?:"Seçili ses akışı henüz doğrulanamadı.",color=HayTextMuted,fontSize=12.sp)
                        Text("Kanal sayısı kaynağın ses biçimidir; hoparlör çıkışı, yeniden karıştırma veya gecikme ayarı değildir. Otomatik sınır bir seçim tercihidir, cihaz/akış nedeniyle farklı sonuç çıkabilir.",color=HayTextMuted,fontSize=11.sp)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).focusGroup(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                            (listOf<HayTvAudioChannelPolicy.Layout?>(null)+HayTvAudioChannelPolicy.Layout.values()).forEach{filter->
                                FilterChip(selected=audioFilter==filter,onClick={audioFilter=filter},modifier=Modifier.hayTvFocusOutline(),
                                    label={Text(filter?.label?:"Tümü",fontSize=10.sp)})
                            }
                        }
                        if(audioFilter!=null&&trackChoices.none{it.groupIndex>=0&&HayTvAudioChannelPolicy.matches(audioFilter,it.channels)})
                            Text("Bu kanal düzeninde desteklenen parça bulunamadı.",color=HayTextMuted,fontSize=11.sp)
                        val autoChoices=buildList{
                            add(HayTvTrackChoice(-1,-1,"Otomatik • cihaz ve dil tercihleri"))
                            if(HayTvAudioChannelPolicy.canPrefer(2,liveCounts))add(HayTvTrackChoice(-4,-1,"Otomatik • en fazla 2 kanal tercihi"))
                            if(HayTvAudioChannelPolicy.canPrefer(1,liveCounts))add(HayTvTrackChoice(-5,-1,"Otomatik • mono tercihi"))
                        }
                        autoChoices+trackChoices.filter{it.groupIndex>=0&&HayTvAudioChannelPolicy.matches(audioFilter,it.channels)}
                    }else if(trackDialogType==C.TRACK_TYPE_VIDEO){
                        val activeFormat=dialogTracks.groups.filter{it.type==C.TRACK_TYPE_VIDEO}.flatMap{group->
                            (0 until group.length).filter{group.isTrackSelected(it)}.map{group.getTrackFormat(it)}
                        }.firstOrNull()
                        Text("Ekran: ${displayCaps.widthPx} × ${displayCaps.heightPx} • ${displayCaps.refreshRateHz.toInt()} Hz",fontSize=11.sp,color=HayTextMuted)
                        activeFormat?.let{format->Text("Seçili giriş: "+hayVideoRange(format).label+
                            (if(HayTvVideoRangePolicy.advertised(hayVideoRange(format),displayCaps.hdrLabels.toSet())==false)" • ekran bu HDR türünü bildirmiyor." else ""),fontSize=11.sp,color=HayTextMuted)}
                        Text("Çözünürlük üst sınırı otomatik akış seçimi içindir. HDR dönüştürme, renk eşleme veya TV çıkış biçimini zorlamaz.",fontSize=11.sp,color=HayTextMuted)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).focusGroup(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                            (listOf<HayTvVideoRangePolicy.Range?>(null)+HayTvVideoRangePolicy.Range.values()).forEach{filter->
                                FilterChip(selected=videoFilter==filter,onClick={videoFilter=filter},modifier=Modifier.hayTvFocusOutline(),
                                    label={Text(filter?.label?:"Tümü",fontSize=10.sp)})
                            }
                        }
                        val sizes=supportedVideoSizes(dialogTracks)
                        val limits=listOf(
                            Triple(-6,"Ekran boyutuna göre",HayTvVideoRangePolicy.Size(displayCaps.widthPx,displayCaps.heightPx)),
                            Triple(-7,"HD 720p üst sınırı",HayTvVideoRangePolicy.Size(1280,720)),
                            Triple(-8,"Full HD 1080p üst sınırı",HayTvVideoRangePolicy.Size(1920,1080)),
                            Triple(-9,"4K 2160p üst sınırı",HayTvVideoRangePolicy.Size(3840,2160)))
                        val caps=limits.filter{HayTvVideoRangePolicy.canLimit(it.third,sizes)}.distinctBy{it.third}.map{(code,label,cap)->
                            HayTvTrackChoice(code,-1,"Otomatik • $label",videoCap=cap)
                        }
                        val candidates=trackChoices.filter{it.groupIndex>=0&&(videoFilter==null||it.format?.let(::hayVideoRange)==videoFilter)}
                        if(videoFilter!=null&&candidates.isEmpty())Text("Bu giriş türünde desteklenen parça bulunamadı.",fontSize=11.sp,color=HayTextMuted)
                        trackChoices.filter{it.groupIndex<0}+caps+candidates
                    }else trackChoices
                    fun freshTrack(choice:HayTvTrackChoice,tracks:androidx.media3.common.Tracks)=tracks.groups.singleOrNull{it.mediaTrackGroup==choice.mediaGroup}
                        ?.takeIf{group->group.type==trackDialogType&&choice.trackIndex in 0 until group.length&&group.isTrackSupported(choice.trackIndex)&&
                            (choice.format==null||group.getTrackFormat(choice.trackIndex)==choice.format)}
                    if(trackDialogType in setOf(C.TRACK_TYPE_AUDIO,C.TRACK_TYPE_VIDEO)&&displayed.any{it.groupIndex>=0&&freshTrack(it,dialogTracks)==null})
                        HayTvTextButton(onClick={openTrackPicker(trackDialogType,trackDialogTitle)}){Text("Parçaları yeniden tara")}
                    displayed.forEach { choice ->
                        HayTvTextButton(
                            onClick = {
                                if(!mayPlaySelectedEntry||playerControlsLocked||trackDialogMediaTag==null||
                                    AdvancedPrefs.get(context).profile.name!=historyProfile||currentChannel?.let(::familyAllowedFresh)!=true||
                                    !frameTracker.owns(trackDialogMediaTag)||player.currentMediaItem?.localConfiguration?.tag!==trackDialogMediaTag||
                                    player.currentMediaItem?.mediaId!=entryPlaybackKey){
                                    trackDialogType=C.TRACK_TYPE_UNKNOWN;trackDialogMediaTag=null
                                    android.widget.Toast.makeText(context,"Etkin yayın değişti. Parça listesini yeniden açın.",android.widget.Toast.LENGTH_SHORT).show()
                                    return@HayTvTextButton
                                }
                                if(trackDialogType==C.TRACK_TYPE_VIDEO&&choice.videoCap!=null){
                                    val cap=choice.videoCap
                                    val latestDisplay=readDisplayCapabilities(context)
                                    if((choice.groupIndex==-6&&cap!=HayTvVideoRangePolicy.Size(latestDisplay.widthPx,latestDisplay.heightPx))||
                                        !HayTvVideoRangePolicy.canLimit(cap,supportedVideoSizes(player.currentTracks))){
                                        android.widget.Toast.makeText(context,"Ekran veya desteklenen yayın kaliteleri değişti.",android.widget.Toast.LENGTH_SHORT).show()
                                        return@HayTvTextButton
                                    }
                                    initialQuality.end()
                                    player.trackSelectionParameters=player.trackSelectionParameters.buildUpon().clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                                        .clearViewportSizeConstraints().setMaxVideoSize(cap.width,cap.height).setMaxVideoBitrate(Int.MAX_VALUE)
                                        .setForceLowestBitrate(false).setForceHighestSupportedBitrate(false).build()
                                }else if (trackDialogType==C.TRACK_TYPE_VIDEO && choice.groupIndex<0) {
                                    highestVideoQuality=choice.groupIndex == -3
                                    prefs.edit().putBoolean("quality_highest",highestVideoQuality).apply()
                                    player.trackSelectionParameters=player.trackSelectionParameters.buildUpon().clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                                        .clearViewportSizeConstraints().setMaxVideoSize(Int.MAX_VALUE,Int.MAX_VALUE).setMaxVideoBitrate(Int.MAX_VALUE)
                                        .setForceLowestBitrate(false).setForceHighestSupportedBitrate(highestVideoQuality).build()
                                } else if(trackDialogType==C.TRACK_TYPE_AUDIO&&choice.groupIndex<0){
                                    val maximum=when(choice.groupIndex){-4->2;-5->1;else->Int.MAX_VALUE}
                                    if(maximum!=Int.MAX_VALUE&&!HayTvAudioChannelPolicy.canPrefer(maximum,supportedAudioChannelCounts(player.currentTracks))){
                                        android.widget.Toast.makeText(context,"Bu kanal düzeni artık desteklenmiyor.",android.widget.Toast.LENGTH_SHORT).show()
                                        return@HayTvTextButton
                                    }
                                    player.trackSelectionParameters=player.trackSelectionParameters.buildUpon()
                                        .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO,false).clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                                        .setMaxAudioChannelCount(maximum).build()
                                } else if (choice.groupIndex == -2) {
                                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).clearOverridesOfType(C.TRACK_TYPE_TEXT).build()
                                } else if (choice.groupIndex < 0) {
                                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                        .setTrackTypeDisabled(trackDialogType, false)
                                        .clearOverridesOfType(trackDialogType)
                                        .build()
                                } else {
                                    val group = freshTrack(choice,player.currentTracks)
                                    if (group != null) {
                                        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                            .setTrackTypeDisabled(trackDialogType, false)
                                            .clearOverridesOfType(trackDialogType)
                                            .apply{
                                                if(trackDialogType==C.TRACK_TYPE_AUDIO)setMaxAudioChannelCount(Int.MAX_VALUE)
                                                if(trackDialogType==C.TRACK_TYPE_VIDEO)setMaxVideoSize(Int.MAX_VALUE,Int.MAX_VALUE).clearViewportSizeConstraints()
                                            }
                                            .addOverride(TrackSelectionOverride(group.mediaTrackGroup, choice.trackIndex))
                                            .build()
                                    } else {
                                        android.widget.Toast.makeText(context, "Yayın parçaları değişti. Kalite veya parça listesini yeniden açın.", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                }
                                trackDialogType = C.TRACK_TYPE_UNKNOWN
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled=choice.groupIndex<0||freshTrack(choice,dialogTracks)!=null
                        ) {
                            val selected=if(trackDialogType==C.TRACK_TYPE_AUDIO&&choice.groupIndex<0){
                                !player.trackSelectionParameters.overrides.values.any{it.type==C.TRACK_TYPE_AUDIO}&&player.trackSelectionParameters.maxAudioChannelCount==when(choice.groupIndex){-4->2;-5->1;else->Int.MAX_VALUE}
                            }else if(trackDialogType==C.TRACK_TYPE_VIDEO&&choice.groupIndex<0){
                                val parameters=player.trackSelectionParameters
                                !parameters.overrides.values.any{it.type==C.TRACK_TYPE_VIDEO}&&
                                    (if(choice.videoCap!=null)parameters.maxVideoWidth==choice.videoCap.width&&parameters.maxVideoHeight==choice.videoCap.height&&!parameters.forceHighestSupportedBitrate
                                    else parameters.maxVideoWidth==Int.MAX_VALUE&&parameters.maxVideoHeight==Int.MAX_VALUE&&
                                        parameters.forceHighestSupportedBitrate==(choice.groupIndex == -3))
                            }else if(choice.groupIndex>=0)player.currentTracks.groups.firstOrNull{it.mediaTrackGroup==choice.mediaGroup}?.let{choice.trackIndex in 0 until it.length && it.isTrackSelected(choice.trackIndex)}==true else false
                            val hdrNote=if(trackDialogType==C.TRACK_TYPE_VIDEO&&choice.groupIndex>=0&&choice.format?.let{HayTvVideoRangePolicy.advertised(hayVideoRange(it),displayCaps.hdrLabels.toSet())}==false)" • ekran bildirimi yok" else ""
                            Text((if(selected)"✓ " else "")+choice.label+hdrNote, color = Color.White, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = {
                HayTvTextButton(onClick = { trackDialogType = C.TRACK_TYPE_UNKNOWN }) { Text("Kapat") }
            }
        )
        if (captionEnabled && captionOriginal.isNotBlank()) {
            Box(Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 90.dp), contentAlignment = Alignment.BottomCenter) {
                Column(Modifier.fillMaxWidth(.82f).clip(RoundedCornerShape(14.dp)).background(Color(0xD9080A12)).padding(horizontal = 18.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(captionOriginal, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                    if (captionTranslated.isNotBlank()) Text(captionTranslated, color = Color(0xFFD6C4FF), fontSize = 16.sp, textAlign = TextAlign.Center)
                }
            }
        }
        if (subtitleSyncDialog) HayTvAlertDialog(
            onDismissRequest = { subtitleSyncDialog = false },
            containerColor = HayPanel,
            title = { Text("Harici SRT zamanlama düzeltmesi", color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("Yalnız seçili, UTF-8 SRT film/dizi dosyasının özel geçici kopyası değiştirilir. Orijinal dosya korunur. + geciktirir, − öne alır. Ses veya gömülü altyazı zamanlaması değişmez.", color = HayTextMuted, fontSize = 12.sp)
                    Text("Seçili ayar: ${HayTvSyncOffsetPolicy.format(srtOffsetMs)}", color = Color.White, fontWeight = FontWeight.SemiBold)
                    if (srtAdjustNotice.isNotBlank()) Text(srtAdjustNotice, color = HayTextMuted, fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HayTvTextButton(enabled = canAdjustSrt && !srtAdjustBusy && srtOffsetMs > -HayTvSrtOffsetPolicy.MAX_OFFSET_MS,
                            onClick = { adjustExternalSrt(srtOffsetMs - 250) }) { Text("−250 ms") }
                        HayTvTextButton(enabled = canAdjustSrt && !srtAdjustBusy && srtOffsetMs != 0,
                            onClick = { adjustExternalSrt(0) }) { Text("Sıfırla") }
                        HayTvTextButton(enabled = canAdjustSrt && !srtAdjustBusy && srtOffsetMs < HayTvSrtOffsetPolicy.MAX_OFFSET_MS,
                            onClick = { adjustExternalSrt(srtOffsetMs + 250) }) { Text("+250 ms") }
                    }
                }
            },
            confirmButton = { HayTvTextButton(onClick = { subtitleSyncDialog = false }) { Text("Kapat") } }
        )
        if (captionDialog) HayTvAlertDialog(
            onDismissRequest = { captionDialog = false },
            containerColor = HayPanel,
            title = { Text("Canlı altyazı ve çeviri", color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("Türkçe konuşmayı cihaz mikrofonundan algılar. TV hoparlörünün sesi duyulabilir olmalı; bu özellik korumalı uygulama sesini doğrudan yakalamaz. Ses tanıma bileşeni isteğe bağlı kurulur. İlk kullanımda çevrimdışı Türkçe model ve seçilen çeviri modeli indirilir.", color = HayTextMuted, fontSize = 12.sp)
                    Text("Çeviri dili", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf("en" to "İngilizce", "ar" to "Arapça", "de" to "Almanca", "fr" to "Fransızca", "es" to "İspanyolca").forEach { (code, label) ->
                            FilterChip(modifier = Modifier.hayTvFocusOutline(), selected = captionTarget == code, onClick = { captionTarget = code }, label = { Text(label, fontSize = 10.sp) })
                        }
                    }
                    if (captionPartial.isNotBlank()) Text("Dinleniyor: $captionPartial", color = Color(0xFFBDA4FF), fontSize = 12.sp)
                    if (captionOriginal.isNotBlank()) Text("Algılanan: $captionOriginal", color = Color.White, fontSize = 12.sp)
                    if (captionTranslated.isNotBlank()) Text("Çeviri: $captionTranslated", color = Color(0xFFD6C4FF), fontSize = 12.sp)
                    if (captionStatus.isNotBlank()) Text(captionStatus, color = Color(0xFFBDA4FF), fontSize = 11.sp)
                    Text("Canlı ve gömülü altyazı ile ses gecikmesi bu oynatma motorunda ayarlanamıyor. Harici SRT seçtiğinde Araçlar → Yayın bölümünden dosya zamanlamasını düzeltebilirsin.", color = HayTextMuted, fontSize = 11.sp)
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    HayTvTextButton(onClick = {
                        if (captionEnabled) { captionEnabled = false; captionStatus = "Canlı altyazı durduruldu." }
                        else if (!HayalComponents.isInstalled(context, HayalComponent.SPEECH)) {
                            captionStatus = "Ses tanıma bileşenini kurduktan sonra Başlat'a bas."
                            HayalComponents.openInstaller(context, HayalComponent.SPEECH)
                        } else if (!HayalComponents.isInstalled(context, HayalComponent.TRANSLATION)) {
                            captionStatus = "Çeviri bileşenini kurduktan sonra Başlat'a bas."
                            HayalComponents.openInstaller(context, HayalComponent.TRANSLATION)
                        } else if (captionPermissionGranted) captionEnabled = true
                        else fileActions.requestCaptionPermission(Manifest.permission.RECORD_AUDIO)
                    }) { Text(if (captionEnabled) "Durdur" else "Başlat") }
                    HayTvTextButton(onClick = { captionDialog = false }) { Text("Kapat") }
                }
            }
        )
        if(localMediaBrowserOpen)HayTvLocalMediaBrowser(onDismiss={localMediaBrowserOpen=false},onOpen={entry->
            if(sourceOwner&&!playerControlsLocked&&mayBrowseHayTvLocalMedia(context)&&mayPlayHayTvLocalMedia(context,entry)){
                localMediaBrowserOpen=false;openEntry(entry);controlsVisible=false
            }else{localMediaBrowserOpen=false;playbackError="Yerel dosya erişimi veya profil değişti."}
        })
        if (castDialog && !privateSaf&&historyProfile!="CHILD"&&mayPlaySelectedEntry) HayalCastPlayerDialog(
            streamUrl = visiblePlaybackUrl,
            title = currentChannel?.name.orEmpty().ifBlank { "HayalOS Medya" },
            isLive = currentChannel?.kind == "live",
            onOpenHayCast = onOpenHayCast,
            onDismiss = { castDialog = false }
        )
        remotePendingEntry?.let { requestedEntry ->
            HayTvAlertDialog(
                onDismissRequest = { remotePendingEntry = null },
                title = { Text("Telefondan gelen içerik") },
                text = { Text("${requestedEntry.name}\n\nBu içeriği TV'de açmak mevcut oynatmayı değiştirebilir. Devam edilsin mi?") },
                confirmButton = {
                    HayTvTextButton(onClick = {
                        remotePendingEntry = null
                        openEntry(requestedEntry)
                    }) { Text("TV'de oynat") }
                },
                dismissButton = {
                    HayTvTextButton(onClick = { remotePendingEntry = null }) { Text("Vazgeç") }
                }
            )
        }
        if (multiViewDialog&&sourceOwner) HayTvMultiViewDialog(
            entries = allEntries.filter { it.kind == "live" && !hayIsRadioEntry(it) && it.streamUrl.isNotBlank() && !isEntryLocked(it) },
            favoriteEntries = allEntries.filter { it.kind == "live" && !hayIsRadioEntry(it) && it.streamUrl.isNotBlank() && !isEntryLocked(it) && IptvVault.isFavorite(favorites, it.id, it.sourceId) },
            initialEntry = currentChannel?.takeIf { it.kind == "live" && !hayIsRadioEntry(it) && !isEntryLocked(it) },
            sourceNames = sources.associate { it.id to it.name },
            sourceCatalog=sources.associateBy{it.id},nightCapEnabled=nightVolumeEnabled,nightCap=nightVolumeLimit,
            onClose = {
                multiViewDialog = false
                if (resumeAfterMultiView && canManageHayTvSources(context)) playActivePlayer()
                resumeAfterMultiView = false
            }
        )
        if (backupDialog && sourceOwner) HayTvAlertDialog(
            onDismissRequest = { backupDialog = false; backupStatus = "" },
            containerColor = HayPanel,
            title = { Text("Şifreli kaynak yedeği", color = Color.White) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Xtream kullanıcı bilgileri dahil kaynaklar ve favoriler, yalnızca senin belirlediğin parola ile şifrelenir. Yedek parolasını unutma; başka cihazda geri yüklemek için aynı parola gerekir.", color = HayTextMuted, fontSize = 12.sp)
                HayalGatedTextField(value = backupPassphrase, onValueChange = { backupPassphrase = it.take(128) }, modifier = Modifier,
                    label = { Text("Yedek parolası (en az 8 karakter)") }, singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                if (backupStatus.isNotBlank()) Text(backupStatus, color = if (backupStatus.contains("kaydedildi") || backupStatus.contains("geri yüklendi")) Color(0xFF75D6AD) else Color(0xFFFFA0A0), fontSize = 11.sp)
            } },
            confirmButton = { Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                HayTvTextButton(enabled = backupPassphrase.length >= 8, onClick = {
                    backupStatus = ""
                    fileActions.exportBackup("HayTv-Yedek-${System.currentTimeMillis()}.json")
                }) { Text("Dışa aktar") }
                HayTvTextButton(enabled = backupPassphrase.length >= 8, onClick = {
                    backupStatus = ""
                    fileActions.importBackup(arrayOf("application/json", "text/*", "application/octet-stream"))
                }) { Text("Geri yükle") }
            } },
            dismissButton = { HayTvTextButton(onClick = { backupDialog = false; backupStatus = "" }) { Text("Kapat") } }
        )
        if (remoteResetConfirm) HayTvAlertDialog(
            onDismissRequest = { remoteResetConfirm = false },
            title = { Text("Kumanda ayarları sıfırlansın mı?") },
            text = { Text("Dört profilin özel tuş atamaları ve kumanda süreleri varsayılana döner. Diğer oynatıcı ayarları korunur.") },
            confirmButton = { HayTvTextButton(onClick = {
                clearRemotePending()
                remoteKeyMappings = emptyMap()
                remoteProfile = "tv"
                remoteLongMs = 550
                remoteDoubleMs = 300
                remoteAutoDetect = false
                remoteJoystickEnabled = true
                remoteJoystickThreshold = .60f
                keyCaptureAction = null
                val editor = prefs.edit()
                listOf("tv", "box", "universal", "gamepad").forEach { editor.remove("remote_profile_$it") }
                editor.putString("remote_active_profile", "tv").remove("remote_key_mappings")
                    .putInt("remote_long_ms", 550).putInt("remote_double_ms", 300)
                    .putBoolean("remote_auto_detect", false)
                    .putBoolean("remote_joystick_enabled", true).putFloat("remote_joystick_threshold", .60f).apply()
                remoteResetConfirm = false
                remoteBackupStatus = "Kumanda ayarları sıfırlandı."
            }) { Text("Sıfırla") } },
            dismissButton = { HayTvTextButton(onClick = { remoteResetConfirm = false }) { Text("Vazgeç") } }
        )

        }

        HayTvUiSection {
        if (settingsDialog) HayTvDialog(
            utilitySurface = true, onDismissRequest = {
                settingsDialog = false
                keyCaptureAction = null
                remoteTestMode=false
                HayTvRemoteActionBus.capturingKey = false
            },
            properties = DialogProperties(usePlatformDefaultWidth = false),dialogId="hayplayer_settings_center"
        ) {
            Column(
                Modifier.fillMaxWidth(.94f).fillMaxHeight(.92f).testTag("hayplayer-settings-center")
                    .clip(RoundedCornerShape(20.dp)).background(hayPlayerPanelBrush())
                    .border(1.dp,playerAccent().copy(alpha=.55f),RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                val settingsFirstFocus = remember { FocusRequester() }
                val remoteSectionFocus = remember { FocusRequester() }
                val favoritesSectionFocus = remember { FocusRequester() }
                val sleepSectionFocus = remember { FocusRequester() }
                val navFocus=remember{FocusRequester()}
                val wideSettings=androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp>=700
                val changeSection:(String)->Unit={target->
                    adaptiveSettingsSection=target;keyCaptureAction=null;remoteTestMode=false;HayTvRemoteActionBus.capturingKey=false
                }
                LaunchedEffect(Unit){withFrameNanos{};runCatching{navFocus.requestFocus()}}
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("HayPlayer Ayarları", color = playerPanelInk(), fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                        Text("Oynatma • Kumanda • Görünüm • Kişiselleştirme", color = playerPanelMuted(), fontSize = 11.sp)
                    }
                    HayTvIconButton(onClick = {
                        settingsDialog = false
                        remoteTestMode=false
                        keyCaptureAction = null
                        HayTvRemoteActionBus.capturingKey = false
                    }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Ayarları kapat", tint = playerPanelInk())
                    }
                }
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0x667E9AB8), Color.Transparent))))
                Spacer(Modifier.height(12.dp))
                if(!wideSettings)HayPlayerSettingsNavigation(adaptiveSettingsSection,false,Modifier.fillMaxWidth(),navFocus,changeSection)
                Row(Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                if(wideSettings)HayPlayerSettingsNavigation(adaptiveSettingsSection,true,Modifier.width(190.dp).fillMaxHeight(),navFocus,changeSection)
                key(adaptiveSettingsSection){Column(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(13.dp)).background(hayPlayerPanelBrush()).border(1.dp,playerAccent().copy(alpha=.35f),RoundedCornerShape(13.dp)).padding(12.dp).verticalScroll(rememberScrollState()).onPreviewKeyEvent { event ->
                    val captureAction = keyCaptureAction
                    val keyCode = event.nativeKeyEvent.keyCode
                    if (event.type == KeyEventType.KeyUp && keyCode == capturedRemoteKeyCode) {
                        capturedRemoteKeyCode = -1
                        return@onPreviewKeyEvent true
                    }
                    if (remoteTestMode) {
                        val native = event.nativeKeyEvent
                        if (event.type == KeyEventType.KeyDown && (event.key == Key.Back || event.key == Key.Escape)) {
                            remoteTestMode = false
                        } else {
                            val name = android.view.KeyEvent.keyCodeToString(native.keyCode).removePrefix("KEYCODE_")
                            val elapsed = (native.eventTime - native.downTime).coerceAtLeast(0L)
                            remoteTestResult = "$name • Kod: ${native.keyCode} • ${if (event.type == KeyEventType.KeyUp) "Bırakıldı" else "Basıldı"} • ${elapsed} ms • Tekrar: ${native.repeatCount}"
                        }
                        true
                    } else if (event.type == KeyEventType.KeyDown && captureAction != null) {
                        if (event.key == Key.Back || event.key == Key.Escape) { keyCaptureAction = null; HayTvRemoteActionBus.capturingKey = false }
                        else { capturedRemoteKeyCode = keyCode; bindRemoteKey(captureAction, keyCode) }
                        true
                    } else false
                },
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(HayPlayerSettingsCategory.label(adaptiveSettingsSection),color=playerAccent(),fontSize=21.sp,fontWeight=FontWeight.Bold)
                if(adaptiveSettingsSection == "appearance"){
                val playerThemeId = LocalTheme.current.id
                val modeStyleKey = HayTvApprovedPlayerPolicy.modePreferenceKey(playerThemeId, mediaMode)
                val settingsMode = mediaMode
                var typeOnly by remember(playerThemeId, settingsMode) { mutableStateOf(false) }
                var chooserRevision by remember(playerThemeId, settingsMode) { mutableIntStateOf(0) }
                val canEditType = sourceOwner && modeStyleKey != null
                val useType = typeOnly && canEditType
                val commonKey = HayTvApprovedPlayerPolicy.preferenceKey(playerThemeId)
                val commonStyle = remember(commonKey, chooserRevision) {
                    HayTvApprovedPlayerPolicy.normalize(playerThemeId, prefs.getString(commonKey, null))
                }
                val typeStyle = remember(modeStyleKey, chooserRevision) {
                    modeStyleKey?.let { runCatching { prefs.getString(it, null) }.getOrNull() }
                }
                val activeVisualStyle = if (useType) typeStyle else commonStyle
                val approvedThemeStyle = HayTvApprovedPlayerPolicy.approvedLayout(playerThemeId)
                val modeTitle = when(settingsMode) { "movie" -> "Film"; "series" -> "Dizi"; "radio" -> "Radyo"; else -> "Canlı TV" }
                fun selectStyle(value: String) {
                    if (settingsMode != mediaMode) return
                    if (useType) {
                        if (modeStyleKey == null || !canManageHayTvSources(context)) return
                        prefs.edit().putString(modeStyleKey, value).apply()
                    } else {
                        prefs.edit().putString(commonKey, value).apply()
                    }
                    chooserRevision++
                }
                Text("HayPlayer arayüz tasarımı", color = HayPurpleBright, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f)){
                        Text("Player kontrol güvenli alanı",color=playerPanelInk(),fontSize=13.sp)
                        Text(if(!DisplaySafeAreaPolicy.supported(playerDisplayClass))"TV ekranına özeldir."else "Sistem TV kalibrasyonu: yatay %${playerCalibration.horizontal}, dikey %${playerCalibration.vertical}. Yalnız kontrol katmanı orantılı küçülür.",color=playerPanelMuted(),fontSize=11.sp)
                    }
                    Switch(modifier=Modifier.hayTvFocusOutline(),checked=playerSafeEnabled,
                        enabled=DisplaySafeAreaPolicy.supported(playerDisplayClass)&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN,
                        onCheckedChange={DisplaySafeAreaPrefs.setPlayerControlsEnabled(context,playerDisplayClass,it)})
                }

                Text("Ortak düzeni veya bu içerik türünün bağımsız düzenini seç. Türe özel seçim önceliklidir.", color = playerPanelMuted(), fontSize = 11.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HayTvTextButton(onClick = { typeOnly = false }, modifier = Modifier.weight(1f)) {
                        Text((if (!useType) "✓ " else "") + "Ortak düzen", color = playerPanelInk())
                    }
                    if (canEditType) HayTvTextButton(onClick = { typeOnly = true }, modifier = Modifier.weight(1f)) {
                        Text((if (useType) "✓ " else "") + "Bu türe özel: $modeTitle", color = playerPanelInk())
                    }
                }
                if (useType && modeStyleKey != null) HayTvTextButton(
                    enabled = typeStyle != null, onClick = {
                        if (settingsMode == mediaMode && canManageHayTvSources(context)) {
                            prefs.edit().remove(modeStyleKey).apply()
                            chooserRevision++
                        }
                    }, modifier = Modifier.fillMaxWidth()
                ) { Text(if(typeStyle == null) "✓ Ortak düzen kullanılıyor" else "Ortak düzene dön", color = playerPanelInk()) }
                if (approvedThemeStyle != null) HayTvTextButton(
                    onClick = { selectStyle(HayTvApprovedPlayerPolicy.THEME_AUTO) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text((if (activeVisualStyle == HayTvApprovedPlayerPolicy.THEME_AUTO) "✓ " else "") + approvedThemeStyle.title + " • Tema düzeni", color = playerPanelInk())
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("classic" to "Klasik", "cinema" to "Sinema Camı", "live_center" to "Canlı Merkez").forEach { (key, label) ->
                        val selected = activeVisualStyle == key
                        HayTvTextButton(
                            onClick = { selectStyle(key) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                (if (selected) "✓ " else "") + label,
                                color = if (selected) playerAccent() else playerPanelInk(),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1
                            )
                        }
                    }
                }
                HayTvAdaptiveLayout.values().toList().chunked(2).forEach { options ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        options.forEach { option ->
                            HayTvTextButton(onClick = { selectStyle(option.key) },
                                modifier = Modifier.weight(1f)) {
                                Text((if (activeVisualStyle == option.key) "✓ " else "") + option.label,
                                    color = if (activeVisualStyle == option.key) playerAccent() else playerPanelInk(), maxLines = 1)
                            }
                        }
                    }
                }
                if(sourceOwner){
                    if(currentLogoKey!=null){
                        val customLogo=remember(currentLogoKey,logoRevision){HayTvManualLogoStore.url(context,currentLogoKey)}
                        Text("Seçili kanal / radyo logosu",fontSize=13.sp,color=playerPanelInk())
                        Text(if(customLogo==null)"Sağlayıcı veya varsayılan logo" else "Bu kaynağa ait yerel logo",fontSize=11.sp,color=playerPanelMuted())
                        HayTvTextButton(enabled=!logoBusy,onClick={
                            if(canManageHayTvSources(context)&&latestLogoKey.value==currentLogoKey){
                                logoPick=currentLogoKey to HayTvManualLogoStore.stamp(context,currentLogoKey)
                                runCatching{logoPicker.launch(arrayOf("image/png","image/jpeg","image/webp"))}.onFailure{logoPick=null;logoMessage="Android görsel seçici açılamadı."}
                            }
                        }){Text(if(logoBusy)"Logo hazırlanıyor…" else "PNG / JPEG / WebP görsel seç")}
                        if(customLogo!=null)HayTvTextButton(onClick={
                            if(!confirmLogoReset){armedLogoStamp=HayTvManualLogoStore.stamp(context,currentLogoKey);confirmLogoReset=armedLogoStamp!=null}else{
                                if(latestLogoKey.value==currentLogoKey&&HayTvManualLogoStore.reset(context,currentLogoKey,armedLogoStamp))logoRevision++
                                else logoMessage="Logo veya kaynak değişti."
                                confirmLogoReset=false;armedLogoStamp=null
                            }
                        }){Text(if(confirmLogoReset)"Yerel logoyu kaldırmayı onayla" else "Varsayılan logoya dön")}
                        if(logoMessage.isNotBlank())Text(logoMessage,fontSize=11.sp)
                    }
                    HayTvPanelStudioEditor(context,panelTheme,storedPanelPlacements){kind,expected,next->
                        previewControlDraft(HayTvControlPreviewPolicy.Draft.Panel(kind,expected,next))
                    }
                    val cardSource=sources.firstOrNull{it.id==(currentChannel?.sourceId?:activeSourceId)}
                    if(cardSource!=null){
                        val cardStyle=sourceCardStyles[cardSource.id]?:HayTvSourceCardStylePolicy.Style()
                        HayTvSourceCardStylePanel(cardSource,panelTheme,cardStyle){next->
                            if(currentPanelTheme.value!=panelTheme||!canManageHayTvSources(context)||
                                sources.firstOrNull{it.id==(channels.getOrNull(channelIndex)?.sourceId?:activeSourceId)}!=cardSource)false
                            else HayTvSourceCardStyleStore.save(context,cardSource,panelTheme,cardStyle,next).also{if(it)sourceCardRevision++}
                        }
                    }
                }
                Text("Görüntü oranı",color=playerAccent(),fontWeight=FontWeight.Bold)
                Row(Modifier.fillMaxWidth().focusGroup(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    listOf("Sığdır","Yakınlaştır","Doldur").forEachIndexed{index,label->FilterChip(selected=aspect==index,onClick={aspect=index;prefs.edit().putInt("player_aspect_mode",aspect).apply()},label={Text(label)},modifier=Modifier.hayTvFocusOutline())}
                }
                }
                if(adaptiveSettingsSection == "general"){
                if(sourceOwner){
                    HayTvModePresetPanel(mediaMode,modePreset.state,modePreset.current,modePreset.save)
                    if(!privateSaf)HayTvLocalResumePanel(localResume)
                    val modeAtEdit=mediaMode
                    HayTvQuickControlEditor(panelTheme+"|"+modeAtEdit,storedQuickControls){next->
                        if(currentPanelTheme.value!=panelTheme||currentQuickMode.value!=modeAtEdit||!canManageHayTvSources(context))false
                        else previewControlDraft(HayTvControlPreviewPolicy.Draft.Quick(storedQuickControls,next))
                    }
                }
                HayPlayerSettingSwitch("Yeni içerikleri otomatik oynat","Katalog açıldığında ilk oynatılabilir içerik",autoPlayNewContent){autoPlayNewContent=it;IptvPreferences.setAutoPlay(context,it)}
                HayPlayerSettingSwitch("Sonraki bölüme otomatik geç","Dizi sona erince iptal edilebilir sayaç",autoNextEpisode){autoNextEpisode=it;IptvPreferences.setAutoNext(context,it)}
                if (autoNextEpisode) HayTvTextButton(onClick = {
                    nextEpisodeDelaySeconds = HayTvNextEpisodePolicy.nextDelay(nextEpisodeDelaySeconds)
                    prefs.edit().putInt("next_episode_delay_seconds", nextEpisodeDelaySeconds).apply()
                }) { Text("Sonraki bölüm sayacı: $nextEpisodeDelaySeconds sn") }
                HayPlayerSettingSwitch("Kaldığım yerden başla","Film ve diziye son konumdan devam",resumeEnabled){resumeEnabled=it;prefs.edit().putBoolean("resume_enabled",it).apply()}
                HayPlayerSettingSwitch("Film/dizi kontrolleri açık kalsın","Otomatik gizleme yalnızca TV ve radyoda",keepVodControls){keepVodControls=it;prefs.edit().putBoolean("keep_vod_controls",it).apply()}
                HayPlayerSettingSwitch("Dokunma hareketleri","Çift dokunma, kaydırma, uzun basma; tek dokunma daima etkin",touchGesturesEnabled){touchGesturesEnabled=it;prefs.edit().putBoolean("touch_gestures",it).apply()}
                Text("Akıllı yön tuşları", color = HayPurpleBright, fontWeight = FontWeight.Bold)
                Text("Oynatmada ↑ / ↓ önceki veya sonraki içerik, ← / → desteklenen yayında 10 saniye sarma. OK menüyü açar. Menüde yön tuşları odaklar arasında gezinir. TV/Radyo modunda sayı tuşları liste sırasına göre kanal seçer. Kırmızı: kaynak seçimi, yeşil: TV rehberi veya içerik listesi, sarı: arama, mavi: ayarlar.", color = playerPanelMuted(), fontSize = 11.sp)
                Text("Kontrolleri otomatik gizleme: " + if (controlsHideSeconds == 0) "Kapalı" else "$controlsHideSeconds sn", color = playerPanelInk())
                HayTvSlider(value = controlsHideSeconds.toFloat(), modifier = Modifier.focusRequester(settingsFirstFocus), onValueChange = { controlsHideSeconds = it.toInt(); prefs.edit().putInt("controls_hide_seconds", controlsHideSeconds).apply() }, valueRange = 0f..60f, steps = 59)
                Text("İleri / geri sarma: $seekSeconds saniye", color = playerPanelInk())
                HayTvSlider(value = seekSeconds.toFloat(), onValueChange = { seekSeconds = it.toInt(); prefs.edit().putInt("seek_seconds", seekSeconds).apply() }, valueRange = 5f..60f, steps = 10)
                }
                if(adaptiveSettingsSection == "network"){
                Text("Etkin kaynak: "+(sources.firstOrNull{it.id==activeSourceId}?.name?:"Yok"),color=playerPanelMuted())
                if(sourceOwner)HayTvInitialQualityPanel(initialQuality)
                if(!privateSaf)HayTvCurrentTrackCapabilityPanel(player,entryPlaybackKey,allowed=mayPlaySelectedEntry&&youtubeVideoId==null,ownsTag={frameTracker.owns(it)})
                if(sourceOwner&&currentChannel!=null){
                    val primary=currentChannel
                    val primarySource=sourceById[primary.sourceId]
                    val primaryKey=HayTvExplicitBackupPolicy.key(primarySource,primary)
                    if(primaryKey!=null&&primarySource!=null&&HayTvSourceConsent.accepted(context,primarySource.address,primarySource.type)){
                        val saved=remember(primaryKey,backupRevision){HayTvExplicitBackupStore.read(context,primaryKey)}
                        val candidates=remember(primaryKey,allEntries,sources,lockedChannelKeys,backupRevision){
                            val allowed=consentedBackupSources(sources)
                            allEntries.mapNotNull{item->sourceById[item.sourceId]?.let{source->
                                if(HayTvExplicitBackupPolicy.eligible(primary,primarySource,item,source,lockedChannelKeys,allowed))source to item else null
                            }}
                        }
                        if(saved.isNotEmpty()){
                            Text("Onaylı eşdeğer yayın grubu",fontWeight=FontWeight.Bold,color=playerPanelInk())
                            Text("Bu grupta kaynak kimlikleri, erişimler ve yayın adresleri ayrı kalır. Yalnız sahip tarafından açıkça eşdeğer seçilenler görünür.",fontSize=10.sp,color=playerPanelMuted())
                            Text("Ana: "+primarySource.name.take(64)+" • "+primary.name.take(90),fontSize=11.sp,color=playerPanelInk(),maxLines=2)
                            saved.take(3).forEach{ref->
                                val candidate=candidates.singleOrNull{(s,e)->HayTvExplicitBackupPolicy.key(s,e)==ref.key}
                                if(candidate==null)Text("Eşdeğer kaynak şu anda erişilemiyor.",fontSize=11.sp,color=playerPanelMuted())
                                else{
                                    val (targetSource,target)=candidate
                                    HayTvTextButton(modifier=Modifier.fillMaxWidth(),enabled=!recordingActive&&!recordingFinishing&&!multiViewDialog&&archiveSelection==null&&!localTimeshiftEnabled,onClick={
                                        val current=channels.getOrNull(channelIndex)
                                        if(canManageHayTvSources(context)&&current==primary&&!playerControlsLocked&&!recordingActive&&!recordingFinishing&&
                                            !multiViewDialog&&archiveSelection==null&&!localTimeshiftEnabled&&localTimeshiftUrl==null&&
                                            sources.singleOrNull{it.id==primarySource.id}==primarySource&&sources.singleOrNull{it.id==targetSource.id}==targetSource&&
                                            allEntries.singleOrNull{it.sourceId==target.sourceId&&it.id==target.id}==target&&
                                            HayTvExplicitBackupStore.read(context,primaryKey).contains(ref)&&freshBackupEligibility(primary,primarySource,target,targetSource)&&familyAllowedFresh(target)){
                                            settingsDialog=false;adaptiveTray="none";openEntry(target)
                                        }else playbackError="Eşdeğer yayın, izin veya kayıt durumu değişti."
                                    }){Text(targetSource.name.take(58)+" • "+target.name.take(80),maxLines=2)}
                                }
                            }
                        }
                        HayTvExplicitBackupEditor(primaryKey,saved,candidates){next->
                            val chosen=next.mapNotNull{ref->candidates.singleOrNull{(source,item)->HayTvExplicitBackupPolicy.key(source,item)==ref.key}}
                            if(!canManageHayTvSources(context)||channels.getOrNull(channelIndex)!=primary||
                                sources.firstOrNull{it.id==primarySource.id}!=primarySource||
                                chosen.size!=next.size||chosen.map{it.first.id}.distinct().size!=chosen.size||
                                chosen.any{(source,item)->sources.firstOrNull{it.id==source.id}!=source||
                                    allEntries.singleOrNull{it.sourceId==item.sourceId&&it.id==item.id}!=item||
                                    !freshBackupEligibility(primary,primarySource,item,source)})false
                            else HayTvExplicitBackupStore.save(context,primaryKey,saved,next).also{if(it)backupRevision++}
                        }
                    }
                }
                Text("Oynatma tamponu", color = HayPurpleBright, fontWeight = FontWeight.Bold)
                listOf("fast" to "Hızlı", "balanced" to "Dengeli", "stable" to "Kararlı").forEach { (key, label) ->
                    HayTvTextButton(onClick = { bufferProfile = key; IptvPreferences.setBufferProfile(context, key) }) {
                        Text((if (bufferProfile == key) "✓ " else "") + label)
                    }
                }
                if (bufferProfile != initialBufferProfile) Text("Yeni tampon profili oynatıcı yeniden açıldığında uygulanır.", color = playerPanelMuted(), fontSize = 11.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Otomatik yayın kurtarma", color = playerPanelInk(), modifier = Modifier.weight(1f))
                    Switch(modifier = Modifier.hayTvFocusOutline(), checked = autoRecover, onCheckedChange = { autoRecover = it; IptvPreferences.setAutoReconnect(context, it) })
                }
                HayTvTextButton(onClick={settingsDialog=false;playbackStatsDialog=true}){Text("Bağlantı ve oynatma istatistikleri")}
                }
                if(adaptiveSettingsSection == "remote"){
                Text("Kumanda profili", color = HayPurpleBright, fontWeight = FontWeight.Bold)
                listOf("tv" to "Android TV", "box" to "TV Box", "universal" to "Evrensel", "gamepad" to "Gamepad").forEach { (profile, label) ->
                    HayTvTextButton(onClick = { changeRemoteProfile(profile) }, modifier = if (profile == "tv") Modifier.focusRequester(remoteSectionFocus) else Modifier) {
                        Text((if (remoteProfile == profile) "✓ " else "") + label, color = if (remoteProfile == profile) HayPurpleBright else playerPanelMuted())
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Gamepad otomatik tanıma", color = playerPanelInk(), modifier = Modifier.weight(1f))
                    Switch(modifier = Modifier.hayTvFocusOutline(), checked = remoteAutoDetect, onCheckedChange = {
                        remoteAutoDetect = it
                        prefs.edit().putBoolean("remote_auto_detect", it).apply()
                    })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Analog joystick", color = playerPanelInk(), modifier = Modifier.weight(1f))
                    Switch(modifier = Modifier.hayTvFocusOutline(), checked = remoteJoystickEnabled, onCheckedChange = {
                        remoteJoystickEnabled = it
                        prefs.edit().putBoolean("remote_joystick_enabled", it).apply()
                    })
                }
                Text("Joystick eşiği: ${(remoteJoystickThreshold * 100).toInt()}%", color = playerPanelInk())
                HayTvSlider(value = remoteJoystickThreshold, onValueChange = {
                    remoteJoystickThreshold = it
                    prefs.edit().putFloat("remote_joystick_threshold", it).apply()
                }, valueRange = 0.40f..0.85f, steps = 8)
                HayTvTextButton(onClick = { remoteExport.launch("HayTv-kumanda-profilleri.json") }) { Text("Profilleri dışa aktar") }
                HayTvTextButton(onClick = { remoteImport.launch(arrayOf("application/json", "text/plain")) }) { Text("Profilleri içe aktar") }
                HayTvTextButton(onClick = { remoteResetConfirm = true }) { Text("Kumanda ayarlarını sıfırla") }
                if (remoteBackupStatus.isNotBlank()) Text(remoteBackupStatus, color = playerPanelMuted(), fontSize = 11.sp)
                Text("Uzun basma: $remoteLongMs ms", color = playerPanelInk())
                HayTvSlider(value = remoteLongMs.toFloat(), onValueChange = {
                    remoteLongMs = it.toInt()
                    prefs.edit().putInt("remote_long_ms", remoteLongMs).apply()
                }, valueRange = 350f..1200f, steps = 16)
                Text("Çift basma aralığı: $remoteDoubleMs ms", color = playerPanelInk())
                HayTvSlider(value = remoteDoubleMs.toFloat(), onValueChange = {
                    remoteDoubleMs = it.toInt()
                    prefs.edit().putInt("remote_double_ms", remoteDoubleMs).apply()
                }, valueRange = 200f..600f, steps = 7)
                HayTvTextButton(onClick = {
                    keyCaptureAction = null
                    remoteTestResult = "Kumandada bir tuşa basın."
                    remoteTestMode = true
                }) { Text("Kumanda tuş testi") }
                if (remoteTestMode) {
                    Text("Test açık • Çıkmak için Geri tuşuna basın.", color = HayPurpleBright, fontSize = 11.sp)
                    Text(remoteTestResult, color = playerPanelInk(), fontSize = 12.sp)
                    HayTvTextButton(onClick = { remoteTestMode = false }) { Text("Testi kapat") }
                }
                Text("Kumanda eşlemesi", color = HayPurpleBright, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("short" to "Kısa", "long" to "Uzun", "double" to "Çift").forEach { (mode, label) ->
                        HayTvTextButton(onClick = { remotePressMode = mode; keyCaptureAction = null }) {
                            Text(label, color = if (remotePressMode == mode) HayPurpleBright else playerPanelMuted())
                        }
                    }
                }
                Text("Uzun: $remoteLongMs ms • Çift: $remoteDoubleMs ms. Uzun/çift atanan tuşun kısa işlevini de ayrıca atayın.", color = playerPanelMuted(), fontSize = 11.sp)
                Text(
                    if (keyCaptureAction == null) "Bir işlev için 'Tuş ata' seçip kumandada kullanmak istediğin tuşa bas." else "Şimdi kumandada bir tuşa bas: " + when (keyCaptureAction?.substringAfter("/")) {
                        "play_pause" -> "Oynat / Duraklat"
                        "controls" -> "Kontrolleri göster / gizle"
                        "channel_prev" -> "Önceki kanal / içerik"
                        "channel_next" -> "Sonraki kanal / içerik"
                        "volume_up" -> "Sesi artır"
                        "volume_down" -> "Sesi azalt"
                        "tools" -> "Araçlar menüsü"
                        "library" -> "Kütüphanem"
                        "seek_back" -> "$seekSeconds saniye geri sar"
                        "seek_forward" -> "$seekSeconds saniye ileri sar"
                        "mini_player" -> "Mini oynatıcı"
                        "last_channel" -> "Son izlenen kanal"
                        "epg" -> "Program rehberi"
                        "search" -> "Ara"
                        "history" -> "İzleme geçmişi"
                        else -> "Geri"
                    },
                    color = if (keyCaptureAction == null) playerPanelMuted() else HayPurpleBright,
                    fontSize = 11.sp
                )
                listOf(
                    "play_pause" to "Oynat / Duraklat",
                    "controls" to "Kontrolleri göster / gizle",
                    "channel_prev" to "Önceki kanal / içerik",
                    "channel_next" to "Sonraki kanal / içerik",
                    "volume_up" to "Sesi artır",
                    "volume_down" to "Sesi azalt",
                    "tools" to "Araçlar menüsü",
                    "library" to "Kütüphanem",
                    "seek_back" to "$seekSeconds saniye geri sar",
                    "seek_forward" to "$seekSeconds saniye ileri sar",
                    "mini_player" to "Mini oynatıcı",
                    "last_channel" to "Son izlenen kanal",
                    "epg" to "Program rehberi",
                    "search" to "Ara",
                    "history" to "İzleme geçmişi",
                    "back" to "Geri"
                ).forEach { (action, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, color = playerPanelInk(), modifier = Modifier.weight(1f), fontSize = 12.sp)
                        val mappingKey = if (remotePressMode == "short") action else "$remotePressMode/$action"
                        val assignedCode = remoteKeyMappings[mappingKey]
                        Text(
                            assignedCode?.let { android.view.KeyEvent.keyCodeToString(it).removePrefix("KEYCODE_") } ?: "Varsayılan",
                            color = playerPanelMuted(),
                            fontSize = 10.sp
                        )
                        HayTvTextButton(onClick = { keyCaptureAction = mappingKey; HayTvRemoteActionBus.capturingKey = true }) { Text("Tuş ata") }
                        if (assignedCode != null) {
                            HayTvTextButton(onClick = {
                                remoteKeyMappings = remoteKeyMappings - mappingKey
                                prefs.edit().putString("remote_key_mappings", remoteKeyMappings.entries.joinToString(";") { "${it.key}:${it.value}" }).apply()
                            }) { Text("Sıfırla") }
                        }
                    }
                }
                }
                if(adaptiveSettingsSection == "appearance"){
                if(sourceOwner){
                    HayPlayerSettingSwitch("Sinema ortam rengi","Sinema / tiyatro film-dizi düzeninde gerçek, korumasız video yüzeyinden 16×16 renk ortalaması; kare saklanmaz.",cinemaAmbientOptIn){
                        if(canManageHayTvSources(context)){cinemaAmbientOptIn=it;prefs.edit().putBoolean("cinema_ambient_v1",it).apply()}
                    }
                    if(cinemaAmbientOptIn)Text(cinemaAmbient.status,fontSize=11.sp,color=playerPanelMuted())
                }
                val savedLayout=savedInfoLayout()
                var draftPosition by remember(panelTheme,mediaMode,scopedInfoLayout){ mutableStateOf(savedLayout.position) }
                var draftScale by remember(panelTheme,mediaMode,scopedInfoLayout){ mutableFloatStateOf(savedLayout.scale) }
                var infoTypeOnly by remember(panelTheme,mediaMode,scopedInfoLayout){mutableStateOf(scopedInfoLayout!=null)}
                val isOwner=canManageHayTvSources(context)
                Text("Bilgi kartı yerleşim stüdyosu", color = HayPurpleBright, fontWeight = FontWeight.Bold)
                Text("Önce seç, ardından gerçek oynatma ekranda dene. Referans temaların geniş yerleşimlerinde konum sabit olabilir.",color=playerPanelMuted(),fontSize=11.sp)
                if(isOwner){
                    HayTvTextButton(enabled=scopedInfoLayout==null,onClick={infoTypeOnly=!infoTypeOnly}){
                        Text(if(infoTypeOnly)"Bu tema ve içerik türüne özel" else "Ortak bilgi kartı")
                    }
                    if(scopedInfoLayout!=null)HayTvTextButton(onClick={
                        if(HayTvInfoModeStore.save(context,panelTheme,mediaMode,scopedInfoLayout,null)){
                            infoModeRevision++;infoTypeOnly=false;draftPosition=commonInfoLayout().position;draftScale=commonInfoLayout().scale
                        }
                    }){Text("Ortak bilgi kartına dön")}
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val panelPosLabel = when (draftPosition) { "right" -> "Sağ"; "bottom" -> "Alt"; else -> "Sol" }
                    Text("Bilgi paneli konumu: $panelPosLabel", color = playerPanelInk(), modifier = Modifier.weight(1f), fontSize = 12.sp)
                    HayTvTextButton(onClick = {
                        val opts = listOf("left", "right", "bottom")
                        draftPosition=opts[(opts.indexOf(draftPosition).coerceAtLeast(0)+1)%opts.size]
                    }) { Text("Değiştir") }
                }
                Text("Bilgi paneli boyutu: ${(draftScale * 100).toInt()}%", color = playerPanelInk())
                HayTvSlider(value=draftScale,onValueChange={draftScale=it.coerceIn(.8f,1.2f)},valueRange=.8f..1.2f)
                if(isOwner && HayPlayerLayoutPreviewPolicy.normalize(draftPosition,draftScale)!=savedLayout){
                    HayTvTextButton(onClick={startLayoutPreview(draftPosition,draftScale,entryPlaybackKey,infoTypeOnly)}){Text("15 saniye gerçek ekranda dene")}
                }
                if(!isOwner)Text("Kalıcı görünüm ayarları ana kullanıcı içindir.",color=playerPanelMuted(),fontSize=10.sp)
                HayTvTextButton(onClick={draftPosition=savedLayout.position;draftScale=savedLayout.scale}){Text("Kaydedilmiş ayara dön")}
                }
                if(adaptiveSettingsSection == "favorites"){
                Text("Kilitli kanal: ${lockedChannelKeys.size} • İzleme geçmişi: ${recentEntryKeys.size}", color = playerPanelMuted())
                if(sourceOwner){
                    val reviewedEntry=currentChannel
                    val reviewedSource=reviewedEntry?.let{sourceById[it.sourceId]}
                    val reviewedKey=reviewedEntry?.let{HayTvFamilyAgePolicy.reviewKey(reviewedSource,it)}
                    HayTvFamilyAgePanel(familyState,reviewedEntry,reviewedKey?.let(familyState.reviews::get),reviewedKey!=null,
                        {next->HayTvFamilyAgeStore.save(context,familyState,next)},
                        review@{age->
                            val item=reviewedEntry?:return@review false
                            val key=reviewedKey?:return@review false
                            if(channels.getOrNull(channelIndex)!=item||sources.firstOrNull{it.id==item.sourceId}!=reviewedSource)return@review false
                            val next=HayTvFamilyAgePolicy.editReview(familyState,key,age)?:return@review false
                            HayTvFamilyAgeStore.save(context,familyState,next)
                        })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Favorilerle başlat", color = playerPanelInk(), modifier = Modifier.weight(1f))
                    Switch(modifier = Modifier.hayTvFocusOutline(), checked = startWithFavorites, onCheckedChange = { enabled ->
                        startWithFavorites = enabled
                        prefs.edit().putBoolean("start_with_favorites", enabled).apply()
                        if (enabled && channels.any { IptvVault.isFavorite(favorites, it.id, it.sourceId) }) category = when(mediaMode){"live"->"Favori TV";"radio"->"Favori Radyo";else->"Favoriler"}
                    })
                }
                }
                if(adaptiveSettingsSection == "audio"){
                if(nativeAudioAllowed){
                    HayPlayerAudioStudioPanel(fullAudioStudio,nightVolumeEnabled,mediaMode=="radio")
                    HayTvAudioRoutePanel(outputRoute)
                    if(mediaMode=="radio"){
                        Text(listOf(radioNowPlaying,radioArtist,radioAlbum).filter{it.isNotBlank()}.distinct().joinToString(" • ").ifBlank{"Yayın ses eseri / albüm bilgisi bildirmiyor."},fontSize=11.sp,color=playerPanelMuted(),maxLines=3)
                        HayTvTextButton(onClick={
                            if(!nativeAudioAllowed||!canManageHayTvSources(context))return@HayTvTextButton
                            if(fullSpectrumOptIn)fullSpectrumOptIn=false
                            else if(ContextCompat.checkSelfPermission(context,Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)fullSpectrumOptIn=true
                            else {spectrumRequestScope=entryPlaybackKey;spectrumPermission.launch(Manifest.permission.RECORD_AUDIO)}
                        }){Text(if(fullSpectrumOptIn)"Gerçek ses spektrumunu kapat" else "Gerçek ses spektrumunu aç")}
                        Text(fullSpectrum.status,fontSize=11.sp,color=playerPanelMuted())
                        fullSpectrum.frame?.let{frame->
                            Row(Modifier.fillMaxWidth().height(36.dp),horizontalArrangement=Arrangement.spacedBy(3.dp),verticalAlignment=Alignment.Bottom){
                                frame.bands.forEach{band->Box(Modifier.weight(1f).fillMaxHeight(band.coerceIn(.025f,1f)).clip(RoundedCornerShape(2.dp)).background(playerAccent()))}
                            }
                            Text("Anlık ses düzeyi: %"+(frame.level*100).toInt(),fontSize=10.sp,color=playerPanelMuted())
                        }
                    }
                    if(!privateSaf)HayPlayerSettingSwitch("Android medya denetimi","Bu Player oturumunda yalnız ön planda, yerel medya gizliliği korunur.",systemMediaOptIn){
                        if(nativeAudioAllowed&&canManageHayTvSources(context))systemMediaOptIn=it
                    }
                }
                if(sourceOwner){
                    HayPlayerSettingSwitch("Gece ekran parlaklığı","Yalnız bu pencereye istek; TV donanımı uygulamayabilir, sistem ayarı değişmez.",nightBrightnessOptIn){
                        if(canManageHayTvSources(context)){nightBrightnessOptIn=it;prefs.edit().putBoolean("night_window_brightness_v1",it).apply()}
                    }
                    if(nightBrightnessOptIn){
                        Text("Pencere parlaklığı isteği: %"+(nightBrightnessLevel*100).toInt(),fontSize=11.sp,color=playerPanelMuted())
                        HayTvSlider(value=nightBrightnessLevel,onValueChange={value->
                            if(canManageHayTvSources(context)){nightBrightnessLevel=HayTvNightBrightnessPolicy.normalize(value);prefs.edit().putFloat("night_window_brightness_level_v1",nightBrightnessLevel).apply()}
                        },valueRange=.15f..0.75f)
                        Text(if(nightVolumeEnabled)nightBrightnessStatus else "Gece ses sınırı açıldığında etkinleşir.",fontSize=10.sp,color=playerPanelMuted())
                    }
                }
                Text("Ses seviyesi: ${(volume*100).toInt()}%",color=playerPanelInk())
                HayTvSlider(value=volume,onValueChange={adjustVolume(it-volume)},valueRange=0f..1f)
                HayPlayerSettingSwitch("Sessize al","Sesi aç veya kapat",muted){if(muted!=it)toggleMute()}
                HayPlayerSettingSwitch("Gece ses sınırı","Tekli oynatıcıdaki sesi sınırlar; normal ses tercihini korur.",nightVolumeEnabled){ enabled ->
                    nightVolumeEnabled=enabled
                    prefs.edit().putBoolean("night_volume_enabled", enabled).apply()
                    applyPlayerVolume(player)
                }
                if(nightVolumeEnabled){
                    Text("Ses sınırı: %$nightVolumeLimit · Etkin çıkış: %${(HayTvNightVolumePolicy.output(volume, audioFocusGain, muted, nightVolumeEnabled, nightVolumeLimit)*100).toInt()}",color=playerAccent(),fontWeight=FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).focusGroup(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                        listOf(10,15,25,35,50).forEach{ limit ->
                            FilterChip(selected=nightVolumeLimit==limit,onClick={
                                nightVolumeLimit=limit
                                prefs.edit().putInt("night_volume_limit", limit).apply()
                                applyPlayerVolume(player)
                            },label={Text("%$limit")},modifier=Modifier.hayTvFocusOutline())
                        }
                    }
                    Text("Dinamik aralık sıkıştırması değildir. TV sistem sesi ve çoklu ekran ayrı çalışır; YouTube gömülü oynatıcı kendi kontrollerini de kullanabilir.",color=playerPanelMuted(),fontSize=10.sp)
                }
                HayPlayerSettingSwitch("En yüksek görüntü kalitesini tercih et","Uyarlanabilir kalite yerine en yüksek desteklenen video bit hızını seçer; yavaş ağda takılabilir. 4K garantisi değildir.",highestVideoQuality){
                    initialQuality.end()
                    highestVideoQuality=it;prefs.edit().putBoolean("quality_highest",it).apply()
                    player.trackSelectionParameters=player.trackSelectionParameters.buildUpon().clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                        .setMaxVideoSize(Int.MAX_VALUE,Int.MAX_VALUE).setMaxVideoBitrate(Int.MAX_VALUE).clearViewportSizeConstraints()
                        .setForceLowestBitrate(false).setForceHighestSupportedBitrate(it).build()
                }
                Text("Ekran yenileme hızı",color=playerAccent(),fontWeight=FontWeight.Bold)
                Text("Video FPS: ${refreshMatch.fps?.let{"%.2f".format(it)} ?: "—"} • Ekran: ${refreshMatch.actual?.hz?.let{"%.2f Hz".format(it)} ?: "—"} • Öneri: ${refreshMatch.candidate?.hz?.let{"%.2f Hz".format(it)} ?: "yok"}",color=playerPanelMuted(),fontSize=11.sp)
                Text("Yalnız ana kullanıcı, destekli TV ve gerçek film/dizi FPS'si. Çözünürlük değişmez; mod isteği Android'e bağlıdır. Denemede ekran kısa süre karabilir.",color=playerPanelMuted(),fontSize=10.sp)
                if(refreshMatch.pendingUntil>0){
                    Text("${if(refreshMatch.automaticRequest)"Onaylı mod doğrulanıyor" else "Görüntüyü doğrula"} • ${refreshMatch.secondsLeft} sn",color=playerAccent(),fontWeight=FontWeight.Bold)
                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        if(!refreshMatch.automaticRequest)HayTvTextButton(onClick={refreshMatch.confirm()}){Text("Görüntü iyi")}
                        HayTvTextButton(onClick={refreshMatch.restore()}){Text("Geri al")}
                    }
                }else{
                    if(refreshMatch.appliedMode==null && refreshMatch.candidate!=null && refreshMatch.candidate?.id!=refreshMatch.actual?.id)HayTvTextButton(onClick={
                        if(AdvancedPrefs.get(context).profile==HayalProfile.MAIN && mayPlaySelectedEntry &&
                            player.currentMediaItem?.mediaId==entryPlaybackKey &&
                            player.currentMediaItem?.localConfiguration?.uri?.toString()==activePlaybackUrl &&
                            player.videoFormat?.frameRate==refreshMatch.fps &&
                            playerLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))refreshMatch.preview()
                    }){Text("Önerilen modu 12 sn dene")}
                    if(refreshMatch.appliedMode!=null)HayTvTextButton(onClick={refreshMatch.restore()}){Text("Önceki moda dön")}
                    if(refreshMatch.approvedModes.isNotEmpty())HayPlayerSettingSwitch("Onaylı modları otomatik eşleştir","Yalnız bu oturumda daha önce doğruladığın ekran modları",refreshMatch.autoEnabled){refreshMatch.toggleAuto(it)}
                }
                Text(refreshMatch.status,color=playerPanelMuted(),fontSize=10.sp)
                Text("Oynatma hızı",color=playerAccent(),fontWeight=FontWeight.Bold)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).focusGroup(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                    listOf(.5f,.75f,1f,1.25f,1.5f,2f).forEach{speed->FilterChip(selected=playbackSpeed==speed,onClick={playbackSpeed=speed;player.setPlaybackSpeed(speed)},label={Text("${speed}x")},modifier=Modifier.hayTvFocusOutline())}
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    HayTvTextButton(modifier=Modifier.weight(1f),onClick={settingsDialog=false;openTrackPicker(C.TRACK_TYPE_AUDIO,"Ses dili")}){Text("Ses dili seç")}
                    HayTvTextButton(modifier=Modifier.weight(1f),onClick={settingsDialog=false;openTrackPicker(C.TRACK_TYPE_TEXT,"Altyazı")}){Text("Altyazı seç")}
                }
                Text("Altyazı boyutu: ${subtitleTextSize.toInt()} sp", color = playerPanelInk())
                HayTvSlider(value = subtitleTextSize, onValueChange = {
                    subtitleTextSize = it
                    prefs.edit().putFloat("subtitle_text_size", it).apply()
                }, valueRange = 12f..32f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Radyo ekranını karart", color = playerPanelInk(), modifier = Modifier.weight(1f))
                    Switch(modifier = Modifier.hayTvFocusOutline(), checked = radioScreenOff, onCheckedChange = {
                        radioScreenOff = it
                        prefs.edit().putBoolean("radio_screen_off", it).apply()
                    })
                }
                Text("Altyazı rengi", color = playerPanelInk())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "Beyaz" to android.graphics.Color.WHITE,
                        "Sarı" to android.graphics.Color.YELLOW,
                        "Camgöbeği" to android.graphics.Color.CYAN
                    ).forEach { (label, colorValue) ->
                        FilterChip(modifier = Modifier.hayTvFocusOutline(), selected = subtitleTextColor == colorValue, onClick = {
                            subtitleTextColor = colorValue
                            prefs.edit().putInt("subtitle_text_color", colorValue).apply()
                        }, label = { Text(label) })
                    }
                }
                Text("Altyazı görünümü", color = playerAccent(), fontWeight = FontWeight.Bold)
                Text("Metin altyazıları • Gömülü konumlandırma ve resim altyazıları farklı davranabilir. YouTube ve sistem oynatıcılarına uygulanmaz.", color = playerPanelMuted(), fontSize = 11.sp)
                val caption = subtitleAppearance
                Text("Siyah arka plan opaklığı", color = playerPanelInk(), fontSize = 12.sp)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).focusGroup().testTag("hayplayer_subtitle_options_background"), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    HayTvSubtitleAppearance.backgrounds.forEach { value ->
                        FilterChip(selected = caption.backgroundPercent == value, onClick = { changeSubtitleAppearance(background = value) },
                            label = { Text("%$value") }, modifier = Modifier.hayTvFocusOutline().testTag("hayplayer_subtitle_background_$value"))
                    }
                }
                Text("Yazı kenarı", color = playerPanelInk(), fontSize = 12.sp)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).focusGroup().testTag("hayplayer_subtitle_options_edge"), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf("outline" to "Kontur", "shadow" to "Gölge", "none" to "Yok").forEach { (value, label) ->
                        FilterChip(selected = caption.edge == value, onClick = { changeSubtitleAppearance(edge = value) },
                            label = { Text(label) }, modifier = Modifier.hayTvFocusOutline().testTag("hayplayer_subtitle_edge_$value"))
                    }
                }
                Text("Alt kenar mesafesi (varsayılan konumdaki altyazı)", color = playerPanelInk(), fontSize = 12.sp)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).focusGroup().testTag("hayplayer_subtitle_options_bottom"), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    HayTvSubtitleAppearance.bottoms.forEach { value ->
                        FilterChip(selected = caption.bottomPercent == value, onClick = { changeSubtitleAppearance(bottom = value) },
                            label = { Text("%$value") }, modifier = Modifier.hayTvFocusOutline().testTag("hayplayer_subtitle_bottom_$value"))
                    }
                }
                Text("Yazı biçimi", color = playerPanelInk(), fontSize = 12.sp)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).focusGroup().testTag("hayplayer_subtitle_options_font"), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf("default" to "Normal", "bold" to "Kalın", "mono" to "Eş aralıklı").forEach { (value, label) ->
                        FilterChip(selected = caption.font == value, onClick = { changeSubtitleAppearance(font = value) },
                            label = { Text(label) }, modifier = Modifier.hayTvFocusOutline().testTag("hayplayer_subtitle_font_$value"))
                    }
                }
                AndroidView(factory = { ctx ->
                    androidx.media3.ui.SubtitleView(ctx).apply { setBackgroundColor(android.graphics.Color.DKGRAY) }
                }, update = { preview ->
                    applyHayTvSubtitleAppearance(preview, subtitleTextSize, subtitleTextColor, caption)
                    preview.setCues(listOf(androidx.media3.common.text.Cue.Builder().setText("Örnek altyazı • HayPlayer").build()))
                }, modifier = Modifier.fillMaxWidth().height(104.dp).focusProperties { canFocus = false }.testTag("hayplayer_subtitle_preview"))
                HayTvTextButton(onClick = { changeSubtitleAppearance(0, "outline", 8, "default") }, modifier = Modifier.fillMaxWidth()) {
                    Text("Altyazı görünümünü sıfırla")
                }
                }
                if(adaptiveSettingsSection == "favorites"){
                HayPlayerSettingSwitch("A-Z katalog sırası","Favori sırası ve dizi bölümlerinin kronolojisi korunur",sortCatalogAz){sortCatalogAz=it;IptvPreferences.setSortAz(context,it)}
                Text("Kategori görünürlüğü ve sabitleme", color = HayPurpleBright, fontWeight = FontWeight.Bold)
                if(sourceOwner&&selectedSeries==null)HayTvSourceLayoutExportPanel(context,channels,sources,mediaMode,hiddenSourceGroups,categoryPins,categoryAliases)
                if(sourceOwner&&selectedSeries==null)HayTvSourceGroupVisibilityPanel(context,channels,sources,mediaMode,hiddenSourceGroups){
                    hiddenSourceGroups=HayTvSourceGroupVisibilityStore.read(context);category="Tümü";categoryMemory.clear()
                }
                if(sourceOwner&&selectedSeries==null)HayTvCategoryAliasPanel(context,channels,sources,mediaMode,categoryAliases){
                    categoryAliases=HayTvCategoryAliasStore.read(context);category="Tümü";categoryMemory.clear()
                }

                if (favoriteProfile == HayalProfile.MAIN) {
                    HayPlayerSettingSwitch("Son seçilen kategorilere dön", "Bu Player oturumunda TV, radyo, film ve dizi kataloğunda ayrı ayrı hatırla; sezonlar ve özel kaynak açılışı hariç.", rememberCatalogCategory) { enabled ->
                        rememberCatalogCategory = enabled
                        if (!enabled) categoryMemory.clear()
                        prefs.edit().putBoolean("remember_catalog_category", enabled).apply()
                    }
                    HayTvTextButton(onClick = { categoryMemory.clear() }, modifier = Modifier.fillMaxWidth()) { Text("Hatırlanan kategorileri temizle") }
                }
                Text("Her içerik türünde en çok 8 kategori. Sabitlenenler favori kısayollarından hemen sonra gelir; sezon sırası değişmez.", color = playerPanelMuted(), fontSize = 11.sp)
                categoryItems.filter { it.title !in setOf("Tümü", "Favoriler") }.forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(item.title, color = playerPanelInk(), modifier = Modifier.weight(1f))
                        if (HayTvCategoryPinPolicy.canPin(mediaMode, item.filterKey, selectedSeries != null)) {
                            val pinned = HayTvCategoryPinPolicy.isPinned(categoryPins, mediaMode, item.filterKey)
                            HayTvIconButton(modifier = Modifier.testTag("hayplayer_category_pin_${item.filterKey}"), onClick = {
                                categoryPins = HayTvCategoryPinPolicy.toggle(categoryPins, mediaMode, item.filterKey)
                                prefs.edit().putString("category_pins_v1", categoryPins).apply()
                            }) { Icon(Icons.Rounded.Star, if (pinned) "Sabitlemeyi kaldır" else "Kategori sabitle", tint = if (pinned) HayPurpleBright else playerPanelMuted()) }
                        }
                        Checkbox(modifier = Modifier.hayTvFocusOutline(), checked = item.filterKey !in hiddenCategories, onCheckedChange = { visible ->
                            hiddenCategories = if (visible) hiddenCategories - item.filterKey else hiddenCategories + item.filterKey
                            prefs.edit().putStringSet("hidden_categories", hiddenCategories).apply()
                            if (!visible && category == item.filterKey) category = "Tümü"
                        })
                    }
                }
                Text("Favori kanal sıralaması", color = HayPurpleBright, fontWeight = FontWeight.Bold)
                val favoriteSettingsEntries = channels.filter { IptvVault.isFavorite(favorites, it.id, it.sourceId) }
                    .sortedWith(compareBy<IptvEntry> {
                        val key = it.sourceId + "|" + it.id
                        favoriteOrderKeys.indexOf(key).let { index -> if (index < 0) Int.MAX_VALUE else index }
                    }.thenBy { it.name.lowercase(Locale("tr", "TR")) })
                if (favoriteSettingsEntries.isEmpty()) {
                    Text("Bu kategoride henüz favori kanal yok.", color = playerPanelMuted(), fontSize = 11.sp)
                }
                favoriteSettingsEntries.forEachIndexed { favoriteIndex, entry ->
                    val key = entry.sourceId + "|" + entry.id
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(entry.name, color = playerPanelInk(), modifier = Modifier.weight(1f), maxLines = 1)
                        HayTvIconButton(modifier = if (favoriteIndex == 0) Modifier.focusRequester(favoritesSectionFocus) else Modifier, onClick = {
                            val order = favoriteSettingsEntries.map { it.sourceId + "|" + it.id }.toMutableList()
                            val index = order.indexOf(key)
                            if (index > 0) {
                                val previous = order[index - 1]
                                order[index - 1] = order[index]
                                order[index] = previous
                                favoriteOrderKeys = order
                                IptvVault.setFavoriteOrder(context, order)
                            }
                        }) { Icon(Icons.Rounded.ArrowUpward, "Yukarı taşı", tint = playerPanelInk()) }
                        HayTvIconButton(onClick = {
                            val order = favoriteSettingsEntries.map { it.sourceId + "|" + it.id }.toMutableList()
                            val index = order.indexOf(key)
                            if (index >= 0 && index < order.lastIndex) {
                                val next = order[index + 1]
                                order[index + 1] = order[index]
                                order[index] = next
                                favoriteOrderKeys = order
                                IptvVault.setFavoriteOrder(context, order)
                            }
                        }) { Icon(Icons.Rounded.ArrowDownward, "Aşağı taşı", tint = playerPanelInk()) }
                    }
                }
                }
                if(adaptiveSettingsSection == "diagnostics"){
                    HayTvDeviceCodecPanel(context)
                    HayTvSettingsDiagnosticsPanel(context)
                }
                if(adaptiveSettingsSection == "sleep"){
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (sleepTimerMinutes == 0) "Uyku zamanlayıcısı: Kapalı" else "Uyku zamanlayıcısı: ${sleepTimerMinutes} dk", color = playerPanelInk(), modifier = Modifier.weight(1f))
                    listOf(0, 15, 30, 60, 90).forEach { minutes ->
                        HayTvTextButton(modifier = if (minutes == 0) Modifier.focusRequester(sleepSectionFocus) else Modifier, onClick = { sleepTimerMinutes = minutes }) { Text(if (minutes == 0) "Kapat" else minutes.toString(), color = if (sleepTimerMinutes == minutes) HayPurpleBright else playerPanelInk()) }
                    }
                }
                HayTvTextButton(onClick = { settingsDialog=false;pinInput = ""; pinError = ""; pinSetupDialog = true }) { Text("Ebeveyn PIN'ini ayarla / değiştir") }
                }
                }} // section content
                } // responsive settings split
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .10f)))
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Değişiklikler otomatik kaydedilir", color = playerPanelMuted(), fontSize = 10.sp, modifier = Modifier.weight(1f))
                    HayTvTextButton(onClick = { settingsDialog = false; keyCaptureAction = null; remoteTestMode = false; HayTvRemoteActionBus.capturingKey = false }) { Text("TAMAM", color = playerAccent(), fontWeight = FontWeight.Bold) }
                }
            }
        }

        }

        HayTvUiSection {
        if(discoveryDialog)HayTvDiscoveryDialog(context,allEntries,sources,lockedChannelKeys,
            freshAllowed={entry,source->canManageHayTvSources(context)&&!playerControlsLocked&&familyAllowedFresh(entry)&&
                entry.sourceId+"|"+entry.id !in lockedChannelKeys&&sources.singleOrNull{it.id==source.id}==source&&
                allEntries.singleOrNull{it.sourceId==entry.sourceId&&it.id==entry.id}==entry&&HayTvSourceConsent.accepted(context,source.address,source.type)},
            onClose={discoveryDialog=false},onOpen={entry,source->
                if(!canManageHayTvSources(context)||playerControlsLocked||entry.sourceId+"|"+entry.id in lockedChannelKeys||
                    !familyAllowedFresh(entry)||sources.singleOrNull{it.id==source.id}!=source||
                    allEntries.singleOrNull{it.sourceId==entry.sourceId&&it.id==entry.id}!=entry||!HayTvSourceConsent.accepted(context,source.address,source.type))false
                else{discoveryDialog=false;adaptiveTray="none";openEntry(entry);true}
            })
        if(playQueueDialog)HayTvPlayQueueDialog(context,allEntries,sources,currentChannel,playQueue,::familyAllowedFresh,
            onClose={playQueueDialog=false},onPlay={request->
                if(!freshQueueStartAllowed())false else{
                    val next=playQueue.start(request,allEntries,sources,manualSelectionGeneration.toLong()+1,::familyAllowedFresh)
                    if(next==null)false else if(!freshQueueStartAllowed()||next.sourceId+"|"+next.id in lockedChannelKeys||!familyAllowedFresh(next)){playQueue.stop();false}
                    else{playQueueDialog=false;adaptiveTray="none";openEntry(next);true}
                }
            })
        if (watchCollectionsOpen && sourceOwner) {
            HayTvWatchCollectionDialog(context, allEntries, sources,
                onFreshEntry = { HayTvWatchCollections.resolveFresh(context,it,allEntries,sources) },
                onOpen = { entry -> watchCollectionsOpen = false; openEntry(entry) },
                onDismiss = { watchCollectionsOpen = false })
        }
        sceneBookmarkScope?.takeIf { it == activeSceneScope }?.let { bookmarkScope ->
            HayTvSceneBookmarkDialog(context, scope = bookmarkScope,
                currentPlayback = { currentScenePlayback() },
                onSeek = { bookmark, expectedScope ->
                    val current = currentScenePlayback()
                    if (current == null || current.scope != expectedScope ||
                        !HayTvSceneBookmarkPolicy.canJump(bookmark, current) ||
                        HayTvSceneBookmarkStore.forContent(context, expectedScope.mediaKey)?.contains(bookmark) != true) false
                    else runCatching { player.seekTo(bookmark.positionMs); true }.getOrDefault(false)
                },
                onDismiss = { sceneBookmarkScope = null }
            )
        }
        if (infoDialog) HayTvAlertDialog(
            onDismissRequest = { infoDialog = false }, containerColor = HayPanel,
            title = { Text(
                when {
                    isLiveContent -> "Kanal bilgisi"
                    currentChannel?.kind == "episode" -> "Dizi ve bölüm bilgisi"
                    else -> "Film bilgisi"
                }, color = Color.White
            ) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(currentChannel?.name ?: "İçerik seçilmedi", color = Color.White)
                if (selectedSeries != null) Text("Dizi: ${selectedSeries?.name}", color = HayTextMuted)
                Text(currentChannel?.group ?: "Kategori bilgisi yok", color = HayTextMuted)
                Text(guide.currentProgram?.title ?: currentChannel?.description ?: "Program bilgisi bulunamadı", color = HayTextMuted)
                if (currentChannel?.genre?.isNotBlank() == true) Text("Tür: ${currentChannel?.genre}", color = HayTextMuted)
                if (currentChannel?.releaseYear?.isNotBlank() == true) Text("Yıl: ${currentChannel?.releaseYear}", color = HayTextMuted)
                if (playbackError.isNotBlank()) Text(playbackError, color = Color(0xFFFF9A9A))
            } },
            confirmButton = {
                Row {
                    currentChannel?.let { item ->
                        HayTvTextButton(onClick = {
                            val key = item.sourceId + "|" + item.id
                            if (key in lockedChannelKeys) {
                                if (!hasParentalPinConfigured()) {
                                    pinError = "Kilidi kaldırmak için önce ebeveyn PIN'i oluştur."
                                    pinInput = ""
                                    pinSetupDialog = true
                                } else {
                                    pendingUnlockKey = key
                                    pinInput = ""
                                    pinError = ""
                                    pinDialog = true
                                }
                            } else {
                                lockedChannelKeys = lockedChannelKeys + key
                                prefs.edit().putStringSet("locked_channels", lockedChannelKeys).apply()
                                if (!hasParentalPinConfigured()) {
                                    pinInput = ""
                                    pinError = ""
                                    pinSetupDialog = true
                                }
                            }
                        }) { Text(if (currentChannel?.let { isEntryLocked(it) } == true) "Kilidi kaldır" else "Kanalı kilitle") }
                    }
                    if (sceneAvailable) HayTvTextButton(onClick = { openSceneBookmarks() }) { Text("Sahne işareti") }
                    HayTvTextButton(onClick = { infoDialog = false }) { Text("Kapat") }
                }
            }
        )
        }

    }
}


// Keep ActivityResult registration and the per-request state outside PlayerContent's
// large method. ART has rejected register types in the old monolithic DEX method.
private class PlayerRecordingActions(
    private val choose:(String)->Unit,val pickTarget:()->Unit,val export:(String)->Unit,
    val retryTarget:(String)->Unit,val chooseFolder:(String)->Unit
){
    fun chooseDrive(retryId:String="")=choose(retryId)
}
@Composable
private fun HayTvPlayerSession.rememberPlayerRecordingActions(scope:kotlinx.coroutines.CoroutineScope):PlayerRecordingActions {
    var driveRecordAccount by remember { mutableStateOf("") }
    var driveRetryId by remember { mutableStateOf("") }
    var folderRetryId by remember { mutableStateOf("") }
    fun driveSelectionError(message:String){
        if(driveRetryId.isNotBlank())recordExportStatus=message
        else if(recordPlanDialog&&recordTargetMode=="Bulut"){recordTargetUri="";recordTargetError=message}
        driveRetryId="";driveSelectionBusy=false;driveRecordAccount=""
    }
    fun finishDriveSelection(account:String){
        if(driveRetryId.isNotBlank()){
            val id=driveRetryId
            driveRetryId=""
            scope.launch{
                try{
                    if(!canManageHayTvSources(context))return@launch
                    val queued=HayTvDriveRecording.enqueue(context,account,id)
                    recordExportStatus=if(queued)"Google Drive aktarımı sıraya alındı." else "Bu kayıt için önceki aktarım sürüyor; yeni hedefe başlanmadı."
                    driveUploadStatuses=driveUploadStatuses+(id to HayTvDriveRecording.status(context,id))
                }catch(cancel:kotlinx.coroutines.CancellationException){throw cancel}
                catch(_:Exception){recordExportStatus="Google Drive aktarımı sıraya alınamadı; yerel kayıt korundu."}
                finally{driveSelectionBusy=false;driveRecordAccount=""}
            }
            return
        }else if(recordPlanDialog&&recordTargetMode=="Bulut"){
            recordTargetUri=HayTvDriveRecording.PREFIX+account;recordTargetError=""
        }
        driveSelectionBusy=false
    }
    val recordDriveConsent=rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()){result->
        if(result.resultCode==android.app.Activity.RESULT_OK&&driveRecordAccount.isNotBlank()){
            val auth=runCatching{com.google.android.gms.auth.api.identity.Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(result.data)}.getOrNull()
            if(auth!=null&&HayTvDriveRecording.granted(auth))finishDriveSelection(driveRecordAccount)
            else driveSelectionError("Google Drive dosya izni doğrulanamadı.")
        }else driveSelectionError("Google Drive izni verilmedi.")
    }
    val recordDrivePicker=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){result->
        val name=result.data?.getStringExtra(android.accounts.AccountManager.KEY_ACCOUNT_NAME).orEmpty()
        val type=result.data?.getStringExtra(android.accounts.AccountManager.KEY_ACCOUNT_TYPE).orEmpty()
        if(result.resultCode==android.app.Activity.RESULT_OK&&type=="com.google"&&name.isNotBlank()&&(driveRetryId.isNotBlank()||recordPlanDialog&&recordTargetMode=="Bulut")){
            driveRecordAccount=name
            com.google.android.gms.auth.api.identity.Identity.getAuthorizationClient(context).authorize(HayTvDriveRecording.authorization(name))
                .addOnSuccessListener{auth->
                    if(driveSelectionBusy&&driveRecordAccount==name){
                        if(auth.hasResolution()){
                            val pending=auth.pendingIntent
                            if(pending!=null)runCatching{recordDriveConsent.launch(androidx.activity.result.IntentSenderRequest.Builder(pending.intentSender).build())}.onFailure{driveSelectionError("Google izin ekranı açılamadı.")}
                            else driveSelectionError("Google izin ekranı bulunamadı.")
                        }else if(HayTvDriveRecording.granted(auth))finishDriveSelection(name)
                        else driveSelectionError("Google Drive dosya izni alınamadı.")
                    }
                }.addOnFailureListener{if(driveSelectionBusy&&driveRecordAccount==name)driveSelectionError("Google Drive yetkilendirmesi başarısız. Google Play Hizmetleri ve OAuth yapılandırmasını kontrol et.")}
        }else driveSelectionError("Google hesabı seçilmedi.")
    }
    fun chooseRecordingDrive(retryId:String=""){
        if(driveSelectionBusy)return
        driveRetryId=retryId
        driveRecordAccount=""
        if(retryId.isBlank()){recordTargetUri="";recordTargetError=""}
        driveSelectionBusy=true
        runCatching{
            recordDrivePicker.launch(android.accounts.AccountManager.newChooseAccountIntent(null,null,arrayOf("com.google"),null,null,null,null))
        }.onFailure{driveSelectionError("Google hesap seçici bu cihazda açılamadı.")}
    }
    fun queueSelectedTarget(id:String,address:String){
        if(!canManageHayTvSources(context)){driveSelectionBusy=false;return}
        scope.launch{
            try{
                if(!canManageHayTvSources(context))return@launch
                val queued=HayTvDriveRecording.enqueueTarget(context,address,id)
                recordExportStatus=if(queued)"Hedef aktarımı sıraya alındı." else "Bu kayıt için önceki aktarım sürüyor; yeni hedefe başlanmadı."
                driveUploadStatuses=driveUploadStatuses+(id to HayTvDriveRecording.status(context,id))
            }catch(cancel:kotlinx.coroutines.CancellationException){throw cancel}
            catch(_:Exception){recordExportStatus="Hedef aktarımı sıraya alınamadı; yerel kayıt korundu."}
            finally{driveSelectionBusy=false}
        }
    }
    val recordTargetPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()){uri->
        if(folderRetryId.isNotBlank()){
            val id=folderRetryId;folderRetryId=""
            if(uri!=null&&canManageHayTvSources(context)){
                val result=runCatching{HayalSafTarget.persist(context,uri)}
                if(result.isSuccess)queueSelectedTarget(id,result.getOrThrow().toString())
                else{driveSelectionBusy=false;recordExportStatus="Klasör için kalıcı yazma izni alınamadı."}
            }else{driveSelectionBusy=false;recordExportStatus="Hedef klasör seçilmedi."}
        }else if(uri!=null&&recordPlanDialog&&recordTargetMode in setOf("USB","Bulut klasörü")&&(recordTargetMode!="Bulut klasörü"||canManageHayTvSources(context))){
            val result=runCatching{HayalSafTarget.persist(context,uri)}
            if(result.isSuccess){recordTargetUri=result.getOrThrow().toString();recordTargetError=""}
            else{recordTargetUri="";recordTargetError="Klasör için kalıcı yazma izni alınamadı."}
        }
    }
    val recordExportFile=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){uri->
        if(uri!=null&&canManageHayTvSources(context)&&!recordDeletionRunning&&!recordExportRunning)scope.launch{
            val ids=recordExportIds.toSet();recordExportRunning=true
            try{
                recordExportStatus="Yedekleniyor…"
                val result=runCatching{HayTvRecordings.export(context,uri,ids)}
                recordExportStatus=result.fold({"$it kayıt yedeklendi."},{"Yedekleme başarısız."})
                android.widget.Toast.makeText(context,recordExportStatus,android.widget.Toast.LENGTH_LONG).show()
            }finally{recordExportRunning=false;recordExportIds=emptySet()}
        }
    }
    return PlayerRecordingActions(
        {chooseRecordingDrive(it)},
        {recordTargetPicker.launch(null)},
        {recordExportFile.launch(it)},
        {id->
            if(!driveSelectionBusy&&canManageHayTvSources(context)){
                val target=HayTvDriveRecording.pendingTarget(context,id)
                if(target==null)recordExportStatus="Önce bir kayıt hedefi seç."
                else if(target.startsWith(HayTvDriveRecording.PREFIX))chooseRecordingDrive(id)
                else{driveSelectionBusy=true;queueSelectedTarget(id,target)}
            }
        },
        {id->
            if(!driveSelectionBusy&&canManageHayTvSources(context)){
                folderRetryId=id;driveSelectionBusy=true
                runCatching{recordTargetPicker.launch(null)}.onFailure{
                    folderRetryId="";driveSelectionBusy=false;recordExportStatus="Android klasör seçici açılamadı."
                }
            }
        }
    )
}

internal fun canManageHayTvSources(context:android.content.Context):Boolean =
    HayalSections.enabled(context,"player") && AdvancedPrefs.get(context).profile == HayalProfile.MAIN

private class PlayerFileActions(val requestCaptionPermission:(String)->Unit,val exportBackup:(String)->Unit,
    val importBackup:(Array<String>)->Unit,val choosePlaylist:(Array<String>)->Unit)
@Composable
private fun HayTvPlayerSession.rememberPlayerFileActions():PlayerFileActions {
    val captionPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        captionPermissionGranted = granted
        if (granted) captionEnabled = true else captionStatus = "Canlı altyazı için mikrofon izni gerekli."
    }

    val exportBackupFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null && canManageHayTvSources(context)) {
            backupStatus = runCatching {
                val data = IptvVault.exportBackup(context, backupPassphrase)
                context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(data) }
                    ?: error("Yedek dosyası oluşturulamadı.")
                "Kaynak ve favori yedeği güvenli biçimde kaydedildi."
            }.getOrElse { it.message ?: "Yedek oluşturulamadı." }
        }
    }
    val importBackupFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && canManageHayTvSources(context)) {
            backupStatus = runCatching {
                val data = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error("Yedek dosyası okunamadı.")
                val count = IptvVault.importBackup(context, data, backupPassphrase)
                sources = IptvVault.load(context)
                favorites = IptvVault.favorites(context)
                favoriteOrderKeys = IptvVault.favoriteOrder(context)
                startWithFavorites = prefs.getBoolean("start_with_favorites", false)
                "$count kaynak ve favoriler geri yüklendi."
            }.getOrElse { it.message ?: "Yedek geri yüklenemedi." }
        }
    }
    val choosePlaylistFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && canManageHayTvSources(context)) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            sourceUrl = uri.toString()
            sourceError = ""
        }
    }
    return PlayerFileActions({captionPermissionLauncher.launch(it)},{if(canManageHayTvSources(context))exportBackupFile.launch(it)},{if(canManageHayTvSources(context))importBackupFile.launch(it)},{if(canManageHayTvSources(context))choosePlaylistFile.launch(it)})
}
private data class PlayerEngine(val player:ExoPlayer,val httpDataSourceFactory:DefaultHttpDataSource.Factory)
@Composable
private fun HayTvPlayerSession.rememberPlayerEngine():PlayerEngine {
    val httpDataSourceFactory = remember(context) {
        DefaultHttpDataSource.Factory()
            .setUserAgent("HayalOS/4.4.0 (Android TV)")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(8_000)
            .setReadTimeoutMs(10_000)
    }
    val player = remember(context) {
        val buffer = when (initialBufferProfile) {
            "fast" -> intArrayOf(2_000, 12_000, 350, 1_100)
            "stable" -> intArrayOf(30_000, 90_000, 2_500, 5_000)
            else -> intArrayOf(15_000, 50_000, 650, 1_800)
        }
        val backBufferMs = if (initialBufferProfile == "fast") 5_000 else 12_000
        ExoPlayer.Builder(context)
            .setBandwidthMeter(androidx.media3.exoplayer.upstream.DefaultBandwidthMeter.Builder(context)
                .setInitialBitrateEstimate(7_000_000L).build())
            .setRenderersFactory(androidx.media3.exoplayer.DefaultRenderersFactory(context).setEnableDecoderFallback(true))
            .setLoadControl(androidx.media3.exoplayer.DefaultLoadControl.Builder()
                .setBufferDurationsMs(buffer[0], buffer[1], buffer[2], buffer[3])
                .setPrioritizeTimeOverSizeThresholds(true)
                .setBackBuffer(backBufferMs, true)
                .build())
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(context, httpDataSourceFactory)))
            // Audio focus is owned by HayalAudioFocusCoordinator in PlayerAudioLifecycle;
            // letting ExoPlayer also request AUDIOFOCUS_GAIN causes self-inflicted AUDIOFOCUS_LOSS.
            .setAudioAttributes(androidx.media3.common.AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), false)
            .setHandleAudioBecomingNoisy(true)
            .build()
    }
    return PlayerEngine(player,httpDataSourceFactory)
}
@Composable
private fun HayTvEpgCorrectionBar(offset: Int, onChange: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().testTag("hayplayer-epg-time-correction"),verticalArrangement=Arrangement.spacedBy(3.dp)) {
        Text("Kanal EPG saat düzeltmesi · ${if(offset>0) "+" else ""}$offset dk",color=playerAccent(),fontSize=10.sp,fontWeight=FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            HayPlayerKey(null,"−30 dk",28.dp,Modifier.weight(1f),enabled=offset > -HayTvEpgOffsetPolicy.MAX_MINUTES) { onChange(offset-30) }
            HayPlayerKey(null,"Sıfırla",28.dp,Modifier.weight(1f),enabled=offset != 0) { onChange(0) }
            HayPlayerKey(null,"+30 dk",28.dp,Modifier.weight(1f),enabled=offset < HayTvEpgOffsetPolicy.MAX_MINUTES) { onChange(offset+30) }
        }
        Text("Yeni kayıt ve hatırlatıcı seçimi düzeltilmiş saati kullanır; önceki planlar değişmez. Arşiv adreslerinde sağlayıcının özgün zamanı korunur.",color=playerPanelMuted(),fontSize=9.sp)
    }
}

private fun HayTvPlayerSession.epgOffsetFor(entry: IptvEntry): Int = runCatching {
    HayTvEpgOffsetPolicy.normalize(prefs.getInt(HayTvEpgOffsetPolicy.key(entry.sourceId, entry.id), 0))
}.getOrDefault(0)

private data class PlayerModePresetController(val state:HayTvModePresetPolicy.State,val current:HayTvModePresetPolicy.Preset,val save:(HayTvModePresetPolicy.State)->Boolean)
@Composable
private fun HayTvPlayerSession.rememberModePresetController(player:ExoPlayer,owner:Boolean):PlayerModePresetController{
    val mode=mediaMode
    var revision by remember{mutableIntStateOf(0)}
    val state=remember(mode,owner,revision){if(owner)HayTvModePresetStore.read(context,mode)else HayTvModePresetPolicy.State()}
    var wasApplied by remember{mutableStateOf(false)}
    var baselineSpeed by remember{mutableFloatStateOf(1f)}
    LaunchedEffect(mode,owner,state.selected,player){
        val preset=state.selected
        if(preset!=null&&owner){
            if(!wasApplied)baselineSpeed=playbackSpeed
            aspect=preset.aspect;playbackSpeed=preset.speed;seekSeconds=preset.seek;controlsHideSeconds=preset.hide
            highestVideoQuality=preset.highest
            val cap=HayTvModePresetPolicy.cap(prefs.getBoolean("night_volume_enabled",false),prefs.getInt("night_volume_limit",25),preset.cap)
            nightVolumeEnabled=cap.first;nightVolumeLimit=cap.second;wasApplied=true
        }else if(wasApplied){
            aspect=prefs.getInt("player_aspect_mode",0).coerceIn(0,2)
            seekSeconds=prefs.getInt("seek_seconds",10).coerceIn(5,60);controlsHideSeconds=prefs.getInt("controls_hide_seconds",8).coerceIn(0,60)
            highestVideoQuality=prefs.getBoolean("quality_highest",false);playbackSpeed=baselineSpeed
            nightVolumeEnabled=prefs.getBoolean("night_volume_enabled",false)
            nightVolumeLimit=HayTvNightVolumePolicy.normalizeLimit(prefs.getInt("night_volume_limit",25));wasApplied=false
        }else return@LaunchedEffect
        player.setPlaybackSpeed(playbackSpeed);player.trackSelectionParameters=player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO).setMaxVideoSize(Int.MAX_VALUE,Int.MAX_VALUE).clearViewportSizeConstraints().setForceHighestSupportedBitrate(highestVideoQuality).build()
        applyPlayerVolume(player)
    }
    val current=HayTvModePresetPolicy.Preset("Ön ayar",aspect,playbackSpeed,seekSeconds,controlsHideSeconds,highestVideoQuality,
        if(nightVolumeEnabled)nightVolumeLimit else 0)
    val save:(HayTvModePresetPolicy.State)->Boolean = save@{next->
        if(mediaMode!=mode||!canManageHayTvSources(context))return@save false
        val ok=HayTvModePresetStore.save(context,mode,state,next);if(ok)revision++;ok
    }
    return PlayerModePresetController(state,current,save)
}

private data class PlayerManualEpgState(val entries:List<IptvEntry>,val saved:Map<String,String>,val applied:Map<String,String>,
    val sourceScope:String,val editableTarget:String?,val save:(String)->Boolean)
@Composable
private fun HayTvPlayerSession.rememberManualEpgState(guideSource:IptvSource?,currentChannel:IptvEntry?,sourceOwner:Boolean):PlayerManualEpgState {
    val guideEntries=remember(guideSource,allEntries){allEntries.filter{it.sourceId==guideSource?.id&&it.kind=="live"}}
    val savedGuideMappings=remember(guideSource,epgMappingRevision) {
        guideSource?.let{HayTvEpgManualMappingStore.read(context,it)}.orEmpty()
    }
    val guideMappings=remember(guideSource,guideEntries,lockedChannelKeys,savedGuideMappings) {
        guideSource?.let{HayTvEpgManualMappingPolicy.effective(it,guideEntries,lockedChannelKeys,savedGuideMappings)}.orEmpty()
    }
    val editableGuideTarget=remember(epgDialog,sourceOwner,guideSource,currentChannel,guideEntries,lockedChannelKeys,playerControlsLocked) {
        if(!epgDialog||!sourceOwner||playerControlsLocked)null else guideSource?.let{source->currentChannel?.let{
            HayTvEpgManualMappingPolicy.eligibleTarget(source,it,guideEntries,lockedChannelKeys)
        }}
    }
    val saveGuideMapping:(String)->Boolean = save@{raw->
        val source=guideSource?:return@save false
        val target=editableGuideTarget?:return@save false
        val current=channels.getOrNull(channelIndex)?:return@save false
        if(!epgDialog||!canManageHayTvSources(context)||playerControlsLocked||sources.firstOrNull{it.id==source.id}!=source||
            HayTvEpgManualMappingPolicy.eligibleTarget(source,current,allEntries,lockedChannelKeys)!=target)return@save false
        if(!HayTvEpgManualMappingStore.save(context,source,target,raw,savedGuideMappings[target]))return@save false
        epgSnapshot=null;epgCache.remove(source);epgMappingRevision++;epgRefreshSignal++
        true
    }
    val scope=remember(guideSource){guideSource?.let{HayTvEpgManualMappingPolicy.scopeKey(it)}.orEmpty()}
    return PlayerManualEpgState(guideEntries,savedGuideMappings,guideMappings,scope,editableGuideTarget,saveGuideMapping)
}

private data class PlayerGuideSnapshot(val channelPrograms:List<IptvProgram>,val guideNow:Long,val currentProgram:IptvProgram?,
    val nextProgram:IptvProgram?,val guideDayStart:Long,val selectedDayPrograms:List<IptvProgram>,val fullGuideEntries:List<Pair<IptvEntry,List<IptvProgram>>>, val singleGenres:List<String>, val fullGenres:List<String>)
@Composable
private fun HayTvPlayerSession.rememberPlayerGuide(programs:List<IptvProgram>,currentChannel:IptvEntry?,guideSource:IptvSource?,
    correctionAllowed:Boolean, correctionRevision:Int,manualTargets:Set<String>):PlayerGuideSnapshot {
    val epgIndex = remember(programs) { programs.groupBy { it.channelId.trim().lowercase(Locale.ROOT) } }
    val epgNameIndex = remember(epgIndex) { epgIndex.keys.groupBy { key -> key.filter(Char::isLetterOrDigit) } }
    val channelPrograms = remember(epgIndex, currentChannel?.sourceId, currentChannel?.id, currentChannel?.epgId, currentChannel?.name, correctionAllowed, correctionRevision,manualTargets) {
        val entry = currentChannel
        if (entry == null) emptyList() else {
            val exact = listOf(entry.epgId, entry.id).filter { it.isNotBlank() }.distinct().flatMap { epgIndex[it.trim().lowercase(Locale.ROOT)].orEmpty() }
            val manualTarget=HayTvEpgManualMappingPolicy.target(entry)?.takeIf{it in manualTargets}
            val matched = if(manualTarget!=null)epgIndex[manualTarget].orEmpty()
                else if (exact.isNotEmpty()) exact else epgNameIndex[entry.name.lowercase(Locale.ROOT).filter(Char::isLetterOrDigit)].orEmpty().flatMap { epgIndex[it].orEmpty() }
            val offset = if (correctionAllowed) epgOffsetFor(entry) else 0
            matched.distinctBy { Triple(it.channelId, it.startMillis, it.endMillis) }.map { HayTvEpgOffsetPolicy.adjust(it, offset) }.sortedBy { it.startMillis }
        }
    }
    val guideNow = System.currentTimeMillis()
    val currentProgram = channelPrograms.firstOrNull { it.startMillis <= guideNow && it.endMillis > guideNow }
    val nextProgram = channelPrograms.firstOrNull { it.startMillis > guideNow }
    val todayKey = HayTvGuidePolicy.dayKey(guideNow)
    val guideDayStart = remember(guideDayOffset, todayKey) {
        java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0); add(java.util.Calendar.DAY_OF_YEAR, guideDayOffset) }.timeInMillis
    }
    val guideDayEnd = remember(guideDayStart) { java.util.Calendar.getInstance().apply { timeInMillis = guideDayStart; add(java.util.Calendar.DAY_OF_YEAR, 1) }.timeInMillis }
    // Only active time filters depend on the clock, so the full catalog is not
    // rebuilt on every playback progress tick.
    val guideFilterNow = remember(guideStatusFilter, if (guideStatusFilter != HayTvGuideStatus.ALL) clock else "") { System.currentTimeMillis() }
    val selectedDayPrograms = remember(channelPrograms, guideDayStart, guideDayEnd, guideSearch, guideStatusFilter, guideFilterNow, guideGenre) {
        val search = HayTvSearchQuery(guideSearch)
        channelPrograms.filter { it.startMillis < guideDayEnd && it.endMillis > guideDayStart && search.matches(it.title, it.description, it.category) && HayTvGuidePolicy.matchesStatus(it.startMillis, it.endMillis, guideFilterNow, guideStatusFilter) && HayTvGuidePolicy.matchesGenre(it.category, guideGenre) }
    }
    val singleGenres = remember(channelPrograms, guideDayStart, guideDayEnd) {
        HayTvGuidePolicy.genres(channelPrograms.filter { it.startMillis < guideDayEnd && it.endMillis > guideDayStart && it.endMillis > it.startMillis }.map { it.category })
    }
    val allGuideSchedules = remember(channels, guideSource, epgIndex, epgNameIndex, guideDayStart, guideDayEnd, fullGuideDialog, correctionAllowed, correctionRevision, lockedChannelKeys,manualTargets) {
        if (!fullGuideDialog) emptyList() else channels.asSequence().filter { it.sourceId == guideSource?.id && it.kind == "live" && !hayIsRadioEntry(it) && (it.sourceId + "|" + it.id) !in lockedChannelKeys }
            .map { entry ->
                val exact = listOf(entry.epgId, entry.id).filter { it.isNotBlank() }.distinct().flatMap { epgIndex[it.trim().lowercase(Locale.ROOT)].orEmpty() }
                val manualTarget=HayTvEpgManualMappingPolicy.target(entry)?.takeIf{it in manualTargets}
                val available = if(manualTarget!=null)epgIndex[manualTarget].orEmpty()
                    else if (exact.isNotEmpty()) exact else epgNameIndex[entry.name.lowercase(Locale.ROOT).filter(Char::isLetterOrDigit)].orEmpty().flatMap { epgIndex[it].orEmpty() }
                val offset = if (correctionAllowed) epgOffsetFor(entry) else 0
                entry to available.distinctBy { Triple(it.channelId, it.startMillis, it.endMillis) }.map { HayTvEpgOffsetPolicy.adjust(it, offset) }.filter { it.startMillis < guideDayEnd && it.endMillis > guideDayStart && it.endMillis > it.startMillis }.sortedBy { it.startMillis }
            }.filter { it.second.isNotEmpty() }.toList()
    }
    val fullGenres = remember(allGuideSchedules) { HayTvGuidePolicy.genres(allGuideSchedules.flatMap { (_, items) -> items.map { it.category } }) }
    val fullGuideEntries = remember(allGuideSchedules, fullGuideSearch, guideStatusFilter, guideFilterNow, lockedChannelKeys, guideGenre) {
        val search = HayTvSearchQuery(fullGuideSearch)
        allGuideSchedules.map { (entry, schedule) ->
            entry to schedule.filter { search.matches(entry.name, it.title, it.description, it.category) && HayTvGuidePolicy.matchesStatus(it.startMillis, it.endMillis, guideFilterNow, guideStatusFilter) && HayTvGuidePolicy.matchesGenre(it.category, guideGenre) }
        }.filter { it.second.isNotEmpty() }
    }

    return PlayerGuideSnapshot(channelPrograms,guideNow,currentProgram,nextProgram,guideDayStart,selectedDayPrograms,fullGuideEntries,singleGenres,fullGenres)
}

@Composable
private fun HayTvGuideGenreBar(selected: String, genres: List<String>, scope: String, onSelect: (String) -> Unit) {
    if (genres.isEmpty() && selected.isBlank()) return
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("hayplayer-epg-genre-filter"),
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        HayPlayerKey(null, "Tüm türler", 28.dp, selected = selected.isBlank(),
            focusIdentity = "epg_genre_${scope}_all") { onSelect("") }
        genres.forEachIndexed { index, genre ->
            HayPlayerKey(null, genre, 28.dp, selected = selected.isNotBlank() && HayTvGuidePolicy.matchesGenre(genre, selected),
                description = "Program türü: $genre", focusIdentity = "epg_genre_${scope}_$index") { onSelect(genre) }
        }
        if (selected.isNotBlank() && genres.none { HayTvGuidePolicy.matchesGenre(it, selected) })
            Text("Seçili tür: $selected", color = playerPanelMuted(), fontSize = 11.sp)
    }
}

@Composable
private fun HayTvGuideStatusBar(selected: HayTvGuideStatus, scope: String, onSelect: (HayTvGuideStatus) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("hayplayer-epg-status-filter"),
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        HayTvGuideStatus.values().forEach { status ->
            HayPlayerKey(null, status.label, 28.dp, selected = selected == status,
                description = "Program durumu: ${status.label}",
                focusIdentity = "epg_status_${scope}_${status.name}") { onSelect(status) }
        }
    }
}

@Composable
private fun HayTvRadioStationStage(
    title:String,logo:String,playing:Boolean,requested:Boolean,controls:Boolean,contextWide:Boolean,
    compactPortrait:Boolean,playerMaxHeight:androidx.compose.ui.unit.Dp,onMinimize:()->Unit
) {
    val radioTheme=LocalTheme.current
    val stageWidth=if(controls && contextWide) .40f else .66f
    val logoSize=(playerMaxHeight*.16f).coerceIn(36.dp,92.dp)
    Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(radioTheme.hues.a.copy(alpha=.22f),radioTheme.hues.b,Color.Black)))) {
        Column(Modifier.align(Alignment.Center).fillMaxWidth(stageWidth).widthIn(max=520.dp)
            .clip(premiumControlShape(radioTheme,16.dp)).background(hayalSurfaceBrush(radioTheme,video=true))
            .border(1.dp,radioTheme.hues.a.copy(alpha=.66f),premiumControlShape(radioTheme,16.dp))
            .padding(if(compactPortrait)14.dp else 18.dp).testTag("hayradio-full-station-stage"),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(7.dp)){
            if(logo.isNotBlank()) AsyncImage(model=logo,contentDescription="Radyo istasyonu logosu",modifier=Modifier.size(logoSize),contentScale=ContentScale.Fit)
            else Icon(Icons.Rounded.Radio,null,tint=radioTheme.hues.a,modifier=Modifier.size(logoSize))
            Text(title,color=Color.White,fontSize=if(compactPortrait)18.sp else 25.sp,fontWeight=FontWeight.Bold,maxLines=2,overflow=TextOverflow.Ellipsis,textAlign=TextAlign.Center)
            Text(if(playing)"● CANLI • RADYO" else if(requested)"RADYO • BAĞLANIYOR / BEKLİYOR" else "RADYO • DURAKLATILDI",
                color=radioTheme.hues.a,fontSize=12.sp,fontWeight=FontWeight.SemiBold)
            if(controls)HayPlayerKey(Icons.Rounded.PictureInPictureAlt,"Ana ekranda dinle",34.dp,Modifier.fillMaxWidth(),focusIdentity="radio_full_minimize",onClick=onMinimize)
        }
    }
}

/** Separate composable bytecode boundaries keep the full player below JVM method-size limits. */
@Composable
private fun HayTvUiSection(content: @Composable () -> Unit) {
    content()
}

@Composable
private fun MediaModePill(
    title: String, icon: ImageVector, count: Int,
    selected: Boolean, enabled: Boolean, wide: Boolean, scale: Float = 1f, modifier: Modifier = Modifier, onClick: () -> Unit
) {
    var remoteFocused by remember { mutableStateOf(false) }
    val palette = homePalette(LocalTheme.current)
    val tone = palette[when (title) { "TV" -> 0; "DİZİ" -> 2; "FİLM" -> 1; "RADYO" -> 3; "FAVORİ TV" -> 4; else -> 5 }]
    Row(
        modifier.then(Modifier.onFocusChanged { remoteFocused = it.isFocused })
            .clip(RoundedCornerShape(14.dp))
            .background(hayalRibbonBrush(LocalTheme.current, tone, selected || remoteFocused, video = true))
            .border(if (remoteFocused) 2.dp else if (selected) 1.4.dp else .7.dp,
                if (remoteFocused) Color.White else if (selected) tone else tone.copy(alpha = .42f), RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = (if (wide) 10.8.dp else 7.2.dp) * scale * 0.5f, vertical = 4.5.dp * scale),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (wide) 4.dp else 3.dp)
    ) {
        Icon(icon, null, tint = if (enabled) Color.White else HayTextMuted.copy(.35f), modifier = Modifier.size((if (wide) 13.2.dp else 10.8.dp) * scale))
        Text(title, color = if (enabled) Color.White else HayTextMuted.copy(.35f),
            fontSize = (if (wide) 9.sp else 7.2.sp) * scale, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
        Text(count.toString(), color = if (enabled) Color.White.copy(.80f) else HayTextMuted.copy(.30f),
            fontSize = (if (wide) 6.6.sp else 5.4.sp) * scale, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TopPill(icon: androidx.compose.ui.graphics.vector.ImageVector?, label: String, wide: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Row(
        Modifier.onFocusChanged { focused = it.isFocused }
            .clip(CircleShape).background(if (focused) HayPurple.copy(alpha = .36f) else HayPanel)
            .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else Color.White.copy(.13f), CircleShape)
            .clickable(onClick = onClick).padding(horizontal = if (wide) 16.dp else 9.dp, vertical = if (wide) 10.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        if (icon != null) Icon(icon, null, tint = Color.White, modifier = Modifier.size(if (wide) 19.dp else 14.dp))
        Text(label, color = Color.White, fontSize = if (wide) 14.sp else 9.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun TopCircle(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, wide: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier.size(if (wide) 48.dp else 34.dp).onFocusChanged { focused = it.isFocused }
            .clip(CircleShape).background(if (focused) HayPurple.copy(alpha = .36f) else HayPanel)
            .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else Color.White.copy(.13f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, label, tint = Color.White, modifier = Modifier.size(if (wide) 22.dp else 16.dp)) }
}

@Composable
private fun PlayerTopAction(
    icon: ImageVector,
    label: String,
    wide: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val artTheme = LocalTheme.current
    val shape = if(artTheme.isArtReferenceTheme()) RoundedCornerShape(50) else RoundedCornerShape(10.dp)
    Row(
        modifier.height(if (wide) 34.dp else 27.dp).onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(if (focused) HayPurple.copy(alpha = .42f) else HayPanel)
            .border(if (focused) 1.5.dp else .8.dp,
                if (focused) Color.White else HayPurpleBright.copy(alpha = .42f), shape)
            .artFrame(artTheme,focused).clickable(onClick = onClick)
            .padding(horizontal = if (wide) 11.dp else 7.dp),
        horizontalArrangement = Arrangement.spacedBy(if (wide) 6.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, label, tint = HayPurpleBright,
            modifier = Modifier.size(if (wide) 17.dp else 14.dp))
        Text(label, color = Color.White, fontSize = if (wide) 11.sp else 8.sp,
            fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

private val HayPlayerGold = Color(0xFFE7C58E)
private val LocalLiveCenter = compositionLocalOf { false }
private val LocalPlayerCinema = compositionLocalOf { false }
private val LocalApprovedPlayerLayout = compositionLocalOf<HayTvApprovedPlayerLayout?> { null }
private val LocalPlayerVisualStyle = compositionLocalOf { "classic" }
private val LocalReferenceContentMode = compositionLocalOf { "live" }
@Composable private fun htmlPlayerTheme():Boolean=PremiumHomeLayout.forWindow(LocalTheme.current.id,1280f,720f).htmlReference
@Composable private fun playerAccent(): Color = if(LocalHayTvUtilitySurface.current)HayTvUtilityAccent else if(htmlPlayerTheme())LocalTheme.current.hues.a else when (LocalApprovedPlayerLayout.current) {
    HayTvApprovedPlayerLayout.NOVA -> Color(0xFFEBC58C)
    HayTvApprovedPlayerLayout.MOSAIC -> Color(0xFF9CED42)
    HayTvApprovedPlayerLayout.IVORY -> Color(0xFF780D2C)
    null -> when(HayTvAdaptiveLayout.fromKey(LocalPlayerVisualStyle.current)){
        HayTvAdaptiveLayout.ATLAS -> Color(0xFF26E3F0)
        HayTvAdaptiveLayout.CONTENT -> when(LocalReferenceContentMode.current){
            "movie" -> Color(0xFFF1C77B)
            "series" -> Color(0xFFC69BFF)
            else -> Color(0xFF26E3F0)
        }
        HayTvAdaptiveLayout.PRISM -> Color(0xFFFFC66B)
        HayTvAdaptiveLayout.SIGNATURE -> Color(0xFFE7C58E)
        HayTvAdaptiveLayout.HTML_RIGHT, HayTvAdaptiveLayout.HTML_THEATER -> Color(0xFFE7C58E)
        null -> if(LocalTheme.current.id!="midnight")LocalTheme.current.hues.a
            else if(LocalLiveCenter.current)Color(0xFF72ECDE) else if(LocalPlayerCinema.current)Color(0xFFD9B6FF) else HayPlayerGold
    }
}
@Composable private fun playerPanelInk(): Color =
    if(LocalHayTvUtilitySurface.current)HayTvUtilityInk else if(htmlPlayerTheme())homeInk(LocalTheme.current) else if (LocalApprovedPlayerLayout.current == HayTvApprovedPlayerLayout.IVORY) Color(0xFF2E261B) else Color.White
@Composable private fun playerPanelMuted(): Color =
    if(LocalHayTvUtilitySurface.current)HayTvUtilityMuted else if(htmlPlayerTheme())homeMuted(LocalTheme.current) else if (LocalApprovedPlayerLayout.current == HayTvApprovedPlayerLayout.IVORY) Color(0xFF665A4D) else HayTextMuted
@Composable private fun hayPlayerGlassBrush(selected: Boolean = false): Brush = Brush.verticalGradient(
    if(htmlPlayerTheme()) listOf(if(selected)androidx.compose.ui.graphics.lerp(LocalTheme.current.panelFill,LocalTheme.current.hues.a,.24f) else LocalTheme.current.panelFill,LocalTheme.current.panelFill) else when (LocalApprovedPlayerLayout.current) {
        HayTvApprovedPlayerLayout.NOVA -> if (selected) listOf(Color(0xEF57472E), Color(0xEA2E2B28)) else listOf(Color(0xEC17293F), Color(0xEC0A1728))
        HayTvApprovedPlayerLayout.MOSAIC -> if (selected) listOf(Color(0xEF294C2C), Color(0xEF163620)) else listOf(Color(0xEC142E25), Color(0xEC0B2119))
        HayTvApprovedPlayerLayout.IVORY -> if (selected) listOf(Color(0xFFF5E1DD), Color(0xFFEBC9C2)) else listOf(Color(0xFFF8F1E5), Color(0xFFF0E5D4))
        null -> if (HayTvAdaptiveLayout.fromKey(LocalPlayerVisualStyle.current) != null) {
            val accent = playerAccent()
            if (selected) listOf(accent.copy(alpha = .43f), Color(0xE80B1220))
            else when(HayTvAdaptiveLayout.fromKey(LocalPlayerVisualStyle.current)){
                HayTvAdaptiveLayout.PRISM -> listOf(Color(0xE3431C4F),Color(0xE3160B29))
                HayTvAdaptiveLayout.SIGNATURE -> listOf(Color(0xEF292522),Color(0xEF161513))
                else -> listOf(Color(0xD91C2636),Color(0xD909101A))
            }
        } else if (LocalPlayerCinema.current) {
            if (selected) listOf(Color(0xDD6843AC), Color(0xD527194B)) else listOf(Color(0xD21D2B48), Color(0xB10B1125))
        } else if (selected) listOf(Color(0xBA786343), Color(0xB0392C1C)) else listOf(Color(0xA6263646), Color(0x990D1722))
    }
)
@Composable private fun hayPlayerPanelBrush(): Brush = Brush.linearGradient(
    if(LocalHayTvUtilitySurface.current)listOf(HayTvUtilityPanel,Color(0xFF0D1724)) else if(htmlPlayerTheme()) listOf(LocalTheme.current.panelFill,LocalTheme.current.hues.b) else when (LocalApprovedPlayerLayout.current) {
        HayTvApprovedPlayerLayout.NOVA -> listOf(Color(0xF513263C), Color(0xFA080F1E))
        HayTvApprovedPlayerLayout.MOSAIC -> listOf(Color(0xF5182F24), Color(0xFA0B2017))
        HayTvApprovedPlayerLayout.IVORY -> listOf(Color(0xFBFFF8EC), Color(0xFBEDDFCA))
        null -> when (HayTvAdaptiveLayout.fromKey(LocalPlayerVisualStyle.current)) {
            HayTvAdaptiveLayout.ATLAS -> listOf(Color(0xDD142D42), Color(0xEF07141F))
            HayTvAdaptiveLayout.PRISM -> listOf(Color(0xDD25203B), Color(0xEF100A20))
            HayTvAdaptiveLayout.SIGNATURE,HayTvAdaptiveLayout.HTML_RIGHT,HayTvAdaptiveLayout.HTML_THEATER -> listOf(Color(0xEF252522), Color(0xFA10100F))
            HayTvAdaptiveLayout.CONTENT -> when(LocalReferenceContentMode.current){
                "movie" -> listOf(Color(0xEB30231F),Color(0xF2100C0B))
                "series" -> listOf(Color(0xEB31203F),Color(0xF2110B1C))
                else -> listOf(Color(0xE51B2535),Color(0xF2090D16))
            }
            null -> if (LocalPlayerCinema.current) listOf(Color(0xF51C2541), Color(0xFA0B1020)) else listOf(Color(0xF5263646), Color(0xFA0D1722))
        }
    }
)
@Composable private fun hayPlayerKeyBrush(selected: Boolean): Brush = Brush.verticalGradient(
    if(LocalHayTvUtilitySurface.current)if(selected)listOf(Color(0xFF59482F),Color(0xFF352A20))else listOf(Color(0xFF26384B),Color(0xFF182331)) else if(htmlPlayerTheme()) listOf(if(selected)androidx.compose.ui.graphics.lerp(LocalTheme.current.panelFill,LocalTheme.current.hues.a,.24f) else LocalTheme.current.panelFill,LocalTheme.current.panelFill) else when (LocalApprovedPlayerLayout.current) {
        HayTvApprovedPlayerLayout.NOVA -> if (selected) listOf(Color(0xFF594B32), Color(0xFF332B21)) else listOf(Color(0xFF23405D), Color(0xFF111E30))
        HayTvApprovedPlayerLayout.MOSAIC -> if (selected) listOf(Color(0xFF2C592D), Color(0xFF153D1F)) else listOf(Color(0xFF244339), Color(0xFF122B21))
        HayTvApprovedPlayerLayout.IVORY -> if (selected) listOf(Color(0xFFF2D9D7), Color(0xFFE7BBB9)) else listOf(Color(0xFFFDF7E9), Color(0xFFF0DFC4))
        null -> if (HayTvAdaptiveLayout.fromKey(LocalPlayerVisualStyle.current) != null) {
            if (selected) listOf(playerAccent().copy(alpha = .36f), Color(0xFF172332))
            else when(HayTvAdaptiveLayout.fromKey(LocalPlayerVisualStyle.current)){
                HayTvAdaptiveLayout.PRISM -> listOf(Color(0xFF482349),Color(0xFF24112F))
                HayTvAdaptiveLayout.SIGNATURE -> listOf(Color(0xFF35312A),Color(0xFF181716))
                else -> listOf(Color(0xFF273548),Color(0xFF131D29))
            }
        } else if (LocalPlayerCinema.current) {
            if (selected) listOf(Color(0xFF7040BA), Color(0xFF352064)) else listOf(Color(0xFF283550), Color(0xFF131D33))
        } else if (selected) listOf(Color(0xFF786343), Color(0xFF392C1C))
        else listOf(Color(0xFF43566A), Color(0xFF253443), Color(0xFF111C28))
    }
)

private data class ReferencePlayerAction(val icon:ImageVector,val title:String,val enabled:Boolean=true,val selected:Boolean=false,val run:()->Unit)
private fun prioritizeReferenceUtilities(actions:List<ReferencePlayerAction>,selected:List<String>):List<ReferencePlayerAction>{
    val ids=actions.map{action->when(action.title){
        "Sessiz"->"mute";"Oran"->"aspect";"Hız"->"speed";"Ses"->"audio_track";"Kalite","Görüntü"->"quality";"EPG"->"epg";else->null
    }}
    return HayTvQuickControlPolicy.utilityOrder(ids,selected).map(actions::get)
}

@Composable
private fun ReferencePlayerHeader(modifier:Modifier,style:String,mode:String,category:String,height:androidx.compose.ui.unit.Dp,
    onMode:(String)->Unit,onFavorites:(String)->Unit,onSources:()->Unit,onAdd:()->Unit,onSearch:()->Unit,onSettings:()->Unit){
    Row(modifier.fillMaxWidth().height(height).background(hayPlayerPanelBrush()).padding(horizontal=8.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
        Text("HayPlayer",color=playerPanelInk(),fontSize=18.sp,fontWeight=FontWeight.Black,maxLines=1)
        Text(style,color=playerAccent(),fontSize=12.sp,fontWeight=FontWeight.Bold,maxLines=1)
        Box(Modifier.width(1.dp).height(23.dp).background(playerAccent().copy(alpha=.4f)))
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()).focusGroup(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
            listOf(Triple("TV","live",Icons.Rounded.LiveTv),Triple("Film","movie",Icons.Rounded.Movie),Triple("Dizi","series",Icons.Rounded.Theaters),Triple("Radyo","radio",Icons.Rounded.Radio)).forEach{(label,key,icon)->
                HayPlayerKey(icon,label,30.dp,selected=mode==key&&category !in setOf("Favori TV","Favori Radyo"),focusIdentity="ref_mode_$key"){onMode(key)}
            }
            HayPlayerKey(Icons.Rounded.Star,"Favori TV",30.dp,selected=category=="Favori TV",focusIdentity="ref_fav_tv"){onFavorites("live")}
            HayPlayerKey(Icons.Rounded.Star,"Favori Radyo",30.dp,selected=category=="Favori Radyo",focusIdentity="ref_fav_radio"){onFavorites("radio")}
        }
        HayPlayerKey(Icons.Rounded.PlaylistAdd,"",32.dp,description="Kaynaklar",onClick=onSources)
        HayPlayerKey(Icons.Rounded.Add,"",32.dp,description="Kaynak ekle",onClick=onAdd)
        HayPlayerKey(Icons.Rounded.Search,"",32.dp,description="Ara",onClick=onSearch)
        HayPlayerKey(Icons.Rounded.Settings,"",32.dp,description="Player ayarları",onClick=onSettings)
    }
}
@Composable private fun ReferencePlayerVideoTitle(modifier:Modifier,title:String,program:String,kindLabel:String){
    Column(modifier.clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha=.48f)).padding(8.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
            Text(kindLabel.uppercase(Locale.forLanguageTag("tr")),color=playerAccent(),fontSize=10.sp,fontWeight=FontWeight.Bold)
            Text(title,color=Color.White,fontSize=16.sp,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
        }
        if(program.isNotBlank())Text(program,color=Color.White,fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
    }
}
@Composable private fun ReferencePlayerTvFooter(actions:List<ReferencePlayerAction>,volume:Float,muted:Boolean,onVolume:(Float)->Unit,onFullscreen:()->Unit,layout:HayTvAdaptiveLayout?,height:androidx.compose.ui.unit.Dp){
    Row(Modifier.fillMaxWidth().height(height).testTag("hayplayer_context_tv_controls")
        .clip(RoundedCornerShape(13.dp)).background(hayPlayerPanelBrush()).border(1.dp,playerAccent().copy(alpha=.45f),RoundedCornerShape(13.dp)).padding(horizontal=5.dp,vertical=4.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
        Row(Modifier.weight(1f).testTag("hayplayer_reference_tv_footer"),horizontalArrangement=Arrangement.spacedBy(3.dp),verticalAlignment=Alignment.CenterVertically){
            if(layout==HayTvAdaptiveLayout.PRISM){
                val transport=actions.filter{it.title in setOf("Önceki","Oynat","Duraklat","Sonraki")}
                val utilities=actions.filterNot{it in transport}
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()).focusGroup(),horizontalArrangement=Arrangement.spacedBy(2.dp)){
                    utilities.take(4).forEach{ReferenceTvActionKey(it,false)}
                }
                Row(Modifier.testTag("hayplayer_prism_transport").focusGroup(),horizontalArrangement=Arrangement.spacedBy(3.dp),verticalAlignment=Alignment.CenterVertically){
                    transport.forEach{ReferenceTvActionKey(it,true)}
                }
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()).focusGroup(),horizontalArrangement=Arrangement.spacedBy(2.dp)){
                    utilities.drop(4).forEach{ReferenceTvActionKey(it,false)}
                }
            }else Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).focusGroup(),horizontalArrangement=Arrangement.spacedBy(3.dp),verticalAlignment=Alignment.CenterVertically){
                actions.forEach{ReferenceTvActionKey(it,layout==HayTvAdaptiveLayout.SIGNATURE)}
            }
        }
        Box(Modifier.width(1.dp).height(32.dp).background(playerAccent().copy(.42f)))
        HayTvSlider(value=if(muted)0f else volume.coerceIn(0f,1f),onValueChange=onVolume,modifier=Modifier.width(104.dp).height(26.dp),
            colors=SliderDefaults.colors(thumbColor=playerAccent(),activeTrackColor=playerAccent(),inactiveTrackColor=Color(0xFF263244)))
        Text("${if(muted)0 else (volume*100).toInt()}",color=playerPanelInk(),fontSize=10.sp)
        Column(horizontalAlignment=Alignment.CenterHorizontally){
            HayPlayerKey(Icons.Rounded.Fullscreen,"",32.dp,description="Tam ekran",onClick=onFullscreen)
            Text("Tam ekran",color=playerPanelInk(),fontSize=9.sp)
        }
    }
}

/** Two concise real EPG entries keep the screen clear while live playback continues. */
@Composable
private fun ReferenceCompactLiveGuide(name:String,current:IptvProgram?,next:IptvProgram?,now:Long,archive:String,enabled:Boolean,onGuide:()->Unit){
    val accent=playerAccent()
    Column(Modifier.fillMaxWidth().testTag("hayplayer_compact_live_guide"),verticalArrangement=Arrangement.spacedBy(4.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
            Icon(Icons.Rounded.CalendarMonth,null,tint=accent,modifier=Modifier.size(15.dp))
            Text(name.ifBlank{"Yayın akışı (EPG)"},Modifier.weight(1f),color=playerPanelInk(),fontSize=12.sp,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
            HayPlayerKey(Icons.Rounded.ExpandMore,"",24.dp,Modifier.testTag("hayplayer_context_tv_epg"),enabled=enabled,description="Yayın akışı",onClick=onGuide)
        }
        if(archive.isNotBlank())Text("Arşiv · $archive",color=playerPanelMuted(),fontSize=10.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
        if(enabled)listOf("Şimdi" to current,"Sonra" to next).forEach{(label,program)->
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
                Text(label,color=accent,fontSize=10.sp,fontWeight=FontWeight.Bold,modifier=Modifier.width(34.dp),maxLines=1)
                Text(program?.title?:"Program bilgisi yok",Modifier.weight(1f),color=playerPanelInk(),fontSize=10.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                if(program!=null)Text(SimpleDateFormat("HH:mm",Locale.getDefault()).format(Date(program.startMillis)),color=playerPanelMuted(),fontSize=9.sp,maxLines=1)
            }
            if(label=="Şimdi"&&program!=null)LinearProgressIndicator(progress={((now-program.startMillis).toDouble()/(program.endMillis-program.startMillis).coerceAtLeast(1L)).toFloat().coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth().height(3.dp),color=accent)
        }
    }
}

@Composable
private fun ReferenceTvActionKey(action:ReferencePlayerAction,emphasizePlay:Boolean){
    val isPlay=action.title=="Oynat"||action.title=="Duraklat"
    val width=if(emphasizePlay&&isPlay)54.dp else 42.dp
    Column(Modifier.width(width),horizontalAlignment=Alignment.CenterHorizontally){
        HayPlayerKey(action.icon,"",if(emphasizePlay&&isPlay)36.dp else 32.dp,Modifier.width(width),selected=action.selected,enabled=action.enabled,
            description=action.title,focusIdentity="ref_footer_${action.title}",onClick=action.run)
        Text(action.title,color=playerPanelInk(),fontSize=9.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
    }
}

@Composable
private fun ReferenceVodFooter(series:Boolean,position:Long,duration:Long,seekable:Boolean,
    lead:List<ReferencePlayerAction>,transport:List<ReferencePlayerAction>,following:List<ReferencePlayerAction>,
    volume:Float,muted:Boolean,onSeek:(Float)->Unit,onVolume:(Float)->Unit) {
    val accent=playerAccent()
    Column(Modifier.fillMaxWidth().testTag(if(series)"hayplayer_context_series_controls" else "hayplayer_context_film_controls")
        .clip(RoundedCornerShape(12.dp)).background(hayPlayerPanelBrush()).border(1.dp,accent.copy(alpha=.45f),RoundedCornerShape(12.dp))
        .padding(horizontal=8.dp,vertical=5.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
        Row(Modifier.fillMaxWidth().testTag("hayplayer_reference_vod_timeline"),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Text(if(duration>0L)timeLabel(position) else "–:–",color=playerPanelInk(),fontSize=11.sp)
            HayTvSlider(value=if(duration>0L)(position.toFloat()/duration).coerceIn(0f,1f) else 0f,onValueChange=onSeek,
                modifier=Modifier.weight(1f).height(25.dp).testTag("hayplayer_context_seek"),enabled=seekable,
                colors=SliderDefaults.colors(thumbColor=accent,activeTrackColor=accent,inactiveTrackColor=Color(0xFF49444A),disabledInactiveTrackColor=Color(0xFF60595E),disabledActiveTrackColor=accent.copy(alpha=.45f)))
            Text(if(duration>0L)timeLabel(duration) else "Süre yok",color=playerPanelMuted(),fontSize=10.sp)
        }
        Row(Modifier.fillMaxWidth().testTag("hayplayer_reference_vod_transport"),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()).focusGroup(),horizontalArrangement=Arrangement.spacedBy(2.dp)){lead.forEach{ReferenceVodKey(it)}}
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp),verticalAlignment=Alignment.CenterVertically){
                transport.forEachIndexed{index,action->ReferenceVodKey(action,if(index==2)46.dp else 30.dp,when(index){0->"hayplayer_context_previous";4->"hayplayer_context_next";else->""})}
            }
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()).focusGroup(),horizontalArrangement=Arrangement.spacedBy(2.dp)){following.forEach{ReferenceVodKey(it)}
                HayTvSlider(value=if(muted)0f else volume.coerceIn(0f,1f),onValueChange=onVolume,modifier=Modifier.width(92.dp).height(25.dp),colors=SliderDefaults.colors(thumbColor=accent,activeTrackColor=accent,inactiveTrackColor=Color(0xFF49444A)))
            }
        }
    }
}
@Composable
private fun ReferenceVodKey(action:ReferencePlayerAction,height:androidx.compose.ui.unit.Dp=30.dp,tag:String=""){
    Column(Modifier.widthIn(min=45.dp,max=78.dp),horizontalAlignment=Alignment.CenterHorizontally){
        HayPlayerKey(action.icon,"",height,Modifier.width(height+8.dp).then(if(tag.isNotEmpty())Modifier.testTag(tag) else Modifier),
            selected=action.selected,enabled=action.enabled,description=action.title,focusIdentity="ref_vod_${action.title}",onClick=action.run)
        Text(action.title,color=playerPanelInk().copy(alpha=if(action.enabled)1f else .45f),fontSize=9.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
    }
}

/** Inline list is independent of the playback surface: selecting a category only filters the catalog. */
@Composable
private fun ReferenceInlineCategories(categories:List<HayCategory>, selected:String, placement:String, onSelect:(String)->Unit) {
    if(categories.isEmpty()) return
    val ordered=remember(categories){categories.sortedBy { if(it.filterKey=="Tümü") 0 else if(it.filterKey.startsWith("Favori")) 2 else 1 }}
    val state=rememberLazyListState()
    LazyRow(Modifier.fillMaxWidth().height(HayTvPrismGeometry.CATEGORY_HEIGHT.dp).testTag("hayplayer_inline_categories_$placement").focusGroup(),
        state=state,verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(3.dp),contentPadding=PaddingValues(horizontal=2.dp)) {
        items(ordered,key={it.filterKey}){ item ->
            HayPlayerKey(null,item.title,30.dp,Modifier.testTag("hayplayer_inline_category_${item.filterKey}"),
                selected=selected==item.filterKey,description="Kategori: ${item.title}",focusIdentity=if(placement=="atlas") "atlas_category_${item.filterKey}" else "inline_${placement}_${item.filterKey}"){onSelect(item.filterKey)}
        }
    }
}

@Composable private fun PremiumPlayerRibbon(modifier: Modifier, mode: String, category: String, categories: List<Pair<String, String>>, onMode: (String) -> Unit, onCategory: (String) -> Unit, onBrowse: () -> Unit,
    onFavoriteMode: ((String) -> Unit)? = null, categoryHeading: String = "") {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(hayPlayerPanelBrush()).border(1.dp, playerAccent().copy(alpha=.45f), RoundedCornerShape(14.dp)).padding(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth().focusGroup(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            HayPlayerKey(Icons.Rounded.LiveTv, "TV", 30.dp, Modifier.weight(1f), selected = mode == "live", focusIdentity = "cinema_mode_live") { onMode("live") }
            HayPlayerKey(Icons.Rounded.Movie, "Film", 30.dp, Modifier.weight(1f), selected = mode == "movie", focusIdentity = "cinema_mode_movie") { onMode("movie") }
            HayPlayerKey(Icons.Rounded.Theaters, "Dizi", 30.dp, Modifier.weight(1f), selected = mode == "series", focusIdentity = "cinema_mode_series") { onMode("series") }
            HayPlayerKey(Icons.Rounded.Radio, "Radyo", 30.dp, Modifier.weight(1f), selected = mode == "radio", focusIdentity = "cinema_mode_radio") { onMode("radio") }
            if (onFavoriteMode != null) {
                HayPlayerKey(Icons.Rounded.Star, "Favori TV", 30.dp, Modifier.weight(1f), selected = category == "Favori TV", focusIdentity = "adaptive_fav_tv") { onFavoriteMode("live") }
                HayPlayerKey(Icons.Rounded.Star, "Favori Radyo", 30.dp, Modifier.weight(1f), selected = category == "Favori Radyo", focusIdentity = "adaptive_fav_radio") { onFavoriteMode("radio") }
            }
            HayPlayerKey(Icons.Rounded.GridView, "İçerikler", 30.dp, Modifier.weight(1f), focusIdentity = "cinema_browse") { onBrowse() }
        }
        if(categories.isNotEmpty())Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).focusGroup(), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            if (categoryHeading.isNotBlank()) Text(categoryHeading, modifier = Modifier.testTag("hayplayer_context_categories"), color = playerAccent(), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            categories.forEach { (label, key) ->
                androidx.compose.runtime.key(key) {
                    HayPlayerKey(null, label, 28.dp, selected = key == category, description = "Kategori: $label", focusIdentity = "cinema_category_$key") { onCategory(key) }
                }
            }
        }
    }
}

@Composable
private fun HayPlayerKey(icon: ImageVector?, label: String, height: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier, selected: Boolean = false, enabled: Boolean = true, description: String = label, focusIdentity: String = "", onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val section = LocalFocusSection.current
    val keyId = remember(label, description, icon?.name, focusIdentity) { buildStableFocusKey("hp_key", focusIdentity.ifBlank { description.ifBlank { label.ifBlank { icon?.name.orEmpty() } } }) }
    val requester = rememberHayalFocusRequester(section, keyId, enabled = enabled, isFocusedProvider = { focused })
    val shape = premiumControlShape(LocalTheme.current, if (LocalPlayerCinema.current || LocalApprovedPlayerLayout.current != null || HayTvAdaptiveLayout.fromKey(LocalPlayerVisualStyle.current) != null) 13.dp else 8.dp)
    val accent = playerAccent()
    val ink = playerPanelInk()
    val mutedInk = playerPanelMuted()
    val focusStroke = if (LocalApprovedPlayerLayout.current == HayTvApprovedPlayerLayout.IVORY) accent else Color.White
    val keyBringIntoView = remember { BringIntoViewRequester() }
    LaunchedEffect(focused) { if(focused) runCatching { keyBringIntoView.bringIntoView() } }
    Row(modifier.focusRequester(requester).bringIntoViewRequester(keyBringIntoView).height(height).widthIn(min = height - 2.dp).onFocusChanged {
        focused = it.isFocused
        if (it.isFocused) HayalFocusHub.rememberItem(section, keyId) else HayalFocusHub.reportFocusLost(section, keyId)
    }
        .shadow(if (focused) 5.dp else 2.dp, shape).clip(shape).background(hayPlayerKeyBrush(selected || focused))
        .border(if (focused) 2.dp else 1.dp, if (focused) focusStroke else if (selected) accent else Color(0xFF53677C), shape)
        .then(modulePanelLayer(ModuleLayerPolicy.Scope.PLAYER_CONTROL,accent,shape,focused))
        .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick).padding(horizontal = if (label.isEmpty()) 4.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
        if (icon != null) Icon(icon, description.ifBlank { null }, tint = if (!enabled) mutedInk.copy(.4f) else if (selected || focused) accent else ink, modifier = Modifier.size(if (height > 34.dp) 20.dp else 16.dp))
        if (label.isNotEmpty()) Text(label, color = if (!enabled) mutedInk.copy(.4f) else if (selected || focused) accent else ink,
            fontSize = if (height > 34.dp) 12.sp else 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HayPlayerToolTile(icon: ImageVector, title: String, subtitle: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val section = LocalFocusSection.current
    val keyId = remember(title, icon.name) { buildStableFocusKey("hp_tool", title) }
    val requester = rememberHayalFocusRequester(section, keyId, contentId = title, enabled = enabled, isFocusedProvider = { focused })
    val shape = RoundedCornerShape(if(LocalPlayerCinema.current) 13.dp else 8.dp)
    val accent = playerAccent()
    val ink = playerPanelInk()
    val mutedInk = playerPanelMuted()
    val stroke = if (LocalApprovedPlayerLayout.current == HayTvApprovedPlayerLayout.IVORY) accent else Color.White
    Column(modifier.focusRequester(requester).heightIn(min = 58.dp).onFocusChanged {
        focused = it.isFocused
        if (it.isFocused) HayalFocusHub.rememberItem(section, keyId, contentId = title) else HayalFocusHub.reportFocusLost(section, keyId)
    }.shadow(2.dp, shape).clip(shape)
        .background(hayPlayerKeyBrush(focused)).border(if (focused) 2.dp else 1.dp, if (focused) stroke else Color(0xFF53677C), shape)
        .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick).padding(7.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)) {
        Icon(icon, null, tint = if (enabled) accent else mutedInk.copy(.4f), modifier = Modifier.size(22.dp))
        Text(title, color = if (enabled) ink else mutedInk.copy(.4f), fontSize = 10.sp, textAlign = TextAlign.Center)
        if (subtitle.isNotBlank()) Text(subtitle, color = mutedInk, fontSize = 9.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun PlayerTransportButton(
    icon: ImageVector,
    description: String,
    wide: Boolean,
    largeSize: androidx.compose.ui.unit.Dp,
    compactSize: androidx.compose.ui.unit.Dp,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val section = LocalFocusSection.current
    val keyId = remember(description, icon.name) { buildStableFocusKey("hp_transport", description.ifBlank { icon.name }) }
    val requester = rememberHayalFocusRequester(section, keyId, enabled = enabled, isFocusedProvider = { focused })
    val artTheme = LocalTheme.current
    val size = if (wide) largeSize else compactSize
    val shape = if(artTheme.isParchmentTheme()) RoundedCornerShape(50) else RoundedCornerShape(8.dp)
    Box(
        Modifier.size(size)
            .focusRequester(requester)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) HayalFocusHub.rememberItem(section, keyId) else HayalFocusHub.reportFocusLost(section, keyId)
            }
            .clip(shape)
            .background(if (focused) Brush.linearGradient(listOf(HayPurple, HayPanel))
                else if(artTheme.isArtReferenceTheme() || artTheme.isSignatureTheme()) hayalSurfaceBrush(artTheme,video=true) else Brush.linearGradient(listOf(Color(0x332C2340), Color(0x22101420))))
            .border(if (focused) 1.6.dp else .6.dp,
                if (focused) Color.White else Color.White.copy(.10f), shape)
            .artFrame(artTheme,focused).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, description, tint = Color.White,
            modifier = Modifier.size(if (wide) 24.dp else 18.dp))
    }
}

@Composable
private fun PlayerMuteButton(muted: Boolean, wide: Boolean, onClick: () -> Unit, enabled: Boolean = true) {
    var focused by remember { mutableStateOf(false) }
    val section = LocalFocusSection.current
    val requester = rememberHayalFocusRequester(section, "hp_mute", enabled = enabled, isFocusedProvider = { focused })
    val artTheme = LocalTheme.current
    val shape = if(artTheme.isParchmentTheme()) RoundedCornerShape(50) else RoundedCornerShape(8.dp)
    Box(
        Modifier.size(if (wide) 30.dp else 24.dp)
            .focusRequester(requester)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) HayalFocusHub.rememberItem(section, "hp_mute") else HayalFocusHub.reportFocusLost(section, "hp_mute")
            }
            .clip(shape)
            .background(if (focused) HayPurple.copy(alpha = .32f) else Color.Transparent)
            .border(if (focused) 1.4.dp else 0.dp, if (focused) Color.White else Color.Transparent, shape)
            .artFrame(artTheme,focused).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(if (muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
            if (muted) "Sesi aç" else "Sesi kapat", tint = Color.White,
            modifier = Modifier.size(if (wide) 21.dp else 17.dp))
    }
}

@Composable
private fun PlayerSpeedButton(speed: Float, wide: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    var focused by remember { mutableStateOf(false) }
    val section = LocalFocusSection.current
    val requester = rememberHayalFocusRequester(section, "hp_speed", enabled = enabled, isFocusedProvider = { focused })
    val artTheme = LocalTheme.current
    val size = if (wide) 34.dp else 27.dp
    val shape = if(artTheme.isArtReferenceTheme()) RoundedCornerShape(50) else RoundedCornerShape(10.dp)
    Row(
        modifier.focusRequester(requester).height(size).onFocusChanged {
            focused = it.isFocused
            if (it.isFocused) HayalFocusHub.rememberItem(section, "hp_speed") else HayalFocusHub.reportFocusLost(section, "hp_speed")
        }.clip(shape)
            .background(if (focused) HayPurple.copy(alpha = .36f) else Color.White.copy(alpha = .09f))
            .border(if (focused) 1.8.dp else 1.dp, if (focused) Color.White else Color.White.copy(alpha = .14f), shape)
            .artFrame(artTheme,focused).clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = if (wide) 7.dp else 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(Icons.Rounded.Speed, "Oynatma hızı", tint = Color.White,
            modifier = Modifier.size(if (wide) 17.dp else 14.dp))
        Text(text = "Hız " + speed.toString() + "x", color = Color.White,
            fontSize = if (wide) 10.sp else 8.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun PlayerBottomIcon(
    icon: ImageVector,
    description: String,
    wide: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    var focused by remember { mutableStateOf(false) }
    val artTheme = LocalTheme.current
    val size = if (wide) 28.dp else 23.dp
    val shape = if(artTheme.isParchmentTheme()) RoundedCornerShape(50) else RoundedCornerShape(9.dp)
    Box(
        modifier.size(size)
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(Brush.linearGradient(if (focused) listOf(HayPurple, HayPanel) else listOf(Color.White.copy(.055f), Color.White.copy(.055f))))
            .border(if (focused) 1.3.dp else .6.dp,
                if (focused) Color.White else HayPurpleBright.copy(.18f), shape)
            .artFrame(artTheme,focused).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, description, tint = Color.White,
            modifier = Modifier.size(if (wide) 18.dp else 14.dp))
    }
}

@Composable
private fun RailAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, wide: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(11.dp)
    Column(
        Modifier.fillMaxWidth().height(if (wide) 48.dp else 42.dp)
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(if (focused) HayPurple.copy(alpha = .30f) else Color.White.copy(alpha = .035f))
            .border(
                if (focused) 1.4.dp else .7.dp,
                if (focused) HayPurpleBright else Color.White.copy(alpha = .12f),
                shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.size(if (wide) 27.dp else 23.dp).clip(CircleShape)
                .background(if (focused) HayPurple.copy(alpha = .48f) else Color.White.copy(alpha = .075f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, label, tint = Color.White, modifier = Modifier.size(if (wide) 18.dp else 15.dp))
        }
        Text(
            label,
            color = if (focused) Color.White else HayTextMuted,
            fontSize = if (wide) 7.5.sp else 5.5.sp,
            fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun timeLabel(milliseconds: Long): String {
    val total = (milliseconds / 1000L).coerceAtLeast(0L)
    return String.format(Locale.getDefault(), "%02d:%02d", total / 60L, total % 60L)
}
 
internal fun resolveMultiViewSlots(
    currentSlots: List<String>,
    availableOrderedKeys: List<String>,
    savedKeys: List<String>,
    initialKey: String?,
    alreadyRestored: Boolean,
    initialKeyChanged: Boolean,
    maxSlots: Int = 4
): List<String> {
    val availableSet = availableOrderedKeys.toSet()
    val validInitial = initialKey?.takeIf { it.isNotBlank() && it in availableSet }
    val resolved = if (!alreadyRestored) {
        (listOfNotNull(validInitial) +
            savedKeys.filter { it.isNotBlank() && it in availableSet } +
            availableOrderedKeys.filter { it.isNotBlank() })
            .distinct()
            .take(maxSlots)
            .toMutableList()
    } else {
        val seen = mutableSetOf<String>()
        val kept = MutableList(maxSlots) { index ->
            val existing = currentSlots.getOrNull(index).orEmpty()
            if (existing.isNotBlank() && existing in availableSet && seen.add(existing)) existing else ""
        }
        if (initialKeyChanged && validInitial != null) {
            val existingIndex = kept.indexOf(validInitial)
            if (existingIndex > 0) {
                kept[existingIndex] = kept[0]
                kept[0] = validInitial
            } else if (existingIndex == -1) {
                kept[0] = validInitial
            }
        }
        kept
    }
    while (resolved.size < maxSlots) resolved.add("")
    return resolved.take(maxSlots)
}

@Composable
internal fun HayTvMultiViewDialog(
    entries: List<IptvEntry>,
    favoriteEntries: List<IptvEntry>,
    initialEntry: IptvEntry?,
    sourceNames: Map<String, String>,
    sourceCatalog:Map<String,IptvSource> = emptyMap(),nightCapEnabled:Boolean=false,nightCap:Int=25,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    if(!canManageHayTvSources(context)){LaunchedEffect(Unit){onClose()};return}
    LaunchedEffect(Unit){while(canManageHayTvSources(context))delay(750L);onClose()}
    val lifecycleOwner = LocalLifecycleOwner.current
    var appInForeground by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> appInForeground = true
                Lifecycle.Event.ON_STOP -> appInForeground = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            HayalAudioFocusCoordinator.release(HayalAudioFocusCoordinator.Owner.MULTIVIEW)
        }
    }
    val budget=rememberHayTvMultiBudget(context)
    val multiPrefs = remember(context) { context.getSharedPreferences("haytv_multiview", android.content.Context.MODE_PRIVATE) }
    var slotCount by remember { mutableIntStateOf(multiPrefs.getInt("slot_count", 2).coerceIn(2, 4)) }
    var maximizedSlot by remember { mutableIntStateOf(-1) }
    var focusedSlot by remember { mutableIntStateOf(0) }
    var refreshGeneration by remember { mutableIntStateOf(0) }
    val slotRefreshGenerations = remember { androidx.compose.runtime.mutableStateListOf(0, 0, 0, 0) }
    val slotFocusRequesters = remember { List(4) { FocusRequester() } }
    val selectedIds = remember { androidx.compose.runtime.mutableStateListOf<String>() }
    var channelsRestored by remember { mutableStateOf(false) }
    var allMuted by remember(multiPrefs) { mutableStateOf(multiPrefs.getBoolean("all_muted", false)) }
    val mutedSlots = remember(multiPrefs) {
        androidx.compose.runtime.mutableStateListOf(*((0..3).map { index ->
            multiPrefs.getBoolean("slot_muted_$index", false)
        }).toTypedArray())
    }
    val slotVolumes = remember(multiPrefs) {
        androidx.compose.runtime.mutableStateListOf(*((0..3).map { index ->
            multiPrefs.getFloat("slot_volume_$index", 1f).coerceIn(0f, 1f)
        }).toTypedArray())
    }
    val slotResizeModes = remember(multiPrefs) {
        androidx.compose.runtime.mutableStateListOf(*((0..3).map { index ->
            multiPrefs.getInt("slot_resize_$index", 0).coerceIn(0, 2)
        }).toTypedArray())
    }
    var lastInitialKey by remember { mutableStateOf<String?>(null) }
    fun entryKey(entry: IptvEntry): String = "${entry.sourceId}|${entry.id}"
    LaunchedEffect(entries, initialEntry?.sourceId, initialEntry?.id) {
        val availableKeys = entries.map(::entryKey)
        val initialKey = initialEntry?.let(::entryKey)
        val savedKeys = multiPrefs.getString("slot_channels", "").orEmpty().split("\n")
        val updated = resolveMultiViewSlots(
            currentSlots = selectedIds.toList(),
            availableOrderedKeys = availableKeys,
            savedKeys = savedKeys,
            initialKey = initialKey,
            alreadyRestored = channelsRestored,
            initialKeyChanged = channelsRestored && initialKey != lastInitialKey
        )
        if (selectedIds.size != updated.size || selectedIds.toList() != updated) {
            selectedIds.clear()
            selectedIds.addAll(updated)
        }
        lastInitialKey = initialKey
        channelsRestored = true
    }
    LaunchedEffect(selectedIds.toList(), channelsRestored) {
        if (channelsRestored) multiPrefs.edit().putString("slot_channels", selectedIds.joinToString("\n")).apply()
    }
    LaunchedEffect(slotCount) {
        multiPrefs.edit().putInt("slot_count", slotCount).apply()
    }
    LaunchedEffect(slotVolumes.toList()) {
        multiPrefs.edit().apply {
            slotVolumes.forEachIndexed { index, volume -> putFloat("slot_volume_$index", volume.coerceIn(0f, 1f)) }
        }.apply()
    }
    LaunchedEffect(mutedSlots.toList()) {
        multiPrefs.edit().apply {
            mutedSlots.forEachIndexed { index, muted -> putBoolean("slot_muted_$index", muted) }
        }.apply()
    }
    LaunchedEffect(slotResizeModes.toList()) {
        multiPrefs.edit().apply {
            slotResizeModes.forEachIndexed { index, mode -> putInt("slot_resize_$index", mode.coerceIn(0, 2)) }
        }.apply()
    }
    LaunchedEffect(allMuted) {
        multiPrefs.edit().putBoolean("all_muted", allMuted).apply()
    }
    LaunchedEffect(maximizedSlot, slotCount) {
        val targetSlot = (if (maximizedSlot >= 0) maximizedSlot else focusedSlot).coerceIn(0, slotCount - 1)
        delay(80)
        runCatching { slotFocusRequesters[targetSlot].requestFocus() }
    }
    HayTvDialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFF070910)) {
            Column(Modifier.fillMaxSize().padding(12.dp).focusGroup().onPreviewKeyEvent { event ->
                val key = event.nativeKeyEvent
                if (key.action == android.view.KeyEvent.ACTION_DOWN) {
                    val directSlot = when (key.keyCode) {
                        android.view.KeyEvent.KEYCODE_1 -> 0
                        android.view.KeyEvent.KEYCODE_2 -> 1
                        android.view.KeyEvent.KEYCODE_3 -> 2
                        android.view.KeyEvent.KEYCODE_4 -> 3
                        else -> -1
                    }
                    if (directSlot >= 0 && directSlot < slotCount) {
                        focusedSlot = directSlot
                        maximizedSlot = -1
                        slotFocusRequesters[directSlot].requestFocus()
                        true
                    } else false
                } else false
            }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("HAYTV • ÇOKLU EKRAN", color = Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp)
                        Text("Pencereyi seç, kanal ata veya ekranları yer değiştir.", color = Color(0xFFB8BDCE), fontSize = 10.sp)
                        Text("Cihaz bütçesi: aynı anda en fazla ${budget.limit} etkin yayın • diğerleri bekler; bildirilen kapasite garanti değildir.",color=Color(0xFFB8BDCE),fontSize=10.sp)
                    }
                    FilterChip(modifier = Modifier.hayTvFocusOutline(), selected = slotCount == 2, onClick = { slotCount = 2; maximizedSlot = -1 }, label = { Text("2 ekran") })
                    Spacer(Modifier.width(6.dp))
                    FilterChip(modifier = Modifier.hayTvFocusOutline(), selected = slotCount == 3, onClick = { slotCount = 3; maximizedSlot = -1 }, label = { Text("3 ekran") })
                    Spacer(Modifier.width(6.dp))
                    FilterChip(modifier = Modifier.hayTvFocusOutline(), selected = slotCount == 4, onClick = { slotCount = 4; maximizedSlot = -1 }, label = { Text("4 ekran") })
                    HayTvTextButton(onClick = { refreshGeneration++ }) {
                        Text("Yayınları yenile", color = Color.White, fontSize = 10.sp)
                    }
                    HayTvTextButton(onClick = { allMuted = !allMuted }) {
                        Text(if (allMuted) "Tüm sesi aç" else "Tüm sesi kapat", color = if (allMuted) HayPurpleBright else Color.White, fontSize = 10.sp)
                    }
                    HayTvIconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Kapat", tint = Color.White) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("PENCEREYE GEÇ:", color = Color(0xFFB8BDCE), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    repeat(slotCount) { slot ->
                        FilterChip(
                            selected = focusedSlot == slot,
                            onClick = {
                                focusedSlot = slot
                                maximizedSlot = -1
                                slotFocusRequesters[slot].requestFocus()
                            },
                            label = { Text("Ekran ${slot + 1}", fontSize = 10.sp) }
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text("Kumandada 1–4 tuşlarıyla doğrudan geçiş", color = Color(0xFF9BA9BD), fontSize = 8.sp)
                }
                Spacer(Modifier.height(6.dp))
                val visibleSlots = if (maximizedSlot >= 0) listOf(maximizedSlot) else (0 until slotCount).toList()
                val occupied=visibleSlots.filter{slot->entries.any{entryKey(it)==selectedIds.getOrNull(slot)}}.toSet()
                val decoderSlots=HayTvMultiBudgetPolicy.activeSlots(visibleSlots,focusedSlot,occupied,budget.limit,appInForeground)
                visibleSlots.chunked(2).forEach { rowSlots ->
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowSlots.forEach { slotIndex ->
                            key(slotIndex) {
                                val selectedId = selectedIds.getOrNull(slotIndex).orEmpty()
                                val entry = entries.firstOrNull { entryKey(it) == selectedId }
                                val slotActive=slotIndex in decoderSlots
                                val slotSource=entry?.let{sourceCatalog[it.sourceId]}
                                var menuOpen by remember { mutableStateOf(false) }
                                var pickerSearch by remember { mutableStateOf("") }
                                var pickerFavoritesOnly by remember { mutableStateOf(false) }
                                var swapMenuOpen by remember { mutableStateOf(false) }
                                var slotFocused by remember { mutableStateOf(false) }
                                var tileError by remember(entry?.sourceId, entry?.id, entry?.streamUrl) { mutableStateOf(false) }
                                var tileErrorMessage by remember(entry?.sourceId, entry?.id, entry?.streamUrl) { mutableStateOf("") }
                                var tileBuffering by remember(entry?.sourceId, entry?.id, entry?.streamUrl) { mutableStateOf(entry != null) }
                                var tileRetryCount by remember(entry?.sourceId, entry?.id, entry?.streamUrl) { mutableIntStateOf(0) }
                                var lastPositionMs by remember(entry?.sourceId, entry?.id, entry?.streamUrl) { mutableLongStateOf(-1L) }
                                var stalledSamples by remember(entry?.sourceId, entry?.id, entry?.streamUrl) { mutableIntStateOf(0) }
                                var trackMenuType by remember { mutableIntStateOf(C.TRACK_TYPE_UNKNOWN) }
                                var swipeDistance by remember { mutableFloatStateOf(0f) }
                                Column(Modifier.weight(1f).fillMaxHeight().onFocusChanged { state -> if (state.hasFocus) focusedSlot = slotIndex }.focusGroup().clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF151927))
                                    .border(if (slotFocused) 2.dp else 1.dp, if (slotFocused) HayPurpleBright else Color.White.copy(.15f), RoundedCornerShape(12.dp))
                                    .padding(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Row(Modifier.weight(1f)
                                            .focusRequester(slotFocusRequesters[slotIndex])
                                            .onFocusChanged {
                                                slotFocused = it.isFocused
                                                if (it.isFocused) focusedSlot = slotIndex
                                            }
                                            .clickable { focusedSlot = slotIndex; menuOpen = true }
                                            .padding(5.dp),
                                            verticalAlignment = Alignment.CenterVertically) {
                                            Text("${slotIndex + 1}. " + (entry?.let { item ->
                                                val sourceLabel = sourceNames[item.sourceId].orEmpty()
                                                if (sourceLabel.isBlank()) item.name else item.name + " • " + sourceLabel
                                            } ?: "Boş pencere • Kanal seç"),
                                                color = Color.White, modifier = Modifier.weight(1f), maxLines = 1,
                                                overflow = TextOverflow.Ellipsis, fontSize = 11.sp)
                                            Icon(Icons.Rounded.ExpandMore, null, tint = Color.White)
                                        }
                                        HayTvTextButton(
                                            onClick = {
                                                focusedSlot = slotIndex
                                                maximizedSlot = if (maximizedSlot == slotIndex) -1 else slotIndex
                                                slotFocusRequesters[slotIndex].requestFocus()
                                            },
                                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                        ) { Text(if (maximizedSlot == slotIndex) "Küçült" else "Büyüt", color = HayPurpleBright, fontSize = 9.sp) }
                                        Box {
                                            HayTvTextButton(
                                                onClick = { focusedSlot = slotIndex; swapMenuOpen = true },
                                                contentPadding = PaddingValues(horizontal = 3.dp, vertical = 0.dp)
                                            ) { Text("⇄", color = Color.White, fontSize = 15.sp) }
                                            HayTvDropdownMenu(expanded = swapMenuOpen, onDismissRequest = { swapMenuOpen = false; slotFocusRequesters[slotIndex].requestFocus() }) {
                                                (0 until slotCount).filter { it != slotIndex }.forEach { targetSlot ->
                                                    DropdownMenuItem(
                                                        text = { Text("${targetSlot + 1}. pencereyle değiştir") },
                                                        onClick = {
                                                            val current = selectedIds[slotIndex]
                                                            selectedIds[slotIndex] = selectedIds[targetSlot]
                                                            selectedIds[targetSlot] = current
                                                            focusedSlot = targetSlot
                                                            swapMenuOpen = false
                                                            slotFocusRequesters[targetSlot].requestFocus()
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                        Box {
                                            var resizeMenuOpen by remember { mutableStateOf(false) }
                                            HayTvTextButton(
                                                onClick = { focusedSlot = slotIndex; resizeMenuOpen = true },
                                                contentPadding = PaddingValues(horizontal = 3.dp, vertical = 0.dp)
                                            ) { Text("Görünüm", color = if (slotResizeModes[slotIndex] == 0) Color.White else HayPurpleBright, fontSize = 9.sp) }
                                            HayTvDropdownMenu(
                                                expanded = resizeMenuOpen,
                                                onDismissRequest = { resizeMenuOpen = false; slotFocusRequesters[slotIndex].requestFocus() }
                                            ) {
                                                listOf("Sığdır", "Doldur", "Yakınlaştır").forEachIndexed { mode, label ->
                                                    DropdownMenuItem(
                                                        text = { Text(if (slotResizeModes[slotIndex] == mode) "✓ $label" else label) },
                                                        onClick = {
                                                            slotResizeModes[slotIndex] = mode
                                                            focusedSlot = slotIndex
                                                            resizeMenuOpen = false
                                                            slotFocusRequesters[slotIndex].requestFocus()
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                        HayTvIconButton(
                                            onClick = {
                                                tileError = false
                                                tileErrorMessage = ""
                                                tileBuffering = entry != null
                                                tileRetryCount = 0
                                                stalledSamples = 0
                                                lastPositionMs = -1L
                                                slotRefreshGenerations[slotIndex]++
                                            }
                                        ) {
                                            Icon(Icons.Rounded.Refresh, "Bu pencerenin yayınını yenile", tint = HayPurpleBright, modifier = Modifier.size(17.dp))
                                        }
                                        HayTvIconButton(
                                            onClick = {
                                                focusedSlot = slotIndex
                                                mutedSlots[slotIndex] = !mutedSlots[slotIndex]
                                                slotFocusRequesters[slotIndex].requestFocus()
                                            }
                                        ) {
                                            Icon(
                                                if (mutedSlots[slotIndex]) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                                "Pencere sesini aç/kapat",
                                                tint = if (mutedSlots[slotIndex]) Color(0xFFFFB86B) else Color.White,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                        HayTvTextButton(
                                            onClick = {
                                                if (slotIndex < selectedIds.size) selectedIds[slotIndex] = ""
                                                if (maximizedSlot == slotIndex) maximizedSlot = -1
                                                focusedSlot = slotIndex
                                                slotFocusRequesters[slotIndex].requestFocus()
                                            },
                                            contentPadding = PaddingValues(horizontal = 3.dp, vertical = 0.dp)
                                        ) { Text("×", color = Color(0xFFFF8A8A), fontSize = 16.sp) }
                                    }
                                    HayTvDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false; pickerSearch = ""; pickerFavoritesOnly = false; slotFocusRequesters[slotIndex].requestFocus() }) {
                                        HayalGatedTextField(
                                            value = pickerSearch,
                                            onValueChange = { pickerSearch = it.take(100) },
                                            modifier = Modifier.width(260.dp).padding(horizontal = 10.dp),
                                            singleLine = true,
                                            placeholder = { Text("Kanal veya kaynak ara") }
                                        )
                                        FilterChip(
                                            selected = pickerFavoritesOnly,
                                            onClick = { pickerFavoritesOnly = !pickerFavoritesOnly },
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp).hayTvFocusOutline(),
                                            label = { Text("★ Favoriler (${favoriteEntries.size})") }
                                        )
                                        val search = HayTvSearchQuery(pickerSearch)
                                        (if (pickerFavoritesOnly) favoriteEntries else entries).asSequence()
                                            .filter { candidate ->
                                                val candidateKey = entryKey(candidate)
                                                val available = candidateKey == selectedId || selectedIds.withIndex().none { (otherIndex, otherKey) ->
                                                    otherIndex != slotIndex && otherKey == candidateKey
                                                }
                                                val searchable = search.matches(candidate.name, candidate.group, sourceNames[candidate.sourceId].orEmpty())
                                                available && searchable
                                            }
                                            .take(250)
                                            .forEach { candidate ->
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(sourceNames[candidate.sourceId]?.let { candidate.name + " • " + it } ?: candidate.name,
                                                            maxLines = 1)
                                                    },
                                                    onClick = {
                                                        selectedIds[slotIndex] = entryKey(candidate)
                                                        focusedSlot = slotIndex
                                                        menuOpen = false
                                                        pickerSearch = ""
                                                        pickerFavoritesOnly = false
                                                        slotFocusRequesters[slotIndex].requestFocus()
                                                    }
                                                )
                                            }
                                    }
                                    Row(
                                        Modifier.fillMaxWidth().height(24.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text("SES", color = Color(0xFFB8BDCE), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                        HayTvSlider(
                                            value = slotVolumes[slotIndex],
                                            onValueChange = {
                                                focusedSlot = slotIndex
                                                slotVolumes[slotIndex] = it
                                            },
                                            modifier = Modifier.weight(1f).height(22.dp),
                                            enabled = focusedSlot == slotIndex
                                        )
                                        Text("${(slotVolumes[slotIndex] * 100).toInt()}%", color = Color.White,
                                            fontSize = 9.sp, modifier = Modifier.width(30.dp), textAlign = TextAlign.End)
                                    }
                                    var ownedStreamPlayer by remember(slotIndex){mutableStateOf<ExoPlayer?>(null)}
                                    DisposableEffect(slotActive,entry,slotSource,refreshGeneration,slotRefreshGenerations[slotIndex],decoderSlots.size>1){
                                        val safeEntry=entry
                                        val source=slotSource
                                        val permitted=slotActive&&safeEntry!=null&&source!=null&&canManageHayTvSources(context)&&
                                            safeEntry.sourceId==source.id&&safeEntry.sourceId!=HAYTV_LOCAL_SAF_SOURCE&&
                                            safeEntry.sourceId+"|"+safeEntry.id !in context.getSharedPreferences("haytv_player",Context.MODE_PRIVATE).getStringSet("locked_channels",emptySet()).orEmpty()&&
                                            HayTvSourceConsent.accepted(context,source.address,source.type)&&
                                            source.type !in setOf("stalker","stremio")&&safeEntry.streamUrl.startsWith("http",true)
                                        val owned=if(!permitted||safeEntry==null||source==null)null else runCatching{
                                            val rule=HayTvConnectionPolicyStore.resolveFor(context,packaged=TurkiyeCatalog.includes(source),
                                                isRadio=false,sourceType=source.type,streamUrl=safeEntry.streamUrl,sourceTimeoutSeconds=source.timeoutSeconds)
                                            val headers=linkedMapOf<String,String>().apply{
                                                putAll(IptvRepository.requestHeaders(source))
                                                if(source.referer.isNotBlank())put("Referer",source.referer)
                                                source.customHeaders.lineSequence().forEach{line->
                                                    val colon=line.indexOf(':')
                                                    if(colon>0){
                                                        val name=line.substring(0,colon).trim();val value=line.substring(colon+1).trim()
                                                        if(name.matches(Regex("[A-Za-z0-9-]{1,64}"))&&value.length<=4096&&value.none{it=='\r'||it=='\n'})put(name,value)
                                                    }
                                                }
                                            }
                                            val http=DefaultHttpDataSource.Factory().setUserAgent(source.userAgent.ifBlank{"HayalOS/4.4.0 (Android TV)"})
                                                .setAllowCrossProtocolRedirects(false).setConnectTimeoutMs(rule.connectTimeoutMs).setReadTimeoutMs(rule.readTimeoutMs)
                                                .setDefaultRequestProperties(headers)
                                            val loadControl=androidx.media3.exoplayer.DefaultLoadControl.Builder()
                                                .setBufferDurationsMs(3_000,12_000,600,1_500).setPrioritizeTimeOverSizeThresholds(true).setBackBuffer(2_000,false).build()
                                            ExoPlayer.Builder(context)
                                                .setRenderersFactory(androidx.media3.exoplayer.DefaultRenderersFactory(context).setEnableDecoderFallback(true))
                                                .setLoadControl(loadControl).setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(context,http)))
                                                .setAudioAttributes(androidx.media3.common.AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),false)
                                                .build().apply{
                                                    volume=0f
                                                    if(decoderSlots.size>1)trackSelectionParameters=trackSelectionParameters.buildUpon().setMaxVideoSize(1280,720).setMaxVideoBitrate(3_000_000).build()
                                                    setMediaItem(MediaItem.fromUri(safeEntry.streamUrl));playWhenReady=appInForeground;prepare()
                                                }
                                        }.getOrNull()
                                        ownedStreamPlayer=owned
                                        onDispose{if(ownedStreamPlayer===owned)ownedStreamPlayer=null;runCatching{owned?.stop();owned?.clearMediaItems();owned?.release()}}
                                    }
                                    val streamPlayer=ownedStreamPlayer
                                    LaunchedEffect(entry?.sourceId, entry?.id, entry?.streamUrl, streamPlayer,slotActive) {
                                        if(!slotActive){tileError=false;tileBuffering=false;tileErrorMessage=""}
                                        else if (entry != null && streamPlayer == null) {
                                            tileError = true
                                            tileBuffering = false
                                            tileErrorMessage = "Bu pencere için erişimli kaynak veya oynatıcı başlatılamadı."
                                        }else if(streamPlayer!=null){tileBuffering=streamPlayer?.playbackState==Player.STATE_BUFFERING;tileError=false}
                                    }
                                    val audiblePlayer=streamPlayer
                                    LaunchedEffect(audiblePlayer, focusedSlot, slotIndex, mutedSlots[slotIndex], slotVolumes[slotIndex], allMuted, appInForeground,nightCapEnabled,nightCap) {
                                        val audible = appInForeground && !allMuted && slotIndex == focusedSlot && !mutedSlots[slotIndex]
                                        val safeVolume=HayTvNightVolumePolicy.requestedLevel(slotVolumes[slotIndex],nightCapEnabled,nightCap)
                                        if (audiblePlayer != null && audible) {
                                            val granted = HayalAudioFocusCoordinator.request(
                                                context = context,
                                                owner = HayalAudioFocusCoordinator.Owner.MULTIVIEW,
                                                onPause = { audiblePlayer.volume = 0f },
                                                onDuck = { scale -> audiblePlayer.volume = (safeVolume * scale).coerceIn(0f, 1f) }
                                            )
                                            audiblePlayer.volume = if (granted) safeVolume else 0f
                                        } else {
                                            audiblePlayer?.volume = 0f
                                            if (slotIndex == focusedSlot) HayalAudioFocusCoordinator.release(HayalAudioFocusCoordinator.Owner.MULTIVIEW)
                                        }
                                    }
                                    LaunchedEffect(streamPlayer, appInForeground) {
                                        streamPlayer?.playWhenReady = appInForeground
                                    }
                                    LaunchedEffect(streamPlayer, tileError, tileRetryCount, appInForeground) {
                                        val retryUrl = entry?.streamUrl
                                        if (tileError && streamPlayer != null && retryUrl != null && tileRetryCount < 3 && appInForeground) {
                                            delay(1200L * (tileRetryCount + 1))
                                            if (appInForeground) {
                                                tileRetryCount += 1
                                                tileError = false
                                                tileErrorMessage = ""
                                                tileBuffering = true
                                                lastPositionMs = -1L
                                                stalledSamples = 0
                                                runCatching {
                                                    streamPlayer.setMediaItem(MediaItem.fromUri(retryUrl))
                                                    streamPlayer.playWhenReady = true
                                                    streamPlayer.prepare()
                                                }.onFailure {
                                                    tileError = true
                                                    tileBuffering = false
                                                    tileErrorMessage = "Yayın adresi açılamadı."
                                                }
                                            }
                                        }
                                    }
                                    LaunchedEffect(streamPlayer, appInForeground, tileBuffering) {
                                        if (streamPlayer != null && entry != null && appInForeground && tileBuffering) {
                                            delay(45_000L)
                                            if (appInForeground && tileBuffering &&
                                                streamPlayer.playbackState == Player.STATE_BUFFERING) {
                                                tileError = true
                                            }
                                        }
                                    }
                                    LaunchedEffect(streamPlayer) {
                                        while (streamPlayer != null) {
                                            delay(10_000L)
                                            val activePlayer = streamPlayer ?: break
                                            if (appInForeground && activePlayer.isPlaying && activePlayer.playbackState == Player.STATE_READY) {
                                                val position = activePlayer.currentPosition
                                                if (lastPositionMs >= 0L && position <= lastPositionMs) {
                                                    stalledSamples += 1
                                                } else {
                                                    stalledSamples = 0
                                                }
                                                lastPositionMs = position
                                                if (stalledSamples >= 3) {
                                                    stalledSamples = 0
                                                    tileError = true
                                                }
                                            } else {
                                                lastPositionMs = activePlayer.currentPosition
                                                stalledSamples = 0
                                            }
                                        }
                                    }
                                    DisposableEffect(streamPlayer) {
                                        val listener = object : Player.Listener {
                                            override fun onPlayerError(error: PlaybackException) {
                                                tileError = true
                                                val detail = error.message.orEmpty().lowercase(Locale.ROOT)
                                                tileErrorMessage = when {
                                                    detail.contains("behind live window") -> "Canlı yayın akışı yenilenmeli."
                                                    detail.contains("404") || detail.contains("403") || detail.contains("http") ->
                                                        "Yayın kaynağına erişilemiyor."
                                                    detail.contains("decoder") || detail.contains("decode") ->
                                                        "Bu yayın biçimi cihazda açılamıyor."
                                                    detail.contains("timeout") || detail.contains("timed out") ->
                                                        "Bağlantı zaman aşımına uğradı."
                                                    else -> "Yayın oynatılamadı. Kaynağı veya internet bağlantısını kontrol edin."
                                                }
                                                tileBuffering = false
                                            }
                                            override fun onPlaybackStateChanged(playbackState: Int) {
                                                when (playbackState) {
                                                    Player.STATE_BUFFERING -> { tileBuffering = true; tileError = false }
                                                    Player.STATE_READY -> { tileBuffering = false; tileError = false }
                                                    Player.STATE_ENDED -> {
                                                        tileBuffering = false
                                                        tileErrorMessage = "Canlı yayın sona erdi."
                                                        tileError = true
                                                    }
                                                    Player.STATE_IDLE -> tileBuffering = false
                                                }
                                            }
                                        }
                                        streamPlayer?.addListener(listener)
                                        onDispose {
                                            runCatching{streamPlayer?.removeListener(listener)}
                                        }
                                    }
                                    Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                        .background(Color.Black)
                                        .pointerInput(slotIndex) {
                                            detectTapGestures(
                                                onTap = {
                                                    focusedSlot = slotIndex
                                                    slotFocusRequesters[slotIndex].requestFocus()
                                                },
                                                onDoubleTap = {
                                                    focusedSlot = slotIndex
                                                    maximizedSlot = if (maximizedSlot == slotIndex) -1 else slotIndex
                                                    slotFocusRequesters[slotIndex].requestFocus()
                                                }
                                            )
                                        }
                                        .pointerInput(slotIndex, entry?.sourceId, entry?.id, entries) {
                                            detectHorizontalDragGestures(
                                                onDragStart = { swipeDistance = 0f },
                                                onHorizontalDrag = { _, amount -> swipeDistance += amount },
                                                onDragEnd = {
                                                    if (kotlin.math.abs(swipeDistance) > 55f) {
                                                        val currentIndex = entries.indexOfFirst { entryKey(it) == selectedIds[slotIndex] }
                                                        val direction = if (swipeDistance < 0f) 1 else -1
                                                        val available = entries.withIndex().filter { (_, candidate) ->
                                                            selectedIds.withIndex().none { (otherIndex, key) ->
                                                                otherIndex != slotIndex && key == entryKey(candidate)
                                                            }
                                                        }
                                                        val directional = available.filter { (index, _) ->
                                                            currentIndex < 0 || if (direction > 0) index > currentIndex else index < currentIndex
                                                        }
                                                        // Channel swipe wraps at the end of the list instead of silently doing nothing.
                                                        val next = (if (direction > 0) directional.firstOrNull() else directional.lastOrNull())
                                                            ?: if (direction > 0) available.firstOrNull() else available.lastOrNull()
                                                        if (next != null && entryKey(next.value) != selectedIds[slotIndex]) {
                                                            selectedIds[slotIndex] = entryKey(next.value)
                                                            focusedSlot = slotIndex
                                                            slotFocusRequesters[slotIndex].requestFocus()
                                                        }
                                                    }
                                                    swipeDistance = 0f
                                                },
                                                onDragCancel = { swipeDistance = 0f }
                                            )
                                        }) {
                                        AndroidView(
                                            factory = { viewContext ->
                                                PlayerView(viewContext).apply {
                                                    this.player = streamPlayer
                                                    useController = false
                                                    resizeMode = when (slotResizeModes[slotIndex]) {
                                                        1 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                                        2 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                                        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                                    }
                                                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                                                }
                                            },
                                            update = {
                                                it.player = streamPlayer
                                                it.resizeMode = when (slotResizeModes[slotIndex]) {
                                                    1 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                                    2 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                                    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                                }
                                            },
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Row(
                                            modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                                                .background(Color(0xCC080B14), RoundedCornerShape(6.dp))
                                                .padding(horizontal = 7.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(Modifier.size(6.dp).background(
                                                when {
                                                    !slotActive&&entry!=null -> Color.Gray
                                                    tileError -> Color(0xFFFF6262)
                                                    tileBuffering -> Color(0xFFFFC857)
                                                    entry == null -> Color.Gray
                                                    else -> Color(0xFF39D6A5)
                                                }, CircleShape
                                            ))
                                            Text(
                                                when {
                                                    !slotActive&&entry!=null -> "Decoder bütçesi • Bekliyor"
                                                    tileError -> "Bağlantı hatası"
                                                    tileBuffering -> "Bağlanıyor"
                                                    entry == null -> "Boş"
                                                    else -> "Yayında"
                                                },
                                                color = Color.White, fontSize = 9.sp
                                            )
                                        }
                                        if (entry != null) {
                                            Text(
                                                when {
                                                    allMuted || mutedSlots[slotIndex] -> "SESSİZ"
                                                    focusedSlot == slotIndex -> "SES AKTİF"
                                                    else -> "SESSİZ"
                                                },
                                                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                                                    .background(Color(0xCC080B14), RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                                                color = if (!allMuted && !mutedSlots[slotIndex] && focusedSlot == slotIndex)
                                                    Color(0xFF39D6A5) else Color(0xFFFFB86B),
                                                fontSize = 9.sp, fontWeight = FontWeight.Bold
                                            )
                                        }
                                        if (entry != null && streamPlayer != null) {
                                        Row(
                                            modifier = Modifier.align(Alignment.BottomStart)
                                                .padding(6.dp)
                                                .background(Color(0xCC080B14), RoundedCornerShape(8.dp))
                                                .padding(horizontal = 4.dp, vertical = 2.dp),
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            listOf(
                                                Triple(C.TRACK_TYPE_AUDIO, "Ses", Icons.Rounded.VolumeUp),
                                                Triple(C.TRACK_TYPE_TEXT, "Altyazı", Icons.Rounded.Subtitles),
                                                Triple(C.TRACK_TYPE_VIDEO, "Kalite", Icons.Rounded.HighQuality)
                                            ).forEach { (type, label, icon) ->
                                                Box {
                                                    HayTvTextButton(
                                                        onClick = {
                                                            focusedSlot = slotIndex
                                                            trackMenuType = if (trackMenuType == type) C.TRACK_TYPE_UNKNOWN else type
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 5.dp, vertical = 0.dp)
                                                    ) {
                                                        Icon(icon, null, tint = Color.White, modifier = Modifier.size(13.dp))
                                                        Spacer(Modifier.width(3.dp))
                                                        Text(label, color = Color.White, fontSize = 9.sp)
                                                    }
                                                    HayTvDropdownMenu(
                                                        expanded = trackMenuType == type,
                                                        onDismissRequest = { trackMenuType = C.TRACK_TYPE_UNKNOWN }
                                                    ) {
                                                        if (type == C.TRACK_TYPE_TEXT) {
                                                            DropdownMenuItem(
                                                                text = { Text("Altyazı kapalı") },
                                                                onClick = {
                                                                    streamPlayer?.let { active ->
                                                                        active.trackSelectionParameters = active.trackSelectionParameters
                                                                            .buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                                                            .clearOverridesOfType(C.TRACK_TYPE_TEXT).build()
                                                                    }
                                                                    trackMenuType = C.TRACK_TYPE_UNKNOWN
                                                                }
                                                            )
                                                        }
                                                        DropdownMenuItem(
                                                            text = { Text("Otomatik") },
                                                            onClick = {
                                                                streamPlayer?.let { active ->
                                                                    active.trackSelectionParameters = active.trackSelectionParameters.buildUpon()
                                                                        .setTrackTypeDisabled(type, false)
                                                                        .clearOverridesOfType(type).build()
                                                                }
                                                                trackMenuType = C.TRACK_TYPE_UNKNOWN
                                                            }
                                                        )
                                                        streamPlayer?.currentTracks?.groups?.forEach { group ->
                                                            if (group.type == type) {
                                                                for (trackIndex in 0 until group.length) {
                                                                    if (!group.isTrackSupported(trackIndex)) continue
                                                                    val format = group.getTrackFormat(trackIndex)
                                                                    val optionLabel = when (type) {
                                                                        C.TRACK_TYPE_VIDEO -> buildString {
                                                                            append(if (format.height > 0) "${format.height}p" else "Video")
                                                                            if (format.bitrate > 0) append(" • ${format.bitrate / 1000} kbps")
                                                                        }
                                                                        else -> listOfNotNull(
                                                                            format.language?.takeIf { it.isNotBlank() }?.uppercase(Locale.ROOT),
                                                                            format.label?.takeIf { it.isNotBlank() }
                                                                        ).joinToString(" • ").ifBlank { if (type == C.TRACK_TYPE_AUDIO) "Ses" else "Altyazı" }
                                                                    }
                                                                    DropdownMenuItem(
                                                                        text = { Text(optionLabel) },
                                                                        onClick = {
                                                                            streamPlayer?.let { active ->
                                                                                active.trackSelectionParameters = active.trackSelectionParameters.buildUpon()
                                                                                    .setTrackTypeDisabled(type, false)
                                                                                    .clearOverridesOfType(type)
                                                                                    .addOverride(TrackSelectionOverride(group.mediaTrackGroup, listOf(trackIndex)))
                                                                                    .build()
                                                                            }
                                                                            trackMenuType = C.TRACK_TYPE_UNKNOWN
                                                                        }
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        }
                                        if (tileError) {
                                            Column(
                                                modifier = Modifier.align(Alignment.Center)
                                                    .background(Color(0xE67A1824), RoundedCornerShape(8.dp))
                                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    if (tileRetryCount >= 3) "Yayın açılamadı • 3/3" else "Yeniden bağlanıyor • $tileRetryCount/3",
                                                    color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold
                                                )
                                                if (tileErrorMessage.isNotBlank()) {
                                                    Text(tileErrorMessage, color = Color.White.copy(.78f), fontSize = 9.sp,
                                                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                }
                                                if (tileRetryCount >= 3) {
                                                    HayTvTextButton(
                                                        onClick = {
                                                            tileError = false
                                                            tileErrorMessage = ""
                                                            tileRetryCount = 0
                                                            tileBuffering = true
                                                            lastPositionMs = -1L
                                                            stalledSamples = 0
                                                            streamPlayer?.let { active ->
                                                                entry?.streamUrl?.let { url ->
                                                                    active.stop()
                                                                    active.setMediaItem(MediaItem.fromUri(url))
                                                                    active.prepare()
                                                                    active.playWhenReady = appInForeground
                                                                }
                                                            }
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                                                    ) { Text("Tekrar dene", color = Color.White, fontSize = 11.sp) }
                                                }
                                            }
                                        } else if (tileBuffering && entry != null) {
                                            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                CircularProgressIndicator(Modifier.size(24.dp), color = HayPurpleBright, strokeWidth = 2.dp)
                                                Text("Yayın yükleniyor", color = Color.White.copy(.85f), fontSize = 10.sp)
                                            }
                                        } else if (entry == null) {
                                            Text("Kanal seçilmedi", color = Color.White.copy(.65f), fontSize = 11.sp,
                                                modifier = Modifier.align(Alignment.Center))
                                        }
                                    }
                                }
                            }
                        }
                        if (rowSlots.size == 1 && maximizedSlot < 0) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

// Only startup samples and numeric wait states per local item. No title, URI or other user data.
@Composable
private fun LocalPlaybackDiagnostics(player: androidx.media3.exoplayer.ExoPlayer, uri: String) {
    LaunchedEffect(player, uri) {
        var firstPosition = -1L
        repeat(100) { tick ->
            delay(500)
            val currentUri = player.currentMediaItem?.localConfiguration?.uri?.toString()
            if (currentUri != uri || !player.isPlaying) {
                if (tick == 10 || tick == 20 || tick == 40 || tick == 80) {
                    android.util.Log.i(
                        "HayPlayer",
                        "local=wait tick=$tick matched=${currentUri == uri} state=${player.playbackState} playWhenReady=${player.playWhenReady} isPlaying=${player.isPlaying} pos=${player.currentPosition} err=${player.playerError?.errorCodeName.orEmpty()} video=${player.videoSize.width}x${player.videoSize.height} audio=${player.audioFormat != null}"
                    )
                }
                return@repeat
            }
            val position = player.currentPosition
            if (position < 500 || (firstPosition >= 0 && position - firstPosition < 2000)) return@repeat
            val kind = when {
                player.videoSize.width > 0 && player.videoSize.height > 0 -> "video"
                player.audioFormat != null && player.videoFormat == null -> "audio"
                else -> return@repeat
            }
            android.util.Log.i("HayPlayer", "local=$kind playing positionMs=$position")
            if (firstPosition >= 0) return@LaunchedEffect
            firstPosition = position
        }
    }
}

@Composable
private fun PlayerInfoCard(
    title: String, subtitle: String, logo: String, wide: Boolean, infoPanelScale: Float,
    infoCardWidth: androidx.compose.ui.unit.Dp, infoCardHeight: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
    val topShape = RoundedCornerShape(9.dp)
    var infoFocused by remember { mutableStateOf(false) }
    Row(Modifier.width(infoCardWidth).height(infoCardHeight)
        .onFocusChanged { infoFocused = it.isFocused }.shadow(3.dp, topShape).clip(topShape)
        .background(hayPlayerGlassBrush()).border(if (infoFocused) 2.dp else 1.dp, if (infoFocused) playerAccent() else Color(0x887E94A8), topShape)
        .then(modulePanelLayer(ModuleLayerPolicy.Scope.PLAYER_INFO,playerAccent(),topShape,infoFocused))
        .clickable { onClick() }.padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.width(if (wide) 48.dp * infoPanelScale else 34.dp).fillMaxHeight().clip(RoundedCornerShape(5.dp)).background(Color.White.copy(.12f)), contentAlignment = Alignment.Center) {
            if (logo.isNotBlank()) AsyncImage(model = logo, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(2.dp))
            else Icon(Icons.Rounded.LiveTv, null, tint = playerAccent(), modifier = Modifier.size(19.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(title, color = playerPanelInk(), fontSize = (if (wide) 12.sp else 10.sp) * infoPanelScale, lineHeight = (if (wide) 14.sp else 12.sp) * infoPanelScale,
                fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle,
                color = playerPanelMuted(), fontSize = (if (wide) 9.sp else 8.sp) * infoPanelScale, lineHeight = 11.sp * infoPanelScale, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}


private enum class HayPlayerSettingsCategory(val key:String,val title:String,val icon:ImageVector){
    GENERAL("general","Oynatma",Icons.Rounded.PlayCircle),
    APPEARANCE("appearance","Görünüm",Icons.Rounded.Palette),
    AUDIO("audio","Ses ve altyazı",Icons.Rounded.Subtitles),
    NETWORK("network","Yayın ve bağlantı",Icons.Rounded.Wifi),
    REMOTE("remote","Kumanda ve hareket",Icons.Rounded.Gamepad),
    FAVORITES("favorites","Liste ve favoriler",Icons.Rounded.Star),
    DIAGNOSTICS("diagnostics","Ayar denetimi",Icons.Rounded.Tune),
    SLEEP("sleep","Uyku ve güvenlik",Icons.Rounded.Timer);
    companion object{fun label(key:String)=entries.firstOrNull{it.key==key}?.title?:"Oynatma"}
}

@Composable private fun HayPlayerSettingsNavigation(selected:String,vertical:Boolean,modifier:Modifier,focus:FocusRequester,onChange:(String)->Unit){
    val tile:@Composable (HayPlayerSettingsCategory,Modifier)->Unit={item,m->
        FocusBox(m.testTag("hayplayer-setting-tab-"+item.key).then(if(selected==item.key)Modifier.focusRequester(focus)else Modifier),RoundedCornerShape(9.dp),selected=selected==item.key,scaleOnFocus=false,onClick={onChange(item.key)}){focused->
            Row(Modifier.fillMaxSize().background(playerAccent().copy(alpha=if(focused||selected==item.key).22f else .045f)).padding(horizontal=9.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
                Icon(item.icon,null,tint=playerAccent(),modifier=Modifier.size(19.dp))
                Text(item.title,color=playerPanelInk(),fontSize=12.sp,fontWeight=if(selected==item.key)FontWeight.Bold else FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
        }
    }
    if(vertical)Column(modifier.testTag("hayplayer-settings-navigation").verticalScroll(rememberScrollState()).focusGroup(),verticalArrangement=Arrangement.spacedBy(6.dp)){
        HayPlayerSettingsCategory.entries.forEach{tile(it,Modifier.fillMaxWidth().height(42.dp))}
    }else Row(modifier.testTag("hayplayer-settings-navigation").horizontalScroll(rememberScrollState()).focusGroup(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        HayPlayerSettingsCategory.entries.forEach{tile(it,Modifier.width(145.dp).height(38.dp))}
    }
}

@Composable private fun HayPlayerSettingSwitch(title:String,description:String,checked:Boolean,onChange:(Boolean)->Unit){
    FocusBox(Modifier.fillMaxWidth().heightIn(min=48.dp),RoundedCornerShape(10.dp),scaleOnFocus=false,onClick={onChange(!checked)}){focused->
        Row(Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=5.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
                Text(title,color=playerPanelInk(),fontSize=14.sp,fontWeight=FontWeight.Bold)
                Text(description,color=playerPanelMuted(),fontSize=11.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
            }
            Switch(checked=checked,onCheckedChange=null,colors=SwitchDefaults.colors(checkedThumbColor=Color.White,checkedTrackColor=playerAccent(),checkedBorderColor=playerAccent(),uncheckedThumbColor=playerPanelMuted(),uncheckedTrackColor=playerPanelInk().copy(alpha=.08f)))
        }
    }
}
