package com.hayalos.launcher

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.hayalos.launcher.service.HayalRemoteAccessibilityService
import com.hayalos.launcher.service.HayalNotificationListener
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.Inet4Address
import java.net.NetworkInterface
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.Collections
import java.util.UUID
import java.util.Locale
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Short-lived, token-protected phone remote on the local network.
 * The server is started only after the user explicitly opens the pairing dialog.
 */
internal data class HayCastLocalMediaRequest(val url:String,val deviceId:String,val createdAt:Long)

internal data class HayCastRemoteItem(val sourceId: String, val id: String, val title: String, val kind: String, val group: String)
internal data class HayCastPairingRequest(val id: String, val deviceName: String, val isRelay: Boolean = false)
internal data class HayCastPairedDevice(val id: String, val deviceName: String, val scopes: Set<String>, val connectedAt: Long, val isRelay: Boolean, val guestMinutes: Int = 0, val expiresAt: Long? = null)

internal object HayTvPhoneRemote {
    private val mutableCommands = MutableSharedFlow<String>(extraBufferCapacity = 32)
    val commands = mutableCommands.asSharedFlow()
    private val mutablePlayerCommands = MutableSharedFlow<String>(extraBufferCapacity = 32)
    val playerCommands = mutablePlayerCommands.asSharedFlow()
    internal fun forwardPlayerCommand(action: String): Boolean =
        mutablePlayerCommands.subscriptionCount.value > 0 && mutablePlayerCommands.tryEmit(action)
    private val mutableAppLaunchRequests = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val appLaunchRequests = mutableAppLaunchRequests.asSharedFlow()
    private val mutableCastRequests = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val castRequests = mutableCastRequests.asSharedFlow()
    private val mutableLocalMediaRequests = MutableSharedFlow<HayCastLocalMediaRequest>(extraBufferCapacity = 1)
    val localMediaRequests = mutableLocalMediaRequests.asSharedFlow()

    fun localMediaRequestAllowed(context:Context, request:HayCastLocalMediaRequest):Boolean {
        val device=deviceSessions[request.deviceId] ?: return false
        return localMediaDeviceAllowed(context,device) &&
            android.os.SystemClock.elapsedRealtime()-request.createdAt in 0L..60_000L &&
            HayCastLocalMediaLinkPolicy.approvedLink(request.url,serverHostAddress)==request.url
    }

    internal fun localFolderTransferAllowed(context:Context,deviceId:String):Boolean =
        deviceSessions[deviceId]?.let{localMediaDeviceAllowed(context,it)}==true

    private fun localMediaDeviceAllowed(context:Context,device:BrowserDeviceSession):Boolean =
        layoutOwnerMode && server != null && deviceSessions[device.id]===device &&
        AdvancedPrefs.get(context).profile==HayalProfile.MAIN && HayalSections.enabled(context,"cast") &&
        HayalSections.enabled(context,"player") && device.approved && !device.isRelay &&
        device.guestMinutes==0 && device.guestActive() && SCOPE_MEDIA in device.scopes &&
        System.currentTimeMillis()-device.createdAt in 0L..(24L*60*60*1000)
    private val mutableTextRequests = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val textRequests = mutableTextRequests.asSharedFlow()
    private val mutableContentRequests = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val contentRequests = mutableContentRequests.asSharedFlow()
    private val mutableScreenCaptureRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val screenCaptureRequests = mutableScreenCaptureRequests.asSharedFlow()
    private val mutablePairingRequests = MutableSharedFlow<HayCastPairingRequest>(extraBufferCapacity = 8)
    private val mutableRelaySignals = MutableSharedFlow<JSONObject>(extraBufferCapacity = 128)
    val relaySignals = mutableRelaySignals.asSharedFlow()

