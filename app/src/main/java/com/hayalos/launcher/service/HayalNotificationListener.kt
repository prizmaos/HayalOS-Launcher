package com.hayalos.launcher.service

import com.hayalos.launcher.AdvancedPrefs
import com.hayalos.launcher.HayalProfile
import com.hayalos.launcher.NotificationCenterPolicy
import com.hayalos.launcher.NotificationCategoryPolicy
import com.hayalos.launcher.NotificationCategoryStore
import com.hayalos.launcher.NotificationReadSyncPolicy
import com.hayalos.launcher.NotificationPrivacyPolicy
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.app.Notification
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import androidx.core.graphics.drawable.toBitmap
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Android TV / Google TV bildirim köprüsü.
 * Kullanıcı erişimi sistem ayarlarından açıkça verir; servis yalnızca görünen bildirimleri okur.
 */
class HayalNotificationListener : NotificationListenerService() {

    override fun onCreate() {
        super.onCreate()
        appContext = applicationContext
        restore(applicationContext)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        connected = true
        lastError = ""
        restore(applicationContext)
        runCatching {
            activeNotifications?.let { active ->
                val keys = active.map { it.key }.toSet()
                items.removeAll { it.cached && it.key !in keys }
                active.sortedBy { it.postTime }.forEach { add(it, announce = false) }
            }
        }.onFailure { lastError = it.message.orEmpty() }
        persist(applicationContext)
    }

