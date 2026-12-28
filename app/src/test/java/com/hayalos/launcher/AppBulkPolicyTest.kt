package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class AppBulkPolicyTest {
    @Test fun selectedAndFolderAreValidated(){
        val p=AppBulkPolicy
        val eligible=setOf("app.a","app.b")
        assertNull(p.plan(setOf("app.missing"),eligible,AppBulkOperation.HIDE,null,emptySet(),emptySet(),emptySet(),emptyMap()))
        assertNull(p.plan(setOf("app.a"),eligible,AppBulkOperation.FOLDER,"missing",emptySet(),emptySet(),emptySet(),emptyMap()))
        assertNotNull(p.plan(eligible,eligible,AppBulkOperation.FOLDER,"Media",setOf("Media"),emptySet(),emptySet(),emptyMap()))
    }
    @Test fun reviewedSnapshotMustStillMatch(){
        val p=AppBulkPolicy;val eligible=setOf("app.a","app.b")
        val plan=p.plan(eligible,eligible,AppBulkOperation.FAVORITE,null,emptySet(),setOf("app.a"),emptySet(),emptyMap())!!
        assertTrue(p.canApply(plan,eligible,emptySet(),setOf("app.a"),emptySet(),emptyMap()))
        assertFalse(p.canApply(plan,eligible,emptySet(),emptySet(),emptySet(),emptyMap()))
        assertFalse(p.canApply(plan,setOf("app.a"),emptySet(),setOf("app.a"),emptySet(),emptyMap()))
    }
}
