package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test
class HayBookPdfCropPolicyTest {
 @Test fun symmetricCropRetainsValidViewport(){
    assertEquals(HayBookPdfCropPolicy.Rect(100,100,800,1800),HayBookPdfCropPolicy.geometry(1000,2000,HayBookPdfCropPolicy.Crop(10,5)))
    assertEquals(HayBookPdfCropPolicy.Rect(0,0,1000,2000),HayBookPdfCropPolicy.geometry(1000,2000,HayBookPdfCropPolicy.Crop()))
    assertNull(HayBookPdfCropPolicy.geometry(0,2000,HayBookPdfCropPolicy.Crop()))
    assertNull(HayBookPdfCropPolicy.geometry(1000,2000,HayBookPdfCropPolicy.Crop(50,5)))
    assertEquals(HayBookPdfCropPolicy.Rect(0,0,1,1),HayBookPdfCropPolicy.geometry(1,1,HayBookPdfCropPolicy.Crop(15,15)))
 }
 @Test fun profileBookKeysAndStrictValues(){
    assertNotEquals(HayBookPdfCropPolicy.key("MAIN","book-a"),HayBookPdfCropPolicy.key("MAIN","book-b"))
    assertNotEquals(HayBookPdfCropPolicy.key("MAIN","book-a"),HayBookPdfCropPolicy.key("CHILD","book-a"))
    assertNull(HayBookPdfCropPolicy.key("GUEST","book-a"))
    assertNull(HayBookPdfCropPolicy.decode("5|99"))
    assertEquals(HayBookPdfCropPolicy.Crop(5,10),HayBookPdfCropPolicy.decode("5|10"))
 }
}
