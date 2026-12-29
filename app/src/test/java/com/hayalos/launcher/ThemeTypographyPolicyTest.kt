package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class ThemeTypographyPolicyTest {
    @Test fun invalidChoicePreservesReference(){
        assertEquals(ThemeTypographyPolicy.Spacing.DEFAULT,ThemeTypographyPolicy.parse("invalid"))
        assertEquals(19f,ThemeTypographyPolicy.height(19f,ThemeTypographyPolicy.Spacing.DEFAULT),0f)
    }
    @Test fun compactAndRelaxedSpacingRemainBounded(){
        assertEquals(18f,ThemeTypographyPolicy.height(20f,ThemeTypographyPolicy.Spacing.COMPACT),0f)
        assertEquals(25f,ThemeTypographyPolicy.height(20f,ThemeTypographyPolicy.Spacing.AIRY),0f)
        assertEquals(0f,ThemeTypographyPolicy.height(Float.NaN,ThemeTypographyPolicy.Spacing.AIRY),0f)
    }
}
