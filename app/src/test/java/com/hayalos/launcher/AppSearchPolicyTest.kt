package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test

class AppSearchPolicyTest {
    @Test fun turkishAccentAndMultipleTermsAcrossFields() {
        assertNotNull(AppSearchPolicy.matchScore("İzleme Şöleni","org.example.media","Sinema","izleme sinema"))
        assertNotNull(AppSearchPolicy.matchScore("Müzik Çalar","org.example.audio","Müzik","muzik audio"))
        assertNull(AppSearchPolicy.matchScore("Müzik Çalar","org.example.audio","Müzik","muzik bank"))
    }
    @Test fun namesRankBeforePackageAndCategoryOnlyMatches() {
        val exact=AppSearchPolicy.matchScore("Radyo","org.example.one","Müzik","radyo")!!
        val prefix=AppSearchPolicy.matchScore("Radyo Dinle","org.example.two","Müzik","radyo")!!
        val pkg=AppSearchPolicy.matchScore("Dinle","org.example.radyo","Müzik","radyo")!!
        val type=AppSearchPolicy.matchScore("Dinle","org.example.four","Radyo","radyo")!!
        assertTrue(exact < prefix && prefix < pkg && pkg < type)
    }
    @Test fun blankAndPunctuationAreHandledWithoutRegexInjection() {
        assertEquals(0,AppSearchPolicy.matchScore("Uygulama","com.app","Araç","   "))
        assertNotNull(AppSearchPolicy.matchScore("Uygulama","com.app","Araç","com.app"))
        assertNull(AppSearchPolicy.matchScore("Uygulama","com.app","Araç","[.*"))
        assertNull(AppSearchPolicy.matchScore("Uygulama","com.app","Araç","\u0301"))
    }

    @Test fun renamedAppsMatchBothNamesAndCrossFieldTerms() {
        assertEquals(0, AppSearchPolicy.matchScore("Film Kutusu", "org.example.stream", "Sinema", "film kutusu", "Netflix"))
        assertEquals(0, AppSearchPolicy.matchScore("Film Kutusu", "org.example.stream", "Sinema", "netflix", "Netflix"))
        assertNotNull(AppSearchPolicy.matchScore("Film Kutusu", "org.example.stream", "Sinema", "netflix kutusu", "Netflix"))
        assertNotNull(AppSearchPolicy.matchScore("Müzik Merkezi", "com.example.play", "Müzik", "şarkı", "Şarkı Çalar"))
        assertNull(AppSearchPolicy.matchScore("Film Kutusu", "org.example.stream", "Sinema", "netflix spotify", "Netflix"))
    }

    @Test fun rankingPreservesCallerOrderForBlankQueriesAndEqualScores() {
        data class Example(val label: String, val original: String, val pkg: String)
        val alpha = Example("Dinle", "Sesler", "net.example.radyo")
        val beta = Example("Radyo", "Ses", "net.example.two")
        val gamma = Example("Müzik", "Radyo", "net.example.three")
        val other = Example("Çizim", "Resim", "net.example.paint")
        val visible = listOf(alpha, gamma, beta, other)
        fun ranked(q: String) = AppSearchPolicy.rankVisible(visible,q) { x ->
            AppSearchPolicy.matchScore(x.label,x.pkg,"Araç",q,x.original)
        }
        assertEquals(visible,ranked("  "))
        assertEquals(listOf(gamma,beta,alpha),ranked("radyo"))
        assertEquals(emptyList<Example>(),ranked("yok"))
    }

    @Test fun providerIdentityDoesNotUseUserAlias() {
        assertTrue(AppSearchPolicy.providerMatches("org.example.stream", "Netflix", listOf("netflix")))
        assertFalse(AppSearchPolicy.providerMatches("org.example.audio", "Müzik Çalar", listOf("netflix")))
    }
}
