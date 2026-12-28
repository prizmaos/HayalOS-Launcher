package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class HayTvNativeDiagnosticPolicyTest{
 @Test fun genuineNumericAndAllowedCodecOnly(){
    val observation=HayTvNativeDiagnosticPolicy.Observation(state="playing",videoMime="video/avc",audioMime="audio/mp4a-latm",width=1920,height=1080,fps=29.97f,videoBitrate=2_000_000,channels=2,bufferMs=1500,firstFrameMs=123,errorCode=2004)
    val json=HayTvNativeDiagnosticPolicy.report(2000,observation)
    for(s in listOf("\"video_codec\":\"video/avc\"","\"width\":1920","\"first_frame_ms\":123","\"error_code\":2004"))assertTrue(s,json.contains(s))
    assertFalse(json.contains("source_id"))
 }
 @Test fun unsafeCodecAndUnknownMetricsAreNull(){
    val json=HayTvNativeDiagnosticPolicy.report(2000,HayTvNativeDiagnosticPolicy.Observation(state="secret",videoMime="video/avc?token=secret",audioMime="https://secret",width=-1,height=0,fps=Float.NaN,errorCode=-2,firstFrameMs=-1))
    assertFalse(json.contains("secret"));assertTrue(json.contains("\"state\":\"unknown\""));assertTrue(json.contains("\"video_codec\":null"));assertTrue(json.contains("\"first_frame_ms\":null"))
 }
 @Test fun mediaTrackerOwnershipRejectsOldAndNullTags(){
    val tracker=HayTvFirstFrameTracker()
    assertFalse(tracker.owns(null))
    val old=tracker.begin(10);assertTrue(tracker.owns(old))
    val current=tracker.begin(20);assertFalse(tracker.owns(old));assertTrue(tracker.owns(current))
    tracker.clear();assertFalse(tracker.owns(current))
 }
}