    override fun onListenerDisconnected() {
        connected = false
        instance = null
        super.onListenerDisconnected()
        // Android TV üretici yazılımları servisi zaman zaman ayırabiliyor; kullanıcı izni
        // hâlâ açıksa sistemin tekrar bağlanmasını iste.
        if (Build.VERSION.SDK_INT >= 24) {
            runCatching { requestRebind(ComponentName(this, HayalNotificationListener::class.java)) }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn?.let { add(it) }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn?.let { item ->
            removeLiveNotice(item.key,item.postTime,applicationContext)
        }
    }

    private fun add(sbn: StatusBarNotification, announce: Boolean = true) {
        val notification = sbn.notification ?: return
        val extras = notification.extras ?: android.os.Bundle.EMPTY
        val title = (
            extras.getCharSequence(Notification.EXTRA_TITLE)
                ?: extras.getCharSequence(Notification.EXTRA_TITLE_BIG)
            )?.toString()?.trim().orEmpty()
        val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.map { it.toString().trim() }?.filter { it.isNotBlank() }?.joinToString(" • ").orEmpty()
        val body = (
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_SUB_TEXT)
            )?.toString()?.trim().orEmpty().ifBlank { lines }
        val mediaPlayback = notification.category == Notification.CATEGORY_TRANSPORT ||
            extras.containsKey("android.mediaSession")
        val appName = runCatching { applicationContext.packageManager.getApplicationLabel(applicationContext.packageManager.getApplicationInfo(sbn.packageName, 0)).toString() }.getOrDefault(sbn.packageName)
        val visibility=when(notification.visibility){
            Notification.VISIBILITY_PUBLIC->NotificationPrivacyPolicy.Visibility.PUBLIC
            Notification.VISIBILITY_PRIVATE->NotificationPrivacyPolicy.Visibility.PRIVATE
            Notification.VISIBILITY_SECRET->NotificationPrivacyPolicy.Visibility.SECRET
            else->NotificationPrivacyPolicy.Visibility.UNKNOWN
        }
        // Never retain raw secret-notification content even in the launcher memory snapshot.
        val displayTitle = if(visibility==NotificationPrivacyPolicy.Visibility.SECRET)"Bildirim içeriği gizli" else title.ifBlank { appName }
        val displayBody = if(visibility==NotificationPrivacyPolicy.Visibility.SECRET)"" else body.ifBlank { notification.tickerText?.toString().orEmpty() }

        @Suppress("DEPRECATION")
        val image = if(visibility==NotificationPrivacyPolicy.Visibility.SECRET)null else runCatching {
            val picture = extras.get(Notification.EXTRA_PICTURE) as? Bitmap
            val largeIcon = extras.get(Notification.EXTRA_LARGE_ICON) ?: extras.get(Notification.EXTRA_LARGE_ICON_BIG)
            val largeBitmap = when (largeIcon) {
                is Bitmap -> largeIcon
                is Icon -> largeIcon.loadDrawable(applicationContext)?.toBitmap(320, 180)
                else -> null
            }
            val source = picture ?: largeBitmap
            source?.let { bitmap ->
                val scale = minOf(1f, 480f / maxOf(bitmap.width, bitmap.height).toFloat())
                if (scale < 1f) Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1),
                    true
                ) else bitmap
            }
        }.getOrNull()
        val category=NotificationCategoryPolicy.classify(notification.category)
        val notice = Notice(sbn.key, displayTitle, displayBody, sbn.packageName, sbn.postTime, image, mediaPlayback,category=category,visibility=visibility)
        updateLiveNotice(notice,announce,applicationContext)
    }

    companion object {
        data class Notice(
            val key: String,
            val title: String,
            val body: String,
            val packageName: String,
            val time: Long,
            val image: Bitmap? = null,
            val isMediaPlayback: Boolean = false,
            val cached: Boolean = false,
            val category: NotificationCategoryPolicy.Group = NotificationCategoryPolicy.Group.OTHER,
            val visibility:NotificationPrivacyPolicy.Visibility=NotificationPrivacyPolicy.Visibility.UNKNOWN
        )

        private const val PREFS = "hayalos_notifications"
        private const val KEY_ITEMS = "active_items"
        private const val KEY_READ_KEYS = "read_keys"
        private const val KEY_MUTED_PACKAGES = "muted_packages"
        private const val KEY_CACHE_HOURS = "notification_cache_hours"
        private const val KEY_READ_SYNC_LOG = "read_state_sync_log_v1"
        private const val MAX_ITEMS = 60

        private val stateStore = com.hayalos.launcher.NotificationStateStore()
        private val readSyncLock = Any()
        private val readSyncEntries = linkedMapOf<String, NotificationReadSyncPolicy.Entry>()
        @Volatile private var stateLoaded = false
        val items = CopyOnWriteArrayList<Notice>()
        data class NoticeEvent(val id: Long, val notice: Notice)
        private val eventSequence = java.util.concurrent.atomic.AtomicLong(0)
        private val eventHistory = CopyOnWriteArrayList<NoticeEvent>()
        fun latestEventId(): Long = eventSequence.get()
        fun eventsAfter(id: Long): List<NoticeEvent> = if(owner())eventHistory.filter { it.id > id }.sortedBy { it.id }else emptyList()
        private fun recordReadSync(key: String, read: Boolean, timestamp: Long = System.currentTimeMillis()) {
            val hash = NotificationReadSyncPolicy.hashKey(key)
            if (hash.isEmpty() || timestamp <= 0L) return
            synchronized(readSyncLock) {
                readSyncEntries[hash] = NotificationReadSyncPolicy.Entry(hash, read, timestamp)
                val trimmed = NotificationReadSyncPolicy.merge(readSyncEntries.values, emptyList())
                readSyncEntries.clear()
                trimmed.forEach { readSyncEntries[it.keyHash] = it }
            }
        }
        private fun owner(context:Context?=appContext):Boolean=context!=null&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN
        fun isRead(key: String): Boolean = owner()&&stateStore.isRead(key)
        @Synchronized fun markRead(key: String) {
            if(!owner()||items.none{it.key==key})return
            if (stateStore.markRead(key)) {
                recordReadSync(key, true)
                persistState()
            }
        }
        @Synchronized fun markUnread(key: String) {
            if(!owner())return
            if (items.any { it.key == key } && stateStore.markUnread(key)) {
                recordReadSync(key, false)
                persistState()
            }
        }
        @Synchronized fun markReadKeys(keys: Collection<String>) {
            if(!owner())return
            val currentKeys = items.map { it.key }.toSet()
            val matched = keys.filter { it in currentKeys }
            if (stateStore.markAllRead(matched)) {
                val now = System.currentTimeMillis()
                matched.forEach { recordReadSync(it, true, now) }
                persistState()
            }
        }
        fun markAllRead() = markReadKeys(items.map { it.key })

        /** Privacy-safe NB07 snapshot containing only SHA-256 key hashes, read flags, and timestamps. */
        fun exportReadStateSyncSnapshot(context: Context): String? {
            if (AdvancedPrefs.get(context).profile != HayalProfile.MAIN) return null
            ensureStateLoaded(context.applicationContext)
            val snapshot = synchronized(readSyncLock) { readSyncEntries.values.toList() }
            return NotificationReadSyncPolicy.encode(snapshot)
        }

        /** Deterministically merges remote hashed read-states without mutating Android OS notifications. */
        @Synchronized fun mergeRemoteReadState(context: Context, payload: String): Int {
            if (AdvancedPrefs.get(context).profile != HayalProfile.MAIN) return 0
            ensureStateLoaded(context.applicationContext)
            val remote = NotificationReadSyncPolicy.decode(payload) ?: return 0
            if (remote.isEmpty()) return 0
            val merged = synchronized(readSyncLock) {
                val result = NotificationReadSyncPolicy.merge(readSyncEntries.values, remote)
                readSyncEntries.clear()
                result.forEach { readSyncEntries[it.keyHash] = it }
                result
            }
            val activeKeys = items.map { it.key }
            val nextRead = NotificationReadSyncPolicy.applyToReadKeys(activeKeys, stateStore.readSnapshot(), merged)
            var changed = 0
            activeKeys.forEach { key ->
                val targetRead = key in nextRead
                if (targetRead && stateStore.markRead(key)) changed++
                else if (!targetRead && stateStore.markUnread(key)) changed++
            }
            persistState(context.applicationContext)
            return changed
        }
        /** Recheck current notice identity each time it may be shown or opened.
         * The explicit local test can work even when notification-listener access is off.
         */
        private fun ownerHasAccess(context: Context): Boolean =
            AdvancedPrefs.get(context).profile == HayalProfile.MAIN && connected && accessAllowed(context)

        fun visibleItems(context: Context): List<Notice> {
            if(!owner(context))return emptyList()
            val available=ownerHasAccess(context)
            val rows=items.filter { !it.cached && (available || (it.packageName==context.packageName && it.key.startsWith("hayalos-test:"))) }
            return if(owner(context))rows else emptyList()
        }

        fun notificationCacheHours(context: Context): Int =
            NotificationCenterPolicy.cacheHours(context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getInt(KEY_CACHE_HOURS,0))

        fun changeNotificationCacheHours(context: Context, hours: Int): Boolean {
            if (AdvancedPrefs.get(context).profile != HayalProfile.MAIN || hours != NotificationCenterPolicy.cacheHours(hours)) return false
            if (!context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit().putInt(KEY_CACHE_HOURS,hours).commit())return false
            persist(context)
            return true
        }

        fun isHeadsUpCurrent(context: Context, notice: Notice): Boolean {
            if(!owner(context))return false
            val isLocalTest = notice.packageName == context.packageName && notice.key.startsWith("hayalos-test:")
            if (!isLocalTest && !ownerHasAccess(context)) return false
            val mutedCategories=NotificationCategoryStore.muted(context)
            val presentation=NotificationCategoryStore.presentation(context)
            return NotificationPrivacyPolicy.headsUpAllowed(true,notice.visibility,presentation.mode(notice.category))&&!notice.cached && !notice.isMediaPlayback && notice.category !in mutedCategories && !stateStore.isMuted(notice.packageName) &&
                !stateStore.isRead(notice.key) && items.any { it == notice }
        }
        internal fun headsUpCandidates(context: Context): List<Notice> {
            if(!owner(context))return emptyList()
            val hasListenerAccess = ownerHasAccess(context)
            val mutedCategories=NotificationCategoryStore.muted(context)
            val presentation=NotificationCategoryStore.presentation(context)
            return items.filter { notice ->
                NotificationPrivacyPolicy.headsUpAllowed(true,notice.visibility,presentation.mode(notice.category))&&!notice.cached && (hasListenerAccess || (notice.packageName == context.packageName && notice.key.startsWith("hayalos-test:"))) &&
                    !notice.isMediaPlayback && notice.category !in mutedCategories && !stateStore.isMuted(notice.packageName) && !stateStore.isRead(notice.key)
            }
        }
        fun unreadCount(): Int = stateStore.unreadCount(appContext?.let(::visibleItems).orEmpty().map { it.key })
        /** Deliberately return counts only; never serialize a Notice or event history to HayCast. */
        internal fun phoneSummary(context: Context): Pair<Int, Int>? {
            if (!ownerHasAccess(context)) return null
            val counts = phoneSummaryCounts(visibleItems(context), stateStore)
            return if (ownerHasAccess(context)) counts else null
        }
        /** Only live, unmuted current notices; identify in process and never serialize Notice. */
        @Synchronized internal fun phoneReadRows(context:Context):List<Pair<Notice,Boolean>>? {
            if(!ownerHasAccess(context))return null
            ensureStateLoaded(context.applicationContext)
            val active=runCatching{instance?.activeNotifications?.associateBy{it.key}}.getOrNull()?:return null
            val rows=items.filter{notice-> notice.visibility!=NotificationPrivacyPolicy.Visibility.SECRET&&!notice.cached&&!notice.isMediaPlayback&&!stateStore.isMuted(notice.packageName)&&
                active[notice.key]?.let{it.packageName==notice.packageName&&it.postTime==notice.time}==true
            }.distinctBy{it.key}.take(MAX_ITEMS).map{it to stateStore.isRead(it.key)}
            return rows.takeIf{ownerHasAccess(context)}
        }
        /** Compare the exact current row and prior read state before a single explicit local change. */
        @Synchronized internal fun applyPhoneRead(context:Context,notice:Notice,before:Boolean,next:Boolean,authorized:()->Boolean):Boolean {
            if(!authorized()||!ownerHasAccess(context)||before==next)return false
            if(items.none{it===notice}||notice.visibility==NotificationPrivacyPolicy.Visibility.SECRET||notice.cached||notice.isMediaPlayback||stateStore.isMuted(notice.packageName))return false
            if(stateStore.isRead(notice.key)!=before)return false
            if(currentNotification(notice.key,notice.packageName)?.postTime!=notice.time||!ownerHasAccess(context)||!authorized())return false
            if(next)markRead(notice.key) else markUnread(notice.key)
            return stateStore.isRead(notice.key)==next
        }
        internal fun phoneSummaryCounts(
            notices: List<Notice>,
            states: com.hayalos.launcher.NotificationStateStore
        ): Pair<Int, Int> {
            val visibleKeys = notices.asSequence()
                .filter { it.visibility!=NotificationPrivacyPolicy.Visibility.SECRET&&!it.cached && !it.isMediaPlayback && !states.isMuted(it.packageName) }
                .map { it.key }.filter { it.isNotBlank() }.distinct().take(MAX_ITEMS).toList()
            return visibleKeys.size to states.unreadCount(visibleKeys)
        }
        fun isMuted(pkg: String): Boolean = stateStore.isMuted(pkg)
        fun toggleMute(pkg: String): Boolean {
            val context=appContext ?: return false
            if(AdvancedPrefs.get(context).profile!=HayalProfile.MAIN)return stateStore.isMuted(pkg)
            val muted = stateStore.toggleMute(pkg)
            persistState()
            return muted
        }
        @Synchronized private fun publishEvent(notice: Notice) {
            eventHistory.add(NoticeEvent(eventSequence.incrementAndGet(), notice))
            while (eventHistory.size > MAX_ITEMS) eventHistory.removeAt(0)
        }
        @Synchronized private fun removeLiveNotice(key:String,postTime:Long,context:Context){
            val current=items.firstOrNull{it.key==key}
            if(current!=null&&current.time!=postTime)return
            items.removeAll{it.key==key};stateStore.removeKey(key);persist(context)
        }
        @Synchronized private fun updateLiveNotice(notice:Notice,announce:Boolean,context:Context){
            // A phone capability can never see a new snapshot with the previous event’s read flag.
            val previous=items.firstOrNull{it.key==notice.key}
            val changed=previous==null||previous.time!=notice.time||(!previous.cached&&
                (previous.title!=notice.title||previous.body!=notice.body||previous.category!=notice.category||previous.visibility!=notice.visibility))
            storeNotice(notice)
            if(changed)stateStore.removeKey(notice.key)
            if(announce&&changed&&!notice.isMediaPlayback&&!stateStore.isMuted(notice.packageName))publishEvent(notice)
            persist(context)
        }
        @Synchronized private fun storeNotice(notice: Notice) {
            items.removeAll { it.key == notice.key }
            items.add(0, notice)
            while (items.size > MAX_ITEMS) items.removeAt(items.lastIndex)
        }
        fun testInApp(context: Context) {
            if(!owner(context))return
            appContext = context.applicationContext
            ensureStateLoaded(appContext)
            val now = System.currentTimeMillis()
            val notice = Notice("hayalos-test:$now", "HayalOS bildirim testi", "Uygulama içi bildirim sistemi çalışıyor.", context.packageName, now,visibility=NotificationPrivacyPolicy.Visibility.PUBLIC)
            storeNotice(notice)
            if (!stateStore.isMuted(context.packageName)) publishEvent(notice)
            persist()
        }
        fun accessAllowed(context: Context): Boolean = runCatching {
            val component = ComponentName(context, HayalNotificationListener::class.java)
            if (Build.VERSION.SDK_INT >= 27) (context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager).isNotificationListenerAccessGranted(component)
            else Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty().split(':').any { ComponentName.unflattenFromString(it) == component }
        }.getOrDefault(false)
        @Volatile var instance: HayalNotificationListener? = null
            private set
        @Volatile var connected: Boolean = false
            private set
        @Volatile var lastError: String = ""
            private set
        @Volatile private var appContext: Context? = null
        @Volatile private var lastRebindAttempt = -30_000L

        /** Kullanıcı erişimi daha önce açtıysa TV/Mi Box üretici yazılımı servisi ayırdığında yeniden bağlanmayı ister. */
        @Synchronized fun rebindIfAllowed(context: Context) {
            if (Build.VERSION.SDK_INT < 24 || connected || !accessAllowed(context)) return
            val now = android.os.SystemClock.elapsedRealtime()
            if (now - lastRebindAttempt < 15_000L) return
            lastRebindAttempt = now
            val component = ComponentName(context, HayalNotificationListener::class.java)
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ).orEmpty().split(':').any { ComponentName.unflattenFromString(it) == component }
            if (enabled || accessAllowed(context)) runCatching { NotificationListenerService.requestRebind(component) }
        }

        @Synchronized private fun ensureStateLoaded(context: Context?) {
            if (stateLoaded) return
            val safeContext = context?.applicationContext ?: return
            runCatching {
                val prefs = safeContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                val savedRead = prefs.getStringSet(KEY_READ_KEYS, emptySet()).orEmpty().toSet()
                val savedMuted = prefs.getStringSet(KEY_MUTED_PACKAGES, emptySet()).orEmpty().toSet()
                val savedSync = NotificationReadSyncPolicy.decode(prefs.getString(KEY_READ_SYNC_LOG, "").orEmpty()).orEmpty()
                synchronized(readSyncLock) {
                    readSyncEntries.clear()
                    savedSync.forEach { readSyncEntries[it.keyHash] = it }
                }
                if(notificationCacheHours(safeContext)>0 && accessAllowed(safeContext))stateStore.markAllRead(savedRead)
                savedMuted.forEach { pkg -> if (!stateStore.isMuted(pkg)) stateStore.toggleMute(pkg) }
                stateLoaded = true
            }.onFailure { lastError = it.message.orEmpty() }
        }

        private fun persistState(context: Context? = appContext) = persist(context)

        @Synchronized fun restore(context: Context) {
            appContext = context.applicationContext
            ensureStateLoaded(appContext)
            val hours=notificationCacheHours(context)
            val prefs=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE)
            // Notification text is never restored from disk. Legacy payloads are scrubbed.
            if (items.isEmpty() && hours>0 && accessAllowed(context)) runCatching {
                val json = JSONArray(prefs.getString(KEY_ITEMS,"[]") ?: "[]")
                val now=System.currentTimeMillis()
                for (i in 0 until minOf(json.length(),MAX_ITEMS)) {
                    val o=json.optJSONObject(i) ?: continue
                    val key=o.optString("key")
                    val pkg=o.optString("package")
                    val time=o.optLong("time")
                    if(key.isNotBlank() && pkg.isNotBlank() && NotificationCenterPolicy.inTimeWindow(time,now,hours.toLong()))
                        items.add(Notice(key,"","",pkg,time,null,o.optBoolean("mediaPlayback",false),cached=true))
                }
                stateStore.prune(items.map{it.key}.toSet())
            }.onFailure { lastError = it.message.orEmpty() }
            persist(context)
        }

        @Synchronized private fun persist(context: Context? = appContext) {
            val safeContext = context?.applicationContext ?: return
            runCatching {
                stateStore.prune(items.map { it.key }.toSet())
                val hours=notificationCacheHours(safeContext)
                val eligible=if(hours>0 && accessAllowed(safeContext)) items.take(MAX_ITEMS).filter {
                    NotificationCenterPolicy.inTimeWindow(it.time,System.currentTimeMillis(),hours.toLong())
                } else emptyList()
                val json=JSONArray()
                eligible.forEach { notice ->
                    json.put(JSONObject().put("key",notice.key).put("package",notice.packageName)
                        .put("time",notice.time).put("mediaPlayback",notice.isMediaPlayback))
                }
                val keys=eligible.map{it.key}.toSet()
                val syncLog = synchronized(readSyncLock) { NotificationReadSyncPolicy.encode(readSyncEntries.values) }
                safeContext.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit()
                    .putString(KEY_ITEMS,json.toString())
                    .putStringSet(KEY_READ_KEYS,HashSet(stateStore.readSnapshot().filter{it in keys}))
                    .putStringSet(KEY_MUTED_PACKAGES,HashSet(stateStore.mutedSnapshot()))
                    .putString(KEY_READ_SYNC_LOG,syncLog)
                    .apply()
            }.onFailure { lastError=it.message.orEmpty() }
        }

        /** Bildirim kartının kendi açma eylemini çalıştırır; saklanan eski kartlarda false döner. */
        fun openNotification(key: String): Boolean {
            val service = instance ?: return false
            if(!ownerHasAccess(service)) return false
            return runCatching {
                val active = service.activeNotifications?.firstOrNull { it.key == key } ?: return false
                val pendingIntent = active.notification.contentIntent ?: return false
                if(!ownerHasAccess(service))return false
                pendingIntent.send()
                markRead(key)
                true
            }.getOrDefault(false)
        }

        /** Only explicit, current notification actions; never fabricate a reply or reaction. */
        data class FeedAction(val index: Int, val title: String, val reply: Boolean)
        private fun currentNotification(key: String, pkg: String): StatusBarNotification? =
            runCatching { instance?.activeNotifications?.firstOrNull { it.key == key && it.packageName == pkg } }.getOrNull()

        /** Messaging sources are opt-in and limited to currently active notifications.
         * Do not restore dismissed messages from the general notification history. */
        fun activeFeedMessages(context: Context, packages: Set<String>): List<Notice> {
            if (packages.isEmpty() || !ownerHasAccess(context)) return emptyList()
            return runCatching {
                val active = instance?.activeNotifications.orEmpty().filter { sbn ->
                    sbn.packageName in packages &&
                        (sbn.notification.category == Notification.CATEGORY_MESSAGE ||
                            sbn.notification.actions.orEmpty().any { action -> action.remoteInputs.orEmpty().any { it.allowFreeFormInput } }) &&
                        (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY) == 0
                }.associateBy { it.key }
                items.filter { notice -> active[notice.key]?.let { it.packageName == notice.packageName && it.postTime == notice.time } == true && notice.visibility!=NotificationPrivacyPolicy.Visibility.SECRET&&!notice.isMediaPlayback }
            }.getOrDefault(emptyList())
        }

        fun feedActions(context: Context, key: String, pkg: String, timestamp: Long): List<FeedAction> {
            if (!ownerHasAccess(context)) return emptyList()
            val notification = currentNotification(key, pkg)?.takeIf { it.postTime == timestamp }?.notification ?: return emptyList()
            if(notification.visibility==Notification.VISIBILITY_SECRET)return emptyList()
            return notification.actions.orEmpty().mapIndexedNotNull { index, action ->
                if (action.actionIntent == null) return@mapIndexedNotNull null
                val inputs = action.remoteInputs.orEmpty()
                if (inputs.isNotEmpty() && (inputs.size != 1 || !inputs[0].allowFreeFormInput)) return@mapIndexedNotNull null
                // Expose only direct text reply and reactions expressly supplied by the source.
                val semantic = if (Build.VERSION.SDK_INT >= 28) action.semanticAction else 0
                if (inputs.isEmpty() && semantic !in setOf(Notification.Action.SEMANTIC_ACTION_THUMBS_UP, Notification.Action.SEMANTIC_ACTION_THUMBS_DOWN)) return@mapIndexedNotNull null
                FeedAction(index, action.title?.toString().orEmpty().ifBlank { if (inputs.isNotEmpty()) "Yanıtla" else "Tepki ver" }, inputs.isNotEmpty())
            }
        }

        fun sendFeedAction(context: Context, key: String, pkg: String, timestamp: Long, chosen: FeedAction, message: String): Boolean = runCatching {
            if (!feedActions(context, key, pkg, timestamp).contains(chosen)) return false
            val notification = currentNotification(key, pkg)?.takeIf { it.postTime == timestamp }?.notification ?: return false
            val action = notification.actions?.getOrNull(chosen.index) ?: return false
            val pending = action.actionIntent ?: return false
            if (pending.creatorPackage != pkg || !ownerHasAccess(context)) return false
            if (chosen.reply) {
                val inputs = action.remoteInputs ?: return false
                val input = inputs.singleOrNull()?.takeIf { it.allowFreeFormInput } ?: return false
                val body = message.trim().take(4000)
                if (body.isBlank()) return false
                val intent = android.content.Intent()
                val results = android.os.Bundle().apply { putCharSequence(input.resultKey, body) }
                android.app.RemoteInput.addResultsToIntent(inputs, intent, results)
                if(!ownerHasAccess(context))return false
                pending.send(context, 0, intent)
            } else pending.send()
            true
        }.getOrDefault(false)

        /** Tek bildirimi HayalOS geçmişinden ve izin varsa Android bildirim çekmecesinden kaldırır. */
        fun dismiss(key: String): Boolean {
            val context=appContext ?: return false
            if(visibleItems(context).none{it.key==key})return false
            val existed = items.any { it.key == key }
            if(!owner(context))return false
            instance?.let { service -> runCatching { if(ownerHasAccess(service))service.cancelNotification(key) } }
            items.removeAll { it.key == key }
            stateStore.removeKey(key)
            persist()
            return existed
        }

        /** HayalOS listesini temizler; Android'in sistem bildirimlerini topluca silmez. */
        fun clearAll() {
            val context=appContext ?: return
            if(AdvancedPrefs.get(context).profile!=HayalProfile.MAIN)return
            items.clear()
            stateStore.clearReadKeys()
            synchronized(readSyncLock) { readSyncEntries.clear() }
            persist()
        }
    }
}
