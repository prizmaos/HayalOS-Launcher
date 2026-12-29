package com.hayalos.launcher

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import com.hayalos.launcher.service.HayalNotificationListener

/** Heads-up notification overlay designed for TV remote navigation and touch screens. */
@Composable
fun NotificationHeadsUp(ui: UiCtx, visible: Boolean, playerPage: Boolean = false) {
    val notificationContext = LocalContext.current
    val notificationPrefs = remember(notificationContext) {
        notificationContext.getSharedPreferences("hayalos_notifications", android.content.Context.MODE_PRIVATE)
    }
    var prefRevision by remember { mutableStateOf(0) }
    androidx.compose.runtime.DisposableEffect(notificationPrefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> prefRevision++ }
        notificationPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { notificationPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val headsUpEnabled = remember(prefRevision) { notificationPrefs.getBoolean("heads_up_enabled", true) }
    val quietPlayer = remember(prefRevision) { notificationPrefs.getBoolean("quiet_player", false) }
    val quietWindow = remember(prefRevision) { NotificationQuietHoursStore.read(notificationContext) }
    var minute by remember(quietWindow,visible) { mutableStateOf(NotificationQuietHoursPolicy.localMinute()) }
    LaunchedEffect(quietWindow,visible){
        if(quietWindow.enabled&&visible)while(true){minute=NotificationQuietHoursPolicy.localMinute();delay(1000L)}
    }
    val quietHoursActive=NotificationQuietHoursPolicy.active(quietWindow,minute)
    val owner = AdvancedPrefs.get(notificationContext).profile == HayalProfile.MAIN
    val presentation = remember(prefRevision) { NotificationCategoryStore.presentation(notificationContext) }
    val presentationActive = owner && visible && headsUpEnabled && !(playerPage && quietPlayer) && !quietHoursActive
    val showAppIcon = notificationPrefs.getBoolean("show_app_icon", true)
    val showBodyPreview = notificationPrefs.getBoolean("show_body_preview", true)
    val bodyMaxLines = notificationPrefs.getInt("body_max_lines", 2).coerceIn(1, 4)
    val cardOpacity = notificationPrefs.getInt("card_opacity", 95).coerceIn(65, 100) / 100f
    val cardPosition = notificationPrefs.getString("card_position", "top_end") ?: "top_end"
    val cardAlignment = when (cardPosition) {
        "top_start" -> Alignment.TopStart
        "bottom_start" -> Alignment.BottomStart
        "bottom_end" -> Alignment.BottomEnd
        else -> Alignment.TopEnd
    }
    val cardOuterPadding = when (cardPosition) {
        "bottom_start", "bottom_end" -> Modifier.padding(bottom = 20.dp)
        else -> Modifier.padding(top = 20.dp)
    }
    var current by remember(presentationActive,presentation.categoryPrivacy,presentation.revealPrivateHeadsUp) { mutableStateOf<HayalNotificationListener.Companion.Notice?>(null) }
    LaunchedEffect(presentationActive,quietWindow,presentation.priority,presentation.priorityGroups,presentation.categoryPrivacy,presentation.revealPrivateHeadsUp) {
        // Do not collect a backlog while the notification center or quiet player is visible.
        var cursor = HayalNotificationListener.latestEventId()
        var pending = emptyList<HayalNotificationListener.Companion.Notice>()
        if (!presentationActive) return@LaunchedEffect
        while (true) {
            val events = HayalNotificationListener.eventsAfter(cursor)
            if (events.isNotEmpty()) cursor = events.last().id
            if(quietWindow.enabled&&NotificationQuietHoursPolicy.active(quietWindow,NotificationQuietHoursPolicy.localMinute())){
                current=null;pending=emptyList();delay(200L);continue
            }
            // Query listener access once per nonempty polling iteration, not per queued card.
            val candidates = if (current != null || pending.isNotEmpty() || events.isNotEmpty())
                HayalNotificationListener.headsUpCandidates(notificationContext).toSet() else emptySet()
            val valid = { item: HayalNotificationListener.Companion.Notice -> item in candidates }
            current?.let { if (!valid(it)) current = null }
            pending = NotificationCenterPolicy.reconcileQueue(
                pending, events.map { it.notice }.filter { it != current }, { it.key }, valid
            )
            if (current == null && pending.isNotEmpty()) {
                val ordered=NotificationPresentationPolicy.order(pending,presentation.priority,presentation.priorityGroups){it.category}
                current = ordered.first()
                pending = ordered.drop(1)
            }
            delay(200L)
        }
    }
    LaunchedEffect(current, presentationActive) {
        val shown = current ?: return@LaunchedEffect
        if (!presentationActive) return@LaunchedEffect
        // Extra short local alert is disabled by default and never bypasses silent/DND.
        val audio=notificationContext.getSystemService(android.media.AudioManager::class.java)
        val manager=notificationContext.getSystemService(android.app.NotificationManager::class.java)
        val normal=runCatching{audio?.ringerMode==android.media.AudioManager.RINGER_MODE_NORMAL}.getOrDefault(false)
        val all=runCatching{manager?.currentInterruptionFilter==android.app.NotificationManager.INTERRUPTION_FILTER_ALL}.getOrDefault(false)
        val allowedRinger=runCatching{val mode=audio?.ringerMode;mode==android.media.AudioManager.RINGER_MODE_NORMAL||mode==android.media.AudioManager.RINGER_MODE_VIBRATE}.getOrDefault(false)
        if(NotificationPresentationPolicy.vibration(presentation.vibration,AdvancedPrefs.get(notificationContext).profile==HayalProfile.MAIN,allowedRinger,all)&&
            HayalNotificationListener.isHeadsUpCurrent(notificationContext,shown)&&notificationContext.checkSelfPermission(android.Manifest.permission.VIBRATE)==android.content.pm.PackageManager.PERMISSION_GRANTED){
            val vibrator=notificationContext.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
            if(vibrator?.hasVibrator()==true)try{
                if(android.os.Build.VERSION.SDK_INT>=26)vibrator.vibrate(android.os.VibrationEffect.createOneShot(100,android.os.VibrationEffect.DEFAULT_AMPLITUDE))
                else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(100L)
                }
            }catch(_:Exception){}
        }
        if(NotificationPresentationPolicy.feedback(presentation.chime,AdvancedPrefs.get(notificationContext).profile==HayalProfile.MAIN,normal,all)&&
            HayalNotificationListener.isHeadsUpCurrent(notificationContext,shown)){
            val tone=runCatching{android.media.ToneGenerator(android.media.AudioManager.STREAM_NOTIFICATION,30)}.getOrNull()
            if(tone!=null)try{runCatching{tone.startTone(android.media.ToneGenerator.TONE_PROP_BEEP,140)};delay(160L)}
            finally{runCatching{tone.release()}}
        }
        delay(notificationPrefs.getInt("duration_seconds", 6).coerceIn(3, 15) * 1000L)
        if (current == shown) current = null
    }

    if(owner&&visible&&headsUpEnabled&&presentation.showCriticalLocal&&(quietHoursActive||(playerPage&&quietPlayer)))LocalCriticalNotification(ui)
    val notice = current
    if (!presentationActive || notice == null || !HayalNotificationListener.isHeadsUpCurrent(notificationContext, notice)) return

    val display=NotificationPrivacyPolicy.headsUp(notice.visibility,presentation.mode(notice.category),presentation.revealPrivateHeadsUp,notice.title,notice.body)
    val app = ui.apps.firstOrNull { it.pkg == notice.packageName }
    val theme = LocalTheme.current
    val cardWidth = remember(prefRevision, theme.id) {
        NotificationThemeSizePolicy.normalize(runCatching { notificationPrefs.getInt(NotificationThemeSizePolicy.key(theme.id), NotificationThemeSizePolicy.DEFAULT_WIDTH) }.getOrDefault(NotificationThemeSizePolicy.DEFAULT_WIDTH))
    }
    val categoryAccent = when (notice.category) {
        NotificationCategoryPolicy.Group.CALL -> if (theme.light) Color(0xFF15803D) else Color(0xFF4ADE80)
        NotificationCategoryPolicy.Group.REMINDER -> if (theme.light) Color(0xFFB45309) else Color(0xFFFBBF24)
        NotificationCategoryPolicy.Group.SYSTEM -> if (theme.light) Color(0xFFB91C1C) else Color(0xFFF87171)
        NotificationCategoryPolicy.Group.COMMUNICATION -> theme.hues.a
        NotificationCategoryPolicy.Group.PROMOTION -> homeMuted(theme)
        NotificationCategoryPolicy.Group.OTHER -> themeColor(Color(0xFF7FA8D8), theme)
    }
    Box(Modifier.fillMaxSize()) {
        Row(
            Modifier.align(cardAlignment)
                .then(cardOuterPadding)
                .padding(horizontal = 22.dp)
                .widthIn(max = cardWidth.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(if (theme.isArtReferenceTheme() || theme.isSignatureTheme()) homePanel(theme).copy(alpha = cardOpacity) else themeColor(Color(0xF21B2A40), theme).copy(alpha = cardOpacity))
                .border(
                    width = if (notice.category in setOf(NotificationCategoryPolicy.Group.CALL, NotificationCategoryPolicy.Group.REMINDER, NotificationCategoryPolicy.Group.SYSTEM)) 1.5.dp else 1.dp,
                    color = categoryAccent.copy(alpha = (cardOpacity * 0.85f).coerceIn(0.45f, 0.95f)),
                    shape = RoundedCornerShape(20.dp)
                )
                .artFrame(theme).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (showAppIcon) {
                if (app != null) {
                    if (display.imageAllowed&&notice.image != null) {
                        Image(notice.image.asImageBitmap(), null, Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)))
                    } else {
                        Image(app.icon, app.label, Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)))
                    }
                } else {
                    Box(
                        Modifier.size(38.dp).clip(RoundedCornerShape(10.dp))
                            .background(themeColor(Color(0x334D9CE8), LocalTheme.current)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Notifications, null, tint = themeColor(Color(0xFFB7D3FF), LocalTheme.current))
                    }
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    (app?.label ?: notice.packageName) + if (notice.category != NotificationCategoryPolicy.Group.OTHER) " • ${notice.category.label}" else "",
                    color = categoryAccent,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    display.title,
                    color = if (theme.isArtReferenceTheme() || theme.isSignatureTheme()) homeInk(theme) else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (showBodyPreview && display.body.isNotBlank()) {
                    Text(
                        display.body,
                        color = if (theme.isArtReferenceTheme()) homeMuted(theme) else themeColor(Color(0xFFD0D9E8), theme),
                        fontSize = 10.sp,
                        maxLines = bodyMaxLines,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            FocusBox(Modifier.minimumInteractiveComponentSize().size(30.dp), CircleShape, onClick = {
                current = null
            }) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, "Bildirimi kapat", tint = if (theme.isArtReferenceTheme() || theme.isSignatureTheme()) homeInk(theme) else Color.White, modifier = Modifier.size(15.dp))
                }
            }
            FocusBox(Modifier.minimumInteractiveComponentSize().size(34.dp), RoundedCornerShape(11.dp), onClick = {
                if (!HayalNotificationListener.isHeadsUpCurrent(notificationContext, notice)) {
                    current = null
                    return@FocusBox
                }
                HayalNotificationListener.markRead(notice.key)
                val opened = HayalNotificationListener.openNotification(notice.key)
                if (!opened) {
                    val installed = app
                    if (installed != null) ui.open(installed) else ui.go("notif")
                }
                current = null
            }) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.OpenInNew, "Bildirimi aç", tint = themeColor(Color(0xFFB7D3FF), LocalTheme.current), modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}


