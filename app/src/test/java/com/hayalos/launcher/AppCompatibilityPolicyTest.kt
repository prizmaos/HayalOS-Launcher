package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class AppCompatibilityPolicyTest {
    @Test fun televisionRequiresActualEntryPoint(){
        assertEquals(AppCompatibilityPolicy.EntryPoint.TV,AppCompatibilityPolicy.entry(true,true))
        assertEquals(AppCompatibilityPolicy.EntryPoint.STANDARD,AppCompatibilityPolicy.entry(false,true))
        assertEquals(AppCompatibilityPolicy.EntryPoint.NONE,AppCompatibilityPolicy.entry(false,false))
        assertEquals(AppCompatibilityPolicy.EntryPoint.UNKNOWN,AppCompatibilityPolicy.entry(null,false))
    }
    @Test fun countsOnlyRealNativeLibraryPaths(){
        assertEquals("arm64-v8a",AppCompatibilityPolicy.abiFromEntry("lib/arm64-v8a/libtest.so"))
        assertNull(AppCompatibilityPolicy.abiFromEntry("assets/lib/arm64-v8a/libtest.so"))
        assertNull(AppCompatibilityPolicy.abiFromEntry("lib/../../libtest.so"))
        assertNull(AppCompatibilityPolicy.abiFromEntry("lib/x86/not-native.txt"))
    }
    @Test fun incompleteScanDoesNotClaimCompatibility(){
        val device=setOf("arm64-v8a")
        assertEquals(AppCompatibilityPolicy.AbiEvidence.UNKNOWN,AppCompatibilityPolicy.abiEvidence(false,device,device))
        assertEquals(AppCompatibilityPolicy.AbiEvidence.MATCH,AppCompatibilityPolicy.abiEvidence(true,device,device))
        assertEquals(AppCompatibilityPolicy.AbiEvidence.NO_MATCH,AppCompatibilityPolicy.abiEvidence(true,setOf("x86"),device))
        assertEquals(AppCompatibilityPolicy.AbiEvidence.NO_LIBS,AppCompatibilityPolicy.abiEvidence(true,emptySet(),device))
    }
}
