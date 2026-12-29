package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayCastLayoutProposalPolicyTest {
    private val p=HayCastLayoutProposalPolicy
    private val themes=setOf("midnight","skin-sky-cloud")
    private val shelves=setOf("movies","series","widgets")
    private val before=HayCastLayoutProposalPolicy.Snapshot("midnight",
        p.visibleKeys.associateWith{true},p.sizeKeys.associateWith{100},listOf("movies","series","widgets"))
    private fun bytes(vararg field:String,theme:String="midnight")=
        (listOf("HAYALOS_LAYOUT_PROPOSAL_V1","THEME=$theme")+field).joinToString("\n").toByteArray(Charsets.US_ASCII)
    @Test fun strictDataOnlyLayoutAndExactShelfOrder() {
        val patch=p.decode(bytes("VISIBLE.movies=0","SIZE.poster=120","ORDER=widgets,movies,series"),themes,shelves)!!
        val review=p.review(patch,before,themes,shelves)!!
        assertEquals(false,review.after.visible["movies"])
        assertEquals(120,review.after.size["poster"])
        assertEquals(listOf("widgets","movies","series"),review.after.order)
        assertEquals(100,before.size["poster"])
        for(field in listOf("VISIBLE.catalog_permission=0","VISIBLE.top=0","VISIBLE.dock=0","SIZE.poster=121",
            "SIZE.poster=080","ORDER=movies,movies,widgets","ORDER=movies,series,secret.app",
            "URL=https://server.invalid/private","VISIBLE.movies=true","SIZE.com.example=100"))
            assertNull(field,p.decode(bytes(field),themes,shelves))
        assertNull(p.decode(bytes("SIZE.poster=100","SIZE.poster=120"),themes,shelves))
        assertNull(p.decode(bytes("SIZE.poster=120",theme="private-user"),themes,shelves))
        assertNull(p.decode(ByteArray(p.MAX_BYTES+1),themes,shelves))
        assertNull(p.review(patch,before.copy(themeId="skin-sky-cloud"),themes,shelves))
    }
    private data class Fixture(var time:Long=100L,var owner:Boolean=true,var current:HayCastLayoutProposalPolicy.Snapshot,
        val authorized:MutableSet<HayCastLayoutGrant> = mutableSetOf(),var writes:Int=0,var ids:Long=1L)
    @Test fun previewDoesNotApplyAndOnlyExactPairCanPoll() {
        val f=Fixture(current=before)
        val a=HayCastLayoutGrant();val b=HayCastLayoutGrant()
        f.authorized+=a; f.authorized+=b
        val q=HayCastLayoutProposalQueue({f.time},{java.util.UUID(0,f.ids++).toString()},themes,shelves)
        val (status,rawId)=q.propose(a,bytes("SIZE.poster=120"),{f.current.themeId}){a in f.authorized}
        val id=rawId!!
        assertEquals(HayCastLayoutProposalQueue.Status.PENDING,status)
        assertEquals(HayCastLayoutProposalQueue.Status.DENIED,q.status(b,id){true})
        val view=q.preview(id,{f.owner},{it in f.authorized},{f.current})!!
        assertEquals(before,f.current);assertEquals(0,f.writes)
        val outcome=q.confirm(view,{f.owner},{it in f.authorized},{f.current}){ review,valid ->
            if(!valid()||f.current!=review.before) false else { f.current=review.after;f.writes++;true }
        }
        assertEquals(HayCastLayoutProposalQueue.Status.ACCEPTED,outcome)
        assertEquals(120,f.current.size["poster"]);assertEquals(1,f.writes)
        assertEquals(HayCastLayoutProposalQueue.Status.DENIED,q.confirm(view,{true},{true},{f.current}){_,_->f.writes++;true})
        assertEquals(1,f.writes)
    }
    @Test fun revokedExpiredGuestAndChangedThemeCannotApply() {
        val f=Fixture(current=before)
        val g=HayCastLayoutGrant();f.authorized+=g
        val q=HayCastLayoutProposalQueue({f.time},{java.util.UUID(0,f.ids++).toString()},themes,shelves)
        fun add()=q.propose(g,bytes("SIZE.poster=120"),{f.current.themeId}){g in f.authorized}.second!!
        fun preview(id:String)=q.preview(id,{f.owner},{it in f.authorized},{f.current})!!
        val first=add();val view=preview(first)
        f.owner=false
        assertTrue(q.ownerPending({f.owner},{true}).isEmpty())
        assertEquals(HayCastLayoutProposalQueue.Status.DENIED,q.confirm(view,{f.owner},{true},{f.current}){_,_->f.writes++;true})
        f.owner=true;f.current=before.copy(size=before.size+("top" to 90))
        assertEquals(HayCastLayoutProposalQueue.Status.STALE,q.confirm(view,{true},{true},{f.current}){_,_->f.writes++;true})
        f.current=before;f.authorized.remove(g)
        assertEquals(HayCastLayoutProposalQueue.Status.DENIED,q.confirm(view,{true},{it in f.authorized},{f.current}){_,_->f.writes++;true})
        q.revoke(g)
        val newGrant=HayCastLayoutGrant()
        assertEquals(HayCastLayoutProposalQueue.Status.DENIED,q.status(newGrant,first){true})
        f.authorized+=g; f.time+=5000
        val second=add();val v2=preview(second);f.time+=p.TTL_MS
        assertEquals(HayCastLayoutProposalQueue.Status.DENIED,q.confirm(v2,{true},{true},{f.current}){_,_->f.writes++;true})
        assertEquals(0,f.writes);assertEquals(before,f.current)
    }
    @Test fun onePendingPerGrantBoundedAndExplicitReject() {
        val f=Fixture(current=before)
        val g=HayCastLayoutGrant()
        val q=HayCastLayoutProposalQueue({f.time},{java.util.UUID(0,f.ids++).toString()},themes,shelves)
        val first=q.propose(g,bytes("SIZE.poster=120"),{f.current.themeId}){true}.second!!
        assertEquals(HayCastLayoutProposalQueue.Status.RATE_LIMIT,q.propose(g,bytes("SIZE.poster=80"),{f.current.themeId}){true}.first)
        assertTrue(q.reject(first,{true},{true}))
        assertEquals(HayCastLayoutProposalQueue.Status.REJECTED,q.status(g,first){true})
        f.time+=p.MIN_INTERVAL_MS
        assertEquals(HayCastLayoutProposalQueue.Status.PENDING,q.propose(g,bytes("SIZE.poster=80"),{f.current.themeId}){true}.first)
        repeat(7){assertEquals(HayCastLayoutProposalQueue.Status.PENDING,q.propose(HayCastLayoutGrant(),bytes("SIZE.poster=80"),{f.current.themeId}){true}.first)}
        assertEquals(HayCastLayoutProposalQueue.Status.RATE_LIMIT,q.propose(HayCastLayoutGrant(),bytes("SIZE.poster=80"),{f.current.themeId}){true}.first)
    }
}