/** Explicitly opted-in silent local notice while ordinary HayalOS heads-up cards are suppressed. */
@Composable
private fun LocalCriticalNotification(ui:UiCtx){
    val ctx=LocalContext.current
    if(!ui.store.mayManageLibrary())return
    var finding by remember{mutableStateOf<NotificationCriticalPolicy.Finding?>(null)}
    LaunchedEffect(Unit){
        while(ui.store.mayManageLibrary()){
            finding=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){
                val safe=runCatching{HayalDiagnostics.isSafeModeActive(ctx)}.getOrNull()
                val free=runCatching{android.os.StatFs(ctx.filesDir.path).availableBytes}.getOrNull()
                NotificationCriticalPolicy.actual(safe,free)
            }
            delay(30_000L)
        }
    }
    val item=finding?:return
    if(!ui.store.mayManageLibrary())return
    Box(Modifier.fillMaxSize()){
        Row(Modifier.align(Alignment.TopStart).padding(18.dp).widthIn(max=480.dp).clip(RoundedCornerShape(16.dp))
            .background(homePanel(LocalTheme.current)).border(1.dp,Color(0xFFF87171),RoundedCornerShape(16.dp)).padding(10.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Column(Modifier.weight(1f)){
                Text(item.title,color=homeInk(LocalTheme.current),fontSize=12.sp,fontWeight=FontWeight.Bold)
                Text(item.detail,color=homeMuted(LocalTheme.current),fontSize=10.sp)
            }
            GlassButton("İncele",Icons.Rounded.OpenInNew){
                if(ui.store.mayManageLibrary()&&HayalSections.pageEnabled(ctx,item.route))ui.go(item.route)
            }
        }
    }
}