    fun publishRelaySignal(message: JSONObject) {
        val phoneHash = message.optString("phoneHash")
        val kind = message.optString("kind")
        val signal = message.optJSONObject("signal") ?: return
        if (!phoneHash.matches(Regex("[a-f0-9]{64}")) || kind !in setOf("offer", "answer", "ice")) return
        mutableRelaySignals.tryEmit(JSONObject().put("phoneHash", phoneHash).put("kind", kind).put("signal", signal))
    }
    val pairingRequests = mutablePairingRequests.asSharedFlow()
    private val mutableTapRequests = MutableSharedFlow<String>(extraBufferCapacity = 8)
    private val mutablePowerRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 2)
    val tapRequests = mutableTapRequests.asSharedFlow()
    val powerRequests = mutablePowerRequests.asSharedFlow()
    private val mutableSwipeRequests = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val swipeRequests = mutableSwipeRequests.asSharedFlow()
    @Volatile private var screenSnapshot: ByteArray? = null
    @Volatile private var screenCaptureLatch: CountDownLatch? = null
    @Volatile private var screenError: String = ""
    @Volatile private var contentCatalog: List<HayCastRemoteItem> = emptyList()
    private const val CONTENT_PREFS = "haycast_remote_content_catalog"
    private const val CONTENT_KEY = "items_v1"
    @Volatile private var transferStore: HayCastFileTransferStore? = null

    @Volatile private var server: NanoHTTPD? = null
    @Volatile private var serverHostAddress: String = ""
    @Volatile private var activeConnectionUrl: String = ""
    @Volatile private var relayStartGeneration: Long = 0L
    @Volatile private var relayEnabled: Boolean = false
    @Volatile private var relayStatusText: String = "İnternet rölesi başlatılmadı."
    @Volatile private var accessToken: String = ""
    @Volatile private var sessionExpiresAt: Long = 0L
    @Volatile private var invitation:HayCastInvitationPolicy.Window?=null
    @Volatile private var pairingPin: String = ""
    @Volatile private var pinFailures = 0
    fun currentPairingRemainingSeconds():Long=HayCastInvitationPolicy.remainingSeconds(invitation,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime())
    fun currentPairingPin(): String = if(currentPairingRemainingSeconds()>0&&pinFailures<8)pairingPin else ""
    private fun invitationActive()=currentPairingRemainingSeconds()>0
    private fun invitationHash(value:String):String=MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it.toInt() and 255)}
    private fun prepareInvitation(token:String){
        val w=HayCastInvitationPolicy.create(token,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),SESSION_TTL_MS)?:error("Eşleştirme süresi oluşturulamadı.")
        invitation=w;sessionExpiresAt=w.expiresWall
        pairingPin=SecureRandom().nextInt(100_000_000).toString().padStart(8,'0')
        pinFailures=0
    }
    @Synchronized
    fun renewLocalInvitation(context:Context):String{
        require(HayalSections.enabled(context,"cast")&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN){"Ana profil ve HayCast izni gerekli."}
        val port=server?.listeningPort?.takeIf{it>0}?:error("Önce HayCast bağlantısını başlatın.")
        require(serverHostAddress.isNotBlank()&&accessToken.isNotBlank()){"HayCast bağlantısı hazır değil."}
        // Approved local devices and every relay session stay attached. Only old
        // unapproved LAN invitations are invalidated before the new one is minted.
        deviceSessions.values.filter{!it.isRelay&&!it.approved}.forEach{if(deviceSessions.remove(it.id,it))it.closeLive()}
        val fresh=ByteArray(24).also{SecureRandom().nextBytes(it)}.joinToString(""){"%02x".format(it.toInt() and 255)}
        prepareInvitation(fresh)
        activeConnectionUrl="http://$serverHostAddress:$port/pair#token=$fresh"
        return activeConnectionUrl
    }
    private data class BrowserDeviceSession(val id: String, val deviceName: String, val cookie: String, val createdAt: Long, val isRelay: Boolean = false, val localBootstrapHash:String?=null, @field:Volatile var approved: Boolean = false, @field:Volatile var scopes: Set<String> = emptySet(), @field:Volatile var relayTokenHash: String? = null, @field:Volatile var processing: Boolean = false, var lastRemoteCommandAt: Long = -1000L, @field:Volatile var guestMinutes: Int = 0, @field:Volatile var guestWindow: HayCastGuestPolicy.Window? = null, @field:Volatile var relayExpiresAt: Long? = null) {
        fun guestActive(wall: Long = System.currentTimeMillis()): Boolean =
            guestMinutes == 0 || (guestMinutes in HayCastGuestPolicy.allowedMinutes && scopes == setOf(SCOPE_REMOTE) &&
                if (isRelay) relayExpiresAt?.let { it > wall } == true
                else HayCastGuestPolicy.remainingMillis(guestWindow, wall, android.os.SystemClock.elapsedRealtime()) > 0L)

        fun sessionExpiry(wall: Long = System.currentTimeMillis()): Long? =
            if (isRelay) relayExpiresAt
            else if (guestMinutes == 0) createdAt + 24L * 60 * 60 * 1000
            else wall + HayCastGuestPolicy.remainingMillis(guestWindow, wall, android.os.SystemClock.elapsedRealtime())

        // Independent from the authentication cookie. Never forward local SDP to the relay.
        val liveId by lazy { "10ca1000" + java.util.UUID.randomUUID().toString().replace("-", "") +
            java.util.UUID.randomUUID().toString().replace("-", "").take(24) }
        val signals = java.util.concurrent.ArrayBlockingQueue<JSONObject>(128)
        val notificationReadLease=NotificationPhoneLease<HayalNotificationListener.Companion.Notice>()
        @Volatile var layoutGrant:HayCastLayoutGrant?=null
        @Volatile var mediaResumeGrant:MediaResumeGrant?=null
        @Volatile var watchQueueGrant:HayCastWatchGrant?=null
        @Volatile var pointerGrant:HayCastPointerPolicy.State?=null
        @Volatile var bookControlGrant:Any?=null
        fun closeLive() {
            notificationReadLease.clear()
            revokeLayoutGrant(this)
            mediaResumeGrant=null
            revokeWatchQueueGrant(this)
            revokePointerGrant(this)
            revokeBookControlGrant(this)
            if (isRelay) return
            signals.clear()
            publishRelaySignal(JSONObject().put("phoneHash", liveId).put("kind", "ice")
                .put("signal", JSONObject().put("type", "viewer_disconnected")))
        }
    }

    fun localLive(id: String) = id.startsWith("10ca1000")

    fun sendLocal(id: String, kind: String, signal: JSONObject): Boolean {
        val device = deviceSessions.values.firstOrNull {
            !it.isRelay && it.approved && it.guestActive() && SCOPE_SCREEN in it.scopes && it.liveId == id &&
                System.currentTimeMillis()-it.createdAt in 0L..(24L*60*60*1000)
        } ?: return false
        return device.signals.offer(JSONObject().put("kind", kind).put("signal", signal))
    }
    private val deviceSessions = java.util.concurrent.ConcurrentHashMap<String, BrowserDeviceSession>()
    private val layoutQueue by lazy { HayCastLayoutProposalQueue(
        {android.os.SystemClock.elapsedRealtime()},{java.util.UUID.randomUUID().toString()},
        Themes.map{it.id}.toSet(),UnifiedHomeSections.defaultShelfOrder.toSet()) }
    @Volatile private var layoutOwnerMode=false
    private data class MediaResumeLease(val id:String,val digest:String,val revision:String,val issuedAt:Long)
    private class MediaResumeGrant { @Volatile var lease:MediaResumeLease?=null }
    private const val MEDIA_RESUME_LEASE_MS=120_000L
    @Synchronized private fun revokePointerGrant(device:BrowserDeviceSession){
        device.pointerGrant?.let{grant->grant.clear();HayalRemoteAccessibilityService.hideHayCastPointer(grant)}
        device.pointerGrant=null
    }
    private fun revokeBookControlGrant(device:BrowserDeviceSession){
        device.bookControlGrant=null
        HayCastBookControl.revoke(device)
    }
    @Synchronized fun setPointerOverlayEnabled(context:Context,enabled:Boolean):Boolean{
        if(!layoutOwnerMode||AdvancedPrefs.get(context).profile!=HayalProfile.MAIN||!HayalSections.enabled(context,"cast"))return false
        val changed=HayCastPointerPrefs.set(context,enabled)
        if(!enabled){deviceSessions.values.forEach(::revokePointerGrant);HayalRemoteAccessibilityService.hideHayCastPointer()}
        return changed
    }
    private val watchQueue by lazy{HayCastWatchQueue({android.os.SystemClock.elapsedRealtime()},{java.util.UUID.randomUUID().toString()})}
    internal data class WatchOwnerRow(val item:HayCastWatchQueue.OwnerRow,val deviceName:String)
    @Synchronized private fun revokeWatchQueueGrant(device:BrowserDeviceSession){
        device.watchQueueGrant?.let{watchQueue.revoke(it)};device.watchQueueGrant=null
    }
    @Synchronized fun watchOwnerAllowed(context:Context):Boolean =
        layoutOwnerMode&&server!=null&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&HayalSections.enabled(context,"cast")&&HayalSections.enabled(context,"player")
    private fun currentWatchGrant(device:BrowserDeviceSession,grant:HayCastWatchGrant,context:Context):Boolean =
        watchOwnerAllowed(context)&&deviceSessions[device.id]===device&&device.watchQueueGrant===grant&&device.approved&&
            device.guestMinutes==0&&SCOPE_MEDIA in device.scopes&&
            (if(device.isRelay)device.relayExpiresAt?.let{it>System.currentTimeMillis()}==true
            else isLocalCookieValid(true,device.createdAt,sessionExpiresAt,System.currentTimeMillis()))
    private fun authorizedWatchGrant(grant:HayCastWatchGrant,context:Context)=deviceSessions.values.any{currentWatchGrant(it,grant,context)}
    @Synchronized fun pendingWatchQueue(context:Context):List<WatchOwnerRow> =
        watchQueue.ownerPending({watchOwnerAllowed(context)},{authorizedWatchGrant(it,context)}).mapNotNull{row->
            deviceSessions.values.firstOrNull{currentWatchGrant(it,row.grant,context)}?.let{device->WatchOwnerRow(row,device.deviceName.filterNot{it.isISOControl()}.take(80))}
        }
    @Synchronized fun moveWatchProposal(context:Context,id:String,by:Int)=watchQueue.move(id,by,{watchOwnerAllowed(context)},{authorizedWatchGrant(it,context)})
    @Synchronized fun rejectWatchProposal(context:Context,id:String)=watchQueue.reject(id,{watchOwnerAllowed(context)},{authorizedWatchGrant(it,context)})
    /** Only physical TV review uses this existing cast-confirmation event path.
     * Queued URLs are never resolved or fetched on proposal arrival. */
    @Synchronized fun selectWatchProposal(context:Context,id:String)=watchQueue.select(id,{watchOwnerAllowed(context)},{authorizedWatchGrant(it,context)}){url->
        mutableCastRequests.subscriptionCount.value>0&&mutableCastRequests.tryEmit(url)
    }

    /** Launcher composition publishes its separate legacy guest guard. Leaving
     * the owner session destroys all existing layout grants, even if the
     * normal paired kumanda remains connected. */
    @Synchronized fun updateLayoutOwnerMode(allowed:Boolean){
        if(layoutOwnerMode==allowed)return
        layoutOwnerMode=allowed
        if(!allowed){
            publicFocus=null
            deviceSessions.values.forEach{device->
                revokeLayoutGrant(device)
                device.mediaResumeGrant=null
                revokeWatchQueueGrant(device)
                revokePointerGrant(device)
                revokeBookControlGrant(device)
                device.scopes=device.scopes-setOf(SCOPE_LAYOUT_PROPOSAL,SCOPE_MEDIA_RESUME,SCOPE_BOOK_CONTROL)
            }
            layoutQueue.clear()
            watchQueue.clear()
            HayalRemoteAccessibilityService.hideHayCastPointer()
        }
    }
    @Synchronized fun layoutOwnerAllowed(context:Context):Boolean =
        layoutOwnerMode&&server!=null&&HayCastLayoutProposalAdapter.ownerAllowed(context)
    @Synchronized private fun revokeLayoutGrant(device:BrowserDeviceSession){
        device.layoutGrant?.let{layoutQueue.revoke(it)};device.layoutGrant=null
    }
    private fun layoutGrantCurrent(device:BrowserDeviceSession,grant:HayCastLayoutGrant,context:Context):Boolean=
        layoutOwnerAllowed(context)&&deviceSessions[device.id]===device&&device.layoutGrant===grant&&device.approved&&
            !device.isRelay&&device.guestMinutes==0&&SCOPE_LAYOUT_PROPOSAL in device.scopes&&
            isLocalCookieValid(true,device.createdAt,sessionExpiresAt,System.currentTimeMillis())
    private fun layoutGrantAuthorized(grant:HayCastLayoutGrant,context:Context):Boolean=
        deviceSessions.values.any{layoutGrantCurrent(it,grant,context)}
    @Synchronized fun pendingLayoutProposals(context:Context):List<HayCastLayoutProposalQueue.Pending> =
        layoutQueue.ownerPending({layoutOwnerAllowed(context)},{layoutGrantAuthorized(it,context)})
    @Synchronized fun previewLayoutProposal(context:Context,id:String):HayCastLayoutProposalQueue.Preview? =
        layoutQueue.preview(id,{layoutOwnerAllowed(context)},{layoutGrantAuthorized(it,context)},{HayCastLayoutProposalAdapter.snapshot(context)})
    @Synchronized fun rejectLayoutProposal(context:Context,id:String):Boolean =
        layoutQueue.reject(id,{layoutOwnerAllowed(context)},{layoutGrantAuthorized(it,context)})
    @Synchronized fun confirmLayoutProposal(context:Context,preview:HayCastLayoutProposalQueue.Preview):HayCastLayoutProposalQueue.Status =
        layoutQueue.confirm(preview,{layoutOwnerAllowed(context)},{layoutGrantAuthorized(it,context)},
            {HayCastLayoutProposalAdapter.snapshot(context)},{review,stillAuthorized->HayCastLayoutProposalAdapter.apply(context,review,stillAuthorized)})
    @Volatile private var lastCommandAt: Long = 0L
    private data class HayCastPlayerStatus(val title: String = "", val kind: String = "", val program: String = "", val playing: Boolean = false, val volumePercent: Int = 100, val muted: Boolean = false, val controlsLocked: Boolean = false, val effectiveVolumePercent: Int? = null, val nightVolumeLimitPercent: Int? = null, val guide:HayCastGuidePolicy.Snapshot?=null)
    private data class HayCastLauncherStatus(val page: String = "home", val themeId: String = "", val playerEnabled: Boolean = true, val bookEnabled: Boolean = true)
    @Volatile private var playerStatus = HayCastPlayerStatus()
    @Volatile private var secondScreen:HayCastSecondScreenPolicy.Snapshot?=null
    internal fun updateSecondScreen(snapshot:HayCastSecondScreenPolicy.Snapshot?){secondScreen=snapshot}
    @Volatile private var bookStatus:HayCastBookStatusPolicy.Page?=null
    @Volatile private var launcherStatus = HayCastLauncherStatus()
    private data class PublicFocusSnapshot(val code:String,val owner:Any,val updated:Long)
    @Volatile private var publicFocus:PublicFocusSnapshot?=null
    private const val SESSION_TTL_MS = 10 * 60 * 1000L
    private const val PENDING_SESSION_TTL_MS = 2 * 60 * 1000L
    private const val MAX_BROWSER_SESSIONS = 8
    private const val MAX_REQUEST_BODY_BYTES = 800 * 1024L
    private const val MAX_TRANSFER_CHUNK_BYTES = 512 * 1024

    @Synchronized
    fun configureTransferStore(cacheDirectory: File, quotaContext:Context?=null) {
        val root = File(cacheDirectory, "haycast-transfers")
        if (transferStore == null) transferStore = HayCastFileTransferStore(root)
        quotaContext?.let{transferStore?.setQuotaContext(it)}
    }

    @Synchronized
    fun receivedMediaFiles(): List<File> = transferStore?.completedFiles().orEmpty().filter {
        it.extension.lowercase() in setOf("mp4","m4v","mkv","webm","mov","avi","ts","mpeg","mpg","mp3","m4a","aac","ogg","opus","wav","flac","jpg","jpeg","png","webp","gif","bmp")
    }

    fun transferFiles(): List<File> = transferStore?.completedFiles().orEmpty()
    fun transferDetails(fileName:String):HayCastFileTransferStore.FileDetails?=transferStore?.details(fileName)
    internal fun storageTransferDetails(context:Context):List<HayCastFileTransferStore.FileDetails> {
        if(!StorageOverview.allowed(context))return emptyList()
        val store=transferStore?:return emptyList()
        return store.completedFiles().mapNotNull{store.details(it.name)}
            .sortedByDescending{it.bytes}.take(100)
    }
    internal fun deleteStorageTransfer(context:Context,expected:HayCastFileTransferStore.FileDetails):Boolean =
        StorageOverview.allowed(context)&&transferStore?.deleteCompletedFileIfUnchanged(expected)==true



    fun hasLiveScreenScope(phoneHash: String): Boolean = phoneHash.isNotBlank() && deviceSessions.values.any {
        it.approved && SCOPE_SCREEN in it.scopes &&
            (if (it.isRelay) it.relayTokenHash == phoneHash else it.liveId == phoneHash &&
                System.currentTimeMillis() - it.createdAt < 24L * 60 * 60 * 1000)
    }

    private fun transferOwner(device: BrowserDeviceSession?): String =
        if (device?.approved == true && SCOPE_MEDIA in device.scopes) {
            if (device.isRelay) device.relayTokenHash.orEmpty() else device.id
        } else ""

    private fun transferOwner(session: NanoHTTPD.IHTTPSession): String = transferOwner(browserDeviceSession(session))

    /** Protected progress is restricted to a current approved non-relay owner media session. */
    private fun protectedLocalAllowed(context:Context?,device:BrowserDeviceSession?):Boolean {
        val c=context?.applicationContext?:return false
        val d=device?:return false
        val age=System.currentTimeMillis()-d.createdAt
        return HayBookLibrary.progressTransferAllowed(c)&&HayalSections.enabled(c,"cast")&&deviceSessions[d.id]===d&&
            d.approved&&!d.isRelay&&d.guestMinutes==0&&SCOPE_MEDIA in d.scopes&&d.guestActive()&&age in 0L..(24L*60*60*1000)
    }
    private fun protectedTransferAllowed(context:Context?,session:NanoHTTPD.IHTTPSession,id:String):Boolean{
        val store=transferStore?:return false
        return !store.isProtectedProgress(id)||protectedLocalAllowed(context,browserDeviceSession(session))
    }
    fun shareFileWithPhone(deviceId: String, name: String, mime: String, size: Long,
                           source: java.io.InputStream, progress: (Long, Long) -> Unit): File =
        shareFileWithPhoneInternal(deviceId,name,mime,size,source,progress,null,"")
    internal fun shareProtectedProgressWithPhone(context:Context,deviceId:String,name:String,size:Long,sha256:String,
        source:java.io.InputStream,progress:(Long,Long)->Unit):File {
        require(HayBookProtectedProgressCodec.isProtectedName(name)){"Yalnız şifreli HayBook ilerleme paketi."}
        return shareFileWithPhoneInternal(deviceId,name,"application/octet-stream",size,source,progress,context,sha256)
    }
    private fun shareFileWithPhoneInternal(deviceId:String,name:String,mime:String,size:Long,source:java.io.InputStream,
        progress:(Long,Long)->Unit,protectedContext:Context?,protectedHash:String):File {
        val device = deviceSessions[deviceId]
        val owner = transferOwner(device)
        require(owner.isNotBlank()) { "Hedef cihazda Medya izni gerekli." }
        val secureProgress=HayBookProtectedProgressCodec.isProtectedName(name)
        fun permitted()=!secureProgress||protectedLocalAllowed(protectedContext,deviceSessions[deviceId])
        require(!secureProgress||(permitted()&&mime=="application/octet-stream"&&HayBookProtectedProgressCodec.sizeValid(size)&&protectedHash.matches(Regex("[a-f0-9]{64}")))){"Şifreli ilerleme yalnız yerel onaylı ana kullanıcı medya aktarımına açıktır."}
        val store = transferStore ?: error("HayCast bağlantısı önce açılmalıdır.")
        val item = store.begin(name, mime, size,sha256=if(secureProgress)protectedHash else "", owner = owner, outgoing = true)
        try {
            var offset = 0L
            val buffer = ByteArray(256 * 1024)
            while (true) {
                require(transferOwner(deviceSessions[deviceId]) == owner&&permitted()) { "Cihazın aktarım izni kaldırıldı." }
                progress(offset, size)
                val count = source.read(buffer)
                if (count < 0) break
                if (count == 0) continue
                require(permitted()){"Şifreli ilerleme izni sona erdi."}
                offset = store.append(item.id, offset, buffer.copyOf(count)).receivedBytes
            }
            progress(offset, size)
            require(transferOwner(deviceSessions[deviceId])==owner&&permitted()){"Cihazın aktarım izni kaldırıldı."}
            return store.complete(item.id)
        } catch (error: Throwable) {
            store.cancel(item.id)
            throw error
        }
    }

    fun shareLinkWithPhone(deviceId: String, raw: String): File {
        val url = java.net.URI(raw.trim())
        require(url.scheme.equals("https", true) || url.scheme.equals("http", true)) { "Yalnızca HTTP(S) bağlantıları paylaşılabilir." }
        require(url.host != null && url.userInfo == null && raw.length <= 2048) { "Geçersiz bağlantı." }
        val bytes = url.toASCIIString().toByteArray(Charsets.UTF_8)
        return bytes.inputStream().use { shareFileWithPhone(deviceId, "baglanti.url", "text/plain", bytes.size.toLong(), it) { _, _ -> } }
    }

    @Synchronized
    fun publishGeneratedMedia(file: File): File? =
        runCatching { transferStore?.importGeneratedFile(file) }.getOrNull()


    @Synchronized
    fun deleteReceivedMediaFile(fileName: String): Boolean =
        transferStore?.deleteCompletedFile(fileName) ?: false

    fun currentConnectionUrl(): String = activeConnectionUrl

    fun relayStatus(): String = relayStatusText

    fun currentBleConnectionUrl(): String = HayCastRelayClient.currentPairingUrl()

    @Synchronized
    fun start(context: Context? = null): Pair<String, String> {
        require(context==null||HayalSections.enabled(context,"cast")){"HayCast Ayarlar bölümünden kapatılmış."}
        stop()
        context?.applicationContext?.let { app ->
            configureTransferStore(app.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS) ?: app.cacheDir,app)
            restoreContentCatalog(app)
        }
        val bytes = ByteArray(24).also { SecureRandom().nextBytes(it) }
        accessToken = bytes.joinToString("") { "%02x".format(it) }
        deviceSessions.values.forEach { it.closeLive() }
        deviceSessions.clear()
        val token = accessToken
        prepareInvitation(token)
        val instance = object : NanoHTTPD("0.0.0.0", 0) {
            override fun serve(session: IHTTPSession): Response {
                val path = session.uri ?: "/"
                pruneBrowserSessions()
                if (session.method == Method.POST) {
                    // NanoHTTPD parseBody buffers request data; require a declared bounded length
                    // so chunked/unknown-length bodies cannot bypass the limit.
                    val requestBytes = session.headers["content-length"]?.toLongOrNull()
                    if (requestBytes == null) {
                        return newFixedLengthResponse(
                            Response.Status.LENGTH_REQUIRED,
                            "application/json",
                            JSONObject().put("ok", false).put("error", "POST isteğinde Content-Length zorunludur.").toString()
                        )
                    }
                    if (requestBytes <= 0L) {
                        return newFixedLengthResponse(
                            Response.Status.BAD_REQUEST,
                            "application/json",
                            JSONObject().put("ok", false).put("error", "İstek gövdesi boş veya geçersiz.").toString()
                        )
                    }
                    if (requestBytes > MAX_REQUEST_BODY_BYTES) {
                        return newFixedLengthResponse(
                            Response.Status.PAYLOAD_TOO_LARGE,
                            "application/json",
                            JSONObject().put("ok", false).put("error", "İstek boyutu sınırı aşıldı.").toString()
                        )
                    }
                }
                return when {
                    path == "/pair" && session.method == Method.GET -> {
                        if (!isExpectedHost(session)) newFixedLengthResponse(Response.Status.FORBIDDEN, "text/plain", "Geçersiz bağlantı.")
                        else newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", pinPairingPage()).apply {
                            addHeader("Cache-Control", "no-store")
                            addHeader("Referrer-Policy", "no-referrer")
                            addHeader("X-Frame-Options", "DENY")
                            addHeader("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; connect-src 'self'; frame-ancestors 'none'; base-uri 'none'")
                        }
                    }
                    path == "/pair" && session.method == Method.POST -> {
                        if (!isExpectedHost(session) || !isSameOrigin(session) || (session.headers["content-length"]?.toLongOrNull() ?: 0L) !in 1L..512L) newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", "{\"ok\":false}")
                        else try {
                            val fields=HashMap<String,String>();session.parseBody(fields)
                            val input = JSONObject(fields["postData"].orEmpty())
                            val qr = input.optString("qr")
                            val attempt=pairLocalDevice(session,token,qr,input.optString("pin"))
                            if (!attempt.first) newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", JSONObject().put("ok", false).put("error", "Eşleştirme kodu yanlış, kilitli veya süresi doldu. TV ekranını kontrol edin.").toString())
                            else {
                                val device = attempt.second
                                if (device == null) newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", JSONObject().put("ok", false).put("error", "TV cihaz sınırına ulaşıldı.").toString())
                                else newFixedLengthResponse(Response.Status.OK, "application/json", JSONObject().put("ok", true).put("path", "/haycast/?pair=1").toString()).apply {
                                    addHeader("Set-Cookie", localCookie(device.cookie))
                                    addHeader("Cache-Control", "no-store")
                                    addHeader("Referrer-Policy", "no-referrer")
                                }
                            }
                        }catch(_:Exception){newFixedLengthResponse(Response.Status.BAD_REQUEST,"application/json","{\"ok\":false}")}
                    }
                    path == "/haycast" || path == "/haycast/" || path == "/haycast/index.html" ||
                        path == "/haycast/manifest.webmanifest" || path == "/haycast/sw.js" || path == "/haycast/icon.svg" -> {
                        // Static shell contains no device data. Pending sessions must load the same PWA to request approval.
                        if (!isExpectedHost(session) || session.method != Method.GET) {
                            newFixedLengthResponse(Response.Status.FORBIDDEN, "text/plain; charset=utf-8", "HayCast PWA için önce TV ile eşleşin ve izin verin.")
                        } else {
                            val assetName = when (path) {
                                "/haycast/manifest.webmanifest" -> "haycast/manifest.webmanifest"
                                "/haycast/sw.js" -> "haycast/sw.js"
                                "/haycast/icon.svg" -> "haycast/icon.svg"
                                else -> "haycast/index.html"
                            }
                            val mime = when {
                                assetName.endsWith(".webmanifest") -> "application/manifest+json; charset=utf-8"
                                assetName.endsWith(".js") -> "application/javascript; charset=utf-8"
                                assetName.endsWith(".svg") -> "image/svg+xml"
                                else -> "text/html; charset=utf-8"
                            }
                            val stream = runCatching { context?.applicationContext?.assets?.open(assetName) }.getOrNull()
                            if (stream == null) {
                                newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain; charset=utf-8", "HayCast PWA dosyası bulunamadı.")
                            } else {
                                newChunkedResponse(Response.Status.OK, mime, stream).apply {
                                    addHeader("Cache-Control", "no-store")
                                    addHeader("Service-Worker-Allowed", "/haycast/")
                                    addHeader("Content-Security-Policy", "default-src 'self'; img-src 'self' data: blob:; style-src 'self' 'unsafe-inline'; script-src 'self' 'unsafe-inline'; connect-src 'self'; base-uri 'none'; frame-ancestors 'none'")
                                    addHeader("X-Content-Type-Options", "nosniff")
                                    addHeader("X-Frame-Options", "DENY")
                                    addHeader("Referrer-Policy", "no-referrer")
                                }
                            }
                        }
                    }
                    path == "/" || path == "/legacy" -> {
                        if (!isExpectedHost(session) || !isTokenValid(session)) {
                            newFixedLengthResponse(Response.Status.GONE, "text/plain; charset=utf-8", "Eşleştirme kodunun süresi doldu. TV ekranından yeni QR kod oluşturun.")
                        } else {
                            val device = getOrCreateLocalDevice(session, token,legacyBootstrap=true) ?: return newFixedLengthResponse(
                                Response.Status.SERVICE_UNAVAILABLE, "text/plain; charset=utf-8",
                                "HayCast için izin verilen eşzamanlı telefon sayısına ulaşıldı."
                            )
                            // Legacy entry links retain pairing compatibility but always serve the shared PWA.
                            newFixedLengthResponse(Response.Status.REDIRECT, "text/plain; charset=utf-8", "HayCast tam ekran kumanda açılıyor.").apply {
                                addHeader("Location", "/haycast/?pair=1")
                                addHeader("Set-Cookie", localCookie(device.cookie))
                                addHeader("Cache-Control", "no-store")
                                addHeader("Referrer-Policy", "no-referrer")
                            }
                        }
                    }
                    path == "/installed-apps" && session.method == Method.GET -> {
                        if (!isExpectedHost(session) || !isAuthorized(session, SCOPE_APPS)) {
                            newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", "{\"ok\":false,\"error\":\"Uygulama listesi izni verilmedi.\"}")
                        } else {
                            val pm = context?.packageManager
                            if (pm == null) {
                                newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", "{\"ok\":false,\"error\":\"Uygulama listesi alınamıyor.\"}")
                            } else {
                                val launchers = listOf(
                                    android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_LAUNCHER),
                                    android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_LEANBACK_LAUNCHER)
                                ).flatMap { intent -> pm.queryIntentActivities(intent, 0) }
                                    .mapNotNull { it.activityInfo?.applicationInfo }
                                    .filter { app -> app.packageName != context?.packageName && context?.let { AdvancedPrefs.get(it).canLaunch(app.packageName) } == true }
                                    .distinctBy { it.packageName }
                                    .map { app ->
                                        JSONObject()
                                            .put("packageName", app.packageName)
                                            .put("label", pm.getApplicationLabel(app).toString().take(80))
                                            .also { row -> hayCastRemoteAppIcon(pm, app)?.let { row.put("icon",it) } }
                                    }
                                    .sortedBy { it.optString("label").lowercase(java.util.Locale.ROOT) }
                                val items = JSONArray()
                                launchers.forEach { items.put(it) }
                                newFixedLengthResponse(Response.Status.OK, "application/json", JSONObject().put("ok", true).put("items", items).toString()).apply {
                                    addHeader("Cache-Control", "no-store")
                                }
                            }
                        }
                    }
                    path == "/launch-app" && session.method == Method.POST -> {
                        if (!isExpectedHost(session) || !isSameOrigin(session) || !isAuthorized(session, SCOPE_APPS)) {
                            newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", "{\"ok\":false,\"error\":\"Uygulama açma izni verilmedi.\"}")
                        } else if (!allowCommand()) {
                            newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", "{\"ok\":false,\"error\":\"Çok hızlı komut gönderildi.\"}")
                        } else {
                            try {
                                val fields = HashMap<String, String>()
                                session.parseBody(fields)
                                val packageName = JSONObject(fields["postData"].orEmpty()).optString("packageName").trim()
                                val validPackage = packageName.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+"))
                                val launchIntent = if (validPackage) context?.packageManager?.let { it.getLeanbackLaunchIntentForPackage(packageName) ?: it.getLaunchIntentForPackage(packageName) } else null
                                when {
                                    !validPackage -> newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json", "{\"ok\":false,\"error\":\"Geçersiz uygulama paketi.\"}")
                                    context?.let { AdvancedPrefs.get(it).canLaunch(packageName) } != true -> newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", "{\"ok\":false,\"error\":\"Bu uygulama mevcut profilde engellenmiş.\"}")
                                    launchIntent == null -> newFixedLengthResponse(Response.Status.NOT_FOUND, "application/json", "{\"ok\":false,\"error\":\"Bu uygulama TV’de yüklü veya başlatılabilir değil.\"}")
                                    (mutableAppLaunchRequests.subscriptionCount.value == 0 || !mutableAppLaunchRequests.tryEmit(packageName)) -> newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", "{\"ok\":false,\"error\":\"TV şu anda meşgul.\"}")
                                    else -> newFixedLengthResponse(Response.Status.OK, "application/json", "{\"ok\":true,\"message\":\"Uygulama TV’ye iletildi.\"}")
                                }
                            } catch (_: Exception) {
                                newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json", "{\"ok\":false,\"error\":\"Uygulama isteği okunamadı.\"}")
                            }
                        }
                    }
                    path == "/cast" && session.method == Method.POST -> {
                        if (!isExpectedHost(session) || !isSameOrigin(session) || !isAuthorized(session, SCOPE_MEDIA)) {
                            newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", "{\"ok\":false,\"error\":\"Eşleştirme doğrulanamadı.\"}")
                        } else if (context != null && !HayalSections.enabled(context, "player")) {
                            newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", JSONObject().put("ok", false).put("error", "HayPlayer TV ayarlarında kapalı.").toString())
                        } else if (!allowCommand()) {
                            newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", "{\"ok\":false,\"error\":\"Çok hızlı istek gönderildi.\"}")
                        } else {
                            try {
                                val files = HashMap<String, String>()
                                session.parseBody(files)
                                val raw = JSONObject(files["postData"].orEmpty()).optString("url").trim()
                                val parsed = android.net.Uri.parse(raw)
                                val valid = raw.length <= 4096 && parsed.scheme?.lowercase() in setOf("http", "https") && !parsed.host.isNullOrBlank() && parsed.userInfo == null
                                if (!valid) {
                                    newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json", "{\"ok\":false,\"error\":\"Geçerli bir http/https bağlantısı girin.\"}")
                                } else if (HayCastLocalMediaLinkPolicy.isPrivateLiteral(raw)) {
                                    val app=context
                                    val device=browserDeviceSession(session)
                                    val local=HayCastLocalMediaLinkPolicy.approvedLink(raw,serverHostAddress)
                                    if(app==null||device==null||local==null||!localMediaDeviceAllowed(app,device)||!isAuthorized(session,SCOPE_MEDIA)){
                                        newFixedLengthResponse(Response.Status.FORBIDDEN,"application/json",JSONObject().put("ok",false).put("error","Yerel medya için aynı ağdaki doğrudan dosya adresi, normal eşleşme ve TV sahibi izni gerekir.").toString())
                                    }else if(mutableLocalMediaRequests.subscriptionCount.value==0||!mutableLocalMediaRequests.tryEmit(HayCastLocalMediaRequest(local,device.id,android.os.SystemClock.elapsedRealtime()))){
                                        newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE,"application/json",JSONObject().put("ok",false).put("error","TV yerel medya isteği için hazır değil.").toString())
                                    }else{
                                        newFixedLengthResponse(Response.Status.OK,"application/json",JSONObject().put("ok",true).put("message","Yerel medya için TV ekranındaki onayı bekleyin.").toString())
                                    }
                                } else if (mutableCastRequests.subscriptionCount.value==0 || !mutableCastRequests.tryEmit(parsed.toString())) {
                                    newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", "{\"ok\":false,\"error\":\"TV şu anda meşgul. Tekrar deneyin.\"}")
                                } else {
                                    newFixedLengthResponse(Response.Status.OK, "application/json", "{\"ok\":true,\"message\":\"Bağlantı HayTv Player’a gönderildi.\"}")
                                }
                            } catch (_: Exception) {
                                newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json", "{\"ok\":false,\"error\":\"Bağlantı okunamadı.\"}")
                            }
                        }
                    }
                    path == "/transfer/status" && session.method == Method.GET -> {
                        if (!isExpectedHost(session) || !isAuthorized(session, SCOPE_MEDIA)) newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", "{\"ok\":false}")
                        else {
                            val store = transferStore
                            if (store == null) newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", "{\"ok\":false,\"error\":\"Dosya aktarım alanı hazır değil.\"}")
                            else {
                                val owner = transferOwner(session)
                                val protectedVisible=protectedLocalAllowed(context,browserDeviceSession(session))
                                val active = org.json.JSONArray()
                                store.activeTransfers().filter { it.owner == owner && owner.isNotBlank() && !it.outgoing && (!HayBookProtectedProgressCodec.isProtectedName(it.fileName)||protectedVisible) }.forEach { item -> active.put(JSONObject().put("id", item.id).put("name", item.fileName).put("total", item.totalBytes).put("received", item.receivedBytes)) }
                                val completed = org.json.JSONArray()
                                store.completedReceipts(owner).filter{!HayBookProtectedProgressCodec.isProtectedName(it.name)||protectedVisible}.forEach { receipt ->
                                    val row = JSONObject().put("id", receipt.id).put("name", receipt.name)
                                        .put("bytes", receipt.bytes).put("outgoing", receipt.outgoing)
                                        .put("mime", receipt.mime).put("category", receipt.category)
                                        .put("verifiedAtReceipt", receipt.verifiedAtReceipt)
                                    receipt.completedAt?.let { row.put("completedAt", it) }
                                    completed.put(row)
                                }
                                val history=JSONArray()
                                store.transferHistory(owner).filter{!store.isProtectedProgress(it.id)||protectedVisible}.forEach{event->history.put(JSONObject().put("id",event.id)
                                    .put("state",event.state).put("category",event.category).put("bytes",event.bytes)
                                    .put("outgoing",event.outgoing).put("at",event.at))}
                                if(!isAuthorized(session,SCOPE_MEDIA)||transferOwner(session)!=owner||protectedVisible&&!protectedLocalAllowed(context,browserDeviceSession(session)))
                                    newFixedLengthResponse(Response.Status.FORBIDDEN,"application/json","{\"ok\":false}").apply{addHeader("Cache-Control","no-store")}
                                else newFixedLengthResponse(Response.Status.OK, "application/json", JSONObject().put("ok", true).put("active", active).put("completed", completed).put("history",history).toString()).apply { addHeader("Cache-Control", "no-store") }
                            }
                        }
                    }
                    path == "/transfer/ack" && session.method == Method.POST -> {
                        fun reply(status:Response.Status,body:JSONObject)=newFixedLengthResponse(status,"application/json",body.toString()).apply{addHeader("Cache-Control","no-store")}
                        if(!isExpectedHost(session)||!isSameOrigin(session)||!isAuthorized(session,SCOPE_MEDIA))reply(Response.Status.FORBIDDEN,JSONObject().put("ok",false))
                        else if(!allowCommand())reply(Response.Status.SERVICE_UNAVAILABLE,JSONObject().put("ok",false))
                        else try{
                            require((session.headers["content-length"]?.toLongOrNull()?:0L) in 1L..512L&&session.headers["content-type"]?.substringBefore(';')?.trim()?.equals("application/json",true)==true)
                            val fields=HashMap<String,String>();session.parseBody(fields)
                            val text=fields["postData"].orEmpty();require(text.length in 1..512)
                            val body=JSONObject(text);require(body.length()==3&&body.opt("id") is String&&body.opt("state") is String)
                            val size=body.opt("bytes");require(size is Int||size is Long)
                            val owner=transferOwner(session)
                            val store=transferStore?:error("Dosya aktarım alanı hazır değil.")
                            val id=body.getString("id");val state=body.getString("state")
                            require(protectedTransferAllowed(context,session,id)){"Şifreli ilerleme yalnız yerel ana kullanıcı oturumuna açık."}
                            require(id.matches(Regex("[a-f0-9]{32}"))&&owner.isNotBlank())
                            if(!isAuthorized(session,SCOPE_MEDIA)||transferOwner(session)!=owner)reply(Response.Status.FORBIDDEN,JSONObject().put("ok",false))
                            else if(store.acknowledgeDownload(id,owner,body.getLong("bytes"),state))reply(Response.Status.OK,JSONObject().put("ok",true).put("state",state))
                            else reply(Response.Status.BAD_REQUEST,JSONObject().put("ok",false))
                        }catch(_:Exception){reply(Response.Status.BAD_REQUEST,JSONObject().put("ok",false))}
                    }
                    path == "/transfer/probe" && session.method == Method.GET -> {
                        fun reply(status:Response.Status,body:JSONObject)=newFixedLengthResponse(status,"application/json",body.toString()).apply{addHeader("Cache-Control","no-store")}
                        if(!isExpectedHost(session)||!isAuthorized(session,SCOPE_MEDIA))reply(Response.Status.FORBIDDEN,JSONObject().put("ok",false))
                        else if(!allowCommand())reply(Response.Status.SERVICE_UNAVAILABLE,JSONObject().put("ok",false))
                        else{
                            val id=session.parameters["id"]?.firstOrNull().orEmpty()
                            val owner=transferOwner(session);val store=transferStore;val app=context?.applicationContext
                            val file=store?.completedFileById(id)?.takeIf{store.ownedBy(id,owner)&&protectedTransferAllowed(context,session,id)}
                            if(file==null||app==null||store==null)reply(Response.Status.NOT_FOUND,JSONObject().put("ok",false))
                            else{
                                val report=HayCastMediaCompatibility.inspect(app,file,store.mimeOf(id))
                                if(!isAuthorized(session,SCOPE_MEDIA)||transferOwner(session)!=owner||!store.ownedBy(id,owner)||!protectedTransferAllowed(context,session,id))
                                    reply(Response.Status.FORBIDDEN,JSONObject().put("ok",false))
                                else reply(Response.Status.OK,report)
                            }
                        }
                    }
                    path == "/transfer/delete" && session.method == Method.POST -> {
                        if (!isExpectedHost(session) || !isSameOrigin(session) || !isAuthorized(session, SCOPE_MEDIA)) {
                            newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", JSONObject().put("ok", false).put("error", "Dosya silme izni verilmedi.").toString())
                        } else if (!allowCommand()) {
                            newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", JSONObject().put("ok", false).put("error", "Çok hızlı istek gönderildi.").toString())
                        } else try {
                            val fields = HashMap<String, String>()
                            session.parseBody(fields)
                            val id = JSONObject(fields["postData"].orEmpty()).optString("id")
                            val store = transferStore ?: error("Dosya aktarım alanı hazır değil.")
                            require(store.ownedBy(id, transferOwner(session)) && !store.isOutgoing(id)&&protectedTransferAllowed(context,session,id)) { "Dosya bu cihazın gönderimine ait değil." }
                            val removed = store.deleteCompletedFileById(id)
                            if (removed) newFixedLengthResponse(Response.Status.OK, "application/json", JSONObject().put("ok", true).put("deleted", true).toString())
                            else newFixedLengthResponse(Response.Status.NOT_FOUND, "application/json", JSONObject().put("ok", false).put("error", "Silinecek dosya bulunamadı.").toString())
                        } catch (error: Exception) {
                            newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json", JSONObject().put("ok", false).put("error", error.message ?: "Dosya silinemedi.").toString())
                        }
                    }
                    path == "/transfer/download" && session.method == Method.GET -> {
                        if (!isExpectedHost(session) || !isAuthorized(session, SCOPE_MEDIA)) {
                            newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", JSONObject().put("ok", false).put("error", "Dosya indirme izni verilmedi.").toString())
                        } else {
                            val id = session.parameters["id"]?.firstOrNull().orEmpty()
                            val store = transferStore
                            val file = store?.completedFileById(id)?.takeIf { store.ownedBy(id, transferOwner(session))&&protectedTransferAllowed(context,session,id) }
                            if (file == null) {
                                newFixedLengthResponse(Response.Status.NOT_FOUND, "application/json", JSONObject().put("ok", false).put("error", "İndirilecek dosya bulunamadı.").toString())
                            } else {
                                val encodedName = java.net.URLEncoder.encode(file.name.substringAfter('-'), Charsets.UTF_8.name()).replace("+", "%20")
                                val mime = "application/octet-stream"
                                val owner = transferOwner(session)
                                val authorizedStream = object : java.io.FilterInputStream(file.inputStream()) {
                                    private fun checkAccess() {
                                        if (!isAuthorized(session, SCOPE_MEDIA) || transferOwner(session) != owner || transferStore?.ownedBy(id, owner) != true||!protectedTransferAllowed(context,session,id))
                                            throw IOException("Dosya erişim izni sona erdi.")
                                    }
                                    override fun read(): Int { checkAccess(); return super.read() }
                                    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                                        checkAccess()
                                        return super.read(buffer, offset, length)
                                    }
                                }
                                newFixedLengthResponse(Response.Status.OK, mime, authorizedStream, file.length()).apply {
                                    addHeader("Cache-Control", "no-store")
                                    addHeader("X-Content-Type-Options", "nosniff")
                                    addHeader("Content-Disposition", "attachment; filename=\"haycast-media\"; filename*=UTF-8''$encodedName")
                                }
                            }
                        }
                    }
                    path == "/transfer/read" && session.method == Method.GET -> {
                        if (!isExpectedHost(session) || !isAuthorized(session, SCOPE_MEDIA)) newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", "{\"ok\":false}")
                        else try {
                            val id = session.parameters["id"]?.firstOrNull().orEmpty()
                            val offset = session.parameters["offset"]?.firstOrNull()?.toLongOrNull() ?: -1L
                            require(protectedTransferAllowed(context,session,id)){"Şifreli ilerleme yalnız yerel ana kullanıcı oturumuna açık."}
                            val bytes = (transferStore ?: error("Dosya aktarım alanı hazır değil.")).readChunk(id, transferOwner(session), offset, 256 * 1024)
                            if(!protectedTransferAllowed(context,session,id))throw IOException("Şifreli ilerleme izni sona erdi.")
                            newFixedLengthResponse(Response.Status.OK, "application/octet-stream", bytes.inputStream(), bytes.size.toLong()).apply {
                                addHeader("Cache-Control", "no-store")
                                addHeader("X-Content-Type-Options", "nosniff")
                            }
                        } catch (_: Exception) { newFixedLengthResponse(Response.Status.NOT_FOUND, "application/json", "{\"ok\":false}") }
                    }
                    path == "/transfer/start" && session.method == Method.POST -> {
                        if (!isExpectedHost(session) || !isSameOrigin(session) || !isAuthorized(session, SCOPE_MEDIA)) newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", "{\"ok\":false}")
                        else if (!allowCommand()) newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", "{\"ok\":false,\"error\":\"Çok hızlı istek gönderildi.\"}")
                        else try {
                            val fields = HashMap<String, String>(); session.parseBody(fields)
                            val body = JSONObject(fields["postData"].orEmpty())
                            val store = transferStore ?: throw IllegalStateException("Dosya aktarım alanı hazır değil.")
                            val name = body.optString("name")
                            val type = body.optString("type", "application/octet-stream")
                            val size = body.optLong("size", -1L)
                            val sha256 = body.optString("sha256")
                            val resumeId = body.optString("resumeId")
                            val owner = transferOwner(session)
                            require(owner.isNotBlank()) { "Geçerli cihaz oturumu bulunamadı." }
                            if(HayBookProtectedProgressCodec.isProtectedName(name)||resumeId.isNotBlank()&&store.isProtectedProgress(resumeId)){
                                require(protectedLocalAllowed(context,browserDeviceSession(session))&&HayBookProtectedProgressCodec.isProtectedName(name)&&
                                    type=="application/octet-stream"&&HayBookProtectedProgressCodec.sizeValid(size)&&sha256.matches(Regex("[a-f0-9]{64}"))){"Şifreli ilerleme için yerel ana kullanıcı, geçerli SHA-256 ve sınır gerekli."}
                            }
                            val transfer = if (resumeId.isNotBlank()) {
                                require(store.ownedBy(resumeId, owner) && !store.isOutgoing(resumeId)) { "Aktarım bu cihaz oturumuna ait değil." }
                                store.resumeById(resumeId, name, type, size, sha256) ?: throw IllegalArgumentException("Aktarım artık bulunamadı.")
                            } else {
                                store.findResumable(name, size, type, sha256, owner)
                                    ?: store.begin(name, type, size, sha256, owner)
                            }
                            require(protectedTransferAllowed(context,session,transfer.id)){"Şifreli ilerleme izni sona erdi."}
                            newFixedLengthResponse(Response.Status.OK, "application/json", JSONObject().put("ok", true).put("id", transfer.id).put("offset", transfer.receivedBytes).put("integrity", transfer.sha256.isNotBlank()).toString())
                        } catch (error: Exception) { newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json", JSONObject().put("ok", false).put("error", error.message ?: "Aktarım başlatılamadı.").toString()) }
                    }
                    path == "/transfer/chunk" && session.method == Method.POST -> {
                        if (!isExpectedHost(session) || !isSameOrigin(session) || !isAuthorized(session, SCOPE_MEDIA)) newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", "{\"ok\":false}")
                        else if (!allowCommand()) newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", "{\"ok\":false,\"error\":\"Çok hızlı istek gönderildi.\"}")
                        else try {
                            val fields = HashMap<String, String>(); session.parseBody(fields)
                            val body = JSONObject(fields["postData"].orEmpty())
                            val id = body.optString("id")
                            val owner = transferOwner(session)
                            require(transferStore?.ownedBy(id, owner) == true && transferStore?.isOutgoing(id) == false&&protectedTransferAllowed(context,session,id)) { "Aktarım bu cihaz oturumuna ait değil." }
                            val encoded = body.optString("data")
                            require(encoded.length <= 700_000) { "Aktarım parçası çok büyük." }
                            val bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT)
                            require(bytes.size in 1..MAX_TRANSFER_CHUNK_BYTES) { "Aktarım parçası boyutu geçersiz." }
                            val transfer = (transferStore ?: throw IllegalStateException("Dosya aktarım alanı hazır değil.")).append(id, body.optLong("offset", -1L), bytes)
                            require(protectedTransferAllowed(context,session,id)){"Şifreli ilerleme izni sona erdi."}
                            newFixedLengthResponse(Response.Status.OK, "application/json", JSONObject().put("ok", true).put("received", transfer.receivedBytes).put("total", transfer.totalBytes).toString())
                        } catch (error: Exception) { newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json", JSONObject().put("ok", false).put("error", error.message ?: "Aktarım parçası reddedildi.").toString()) }
                    }
                    path == "/transfer/complete" && session.method == Method.POST -> {
                        if (!isExpectedHost(session) || !isSameOrigin(session) || !isAuthorized(session, SCOPE_MEDIA)) newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", "{\"ok\":false}")
                        else try {
                            val fields = HashMap<String, String>(); session.parseBody(fields)
                            val id = JSONObject(fields["postData"].orEmpty()).optString("id")
                            val owner = transferOwner(session)
                            require(transferStore?.ownedBy(id, owner) == true && transferStore?.isOutgoing(id) == false&&protectedTransferAllowed(context,session,id)) { "Aktarım bu cihaz oturumuna ait değil." }
                            val file = (transferStore ?: throw IllegalStateException("Dosya aktarım alanı hazır değil.")).complete(id)
                            require(protectedTransferAllowed(context,session,id)){"Şifreli ilerleme izni sona erdi."}
                            newFixedLengthResponse(Response.Status.OK, "application/json", JSONObject().put("ok", true).put("name", file.name.substringAfter('-')).put("bytes", file.length()).toString())
                        } catch (error: Exception) { newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json", JSONObject().put("ok", false).put("error", error.message ?: "Dosya tamamlanamadı.").toString()) }
                    }
                    path == "/transfer/cancel" && session.method == Method.POST -> {
                        if (!isExpectedHost(session) || !isSameOrigin(session) || !isAuthorized(session, SCOPE_MEDIA)) newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", "{\"ok\":false}")
                        else try {
                            val fields = HashMap<String, String>(); session.parseBody(fields)
                            val id = JSONObject(fields["postData"].orEmpty()).optString("id")
                            val owner = transferOwner(session)
                            require(transferStore?.ownedBy(id, owner) == true && transferStore?.isOutgoing(id) == false&&protectedTransferAllowed(context,session,id)) { "Aktarım bu cihaz oturumuna ait değil." }
                            val removed = (transferStore ?: throw IllegalStateException("Dosya aktarım alanı hazır değil.")).cancel(id)
                            newFixedLengthResponse(Response.Status.OK, "application/json", JSONObject().put("ok", true).put("cancelled", removed).toString())
                        } catch (error: Exception) { newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json", JSONObject().put("ok", false).put("error", error.message ?: "Aktarım iptal edilemedi.").toString()) }
                    }
                    path == "/capture/status" && session.method == Method.GET -> {
                        if (!isExpectedHost(session) || !isAuthorized(session, SCOPE_SCREEN)) {
                            newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", JSONObject().put("ok", false).toString())
                        } else {
                            val appContext = context?.applicationContext
                            if (appContext == null) {
                                newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", JSONObject().put("ok", false).put("error", "TV bağlamı kullanılamıyor.").toString())
                            } else {
                                newFixedLengthResponse(
                                    Response.Status.OK,
                                    "application/json",
                                    JSONObject()
                                        .put("ok", true)
                                        .put("recording", HayCastCaptureService.isRecording(appContext))
                                        .put("lastRecording", HayCastCaptureService.lastRecording(appContext).isNotBlank())
                                        .toString()
                                ).apply { addHeader("Cache-Control", "no-store") }
                            }
                        }
                    }
                    path == "/capture/start" && session.method == Method.POST -> {
                        if (!isExpectedHost(session) || !isSameOrigin(session) || !isAuthorized(session, SCOPE_SCREEN)) {
                            newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", JSONObject().put("ok", false).put("error", "Ekran kaydı izni verilmedi.").toString())
                        } else if (!allowCommand()) {
                            newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", JSONObject().put("ok", false).put("error", "Çok hızlı komut gönderildi.").toString())
                        } else {
                            val appContext = context?.applicationContext
                            if (appContext == null) {
                                newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", JSONObject().put("ok", false).put("error", "TV uygulama bağlamı kullanılamıyor.").toString())
                            } else if (HayCastCaptureService.isRecording(appContext)) {
                                newFixedLengthResponse(Response.Status.OK, "application/json", JSONObject().put("ok", true).put("recording", true).put("message", "Ekran kaydı zaten çalışıyor.").toString())
                            } else {
                                runCatching {
                                    appContext.startActivity(
                                        android.content.Intent(appContext, HayCastCapturePermissionActivity::class.java)
                                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }.fold(
                                    onSuccess = {
                                        newFixedLengthResponse(Response.Status.ACCEPTED, "application/json", JSONObject().put("ok", true).put("recording", false).put("consentRequired", true).put("message", "TV ekranında Android kayıt iznini onaylayın.").toString())
                                    },
                                    onFailure = { error ->
                                        newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", JSONObject().put("ok", false).put("error", error.message ?: "TV kayıt izni ekranı açılamadı.").toString())
                                    }
                                )
                            }
                        }
                    }
                    path == "/capture/stop" && session.method == Method.POST -> {
                        if (!isExpectedHost(session) || !isSameOrigin(session) || !isAuthorized(session, SCOPE_SCREEN)) {
                            newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", JSONObject().put("ok", false).toString())
                        } else {
                            val appContext = context?.applicationContext
                            if (appContext == null) {
                                newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", JSONObject().put("ok", false).put("error", "TV uygulama bağlamı kullanılamıyor.").toString())
                            } else {
                                HayCastCaptureService.stop(appContext)
                                newFixedLengthResponse(Response.Status.OK, "application/json", JSONObject().put("ok", true).put("message", "TV ekran kaydı durduruluyor. Kayıt dosyası aktarım listesine eklenecek.").toString())
                            }
                        }
                    }
                    path == "/live/signal" && session.method in setOf(Method.GET, Method.POST) -> {
                        val device = browserDeviceSession(session)
                        if (!isExpectedHost(session) || device == null || device.isRelay ||
                            !isAuthorized(session, SCOPE_SCREEN) || (session.method == Method.POST && !isSameOrigin(session))) {
                            newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", "{}")
                        } else if (session.method == Method.GET) {
                            val items = ArrayList<JSONObject>()
                            device.signals.drainTo(items)
                            newFixedLengthResponse(Response.Status.OK, "application/json", JSONArray(items).toString())
                                .apply { addHeader("Cache-Control", "no-store") }
                        } else {
                            val fields = HashMap<String,String>()
                            session.parseBody(fields)
                            val message = runCatching { JSONObject(fields["postData"].orEmpty()) }.getOrNull()
                            val kind = message?.optString("kind")
                            val signal = message?.optJSONObject("signal")
                            if (message == null || signal == null || kind !in setOf("answer","offer","ice") ||
                                signal.toString().length > (if (kind == "ice") 4096 else 240000)) {
                                newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json", "{}")
                            } else {
                                if (kind == "offer" || signal.optString("type") == "viewer_ready") device.signals.clear()
                                publishRelaySignal(message.put("phoneHash", device.liveId))
                                newFixedLengthResponse(Response.Status.OK, "application/json", "{}")
                            }
                        }
                    }
                    path == "/screen" && session.method == Method.GET -> {
                        val automatic = session.parameters["preview"]?.firstOrNull() == "1"
                        val settings = HayCastPreviewPrefs.read(context)
                        if (!isExpectedHost(session) || !isAuthorized(session, SCOPE_SCREEN)) {
                            newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", JSONObject().put("ok", false).toString())
                        } else if (automatic && !settings.enabled) {
                            newFixedLengthResponse(Response.Status.FORBIDDEN,"application/json",JSONObject().put("ok",false).put("error","TV ayarlarından otomatik ekran önizlemesi kapatıldı.").toString()).apply { addHeader("Cache-Control","no-store") }
                        } else if (mutableScreenCaptureRequests.subscriptionCount.value == 0) {
                            newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", JSONObject().put("ok", false).put("error", "TV'de HayalOS Erişilebilirlik hizmetini etkinleştir.").toString())
                        } else {
                            val bytes = requestScreenSnapshot(timeoutMs = 2_200L)
                            if (bytes == null) {
                                newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", JSONObject().put("ok", false).put("error", screenError.ifBlank { "TV ekran görüntüsü alınamadı. Erişilebilirlik hizmetini kontrol et." }).toString()).apply {
                                    addHeader("Cache-Control", "no-store")
                                }
                            } else {
                                newFixedLengthResponse(Response.Status.OK, "image/jpeg", bytes.inputStream(), bytes.size.toLong()).apply {
                                    addHeader("Cache-Control", "no-store, no-cache, must-revalidate")
                                    addHeader("X-HayCast-Preview-Interval",settings.intervalSeconds.toString())
                                }
                            }
                        }
                    }
                    path == "/content" && session.method == Method.GET -> {
                        if (!isExpectedHost(session) || !isAuthorized(session, SCOPE_CONTENT)) {
                            newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", JSONObject().put("ok", false).toString())
                        } else {
                            val items = org.json.JSONArray()
                            contentCatalog.forEach { item ->
                                items.put(JSONObject().put("sourceId", item.sourceId).put("id", item.id).put("title", item.title).put("kind", item.kind).put("group", item.group))
                            }
                            newFixedLengthResponse(Response.Status.OK, "application/json", JSONObject().put("items", items).toString()).apply {
                                addHeader("Cache-Control", "no-store")
                            }
                        }
                    }
                    path == "/swipe" && session.method == Method.POST -> {
                        if (!isExpectedHost(session) || !isSameOrigin(session) || !isAuthorized(session, SCOPE_REMOTE)) {
                            newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", JSONObject().put("ok", false).toString())
                        } else if (!allowCommand()) {
                            newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", JSONObject().put("ok", false).put("error", "Çok hızlı istek gönderildi.").toString())
                        } else {
                            try {
                                val files = HashMap<String, String>()
                                session.parseBody(files)
                                val body = JSONObject(files["postData"].orEmpty())
                                val values = listOf("x1", "y1", "x2", "y2").map { body.optDouble(it, -1.0) }
                                val duration = body.optLong("duration", 280L).coerceIn(100L, 1_200L)
                                if (values.any { it !in 0.0..1.0 }) {
                                    newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json", JSONObject().put("ok", false).put("error", "Kaydırma koordinatı geçersiz.").toString())
                                } else if (mutableSwipeRequests.subscriptionCount.value == 0) {
                                    newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", JSONObject().put("ok", false).put("error", "TV erişilebilirlik servisi bağlı değil.").toString())
                                } else if (!mutableSwipeRequests.tryEmit(values.joinToString(",") + ",$duration")) {
                                    newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", JSONObject().put("ok", false).toString())
                                } else {
                                    newFixedLengthResponse(Response.Status.OK, "application/json", JSONObject().put("ok", true).toString())
                                }
                            } catch (_: Exception) {
                                newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json", JSONObject().put("ok", false).toString())
                            }
                        }
                    }
                    path == "/pointer" && session.method == Method.POST -> {
                        fun reply(status:Response.Status,body:JSONObject)=newFixedLengthResponse(status,"application/json",body.toString()).apply{addHeader("Cache-Control","no-store")}
                        val denied=JSONObject().put("ok",false)
                        val app=context?.applicationContext;val device=browserDeviceSession(session)
                        fun baseAuthorized()=app!=null&&device!=null&&layoutOwnerMode&&server!=null&&
                            AdvancedPrefs.get(app).profile==HayalProfile.MAIN&&HayalSections.enabled(app,"cast")&&HayCastPointerPrefs.enabled(app)&&
                            HayalRemoteAccessibilityService.connected&&deviceSessions[device.id]===device&&browserDeviceSession(session)===device&&
                            device.approved&&device.guestMinutes==0&&isExpectedHost(session)&&isSameOrigin(session)&&isAuthorized(session,SCOPE_REMOTE)&&
                            (!device.isRelay||device.relayExpiresAt?.let{it>System.currentTimeMillis()}==true)
                        if(app==null||device==null||!baseAuthorized())reply(Response.Status.FORBIDDEN,denied)
                        else{
                            val request=runCatching{
                                require((session.headers["content-length"]?.toLongOrNull()?:0L) in 1L..512L&&session.headers["content-type"]?.substringBefore(';')?.trim()?.equals("application/json",true)==true)
                                val fields=HashMap<String,String>();session.parseBody(fields);val body=JSONObject(fields["postData"].orEmpty())
                                require(body.keys().asSequence().toSet()==setOf("mode","sequence","activate","visible","x","y")&&body.opt("mode") is String&&
                                    body.opt("sequence").let{it is Int||it is Long}&&body.opt("activate") is Boolean&&body.opt("visible") is Boolean&&body.opt("x") is Number&&body.opt("y") is Number)
                                HayCastPointerPolicy.Request(body.getString("mode"),body.getLong("sequence"),body.getBoolean("activate"),body.getBoolean("visible"),body.getDouble("x"),body.getDouble("y"))
                                    .takeIf(HayCastPointerPolicy::valid)
                            }.getOrNull()
                            if(request==null)reply(Response.Status.BAD_REQUEST,denied)
                            else{
                                val grant=synchronized(HayTvPhoneRemote){
                                    if(!baseAuthorized())null
                                    else{
                                        val state=device.pointerGrant?:if(request.activate)HayCastPointerPolicy.State().also{device.pointerGrant=it}else null
                                        state?.takeIf{it.accept(request,android.os.SystemClock.elapsedRealtime())}
                                    }
                                }
                                if(grant==null)reply(Response.Status.BAD_REQUEST,denied)
                                else{
                                    // Do not hold the transport lock waiting for Android's main thread.
                                    fun current()=baseAuthorized()&&device.pointerGrant===grant&&grant.current(request)
                                    val acknowledged=HayalRemoteAccessibilityService.requestHayCastPointer(grant,request.x,request.y,request.visible,::current)
                                    if(!baseAuthorized()||device.pointerGrant!==grant){
                                        HayalRemoteAccessibilityService.hideHayCastPointer(grant);reply(Response.Status.FORBIDDEN,denied)
                                    }else if(!current()||!acknowledged)reply(Response.Status.SERVICE_UNAVAILABLE,denied)
                                    else reply(Response.Status.OK,JSONObject().put("ok",true).put("visible",request.visible))
                                }
                            }
                        }
                    }
                    path == "/book_control" && session.method == Method.POST -> {
                        fun reply(status:Response.Status,ok:Boolean)=newFixedLengthResponse(status,"application/json",JSONObject().put("ok",ok).toString()).apply{addHeader("Cache-Control","no-store")}
                        val app=context?.applicationContext;val device=browserDeviceSession(session);val grant=device?.bookControlGrant
                        fun authorized()=app!=null&&device!=null&&grant!=null&&device.bookControlGrant===grant&&!device.isRelay&&device.guestMinutes==0&&layoutOwnerMode&&server!=null&&
                            deviceSessions[device.id]===device&&browserDeviceSession(session)===device&&
                            launcherStatus.page=="haybook"&&launcherStatus.bookEnabled&&AdvancedPrefs.get(app).profile==HayalProfile.MAIN&&
                            HayalSections.enabled(app,"cast")&&HayalSections.enabled(app,"book")&&isExpectedHost(session)&&isSameOrigin(session)&&
                            isAuthorized(session,SCOPE_REMOTE)&&isAuthorized(session,SCOPE_BOOK_CONTROL)
                        if(device==null||!authorized())reply(Response.Status.FORBIDDEN,false)
                        else if(!allowCommand())reply(Response.Status.SERVICE_UNAVAILABLE,false)
                        else{
                            val request=runCatching{
                                require((session.headers["content-length"]?.toLongOrNull()?:0L) in 1L..320L&&session.headers["content-type"]?.substringBefore(';')?.trim()?.equals("application/json",true)==true)
                                val fields=HashMap<String,String>();session.parseBody(fields);val body=JSONObject(fields["postData"].orEmpty())
                                require(body.keys().asSequence().toSet()==setOf("generation","kind","x","y")&&body.opt("generation") is String&&body.opt("kind") is String&&body.opt("x") is Number&&body.opt("y") is Number)
                                val g=body.getString("generation");require(g.matches(Regex("[0-9a-f-]{36}")))
                                val x=body.getDouble("x");val y=body.getDouble("y");require(x in 0.0..1.0&&y in 0.0..1.0)
                                val cmd=HayCastBookControl.Command(body.getString("kind"),x.toFloat(),y.toFloat())
                                require(HayCastBookControl.valid(cmd));g to cmd
                            }.getOrNull()
                            if(request==null)reply(Response.Status.BAD_REQUEST,false)
                            else{
                                val ok=HayCastBookControl.request(device,request.first,request.second,::authorized)
                                if(!authorized()){HayCastBookControl.revoke(device);reply(Response.Status.FORBIDDEN,false)}
                                else if(!ok)reply(Response.Status.SERVICE_UNAVAILABLE,false)
                                else reply(Response.Status.OK,true)
                            }
                        }
                    }
                    path == "/tap" && session.method == Method.POST -> {
                        if (!isExpectedHost(session) || !isSameOrigin(session) || !isAuthorized(session, SCOPE_REMOTE)) {
                            newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", JSONObject().put("ok", false).toString())
                        } else if (!allowCommand()) {
                            newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", JSONObject().put("ok", false).put("error", "Çok hızlı istek gönderildi.").toString())
                        } else {
                            try {
                                val files = HashMap<String, String>()
                                session.parseBody(files)
                                val body = JSONObject(files["postData"].orEmpty())
                                val x = body.optDouble("x", -1.0)
                                val y = body.optDouble("y", -1.0)
                                val duration = body.optLong("duration", 90L).coerceIn(90L, 1_200L)
                                val gestureType = when {
                                    body.optBoolean("context", false) -> "context"
                                    body.optBoolean("double", false) -> "double"
                                    else -> "single"
                                }
                                if (x !in 0.0..1.0 || y !in 0.0..1.0) {
                                    newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json", JSONObject().put("ok", false).put("error", "Dokunma koordinatı geçersiz.").toString())
                                } else if (mutableTapRequests.subscriptionCount.value == 0) {
                                    newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", JSONObject().put("ok", false).put("error", "TV erişilebilirlik servisi bağlı değil.").toString())
                                } else if (!mutableTapRequests.tryEmit("$x,$y,$duration,$gestureType")) {
                                    newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", JSONObject().put("ok", false).put("error", "Dokunma komutu gönderilemedi.").toString())
                                } else {
                                    newFixedLengthResponse(Response.Status.OK, "application/json", JSONObject().put("ok", true).toString())
                                }
                            } catch (_: Exception) {
                                newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json", JSONObject().put("ok", false).toString())
                            }
                        }
                    }
                    path == "/play" && session.method == Method.POST -> {
                        if (!isExpectedHost(session) || !isSameOrigin(session) || !isAuthorized(session, SCOPE_CONTENT)) {
                            newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", JSONObject().put("ok", false).toString())
                        } else if (context != null && !HayalSections.enabled(context, "player")) {
                            newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", JSONObject().put("ok", false).put("error", "HayPlayer TV ayarlarında kapalı.").toString())
                        } else if (!allowCommand()) {
                            newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", JSONObject().put("ok", false).put("error", "Çok hızlı istek gönderildi.").toString())
                        } else {
                            try {
                                val files = HashMap<String, String>()
                                session.parseBody(files)
                                val body = JSONObject(files["postData"].orEmpty())
                                val sourceId = body.optString("sourceId").take(180)
                                val entryId = body.optString("id").take(300)
                                val exists = contentCatalog.any { it.sourceId == sourceId && it.id == entryId }
                                if (!exists) {
                                    newFixedLengthResponse(Response.Status.NOT_FOUND, "application/json", JSONObject().put("ok", false).put("error", "İçerik artık TV'de bulunmuyor.").toString())
                                } else if (mutableContentRequests.subscriptionCount.value == 0 || !mutableContentRequests.tryEmit("$sourceId|$entryId")) {
                                    newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", JSONObject().put("ok", false).put("error", "TV şu anda meşgul.").toString())
                                } else {
                                    newFixedLengthResponse(Response.Status.OK, "application/json", JSONObject().put("ok", true).put("message", "Oynatma onayı TV'ye gönderildi.").toString())
                                }
                            } catch (_: Exception) {
                                newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json", JSONObject().put("ok", false).toString())
                            }
                        }
                    }
                    path == "/pairing-status" && session.method == Method.GET -> {
                        val device = browserDeviceSession(session)
                        if (!isExpectedHost(session) || !isTokenValid(session) || device == null) {
                            newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", JSONObject().put("ok", false).toString())
                        } else {
                            newFixedLengthResponse(Response.Status.OK, "application/json", JSONObject()
                                .put("approved", device.approved).put("pending", !device.approved)
                                .put("auth", if (device.isRelay) "relay" else "cookie")
                                .put("deviceName", device.deviceName)
                                .put("tvName", android.os.Build.MODEL.take(80))
                                .put("connected", true)
                                .put("guestMinutes", if (device.approved) device.guestMinutes else 0)
                                .put("expiresAt", if (device.approved) device.sessionExpiry() ?: JSONObject.NULL else JSONObject.NULL)
                                .put("serverTimeMs", System.currentTimeMillis())
                                .put("scopes", org.json.JSONArray().apply { device.scopes.sorted().forEach { put(it) } })
                                .toString()).apply { addHeader("Cache-Control", "no-store") }
                        }
                    }
                    path == "/notification-summary" && session.method == Method.GET -> {
                        if (!isExpectedHost(session) || !isAuthorized(session, SCOPE_NOTIFICATIONS)) {
                            newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", "{\"ok\":false}").apply { addHeader("Cache-Control", "no-store") }
                        } else {
                            val counts = context?.applicationContext?.let { HayalNotificationListener.phoneSummary(it) }
                            val summary = JSONObject().put("available", counts != null)
                            if (counts != null) summary.put("total", counts.first).put("unread", counts.second)
                            if (!isAuthorized(session, SCOPE_NOTIFICATIONS)) {
                                newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", "{\"ok\":false}").apply { addHeader("Cache-Control", "no-store") }
                            } else {
                                newFixedLengthResponse(Response.Status.OK, "application/json", summary.toString()).apply { addHeader("Cache-Control", "no-store") }
                            }
                        }
                    }
                    path in setOf("/watch-queue/propose","/watch-queue/status") -> {
                        fun reply(status:Response.Status,body:JSONObject)=newFixedLengthResponse(status,"application/json",body.toString()).apply{addHeader("Cache-Control","no-store")}
                        val denied=JSONObject().put("ok",false)
                        val app=context?.applicationContext
                        val device=browserDeviceSession(session)
                        if(session.method!=Method.POST||app==null||device==null||device.guestMinutes>0||!isExpectedHost(session)||!isSameOrigin(session)||!isAuthorized(session,SCOPE_MEDIA)||!watchOwnerAllowed(app))
                            reply(Response.Status.FORBIDDEN,denied)
                        else{
                            val input=runCatching{
                                require((session.headers["content-length"]?.toLongOrNull()?:0L) in 1L..4096L&&session.headers["content-type"]?.substringBefore(';')?.trim()?.equals("application/json",true)==true)
                                val fields=HashMap<String,String>();session.parseBody(fields)
                                val body=JSONObject(fields["postData"].orEmpty())
                                if(path=="/watch-queue/propose")require(body.keys().asSequence().toSet()==setOf("url","title")&&body.opt("url") is String&&body.opt("title") is String)
                                else require(body.keys().asSequence().toSet()==setOf("id")&&body.opt("id") is String&&body.getString("id").matches(Regex("[a-f0-9-]{36}")))
                                body
                            }.getOrNull()
                            synchronized(HayTvPhoneRemote){
                                if(input==null)reply(Response.Status.BAD_REQUEST,denied)
                                else if(browserDeviceSession(session)!==device||deviceSessions[device.id]!==device||!device.approved||device.guestMinutes>0||!isAuthorized(session,SCOPE_MEDIA)||!watchOwnerAllowed(app))
                                    reply(Response.Status.FORBIDDEN,denied)
                                else{
                                    if(path=="/watch-queue/propose"&&device.watchQueueGrant==null)device.watchQueueGrant=HayCastWatchGrant()
                                    val grant=device.watchQueueGrant
                                    fun authorized()=grant!=null&&browserDeviceSession(session)===device&&isAuthorized(session,SCOPE_MEDIA)&&currentWatchGrant(device,grant,app)
                                    if(grant==null||!authorized())reply(Response.Status.FORBIDDEN,denied)
                                    else if(path=="/watch-queue/propose"){
                                        val (outcome,id)=watchQueue.propose(grant,input.getString("url"),input.getString("title"),::authorized)
                                        val response=JSONObject().put("ok",outcome==HayCastWatchQueue.Status.PENDING).put("status",outcome.name.lowercase(Locale.ROOT))
                                        if(id!=null)response.put("id",id)
                                        reply(if(outcome==HayCastWatchQueue.Status.PENDING)Response.Status.OK else Response.Status.BAD_REQUEST,response)
                                    }else{
                                        val outcome=watchQueue.status(grant,input.getString("id"),::authorized)
                                        if(outcome==HayCastWatchQueue.Status.DENIED)reply(Response.Status.FORBIDDEN,denied)
                                        else reply(Response.Status.OK,JSONObject().put("ok",true).put("status",outcome.name.lowercase(Locale.ROOT)))
                                    }
                                }
                            }
                        }
                    }
                    path in setOf("/resume/read","/resume/submit") -> {
                        fun reply(status:Response.Status,body:JSONObject)=newFixedLengthResponse(status,"application/json",body.toString()).apply{addHeader("Cache-Control","no-store")}
                        val denied=JSONObject().put("ok",false)
                        val app=context?.applicationContext
                        val device=browserDeviceSession(session)
                        val grant=device?.mediaResumeGrant
                        val owner=transferOwner(session)
                        val files=transferStore
                        fun authorized()=app!=null&&device!=null&&grant!=null&&files!=null&&transferStore===files&&
                            layoutOwnerMode&&server!=null&&AdvancedPrefs.get(app).profile==HayalProfile.MAIN&&
                            HayalSections.enabled(app,"cast")&&HayalSections.enabled(app,"player")&&
                            deviceSessions[device.id]===device&&device.mediaResumeGrant===grant&&browserDeviceSession(session)===device&&
                            device.approved&&!device.isRelay&&device.guestMinutes==0&&owner.isNotBlank()&&transferOwner(session)==owner&&
                            isExpectedHost(session)&&isSameOrigin(session)&&session.headers["x-haycast-media-resume"]=="1"&&
                            !session.parameters.containsKey("token")&&!session.parameters.containsKey("clientId")&&
                            isAuthorized(session,SCOPE_MEDIA)&&isAuthorized(session,SCOPE_MEDIA_RESUME)
                        if(session.method!=Method.POST||app==null||device==null||grant==null||files==null||!authorized())
                            reply(Response.Status.FORBIDDEN,denied)
                        else{
                            val data=runCatching{
                                require((session.headers["content-length"]?.toLongOrNull()?:0L) in 1L..1024L&&session.headers["content-type"]?.substringBefore(';')?.trim()?.equals("application/json",true)==true)
                                val raw=HashMap<String,String>();session.parseBody(raw)
                                JSONObject(raw["postData"].orEmpty()).also{obj->
                                    val keys=if(path=="/resume/read")setOf("id","digest")else setOf("id","digest","revision","positionMs","durationMs")
                                    require(obj.keys().asSequence().toSet()==keys&&obj.opt("id") is String&&obj.opt("digest") is String)
                                    require(obj.getString("id").matches(Regex("[a-f0-9]{32}"))&&obj.getString("digest").matches(Regex("[a-f0-9]{64}")))
                                    if(path=="/resume/submit"){
                                        require(obj.opt("revision") is String&&obj.getString("revision").let{it=="0"||it.matches(Regex("[a-f0-9-]{36}"))})
                                        require(obj.opt("positionMs").let{it is Int||it is Long}&&obj.opt("durationMs").let{it is Int||it is Long})
                                        require(HayCastLocalResumePolicy.position(obj.getLong("positionMs"),obj.getLong("durationMs"))!=null)
                                    }
                                }
                            }.getOrNull()
                            if(data==null)reply(Response.Status.BAD_REQUEST,denied)
                            else if(path=="/resume/read"){
                                val id=data.getString("id");val digest=data.getString("digest")
                                synchronized(HayTvPhoneRemote){if(authorized())grant.lease=null}
                                val read=HayCastLocalResumeBridge.readPhone(app,files,owner,id,digest,::authorized)
                                synchronized(HayTvPhoneRemote){
                                    if(!authorized())reply(Response.Status.FORBIDDEN,denied)
                                    else if(read==null)reply(Response.Status.BAD_REQUEST,denied)
                                    else{
                                        grant.lease=MediaResumeLease(id,digest,read.revision,android.os.SystemClock.elapsedRealtime())
                                        val position=read.position?.let{JSONObject().put("positionMs",it.positionMs).put("durationMs",it.durationMs)}
                                        reply(Response.Status.OK,JSONObject().put("ok",true).put("revision",read.revision)
                                            .put("position",position?:JSONObject.NULL).put("leaseMs",MEDIA_RESUME_LEASE_MS))
                                    }
                                }
                            }else{
                                val id=data.getString("id");val digest=data.getString("digest");val revision=data.getString("revision")
                                val lease=synchronized(HayTvPhoneRemote){grant.lease?.takeIf{authorized()&&it.id==id&&it.digest==digest&&it.revision==revision&&
                                    android.os.SystemClock.elapsedRealtime()-it.issuedAt in 0L until MEDIA_RESUME_LEASE_MS}}
                                fun leaseAuthorized()=lease!=null&&authorized()&&grant.lease===lease&&android.os.SystemClock.elapsedRealtime()-lease.issuedAt in 0L until MEDIA_RESUME_LEASE_MS
                                if(lease==null||!leaseAuthorized())reply(Response.Status.BAD_REQUEST,denied)
                                else{
                                    val accepted=HayCastLocalResumeBridge.submitPhone(app,files,owner,id,digest,revision,data.getLong("positionMs"),data.getLong("durationMs"),
                                        authorized=::leaseAuthorized,commitGuard={action->
                                            synchronized(HayTvPhoneRemote){
                                                if(!leaseAuthorized())false
                                                else action().also{if(it)grant.lease=null}
                                            }
                                        })
                                    synchronized(HayTvPhoneRemote){
                                        if(!authorized())reply(Response.Status.FORBIDDEN,denied)
                                        else if(accepted)reply(Response.Status.OK,JSONObject().put("ok",true).put("state","pending"))
                                        else reply(Response.Status.BAD_REQUEST,denied)
                                    }
                                }
                            }
                        }
                    }
                    path in setOf("/layout/catalog","/layout/propose","/layout/status") -> {
                        fun reply(status:Response.Status,body:JSONObject)=newFixedLengthResponse(status,"application/json",body.toString()).apply{addHeader("Cache-Control","no-store")}
                        val denied=JSONObject().put("ok",false)
                        val app=context?.applicationContext
                        val device=browserDeviceSession(session)
                        val grant=device?.layoutGrant
                        val methodOk=if(path=="/layout/propose")session.method==Method.POST else session.method==Method.GET
                        fun authorized()=app!=null&&device!=null&&grant!=null&&browserDeviceSession(session)===device&&
                            isExpectedHost(session)&&session.headers["x-haycast-layout-proposal"]=="1"&&
                            !session.parameters.containsKey("token")&&!session.parameters.containsKey("clientId")&&
                            (session.headers["origin"]==null||isSameOrigin(session))&&
                            (session.method!=Method.POST||isSameOrigin(session))&&isAuthorized(session,SCOPE_LAYOUT_PROPOSAL)&&
                            layoutGrantCurrent(device,grant,app)
                        if(!methodOk||app==null||device==null||grant==null||!authorized())reply(Response.Status.FORBIDDEN,denied)
                        else{
                            val proposal=if(path=="/layout/propose")runCatching{
                                require((session.headers["content-length"]?.toLongOrNull()?:0L) in 1L..2048L&&session.headers["content-type"]?.substringBefore(';')?.trim()?.equals("application/json",true)==true)
                                val fields=HashMap<String,String>();session.parseBody(fields)
                                val body=JSONObject(fields["postData"].orEmpty())
                                require(body.length()==1&&body.opt("proposal") is String)
                                val value=body.getString("proposal")
                                require(value.length<=2048&&value.all{it=='\n'||it.code in 32..126})
                                value.toByteArray(Charsets.US_ASCII)
                            }.getOrNull()else null
                            synchronized(HayTvPhoneRemote){
                                if(!authorized())reply(Response.Status.FORBIDDEN,denied)
                                else when(path){
                                    "/layout/catalog"->{
                                        val snapshot=HayCastLayoutProposalAdapter.snapshot(app)
                                        if(snapshot==null)reply(Response.Status.BAD_REQUEST,denied)
                                        else reply(Response.Status.OK,JSONObject().put("ok",true).put("theme",snapshot.themeId)
                                            .put("visible",JSONArray(HayCastLayoutProposalPolicy.visibleKeys.sorted()))
                                            .put("size",JSONArray(HayCastLayoutProposalPolicy.sizeKeys.sorted()))
                                            .put("shelves",JSONArray(UnifiedHomeSections.defaultShelfOrder)))
                                    }
                                    "/layout/status"->{
                                        val id=session.parameters["id"]?.firstOrNull().orEmpty()
                                        if(!id.matches(Regex("[a-f0-9-]{36}")))reply(Response.Status.BAD_REQUEST,denied)
                                        else{
                                            val status=layoutQueue.status(grant,id,::authorized)
                                            if(status==HayCastLayoutProposalQueue.Status.DENIED)reply(Response.Status.FORBIDDEN,denied)
                                            else reply(Response.Status.OK,JSONObject().put("ok",true).put("status",status.name.lowercase(Locale.ROOT)))
                                        }
                                    }
                                    else->if(proposal==null)reply(Response.Status.BAD_REQUEST,denied)
                                    else{
                                        val (status,id)=layoutQueue.propose(grant,proposal,{HayCastLayoutProposalAdapter.snapshot(app)?.themeId},::authorized)
                                        val body=JSONObject().put("ok",status==HayCastLayoutProposalQueue.Status.PENDING).put("status",status.name.lowercase(Locale.ROOT))
                                        if(id!=null)body.put("id",id)
                                        reply(if(status==HayCastLayoutProposalQueue.Status.PENDING)Response.Status.OK else Response.Status.BAD_REQUEST,body)
                                    }
                                }
                            }
                        }
                    }
                    path == "/notification-read-state" && session.method in setOf(Method.GET,Method.POST) -> {
                        fun reply(status:Response.Status,json:JSONObject)=newFixedLengthResponse(status,"application/json",json.toString()).apply{addHeader("Cache-Control","no-store")}
                        val denied=JSONObject().put("ok",false)
                        val app=context?.applicationContext
                        val device=browserDeviceSession(session)
                        // Local-only separately granted capability; count-only permission is never enough.
                        fun authorized()=app!=null&&device!=null&&!device.isRelay&&device.guestMinutes==0&&
                            AdvancedPrefs.get(app).profile==HayalProfile.MAIN&&HayalSections.enabled(app,"cast")&&
                            deviceSessions[device.id]===device&&token==accessToken&&isExpectedHost(session)&&
                            session.headers["x-haycast-read-state"]=="1"&&
                            (session.headers["origin"]==null||isSameOrigin(session))&&
                            (session.method!=Method.POST||isSameOrigin(session))&&
                            isAuthorized(session,SCOPE_NOTIFICATION_READ)
                        if(app==null||device==null||!authorized())reply(Response.Status.FORBIDDEN,denied)
                        else {
                            val data=if(session.method==Method.POST)runCatching {
                                require((session.headers["content-length"]?.toLongOrNull()?:0L) in 1L..512L&&session.headers["content-type"]?.substringBefore(';')?.trim()?.equals("application/json",true)==true)
                                val files=HashMap<String,String>();session.parseBody(files)
                                JSONObject(files["postData"].orEmpty()).also{body->
                                    require(body.length()==3&&body.opt("snapshot") is String&&body.opt("id") is String&&body.opt("read") is Boolean)
                                }
                            }.getOrNull() else null
                            synchronized(HayTvPhoneRemote){
                                if(!authorized())reply(Response.Status.FORBIDDEN,denied)
                                else if(session.method==Method.GET){
                                    val rows=HayalNotificationListener.phoneReadRows(app)
                                    if(rows==null||!authorized()){
                                        device.notificationReadLease.clear()
                                        reply(Response.Status.FORBIDDEN,denied)
                                    }else{
                                        val snapshot=device.notificationReadLease.issue(rows,android.os.SystemClock.elapsedRealtime())
                                        val publicRows=JSONArray()
                                        snapshot.rows.forEach{row->publicRows.put(JSONObject().put("id",row.id).put("read",row.read))}
                                        if(!authorized()){device.notificationReadLease.clear();reply(Response.Status.FORBIDDEN,denied)}
                                        else reply(Response.Status.OK,JSONObject().put("ok",true).put("snapshot",snapshot.token).put("items",publicRows))
                                    }
                                }else if(data==null)reply(Response.Status.BAD_REQUEST,denied)
                                else{
                                    val snapshot=data.getString("snapshot");val id=data.getString("id")
                                    val wanted=data.getBoolean("read")
                                    val entry=if(snapshot.matches(Regex("[a-f0-9]{48}"))&&id.matches(Regex("[a-f0-9]{48}")))
                                        device.notificationReadLease.take(snapshot,id,android.os.SystemClock.elapsedRealtime()) else null
                                    if(entry==null||!authorized()||!HayalNotificationListener.applyPhoneRead(app,entry.value,entry.expectedRead,wanted,::authorized))
                                        reply(Response.Status.BAD_REQUEST,denied.put("refresh",true))
                                    else reply(Response.Status.OK,JSONObject().put("ok",true).put("read",wanted))
                                }
                            }
                        }
                    }
                    path == "/status" && session.method == Method.GET -> {
                        val canViewPlayer = isAuthorized(session, SCOPE_PLAYER)
                        val canRemote = isAuthorized(session, SCOPE_REMOTE)
                        if (!isExpectedHost(session) || (!canViewPlayer && !canRemote)) {
                            newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", JSONObject().put("ok", false).toString())
                        } else {
                            val ui = launcherStatus
                            val snapshot = JSONObject()
                                .put("page", ui.page)
                                .put("themeId", ui.themeId)
                                .put("playerEnabled", ui.playerEnabled)
                                .put("bookEnabled", ui.bookEnabled)
                                .put("tvName", android.os.Build.MODEL.take(80))
                                .put("accessibilityConnected", HayalRemoteAccessibilityService.connected)
                                .put("serverTimeMs", System.currentTimeMillis())
                            if(canRemote&&browserDeviceSession(session)?.guestMinutes==0&&context?.let{AdvancedPrefs.get(it).profile==HayalProfile.MAIN}==true)
                                currentPublicFocus(ui.page)?.let{snapshot.put("focusCode",it)}
                            if (canViewPlayer) {
                                val playback = playerStatus
                                snapshot.put("title", playback.title).put("kind", playback.kind)
                                    .put("program", playback.program).put("playing", playback.playing)
                                    .put("volumePercent", playback.volumePercent).put("muted", playback.muted).put("controlsLocked", playback.controlsLocked)
                                    .put("effectiveVolumePercent", playback.effectiveVolumePercent ?: JSONObject.NULL)
                                    .put("nightVolumeLimitPercent", playback.nightVolumeLimitPercent ?: JSONObject.NULL)
                                if(ui.page=="haytv"&&ui.playerEnabled){
                                    val valid=HayCastGuidePolicy.visible(playback.guide,System.currentTimeMillis())
                                    if(playback.guide!=null)snapshot.put("program",valid?.current?.title.orEmpty())
                                    if(valid!=null){
                                        val guideJson=JSONObject()
                                        fun encode(p:HayCastGuidePolicy.Program)=JSONObject().put("title",p.title).put("startMs",p.startMs).put("endMs",p.endMs)
                                        valid.current?.let{guideJson.put("current",encode(it))}
                                        valid.next?.let{guideJson.put("next",encode(it))}
                                        snapshot.put("guide",guideJson)
                                    }
                                }
                            }
                            if(canViewPlayer&&ui.page=="haytv"&&ui.playerEnabled&&layoutOwnerMode&&
                                isAuthorized(session,SCOPE_CONTENT)&&context?.let{AdvancedPrefs.get(it).profile==HayalProfile.MAIN}==true&&
                                browserDeviceSession(session)?.let{it.approved&&!it.isRelay&&it.guestMinutes==0}==true){
                                HayCastSecondScreenPolicy.visible(secondScreen,contentCatalog,android.os.SystemClock.elapsedRealtime(),System.currentTimeMillis())?.let{v->
                                    val channels=JSONArray();v.channels.forEach{c->channels.put(JSONObject().put("sourceId",c.sourceId)
                                        .put("id",c.id).put("title",c.title).put("active",c.active))}
                                    val upcoming=JSONArray();v.upcoming.forEach{e->upcoming.put(JSONObject().put("title",e.title)
                                        .put("startMs",e.startMs).put("endMs",e.endMs))}
                                    snapshot.put("secondScreen",JSONObject().put("channels",channels).put("upcoming",upcoming))
                                }
                            }
                            if(canRemote&&ui.page=="haybook"&&ui.bookEnabled&&context?.let{AdvancedPrefs.get(it).profile==HayalProfile.MAIN}==true){
                                bookStatus?.let{snapshot.put("book",JSONObject().put("kind","pdf").put("page",it.page).put("total",it.total))}
                                val bookDevice=browserDeviceSession(session)
                                if(bookDevice!=null&&!bookDevice.isRelay&&bookDevice.guestMinutes==0&&layoutOwnerMode&&bookDevice.bookControlGrant!=null&&isAuthorized(session,SCOPE_BOOK_CONTROL))HayCastBookControl.snapshot()?.let{b->snapshot.put("bookControl",JSONObject().put("generation",b.generation).put("page",b.page).put("total",b.total).put("zoom",b.zoom))}
                            }
                            newFixedLengthResponse(Response.Status.OK, "application/json", snapshot.toString()).apply {
                                addHeader("Cache-Control", "no-store")
                            }
                        }
                    }
                    path == "/disconnect" && session.method == Method.POST -> {
                        if (!isExpectedHost(session) || !isSameOrigin(session) || !isAuthorized(session)) {
                            newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", JSONObject().put("ok", false).toString())
                        } else {
                            revokeBrowserSession(session)
                            newFixedLengthResponse(Response.Status.OK, "application/json", JSONObject().put("ok", true).put("message", "Bağlantı sonlandırıldı.").toString()).apply {
                                addHeader("Set-Cookie", "haycast_session=; HttpOnly; SameSite=Strict; Path=/; Max-Age=0")
                                addHeader("Cache-Control", "no-store")
                            }
                        }
                    }
                    path == "/text" && session.method == Method.POST -> {
                        if (!isExpectedHost(session) || !isSameOrigin(session) || !isAuthorized(session, SCOPE_REMOTE)) {
                            newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", JSONObject().put("ok", false).toString())
                        } else if (!allowCommand()) {
                            newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", JSONObject().put("ok", false).put("error", "Çok hızlı istek gönderildi.").toString())
                        } else {
                            try {
                                val files = HashMap<String, String>()
                                session.parseBody(files)
                                val value = JSONObject(files["postData"].orEmpty()).optString("text").take(512)
                                if (value.isBlank() || value.any { it.code == 0 }) {
                                    newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json", JSONObject().put("ok", false).put("error", "Metin boş veya geçersiz.").toString())
                                } else if (mutableTextRequests.subscriptionCount.value == 0 || !mutableTextRequests.tryEmit(value)) {
                                    newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", JSONObject().put("ok", false).put("error", "Metin gönderilemiyor.").toString())
                                } else {
                                    newFixedLengthResponse(Response.Status.OK, "application/json", JSONObject().put("ok", true).put("message", "Metin TV'ye iletildi.").toString())
                                }
                            } catch (_: Exception) {
                                newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json", JSONObject().put("ok", false).toString())
                            }
                        }
                    }
                    path == "/command" && session.method == Method.POST -> {
                        if (!isExpectedHost(session) || !isSameOrigin(session) || !isAuthorized(session)) {
                            newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", "{\"ok\":false,\"error\":\"TV eşleştirmesi veya izin geçersiz.\"}")
                        } else if (!allowRemoteCommand(session)) {
                            newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", "{\"ok\":false,\"error\":\"Çok hızlı komut gönderildi.\"}")
                        } else {
                            try {
                                val files = HashMap<String, String>()
                                session.parseBody(files)
                                val body = files["postData"].orEmpty()
                                val action = JSONObject(body).optString("action")
                                val requiredScope = requiredScopeForAction(action)
                                if (!isAllowedRemoteAction(action)) {
                                    newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json", "{\"ok\":false}")
                                } else if (browserDeviceSession(session)?.guestMinutes?.let { it > 0 } == true && !HayCastGuestPolicy.allowsAction(action)) {
                                    newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", JSONObject().put("ok", false).put("error", "Misafir kumandasında bu tuş kapalı.").toString())
                                } else if (context != null && !HayalSections.enabled(context, "player") &&
                                    action in setOf("open_haytv", "epg", "pip", "sources", "channel_prev", "channel_next", "favorite_toggle", "lock_controls")) {
                                    newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", "{\"ok\":false,\"error\":\"HayPlayer TV ayarlarında kapalı.\"}")
                                } else if (context != null && !HayalSections.enabled(context, "book") &&
                                    (action == "open_haybook" || action.startsWith("book_"))) {
                                    newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", "{\"ok\":false,\"error\":\"HayBook TV ayarlarında kapalı.\"}")
                                } else if (!isAuthorized(session, requiredScope)) {
                                    newFixedLengthResponse(Response.Status.FORBIDDEN, "application/json", "{\"ok\":false,\"error\":\"Bu kumanda izni TV'de verilmedi.\"}")
                                } else if (action == "power" && mutablePowerRequests.subscriptionCount.value == 0) {
                                    newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", "{\"ok\":false,\"error\":\"TV erişilebilirlik servisi bağlı değil.\"}")
                                } else if (action == "power" && !mutablePowerRequests.tryEmit(Unit)) {
                                    newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", "{\"ok\":false}")
                                } else if (action != "power" && (mutableCommands.subscriptionCount.value == 0 || !mutableCommands.tryEmit(action))) {
                                    newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json", "{\"ok\":false,\"error\":\"TV komut kuyruğu şu anda meşgul.\"}")
                                } else {
                                    newFixedLengthResponse(Response.Status.OK, "application/json", "{\"ok\":true}")
                                }
                            } catch (_: Exception) {
                                newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json", "{\"ok\":false}")
                            }
                        }
                    }
                    else -> newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Not found")
                }
            }
        }
        instance.start(5_000, false)
        server = instance
        val ip = localIpv4Address(context) ?: run {
            stop()
            error("Wi-Fi veya Ethernet ağının yerel IPv4 adresi bulunamadı. VPN bağlantısını kapatıp aynı ağa bağlı olduğunu kontrol et.")
        }
        serverHostAddress = ip
        activeConnectionUrl = "http://$ip:${instance.listeningPort}/pair#token=$token"
        context?.applicationContext?.let { HayCastDiscovery.advertise(it, instance.listeningPort) }
        return activeConnectionUrl to token
    }

    // Single owner for manual/automatic relay start, stop and reconnect.
    @Synchronized
    fun enableRelay(context: Context) {
        if (server == null || relayEnabled) return
        relayEnabled = true
        val relayContext = context.applicationContext
            val generation = ++relayStartGeneration
            Thread({
                var retryDelayMs = 1_500L
                while (relayEnabled && generation == relayStartGeneration) {
                    if (HayCastRelayClient.isConnected()) {
                        try {
                            Thread.sleep(2_000L)
                        } catch (_: InterruptedException) {
                            return@Thread
                        }
                        continue
                    }
                    try {
                        relayStatusText = "Güvenli internet rölesine bağlanılıyor…"
                        HayCastRelayClient.start(relayContext, ::registerRelayPairing, ::handleRelayRpc)
                        if (generation != relayStartGeneration) {
                            return@Thread
                        }
                        restoreRelayDevices()
                        relayStatusText = "Güvenli internet rölesi hazır."
                        retryDelayMs = 1_500L
                    } catch (error: Exception) {
                        if (generation != relayStartGeneration) return@Thread
                        relayStatusText = "İnternet rölesi yeniden bağlanacak: ${error.message ?: "bağlantı hatası"}"
                        try {
                            Thread.sleep(retryDelayMs)
                        } catch (_: InterruptedException) {
                            return@Thread
                        }
                        retryDelayMs = (retryDelayMs * 2L).coerceAtMost(30_000L)
                    }
                }
            }, "HayCast-Relay-Supervisor").apply { isDaemon = true; start() }

    }

    @Synchronized
    fun disableRelay() {
        relayEnabled = false
        relayStartGeneration += 1L
        HayCastRelayClient.stop()
        HayCastBleBridge.stop()
        relayStatusText = "İnternet rölesi kapalı."
    }

    @Synchronized
    fun stop() {
        HayCastDiscovery.stopAdvertising()
        pairingPin = ""
        pinFailures = 0
        disableRelay()
        runCatching { server?.stop() }
        server = null
        serverHostAddress = ""
        activeConnectionUrl = ""
        accessToken = ""
        sessionExpiresAt = 0L
        invitation=null
        deviceSessions.values.forEach { it.closeLive() }
        deviceSessions.clear()
        layoutQueue.clear()
        watchQueue.clear()
        HayalRemoteAccessibilityService.hideHayCastPointer()
        lastCommandAt = 0L
        screenSnapshot = null
        screenError = ""
        publicFocus=null
        // The remote server lifecycle is independent of the active Player composition.
        // Player disposal, not QR regeneration, clears its published playback state.
        contentCatalog = emptyList()
        secondScreen=null
    }

    private fun requestScreenSnapshot(timeoutMs: Long): ByteArray? {
        if (mutableScreenCaptureRequests.subscriptionCount.value == 0) {
            screenError = "TV'de HayalOS Erişilebilirlik hizmetini etkinleştir."
            return null
        }
        val latch = CountDownLatch(1)
        screenCaptureLatch = latch
        screenSnapshot = null
        screenError = "TV ekran görüntüsü alınıyor…"
        if (!mutableScreenCaptureRequests.tryEmit(Unit)) {
            screenCaptureLatch = null
            screenError = "Ekran görüntüsü isteği kuyruğa alınamadı."
            return null
        }
        latch.await(timeoutMs, TimeUnit.MILLISECONDS)
        if (screenCaptureLatch === latch) screenCaptureLatch = null
        return screenSnapshot
    }

    fun publishScreenSnapshot(bytes: ByteArray) {
        if (bytes.isNotEmpty() && bytes.size <= 1_500_000) {
            screenSnapshot = bytes
            screenError = ""
        } else {
            screenError = "Ekran görüntüsü boyutu desteklenmiyor."
        }
        screenCaptureLatch?.countDown()
    }

    fun publishScreenError(message: String) {
        screenError = message.take(180)
        screenSnapshot = null
        screenCaptureLatch?.countDown()
    }

    fun updateContentCatalog(context: Context, items: List<HayCastRemoteItem>) {
        val normalized = items.asSequence()
            .filter { it.sourceId.isNotBlank() && it.id.isNotBlank() && it.title.isNotBlank() }
            .distinctBy { it.sourceId + "|" + it.id }
            .take(200)
            .toList()
        contentCatalog = normalized
        val json = JSONArray().apply {
            normalized.forEach { item ->
                put(JSONObject()
                    .put("sourceId", item.sourceId)
                    .put("id", item.id)
                    .put("title", item.title)
                    .put("kind", item.kind)
                    .put("group", item.group))
            }
        }
        context.applicationContext.getSharedPreferences(CONTENT_PREFS, Context.MODE_PRIVATE)
            .edit().putString(CONTENT_KEY, json.toString()).apply()
    }

    private fun restoreContentCatalog(context: Context) {
        val stored = runCatching {
            val raw = context.getSharedPreferences(CONTENT_PREFS, Context.MODE_PRIVATE)
                .getString(CONTENT_KEY, "[]") ?: "[]"
            val json = JSONArray(raw)
            buildList {
                for (index in 0 until json.length()) {
                    val item = json.optJSONObject(index) ?: continue
                    add(HayCastRemoteItem(
                        sourceId = item.optString("sourceId"),
                        id = item.optString("id"),
                        title = item.optString("title"),
                        kind = item.optString("kind"),
                        group = item.optString("group")
                    ))
                }
            }
        }.getOrDefault(emptyList())
        if (stored.isNotEmpty()) {
            contentCatalog = stored
            return
        }
        val cachedHomeItems = IptvHomeContentRepository.read(context).map {
            HayCastRemoteItem(it.sourceId, it.id, it.title, it.kind, it.group)
        }
        if (cachedHomeItems.isNotEmpty()) updateContentCatalog(context, cachedHomeItems)
    }

    fun updatePlayerStatus(title: String, kind: String, program: String, playing: Boolean, volumePercent: Int = 100, muted: Boolean = false, controlsLocked: Boolean = false, effectiveVolumePercent: Int? = null, nightVolumeLimitPercent: Int? = null, guide:HayCastGuidePolicy.Snapshot?=null) {
        playerStatus = HayCastPlayerStatus(title.take(180), kind.take(24), program.take(180), playing, volumePercent.coerceIn(0, 100), muted, controlsLocked, effectiveVolumePercent?.coerceIn(0, 100), nightVolumeLimitPercent?.coerceIn(10, 50),guide)
    }

    fun updateBookStatus(status:HayCastBookStatusPolicy.Page?){bookStatus=status}

    @Synchronized fun updateLauncherStatus(page: String, themeId: String, playerEnabled: Boolean, bookEnabled: Boolean) {
        // Only coarse screen and public theme identifiers are exposed to paired remote users.
        val safePage = when (page) {
            "haytv", "haybook", "haycast", "apps", "settings", "home" -> page
            else -> "other"
        }
        if(safePage!="haybook"||!bookEnabled){bookStatus=null;HayCastBookControl.revoke()}
        if(launcherStatus.page!=safePage)publicFocus=null
        launcherStatus = HayCastLauncherStatus(safePage, themeId.take(48), playerEnabled, bookEnabled)
    }

    /** Never preserve an accessibility node label or arbitrary focused text. */
    @Synchronized fun publishPublicFocus(section:String,key:String,owner:Any){
        val code=HayCastPublicFocusPolicy.code(section,key)
        publicFocus=if(layoutOwnerMode&&code!=null&&HayCastPublicFocusPolicy.visibleOnPage(code,launcherStatus.page))
            PublicFocusSnapshot(code,owner,android.os.SystemClock.elapsedRealtime())else null
    }
    @Synchronized fun clearPublicFocus(owner:Any?=null){
        if(owner==null||publicFocus?.owner===owner)publicFocus=null
    }
    @Suppress("UNUSED_PARAMETER")
    fun publishRemoteFocus(label:String){clearPublicFocus()}
    private fun currentPublicFocus(page:String):String?{
        val snapshot=publicFocus?:return null
        return snapshot.code.takeIf{layoutOwnerMode&&android.os.SystemClock.elapsedRealtime()-snapshot.updated in 0L..7000L&&HayCastPublicFocusPolicy.visibleOnPage(it,page)}
    }

    @Synchronized
    private fun revokeBrowserSession(session: NanoHTTPD.IHTTPSession) {
        browserDeviceSession(session)?.let { device ->
            deviceSessions.remove(device.id)?.closeLive()
            if (device.isRelay) device.relayTokenHash?.let { hash ->
                Thread({ HayCastRelayClient.revokeDevice(hash) }, "HayCast-Relay-Disconnect").start()
            }
        }
    }

    @Synchronized
    private fun revokeAllSessions() {
        deviceSessions.values.forEach { it.closeLive() }
        deviceSessions.clear()
        layoutQueue.clear()
        watchQueue.clear()
        HayalRemoteAccessibilityService.hideHayCastPointer()
    }

    @Synchronized
    private fun pruneBrowserSessions(now: Long = System.currentTimeMillis()) {
        deviceSessions.values
            .filter { device ->
                when {
                    device.approved && !device.guestActive(now) -> true
                    device.approved && device.isRelay -> false
                    device.approved -> now - device.createdAt >= 24L * 60 * 60 * 1000
                    else -> isPendingSessionExpired(device.createdAt, now)
                }
            }
            .forEach { if (deviceSessions.remove(it.id, it)) it.closeLive() }
    }

    internal fun isPendingSessionExpired(createdAt: Long, now: Long): Boolean =
        now >= createdAt && now - createdAt >= PENDING_SESSION_TTL_MS

    internal fun isTransferOwnedBy(recordedOwner: String?, requesterOwner: String): Boolean =
        requesterOwner.isNotBlank() && recordedOwner == requesterOwner

    private fun isExpectedHost(session: NanoHTTPD.IHTTPSession): Boolean {
        val port = server?.listeningPort ?: return false
        val expected = "${serverHostAddress}:$port"
        return session.headers["host"]?.equals(expected, ignoreCase = true) == true
    }

    private fun isSameOrigin(session: NanoHTTPD.IHTTPSession): Boolean {
        val host = session.headers["host"] ?: return false
        val origin = session.headers["origin"] ?: return false
        return origin.trimEnd('/').equals("http://$host", ignoreCase = true)
    }

    @Synchronized
    private fun allowRemoteCommand(session: NanoHTTPD.IHTTPSession): Boolean {
        val device = browserDeviceSession(session) ?: return false
        return synchronized(device) {
            val now = android.os.SystemClock.elapsedRealtime()
            if (now - device.lastRemoteCommandAt < 45L) false else {
                device.lastRemoteCommandAt = now
                true
            }
        }
    }

    @Synchronized private fun allowCommand(): Boolean {
        val now = System.currentTimeMillis()
        if (now - lastCommandAt < 55L) return false
        lastCommandAt = now
        return true
    }

    // Fragment bootstrap prevents the shared pairing token appearing in the HTTP URL.
    // Runtime LAN authorization is bound to the random HttpOnly per-browser cookie.
    internal fun isPairingTokenValid(expected: String, supplied: String, expiresAt: Long, now: Long): Boolean =
        expected.isNotBlank() && supplied.isNotBlank() && now <= expiresAt &&
            MessageDigest.isEqual(supplied.toByteArray(Charsets.UTF_8), expected.toByteArray(Charsets.UTF_8))

    internal fun isLocalCookieValid(approved: Boolean, createdAt: Long, expiresAt: Long, now: Long): Boolean =
        now >= createdAt && if (approved) now - createdAt < 24L * 60 * 60 * 1000 else
            now <= expiresAt && !isPendingSessionExpired(createdAt, now)

    private fun isTokenValid(session: NanoHTTPD.IHTTPSession): Boolean {
        val expected = accessToken
        val supplied = session.parameters["token"]?.firstOrNull().orEmpty()
        val now = System.currentTimeMillis()
        val device = browserDeviceSession(session)
        if (expected.isBlank() || device?.guestActive(now) == false) return false
        if (device != null && !device.isRelay) {
            return isLocalCookieValid(device.approved, device.createdAt, sessionExpiresAt, now) &&
                (device.approved||invitationActive()) &&
                (supplied.isBlank() || MessageDigest.isEqual(supplied.toByteArray(Charsets.UTF_8), expected.toByteArray(Charsets.UTF_8)) ||
                    device.localBootstrapHash?.let{MessageDigest.isEqual(invitationHash(supplied).toByteArray(Charsets.UTF_8),it.toByteArray(Charsets.UTF_8))}==true)
        }
        if (device?.isRelay == true && device.approved && !device.relayTokenHash.isNullOrBlank()) {
            return supplied.isNotBlank() && MessageDigest.isEqual(supplied.toByteArray(Charsets.UTF_8), expected.toByteArray(Charsets.UTF_8))
        }
        // Legacy QR bootstrap is accepted only while the original invitation is live.
        return HayCastInvitationPolicy.accepts(invitation,supplied,now,android.os.SystemClock.elapsedRealtime())
    }

    private fun localCookie(cookie: String) = "haycast_session=$cookie; HttpOnly; SameSite=Strict; Path=/"

    @Synchronized
    private fun pairLocalDevice(session:NanoHTTPD.IHTTPSession,generationToken:String,qr:String,pin:String):Pair<Boolean,BrowserDeviceSession?>{
        if(accessToken.isBlank()||accessToken!=generationToken)return false to null
        val accepted=if(qr.isNotBlank())HayCastInvitationPolicy.accepts(invitation,qr,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime())else verifyPairingPin(pin)
        return if(accepted)true to getOrCreateLocalDevice(session,generationToken)else false to null
    }

    @Synchronized
    private fun getOrCreateLocalDevice(session: NanoHTTPD.IHTTPSession, generationToken: String,legacyBootstrap:Boolean=false): BrowserDeviceSession? {
        if (accessToken.isBlank() || accessToken != generationToken) return null
        pruneBrowserSessions()
        browserDeviceSession(session)?.takeIf { !it.isRelay && (it.approved||invitationActive()) }?.let { return it }
        if(!invitationActive()||(legacyBootstrap&&!isTokenValid(session)))return null
        val invite=invitation?:return null
        if (deviceSessions.size >= MAX_BROWSER_SESSIONS) return null
        val cookie = ByteArray(24).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        val name = session.headers["user-agent"].orEmpty().take(100).ifBlank { "Telefon / tarayıcı" }
        return BrowserDeviceSession(cookie, name, cookie, System.currentTimeMillis(),localBootstrapHash=invitationHash(invite.token)).also {
            deviceSessions[cookie] = it
            mutablePairingRequests.tryEmit(HayCastPairingRequest(cookie, name))
        }
    }

    private fun browserSessionCookie(session: NanoHTTPD.IHTTPSession): String? = session.headers["cookie"].orEmpty()
        .split(';').map { it.trim() }.firstOrNull { it.startsWith("haycast_session=") }
        ?.substringAfter('=')?.takeIf { it.matches(Regex("[a-f0-9]{48}")) }

    private fun browserDeviceSession(session: NanoHTTPD.IHTTPSession): BrowserDeviceSession? {
        val cookie = browserSessionCookie(session) ?: return null
        return deviceSessions.values.firstOrNull { it.cookie == cookie }
    }

    private fun isAuthorized(session: NanoHTTPD.IHTTPSession, requiredScope: String? = null): Boolean {
        val device = browserDeviceSession(session) ?: return false
        return device.approved && isTokenValid(session) && (device.guestMinutes == 0 || HayCastGuestPolicy.allowsPath(session.uri)) && (requiredScope == null || requiredScope in device.scopes)
    }

    internal fun isNativeGamepadAction(action: String): Boolean {
        if (action in NATIVE_GAMEPAD_ACTIONS) return true
        val parts = action.split('_')
        return parts.size == 4 && parts[0] == "axis" && parts[1] in setOf("l", "r") &&
            parts[2].toIntOrNull()?.let { it in -100..100 } == true &&
            parts[3].toIntOrNull()?.let { it in -100..100 } == true && action.length <= 20
    }

    internal fun isAllowedRemoteAction(action: String): Boolean = action in ALLOWED_ACTIONS ||
        (action.length == 7 && action.startsWith("digit_") && action.last() in '0'..'9') || isNativeGamepadAction(action)

    internal fun isPlayerRemoteAction(action: String): Boolean = action in PLAYER_ACTIONS

    internal fun requiredScopeForAction(action: String): String = when {
        action in PLAYER_ACTIONS -> SCOPE_PLAYER
        action in APP_ACTIONS -> SCOPE_APPS
        else -> SCOPE_REMOTE
    }

    internal fun sanitizeApprovedScopes(scopes: Set<String>): Set<String> = scopes.intersect(ALL_SCOPES)

    @Synchronized
    fun approvePairing(requestId: String, scopes: Set<String> = setOf(SCOPE_REMOTE), ownerContext:Context?=null) {
        val device = deviceSessions[requestId] ?: return
        if (!device.approved && !device.processing && device.guestMinutes == 0 && (device.isRelay || (invitationActive()&&isLocalCookieValid(false, device.createdAt, sessionExpiresAt, System.currentTimeMillis())))) {
            device.scopes = localReadScopes(device,scopes,ownerContext)
            if (device.isRelay && device.scopes.isNotEmpty()) {
                device.processing = true
                Thread({
                    val tokenHash = HayCastRelayClient.approvePairing(requestId, device.scopes)
                    if (tokenHash.isNullOrBlank()) {
                        deviceSessions.remove(requestId)
                    } else {
                        device.relayTokenHash = tokenHash
                        device.approved = true
                    }
                    device.processing = false
                }, "HayCast-Relay-Approve").start()
            } else {
                device.approved = device.scopes.isNotEmpty()
                if(device.approved&&SCOPE_LAYOUT_PROPOSAL in device.scopes&&!device.isRelay)device.layoutGrant=HayCastLayoutGrant()
                if(device.approved&&!device.isRelay&&SCOPE_MEDIA_RESUME in device.scopes&&SCOPE_MEDIA in device.scopes)device.mediaResumeGrant=MediaResumeGrant()
                if(device.approved&&!device.isRelay&&SCOPE_BOOK_CONTROL in device.scopes&&SCOPE_REMOTE in device.scopes)device.bookControlGrant=Any()
            }
        }
    }

    /** Explicit owner action. Network work only from Dispatchers.IO; never approve a guest as a normal fallback. */
    fun approveGuestPairing(context: Context, requestId: String, minutes: Int): Boolean {
        fun owner() = AdvancedPrefs.get(context).profile == HayalProfile.MAIN && HayalSections.enabled(context, "cast")
        if (!owner() || minutes !in HayCastGuestPolicy.allowedMinutes) return false
        val device = synchronized(this) {
            val pending = deviceSessions[requestId] ?: return false
            if (pending.approved || pending.processing || !owner()) return false
            val now = System.currentTimeMillis()
            if (isPendingSessionExpired(pending.createdAt, now)) return false
            if (!pending.isRelay) {
                if (!invitationActive() || !isLocalCookieValid(false, pending.createdAt, sessionExpiresAt, now)) return false
                val window = HayCastGuestPolicy.create(minutes, now, android.os.SystemClock.elapsedRealtime()) ?: return false
                pending.guestMinutes = minutes
                pending.guestWindow = window
                pending.scopes = setOf(SCOPE_REMOTE)
                pending.approved = true
                return true
            }
            pending.guestMinutes = minutes
            pending.processing = true
            pending
        }
        val approval = HayCastRelayClient.approveGuestPairing(requestId, minutes)
        val accepted = synchronized(this) {
            device.processing = false
            if (approval == null || deviceSessions[requestId] !== device || !owner()) {
                device.guestMinutes = 0
                false
            } else {
                device.guestMinutes = minutes
                device.scopes = setOf(SCOPE_REMOTE)
                device.relayExpiresAt = approval.expiresAt
                device.relayTokenHash = approval.deviceId
                device.approved = true
                true
            }
        }
        if (!accepted && approval != null) {
            // This exact newly created guest grant must not survive the cancelled/stale owner action.
            HayCastRelayClient.revokeDevice(approval.deviceId)
            deviceSessions.remove(requestId,device)
        }
        return accepted
    }

    fun rejectPairing(requestId: String) {
        val device = deviceSessions.remove(requestId)
        if (device?.isRelay == true) Thread({ HayCastRelayClient.rejectPairing(requestId) }, "HayCast-Relay-Reject").start()
    }

    @Synchronized
    fun registerRelayPairing(requestId: String, deviceName: String) {
        if (requestId.isBlank() || deviceSessions.containsKey(requestId)) return
        pruneBrowserSessions()
        if (deviceSessions.size >= MAX_BROWSER_SESSIONS) {
            Thread({ HayCastRelayClient.rejectPairing(requestId) }, "HayCast-Relay-Reject-Capacity").start()
            return
        }
        val bytes = ByteArray(24).also { SecureRandom().nextBytes(it) }
        val cookie = bytes.joinToString("") { "%02x".format(it) }
        val safeName = deviceName.trim().take(100).ifBlank { "Telefon / tablet" }
        deviceSessions[requestId] = BrowserDeviceSession(requestId, safeName, cookie, System.currentTimeMillis(), isRelay = true)
        mutablePairingRequests.tryEmit(HayCastPairingRequest(requestId, safeName, isRelay = true))
    }

    fun pendingPairings(): List<HayCastPairingRequest> {
        val now = System.currentTimeMillis()
        pruneBrowserSessions(now)
        return deviceSessions.values.filter { !it.approved && (!it.processing || it.guestMinutes > 0) && (it.isRelay||invitationActive()) && now - it.createdAt <= SESSION_TTL_MS }
            .sortedBy { it.createdAt }
            .map { HayCastPairingRequest(it.id, it.deviceName, it.isRelay) }
    }

    fun pairedDevices(): List<HayCastPairedDevice> = deviceSessions.values
        .filter { it.approved && it.guestActive() && (it.isRelay || System.currentTimeMillis() - it.createdAt < 24L * 60 * 60 * 1000) }
        .sortedByDescending { it.createdAt }
        .map { HayCastPairedDevice(it.id, it.deviceName, it.scopes, it.createdAt, it.isRelay, it.guestMinutes, it.sessionExpiry()) }

    fun restoreRelayDevices() {
        val priorApproved = deviceSessions.values.filter { it.isRelay && it.approved }
        val devices = HayCastRelayClient.listDevices() ?: return
        val activeHashes = mutableSetOf<String>()
        val now = System.currentTimeMillis()
        for (index in 0 until devices.length()) {
            val item = devices.optJSONObject(index) ?: continue
            val id = item.optString("id")
            if (!id.matches(Regex("[a-f0-9]{64}")) || item.optBoolean("revoked") || item.optLong("expires", 0L) <= now) continue
            val scopesJson = item.optJSONArray("scopes") ?: JSONArray()
            val scopes = buildSet {
                for (scopeIndex in 0 until scopesJson.length()) {
                    scopesJson.optString(scopeIndex).takeIf { it in ALL_SCOPES&&it!=SCOPE_NOTIFICATION_READ&&it!=SCOPE_LAYOUT_PROPOSAL&&it!=SCOPE_MEDIA_RESUME&&it!=SCOPE_BOOK_CONTROL }?.let { add(it) }
                }
            }
            val guestMinutes = item.optInt("guestMinutes", 0)
            val expiresAt = item.optLong("expires", 0L)
            if (scopes.isEmpty() || guestMinutes != 0 && (guestMinutes !in HayCastGuestPolicy.allowedMinutes || scopes != setOf(SCOPE_REMOTE))) continue
            val existing = deviceSessions.values.firstOrNull { it.isRelay && it.relayTokenHash == id }
            if (existing != null && existing.guestMinutes != guestMinutes) continue
            activeHashes.add(id)
            if (existing != null) {
                val hadScreen = SCOPE_SCREEN in existing.scopes
                synchronized(this){if(existing.scopes!=scopes){revokeWatchQueueGrant(existing);revokePointerGrant(existing)};existing.scopes=scopes;existing.relayExpiresAt=expiresAt}
                if (hadScreen && SCOPE_SCREEN !in scopes) {
                    publishRelaySignal(JSONObject().put("phoneHash", id).put("kind", "ice")
                        .put("signal", JSONObject().put("type", "viewer_disconnected")))
                }
                continue
            }
            deviceSessions.putIfAbsent(
                id,
                BrowserDeviceSession(
                    id = id,
                    deviceName = item.optString("name", "Telefon / tablet"),
                    cookie = ByteArray(24).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) },
                    createdAt = item.optLong("created", now),
                    isRelay = true,
                    approved = true,
                    scopes = scopes,
                    relayTokenHash = id,
                    guestMinutes = guestMinutes,
                    relayExpiresAt = expiresAt
                )
            )
        }
        // Reconcile only after a successful server response; never clear sessions upon an I/O failure.
        priorApproved.filter { it.relayTokenHash?.let { hash -> hash !in activeHashes } == true }
            .forEach { device -> device.relayTokenHash?.let(::removeRevokedRelayDevice) }
    }

    @Synchronized fun removeRevokedRelayDevice(hash: String) {
        if (!hash.matches(Regex("[a-f0-9]{64}"))) return
        deviceSessions.values.filter { it.isRelay && it.relayTokenHash == hash }
            .forEach { if(deviceSessions.remove(it.id,it)){revokeWatchQueueGrant(it);revokePointerGrant(it);revokeBookControlGrant(it)} }
        // Authorization revocation also terminates an already-established peer-to-peer stream.
        publishRelaySignal(JSONObject().put("phoneHash", hash).put("kind", "ice")
            .put("signal", JSONObject().put("type", "viewer_disconnected")))
    }

    @Synchronized fun revokePairedDevice(deviceId: String): Boolean {
        val device = deviceSessions[deviceId] ?: return true
        if (device.isRelay) {
            val hash = device.relayTokenHash ?: return false
            if (!HayCastRelayClient.revokeDevice(hash)) return false
            removeRevokedRelayDevice(hash)
        }
        device.notificationReadLease.clear()
        deviceSessions.remove(deviceId, device)
        device.closeLive()
        return true
    }

    @Synchronized fun updatePairedDeviceScopes(deviceId: String, scopes: Set<String>, ownerContext:Context?=null): Boolean {
        val device = deviceSessions[deviceId] ?: return false
        val cleanScopes = localReadScopes(device,scopes,ownerContext)
        if (cleanScopes.isEmpty() || !device.guestActive() || device.guestMinutes > 0 && cleanScopes != setOf(SCOPE_REMOTE)) return false
        if (device.isRelay) {
            val hash = device.relayTokenHash ?: device.id
            if (!HayCastRelayClient.updateDeviceScopes(hash, cleanScopes)) return false
        }
        val removedScreen = SCOPE_SCREEN in device.scopes && SCOPE_SCREEN !in cleanScopes
        device.notificationReadLease.clear()
        revokeLayoutGrant(device)
        device.mediaResumeGrant=null
        revokeWatchQueueGrant(device)
        revokePointerGrant(device)
        revokeBookControlGrant(device)
        device.scopes = cleanScopes
        if (removedScreen) {
            device.closeLive()
            if (device.isRelay) device.relayTokenHash?.let { hash ->
                publishRelaySignal(JSONObject().put("phoneHash", hash).put("kind", "ice")
                    .put("signal", JSONObject().put("type", "viewer_disconnected")))
            }
        }
        if(!device.isRelay&&device.approved&&SCOPE_LAYOUT_PROPOSAL in cleanScopes)device.layoutGrant=HayCastLayoutGrant()
        if(!device.isRelay&&device.approved&&SCOPE_MEDIA_RESUME in cleanScopes&&SCOPE_MEDIA in cleanScopes)device.mediaResumeGrant=MediaResumeGrant()
        if(!device.isRelay&&device.approved&&SCOPE_BOOK_CONTROL in cleanScopes&&SCOPE_REMOTE in cleanScopes)device.bookControlGrant=Any()
        return true
    }

    fun handleRelayRpc(id: String, deviceHash: String, method: String, path: String, headers: JSONObject, body: String) {
        val device = deviceSessions.values.firstOrNull { it.isRelay && it.approved && it.guestActive() && it.relayTokenHash == deviceHash }
        val port = server?.listeningPort
        if (device == null || port == null || accessToken.isBlank()) {
            HayCastRelayClient.sendRpcResponse(JSONObject().put("type", "rpc_response").put("id", id).put("status", 403).put("body", "TV cihaz izni bulunamadı."))
            return
        }
        runCatching {
            val incoming = android.net.Uri.parse("http://127.0.0.1:$port$path")
            val query = incoming.buildUpon().clearQuery()
            incoming.queryParameterNames.filterNot { it == "token" }.forEach { key ->
                incoming.getQueryParameters(key).forEach { value -> query.appendQueryParameter(key, value) }
            }
            query.appendQueryParameter("token", accessToken)
            val localUrl = query.build().toString()
            val expectedHost = "$serverHostAddress:$port"
            val builder = Request.Builder().url(localUrl)
                .header("Host", expectedHost)
                .header("Origin", "http://$expectedHost")
                .header("Cookie", "haycast_session=${device.cookie}")
            if (method.equals("POST", true)) {
                val mediaType = headers.optString("content-type", "application/json").toMediaTypeOrNull()
                builder.post(body.toRequestBody(mediaType))
            } else builder.get()
            val client = OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(0, TimeUnit.MILLISECONDS)
                .callTimeout(0, TimeUnit.MILLISECONDS)
                .build()
            client.newCall(builder.build()).execute().use { response ->
                val responseHeaders = JSONObject()
                    .put("content-type", response.header("Content-Type") ?: "application/octet-stream")
                response.header("Content-Disposition")?.let { responseHeaders.put("content-disposition", it) }
                response.header("Cache-Control")?.let { responseHeaders.put("cache-control", it) }
                response.header("Content-Range")?.let { responseHeaders.put("content-range", it) }
                response.header("X-HayCast-Preview-Interval")?.let { responseHeaders.put("x-haycast-preview-interval",it) }
                if (!HayCastRelayClient.sendRpcResponse(JSONObject().put("type", "rpc_response_start").put("id", id)
                        .put("status", response.code).put("headers", responseHeaders).put("encoding", "base64"))) {
                    throw IOException("Cloudflare yanıt akışı başlatılamadı.")
                }
                val source = response.body?.source()
                if (source != null) {
                    val buffer = ByteArray(192 * 1024)
                    while (true) {
                        val count = source.read(buffer, 0, buffer.size)
                        if (count < 0) break
                        if (count == 0) continue
                        val chunk = android.util.Base64.encodeToString(buffer.copyOf(count), android.util.Base64.NO_WRAP)
                        if (!HayCastRelayClient.sendRpcResponse(JSONObject().put("type", "rpc_response_chunk").put("id", id).put("body", chunk))) {
                            throw IOException("Cloudflare dosya aktarım bağlantısı kesildi.")
                        }
                        while (HayCastRelayClient.queuedBytes() > 2L * 1024L * 1024L) Thread.sleep(8)
                    }
                }
                HayCastRelayClient.sendRpcResponse(JSONObject().put("type", "rpc_response_end").put("id", id))
            }
        }.onFailure { error ->
            HayCastRelayClient.sendRpcResponse(JSONObject().put("type", "rpc_response").put("id", id)
                .put("status", 502).put("body", error.message ?: "TV iç API isteği başarısız."))
        }
    }

    fun qrCode(value: String, size: Int = 420): Bitmap {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 2
        )
        val matrix = MultiFormatWriter().encode(value, BarcodeFormat.QR_CODE, size, size, hints)
        return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { bitmap ->
            for (x in 0 until size) for (y in 0 until size) {
                bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
        }
    }

    private fun localIpv4Address(context: Context?): String? = runCatching {
        // Önce Android'in Wi-Fi/Ethernet ağlarını kullan; VPN arayüzünün adresini QR'a koyma.
        val connectivity = context?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val networkAddress = connectivity?.allNetworks
            ?.asSequence()
            ?.mapNotNull { network ->
                val capabilities = connectivity.getNetworkCapabilities(network) ?: return@mapNotNull null
                val isLan = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                if (!isLan || capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return@mapNotNull null
                connectivity.getLinkProperties(network)?.linkAddresses
                    ?.mapNotNull { it.address as? Inet4Address }
                    ?.firstOrNull { it.isSiteLocalAddress && !it.isLoopbackAddress && !it.isLinkLocalAddress }
                    ?.hostAddress
            }
            ?.firstOrNull()
        if (!networkAddress.isNullOrBlank()) return@runCatching networkAddress

        // Bazı TV ROM'ları LinkProperties döndürmez; arayüz adını önceliklendirerek güvenli geri dönüş yap.
        Collections.list(NetworkInterface.getNetworkInterfaces())
            .asSequence()
            .filter { it.isUp && !it.isLoopback }
            .filter { network ->
                val name = network.name.lowercase()
                !listOf("tun", "tap", "ppp", "rmnet", "dummy", "veth", "lo").any(name::startsWith)
            }
            .sortedBy { network ->
                val name = network.name.lowercase()
                when {
                    name.startsWith("wlan") || name.startsWith("wifi") -> 0
                    name.startsWith("eth") || name.startsWith("en") -> 1
                    name.startsWith("br") || name.startsWith("ap") -> 2
                    else -> 3
                }
            }
            .flatMap { Collections.list(it.inetAddresses).asSequence() }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { it.isSiteLocalAddress && !it.isLoopbackAddress && !it.isLinkLocalAddress }
            ?.hostAddress
    }.getOrNull()

    @Synchronized
    private fun verifyPairingPin(pin:String):Boolean {
        val expected=currentPairingPin()
        if(expected.isBlank() || pinFailures>=8 || accessToken.isBlank())return false
        if(pin.matches(Regex("[0-9]{8}")) && MessageDigest.isEqual(pin.toByteArray(Charsets.UTF_8),expected.toByteArray(Charsets.UTF_8))) {
            // Still requires the existing, separate TV approval and per-device scopes.
            return true
        }
        pinFailures++
        return false
    }

    private fun pinPairingPage():String = """
        <!doctype html><html lang="tr"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>HayCast • Eşleştirme</title>
        <style>body{background:#142536;color:#e8eef2;font:16px system-ui;margin:24px}main{max-width:420px;margin:8vh auto;background:#1b2b3b;padding:24px;border-radius:12px}input,button{box-sizing:border-box;width:100%;padding:14px;margin:8px 0;border-radius:8px;font:inherit}button{background:#91cddc;color:#142536;border:0}</style></head>
        <body><main><h1>HayCast</h1><p>TV ekranındaki 8 haneli PIN'i girin. Ardından TV'den bağlantıyı onaylayın.</p><p>Yerel HTTP şifrelenmez. Yalnızca güvendiğiniz özel ağda kullanın; ortak Wi-Fi için HTTPS rölesini tercih edin. TV'deki onay yine gereklidir.</p><form id="form"><input id="pin" type="text" inputmode="numeric" pattern="[0-9]{8}" maxlength="8" required autocomplete="off" placeholder="8 haneli PIN" aria-label="Eşleştirme PIN'i"><button id="submit">Eşleştir</button></form><p id="status" role="status"></p></main>
        <script>const b=document.getElementById('submit'),s=document.getElementById('status'),requestedStyle=new URLSearchParams(location.search).get('style'),style=['nova-command','mosaic-pro','ivory-lounge'].includes(requestedStyle)?requestedStyle:'',album=new URLSearchParams(location.search).get('mode')==='album';async function startPair(data){b.disabled=true;try{const r=await fetch('/pair',{method:'POST',credentials:'same-origin',headers:{'Content-Type':'application/json'},body:JSON.stringify(data)});const d=await r.json();if(!r.ok||!d.ok||d.path!=='/haycast/?pair=1')throw Error(d.error||'Eşleştirme reddedildi.');location.replace(d.path+(style?'&style='+encodeURIComponent(style):'')+(album?'&mode=album':''))}catch(e){s.textContent=e.message||'Bağlantı kurulamadı.';b.disabled=false}}document.getElementById('form').addEventListener('submit',e=>{e.preventDefault();startPair({pin:document.getElementById('pin').value})});const qr=new URLSearchParams(location.hash.slice(1)).get('token');if(qr){history.replaceState(null,'',location.pathname);startPair({qr})}</script></body></html>
    """.trimIndent()

    private const val SCOPE_REMOTE = "remote"
    private const val SCOPE_SCREEN = "screen"
    private const val SCOPE_APPS = "apps"
    private const val SCOPE_PLAYER = "player"
    private const val SCOPE_CONTENT = "content"
    private const val SCOPE_MEDIA = "media"
    private const val SCOPE_NOTIFICATIONS = "notifications"
    private const val SCOPE_NOTIFICATION_READ = "notifications_read"
    private const val SCOPE_LAYOUT_PROPOSAL = HayCastLayoutProposalPolicy.SCOPE
    private const val SCOPE_MEDIA_RESUME = "media_resume"
    private const val SCOPE_BOOK_CONTROL = "book_control"
    private val ALL_SCOPES = setOf(SCOPE_REMOTE, SCOPE_SCREEN, SCOPE_APPS, SCOPE_PLAYER, SCOPE_CONTENT, SCOPE_MEDIA, SCOPE_NOTIFICATIONS,SCOPE_NOTIFICATION_READ,SCOPE_LAYOUT_PROPOSAL,SCOPE_MEDIA_RESUME,SCOPE_BOOK_CONTROL)
    private fun localReadScopes(device:BrowserDeviceSession,scopes:Set<String>,context:Context?):Set<String>{
        val clean=sanitizeApprovedScopes(scopes)
        val owner=context!=null&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&HayalSections.enabled(context,"cast")
        val reads=if(NotificationPhoneLease.grantAllowed(owner,!device.isRelay,device.guestMinutes>0,SCOPE_NOTIFICATION_READ in clean))clean else clean-SCOPE_NOTIFICATION_READ
        val layout=if(context!=null&&owner&&!device.isRelay&&device.guestMinutes==0&&layoutOwnerAllowed(context))reads else reads-SCOPE_LAYOUT_PROPOSAL
        val media=if(context!=null&&owner&&layoutOwnerMode&&!device.isRelay&&device.guestMinutes==0&&SCOPE_MEDIA in layout&&HayalSections.enabled(context,"player"))layout else layout-SCOPE_MEDIA_RESUME
        return if(context!=null&&owner&&layoutOwnerMode&&!device.isRelay&&device.guestMinutes==0&&SCOPE_REMOTE in media&&HayalSections.enabled(context,"book"))media else media-SCOPE_BOOK_CONTROL
    }
    private val APP_ACTIONS = setOf("apps", "recent", "open_hayapps", "open_haygame")
    private val PLAYER_ACTIONS = setOf("epg", "pip", "sources", "tools", "library", "settings", "search", "mute", "play_pause", "prev", "next", "channel_prev", "channel_next", "item_prev", "item_next", "seek_back", "seek_forward", "aspect", "subtitle_toggle", "audio_track", "sleep_timer", "speed", "quality", "lock_controls", "info", "favorite_toggle", "stop", "page_next", "page_prev")
    private val NATIVE_GAMEPAD_ACTIONS = setOf("gamepad_a", "gamepad_b", "gamepad_x", "gamepad_y", "gamepad_l1", "gamepad_r1", "gamepad_l2", "gamepad_r2", "gamepad_l3", "gamepad_r3", "gamepad_start", "gamepad_select", "gamepad_up", "gamepad_down", "gamepad_left", "gamepad_right")
    private val ALLOWED_ACTIONS = setOf("open_notifications", "open_haybook", "book_read", "book_pause", "book_scroll_up", "book_scroll_down", "book_a", "book_b", "book_c", "book_d", "book_e", "book_next", "book_previous", "book_library", "up", "down", "left", "right", "ok", "back", "menu", "home", "device_home", "apps", "recent", "quick_settings", "power", "epg", "pip", "sources", "tools", "library", "settings", "search", "a", "b", "x", "y", "start", "select", "vol_up", "vol_down", "play_pause", "prev", "next", "channel_prev", "channel_next", "item_prev", "item_next", "seek_back", "seek_forward", "mute", "aspect", "subtitle_toggle", "audio_track", "sleep_timer", "speed", "quality", "lock_controls", "open_haytv", "open_hayapps", "open_haygame", "color_red", "color_green", "color_yellow", "color_blue", "exit", "info", "favorite_toggle", "stop", "page_next", "page_prev")
}


/** The existing apps permission also authorizes scaled icons of these installed apps.
 * No third-party image fetch, unbounded bitmap or icon lookup outside the filtered list. */
private fun hayCastRemoteAppIcon(pm:android.content.pm.PackageManager,app:android.content.pm.ApplicationInfo):String? =
    runCatching {
        val drawable=pm.getApplicationIcon(app)
        val bitmap=Bitmap.createBitmap(40,40,Bitmap.Config.ARGB_8888)
        try {
            drawable.setBounds(0,0,40,40)
            drawable.draw(android.graphics.Canvas(bitmap))
            val bytes=java.io.ByteArrayOutputStream()
            if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,bytes))return@runCatching null
            val data=bytes.toByteArray()
            if(data.size>10000)null else "data:image/png;base64,"+android.util.Base64.encodeToString(data,android.util.Base64.NO_WRAP)
        } finally { bitmap.recycle() }
    }.getOrNull()
