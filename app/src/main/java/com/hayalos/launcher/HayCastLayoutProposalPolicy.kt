package com.hayalos.launcher

/** Only public section identifiers; neither package IDs, private content nor arbitrary commands. */
internal object HayCastLayoutProposalPolicy {
    const val SCOPE = "layout_proposal"
    const val MAX_BYTES = 2048
    const val TTL_MS = 180_000L
    const val MIN_INTERVAL_MS = 5_000L
    val visibleKeys = setOf("poster","movies","series","channels","favorite_tv","favorite_radio","radio","radio_bar","widgets")
    val sizeKeys = setOf("top","poster","continue","movies","series","channels","favorite_tv","favorite_radio","radio","dock")
    private val knownShelves = setOf("movies","series","channels","favorite_tv","favorite_radio","radio","continue","widgets")
    data class Patch(val themeId:String,val visible:Map<String,Boolean>,val size:Map<String,Int>,val order:List<String>?)
    data class Snapshot(val themeId:String,val visible:Map<String,Boolean>,val size:Map<String,Int>,val order:List<String>,internal val revisionStamp:String = "")
    data class Review(val before:Snapshot,val after:Snapshot)
    private fun validTheme(id:String,known:Set<String>) = id in known && id.matches(Regex("[a-zA-Z0-9_-]{1,80}"))
    private fun orderValid(order:List<String>,allowed:Set<String>) = order.size == allowed.size && order.toSet()==allowed &&
        allowed.isNotEmpty() && allowed.all { it in knownShelves }
    fun decode(bytes:ByteArray,knownThemes:Set<String>,shelves:Set<String>):Patch? {
        if(bytes.isEmpty() || bytes.size>MAX_BYTES || bytes.any { it.toInt()!=10 && it.toInt() !in 32..126 }) return null
        val lines=bytes.toString(Charsets.US_ASCII).split('\n')
        if(lines.size !in 3..(3+visibleKeys.size+sizeKeys.size) || lines.first()!="HAYALOS_LAYOUT_PROPOSAL_V1" ||
            !lines[1].startsWith("THEME=")) return null
        val theme=lines[1].removePrefix("THEME=")
        if(!validTheme(theme,knownThemes)) return null
        val vis=linkedMapOf<String,Boolean>()
        val size=linkedMapOf<String,Int>()
        var order:List<String>?=null
        for(line in lines.drop(2)) {
            val at=line.indexOf('=')
            if(at<1 || at!=line.lastIndexOf('=')) return null
            val key=line.substring(0,at)
            val value=line.substring(at+1)
            when {
                key.startsWith("VISIBLE.") -> {
                    val id=key.removePrefix("VISIBLE.")
                    if(id !in visibleKeys || id in vis || value !in setOf("0","1")) return null
                    vis[id]=value=="1"
                }
                key.startsWith("SIZE.") -> {
                    val id=key.removePrefix("SIZE.")
                    val n=value.toIntOrNull() ?: return null
                    if(id !in sizeKeys || id in size || n.toString()!=value || n !in 80..120 || n%10!=0) return null
                    size[id]=n
                }
                key=="ORDER" -> {
                    if(order!=null) return null
                    val candidate=value.split(',')
                    if(!orderValid(candidate,shelves)) return null
                    order=candidate
                }
                else -> return null
            }
        }
        return Patch(theme,vis.toMap(),size.toMap(),order?.toList()).takeIf { vis.isNotEmpty() || size.isNotEmpty() || order!=null }
    }
    fun review(patch:Patch,current:Snapshot,knownThemes:Set<String>,shelves:Set<String>):Review? {
        if(!validTheme(patch.themeId,knownThemes) || current.themeId!=patch.themeId ||
            current.visible.keys!=visibleKeys || current.size.keys!=sizeKeys ||
            current.size.values.any { it !in 80..120 } || !orderValid(current.order,shelves) ||
            patch.visible.keys.any { it !in visibleKeys } || patch.size.any { (key,value)->key !in sizeKeys || value !in 80..120 || value%10!=0 } ||
            patch.order?.let { !orderValid(it,shelves) }==true) return null
        val before=current.copy(visible=current.visible.toMap(),size=current.size.toMap(),order=current.order.toList())
        val after=before.copy(visible=before.visible+patch.visible,size=before.size+patch.size,order=patch.order?.toList() ?: before.order)
        return Review(before,after).takeIf { before!=after }
    }
}

/** An in-memory grant identity, created exclusively by authenticated TV transport.
 *  Never use or serialize an actual cookie, bearer token, relay token hash or device identifier here. */
internal class HayCastLayoutGrant internal constructor()

/** One pending immutable proposal per issued grant, max eight; expiry uses monotonic elapsed time.
 * All methods must share transport's authoritative grant operation (see integration note). */
