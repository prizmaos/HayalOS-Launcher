package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class RecentAppPolicyTest {
    @Test fun notificationIsNotRunningAndStoppedOverridesStaleEvidence() {
        val notification = classifyAppRuntimeEvidence(false,false,true,false)
        assertEquals(AppRuntimeEvidence.NOTIFICATION_OR_MEDIA,notification)
        assertEquals(AppRuntimeEvidence.STOPPED,classifyAppRuntimeEvidence(false,true,true,true))
        assertEquals(AppRuntimeEvidence.DISABLED,classifyAppRuntimeEvidence(false,true,true,false,false))
        assertEquals(AppRuntimeEvidence.UNKNOWN,classifyAppRuntimeEvidence(false,true,true,null))
        assertEquals(AppRuntimeEvidence.PROTECTED,classifyAppRuntimeEvidence(true,true,true,false))
    }

    @Test fun batchNeverIncludesNotificationsUnknownDisabledOrProtectedPackages() {
        val evidence=mapOf(
            "com.demo.process" to AppRuntimeEvidence.PROCESS_ACTIVE,
            "com.demo.other" to AppRuntimeEvidence.PROCESS_ACTIVE,
            "com.demo.notification" to AppRuntimeEvidence.NOTIFICATION_OR_MEDIA,
            "com.demo.unknown" to AppRuntimeEvidence.UNKNOWN,
            "com.demo.stopped" to AppRuntimeEvidence.STOPPED,
            "com.demo.disabled" to AppRuntimeEvidence.DISABLED,
            "com.demo.protected" to AppRuntimeEvidence.PROTECTED)
        assertEquals(listOf("com.demo.process","com.demo.other"),RecentAppPolicy.batchTargets(evidence.keys.toList(),evidence))
        assertEquals(listOf("com.demo.other"),RecentAppPolicy.batchTargets(evidence.keys.toList(),evidence,setOf("com.demo.other","com.demo.notification")))
        assertTrue(RecentAppPolicy.batchTargets(listOf("com.demo.process"),evidence+("com.demo.process" to AppRuntimeEvidence.STOPPED)).isEmpty())
        assertFalse(RecentAppPolicy.canStopSingle(AppRuntimeEvidence.PROTECTED))
        assertFalse(RecentAppPolicy.canStopSingle(AppRuntimeEvidence.UNKNOWN))
    }

    @Test fun processSnapshotRequiresMatchingNumericUidAndValidPackageNames() {
        val raw="PID UID NAME\n101 10020 com.demo.app\n102 10021 com.demo.app\n103 10020 com.demo.app\n104 10020 com.demo.nonexistent\n105 bad com.demo.app\n"
        assertEquals(mapOf("com.demo.app" to setOf(101,103)),RecentAppPolicy.verifiedProcessSnapshot(raw){ if(it=="com.demo.app")10020 else null })
        assertNull(RecentAppPolicy.verifiedProcessSnapshot("PID NAME\n101 com.demo.app\n"){10020})
    }

    @Test fun freshlyObservedTargetNeverInfersPresenceFromMissingOrMalformedEvidence(){
        val p=RecentAppPolicy
        assertEquals(RecentAppPolicy.Observation.UNVERIFIED,p.observedTarget(null,"com.demo.app"))
        assertEquals(RecentAppPolicy.Observation.NOT_OBSERVED,p.observedTarget(emptyMap(),"com.demo.app"))
        assertEquals(RecentAppPolicy.Observation.NOT_OBSERVED,p.observedTarget(mapOf("com.demo.app" to setOf(0,-1)),"com.demo.app"))
        assertEquals(RecentAppPolicy.Observation.NOT_OBSERVED,p.observedTarget(mapOf("com.demo.other" to setOf(1)),"com.demo.app"))
        assertEquals(RecentAppPolicy.Observation.OBSERVED,p.observedTarget(mapOf("com.demo.app" to setOf(42)),"com.demo.app"))
    }
    @Test fun profileAndTurkishSearchRespectAccessAndNames() {
        assertTrue(RecentAppPolicy.canManage(true,false))
        assertFalse(RecentAppPolicy.canManage(false,false))
        assertFalse(RecentAppPolicy.canManage(true,true))
        assertTrue(RecentAppPolicy.matches("İzleme","com.demo.app","izLEME"))
        assertTrue(RecentAppPolicy.matches("Radyo","com.demo.app","demo.app"))
        assertFalse(RecentAppPolicy.matches("Radyo","com.demo.app","film"))
    }

    @Test fun initialSwitcherUsesRealProcessesThenHistoryThenInstalledList() {
        val p=RecentAppPolicy
        assertEquals("running",p.initialTab(2,3))
        assertEquals("recent",p.initialTab(0,3))
        assertEquals("all",p.initialTab(0,0))
    }

    @Test fun protectedObservedProcessesRemainVisibleButCannotBeStopped() {
        val p=RecentAppPolicy
        assertTrue(p.isVisibleProcess(AppRuntimeEvidence.PROTECTED,true,false,true))
        assertTrue(p.isVisibleProcess(AppRuntimeEvidence.PROCESS_ACTIVE,true,false,true))
        assertFalse(p.isVisibleProcess(AppRuntimeEvidence.PROTECTED,false,false,true))
        assertFalse(p.isVisibleProcess(AppRuntimeEvidence.PROTECTED,true,true,true))
        assertFalse(p.isVisibleProcess(AppRuntimeEvidence.PROTECTED,true,false,false))
        assertFalse(p.isVisibleProcess(AppRuntimeEvidence.PROTECTED,true,null,true))
        assertFalse(p.isVisibleProcess(AppRuntimeEvidence.NOTIFICATION_OR_MEDIA,true,false,true))
        assertFalse(p.canStopSingle(AppRuntimeEvidence.PROTECTED))
        assertFalse(p.canAutoStop(AppRuntimeEvidence.PROTECTED,true,mapOf("com.demo.app" to setOf(1)),"com.demo.app"))
    }

    @Test fun autoStopRequiresPermissionAndActualVerifiedPidNotLimitedProcessFallback() {
        val p=RecentAppPolicy
        val pkg="com.demo.app"
        val active=AppRuntimeEvidence.PROCESS_ACTIVE
        assertFalse(p.canAutoStop(active,false,mapOf(pkg to setOf(42)),pkg))
        assertFalse(p.canAutoStop(active,true,null,pkg))
        assertFalse(p.canAutoStop(active,true,mapOf("com.demo.other" to setOf(42)),pkg))
        assertFalse(p.canAutoStop(active,true,mapOf(pkg to setOf(0)),pkg))
        assertTrue(p.canAutoStop(active,true,mapOf(pkg to setOf(42)),pkg))
        assertFalse(p.canAutoStop(AppRuntimeEvidence.NOT_STOPPED_UNCONFIRMED,true,mapOf(pkg to setOf(42)),pkg))
    }

    @Test fun completeProcessSnapshotNormalizesPrivateProcessNameAndRejectsTruncation(){
        val p=RecentAppPolicy
        val complete=" PID UID NAME\n101 10020 com.demo.app:worker\n102 10020 com.demo.app\n"
        val normalized=p.normalizeProcessSnapshot(complete.reader().buffered())
        assertEquals("PID UID NAME\n101 10020 com.demo.app\n102 10020 com.demo.app\n",normalized)
        assertEquals(mapOf("com.demo.app" to setOf(101,102)),p.verifiedProcessSnapshot(normalized!!){10020})
        val prefix="PID UID NAME\n"
        val rows=(1..4096).joinToString(""){"$it 1 x\n"}
        assertNotNull(p.normalizeProcessSnapshot((prefix+rows).reader().buffered()))
        assertNull(p.normalizeProcessSnapshot((prefix+rows+"4097 1 x\n").reader().buffered()))
        val longName="com.example."+"a".repeat(150)
        val tooBig=(1..1000).joinToString(""){"$it 10020 $longName\n"}
        assertNull(p.normalizeProcessSnapshot((prefix+tooBig).reader().buffered()))
        assertNull(p.verifiedProcessSnapshot(prefix+(1..4097).joinToString(""){"$it 1 x\n"}){1})
    }

    @Test fun conflictingPidOwnershipIsUnverifiedRatherThanStoppable(){
        val raw="PID UID NAME\n42 10020 com.demo.app\n42 10020 com.demo.other\n"
        assertNull(RecentAppPolicy.verifiedProcessSnapshot(raw){10020})
    }
}