internal class HayCastLayoutProposalQueue(
    private val now:()->Long,
    private val id:()->String,
    private val knownThemes:Set<String>,
    private val shelves:Set<String>
) {
    data class Pending internal constructor(val id:String,val patch:HayCastLayoutProposalPolicy.Patch,val created:Long,val expires:Long)
    data class Preview internal constructor(val pending:Pending,val review:HayCastLayoutProposalPolicy.Review)
    enum class Status { PENDING, ACCEPTED, REJECTED, EXPIRED, INVALID, STALE, DENIED, FAILED, RATE_LIMIT }
    private data class Record(val grant:HayCastLayoutGrant,val pending:Pending,var state:Status)
    private val records=linkedMapOf<HayCastLayoutGrant,Record>()
    private val last=linkedMapOf<HayCastLayoutGrant,Long>()
    @Synchronized fun revoke(grant:HayCastLayoutGrant) { records.remove(grant);last.remove(grant) }
    @Synchronized fun clear() {records.clear();last.clear()}
    private fun expiry(record:Record):Boolean = now() in record.pending.created until record.pending.expires
    private fun purge() {
        records.entries.removeAll{!expiry(it.value)}
        last.entries.removeAll{ now()<it.value || now()-it.value>=HayCastLayoutProposalPolicy.TTL_MS }
    }
    /** Called only after per-grant auth on TV; revalidate via stillAuthorized on every operation. */
    @Synchronized fun propose(grant:HayCastLayoutGrant,bytes:ByteArray,activeThemeId:()->String?,stillAuthorized:()->Boolean):Pair<Status,String?> {
        if(!stillAuthorized()) { revoke(grant);return Status.DENIED to null }
        purge()
        val stamp=now()
        if(stamp<0 || stamp>Long.MAX_VALUE-HayCastLayoutProposalPolicy.TTL_MS) return Status.INVALID to null
        if(last[grant]?.let { stamp-it<HayCastLayoutProposalPolicy.MIN_INTERVAL_MS }==true) return Status.RATE_LIMIT to null
        if(grant !in last && last.size>=8) return Status.RATE_LIMIT to null
        last[grant]=stamp
        if(records[grant]?.state==Status.PENDING || (grant !in records && records.size>=8)) return Status.RATE_LIMIT to null
        val patch=HayCastLayoutProposalPolicy.decode(bytes,knownThemes,shelves) ?: return Status.INVALID to null
        if(patch.themeId!=activeThemeId())return Status.STALE to null
        val key=id()
        if(!key.matches(Regex("[a-f0-9-]{36}")) || records.values.any { it.pending.id==key }) return Status.INVALID to null
        val pending=Pending(key,patch,stamp,stamp+HayCastLayoutProposalPolicy.TTL_MS)
        if(!stillAuthorized()) {revoke(grant);return Status.DENIED to null}
        records[grant]=Record(grant,pending,Status.PENDING)
        return Status.PENDING to key
    }
    @Synchronized fun status(grant:HayCastLayoutGrant,proposalId:String,stillAuthorized:()->Boolean):Status {
        if(!stillAuthorized()) {revoke(grant);return Status.DENIED}
        val record=records[grant] ?: return Status.DENIED
        if(record.pending.id!=proposalId) return Status.DENIED
        if(!expiry(record)) {records.remove(grant);return Status.EXPIRED}
        return record.state
    }
    @Synchronized fun ownerPending(owner:()->Boolean,authorized:(HayCastLayoutGrant)->Boolean):List<Pending> {
        if(!owner()) return emptyList()
        purge()
        records.entries.removeAll { !authorized(it.key) }
        return records.values.filter { it.state==Status.PENDING }.map { it.pending }
    }
    @Synchronized fun preview(proposalId:String,owner:()->Boolean,authorized:(HayCastLayoutGrant)->Boolean,
        current:()->HayCastLayoutProposalPolicy.Snapshot?):Preview? {
        if(!owner()) return null
        val record=records.values.singleOrNull{it.pending.id==proposalId&&it.state==Status.PENDING} ?: return null
        if(!expiry(record)||!authorized(record.grant)){records.remove(record.grant);return null}
        val snapshot=current()?:return null
        val review=HayCastLayoutProposalPolicy.review(record.pending.patch,snapshot,knownThemes,shelves)?:return null
        return Preview(record.pending,review)
    }
    @Synchronized fun reject(proposalId:String,owner:()->Boolean,authorized:(HayCastLayoutGrant)->Boolean):Boolean {
        if(!owner())return false
        val record=records.values.singleOrNull{it.pending.id==proposalId&&it.state==Status.PENDING}?:return false
        if(!expiry(record)||!authorized(record.grant)){records.remove(record.grant);return false}
        record.state=Status.REJECTED
        return true
    }
    /** apply must be the TV's atomic compare-and-set (not a chain of individual setters). */
    @Synchronized fun confirm(preview:Preview,owner:()->Boolean,authorized:(HayCastLayoutGrant)->Boolean,
        current:()->HayCastLayoutProposalPolicy.Snapshot?,apply:(HayCastLayoutProposalPolicy.Review,()->Boolean)->Boolean):Status {
        if(!owner())return Status.DENIED
        val record=records.values.singleOrNull{it.pending==preview.pending&&it.state==Status.PENDING}?:return Status.DENIED
        fun valid()=owner()&&authorized(record.grant)&&expiry(record)
        if(!valid()){records.remove(record.grant);return Status.DENIED}
        val snapshot=current()?:return Status.STALE
        if(HayCastLayoutProposalPolicy.review(record.pending.patch,snapshot,knownThemes,shelves)!=preview.review) return Status.STALE
        if(!valid()){records.remove(record.grant);return Status.DENIED}
        // The adapter must hold the transport authorization lock until the commit is finished.
        val applied=runCatching{apply(preview.review,::valid)}.getOrDefault(false)
        record.state=if(applied) Status.ACCEPTED else Status.FAILED
        return record.state
    }
}
