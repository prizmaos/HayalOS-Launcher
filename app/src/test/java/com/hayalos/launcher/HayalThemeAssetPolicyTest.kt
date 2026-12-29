package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32
import java.util.zip.DeflaterOutputStream

class HayalThemeAssetPolicyTest {
    private val p=HayalThemeAssetPolicy
    private fun png(width:Int=16,height:Int=16,extra:Boolean=false):ByteArray {
        val bytes=ByteArrayOutputStream()
        val out=DataOutputStream(bytes)
        out.write(byteArrayOf(0x89.toByte(),0x50,0x4e,0x47,0x0d,0x0a,0x1a,0x0a))
        fun chunk(name:String,data:ByteArray){
            val tag=name.toByteArray(Charsets.US_ASCII)
            out.writeInt(data.size);out.write(tag);out.write(data)
            val crc=CRC32().apply{update(tag);update(data)}
            out.writeInt(crc.value.toInt())
        }
        val header=ByteBuffer.allocate(13).order(ByteOrder.BIG_ENDIAN).putInt(width).putInt(height)
            .put(8).put(6).put(0).put(0).put(0).array()
        chunk("IHDR",header)
        if(extra)chunk("acTL",ByteArray(8))
        val compressed=ByteArrayOutputStream()
        DeflaterOutputStream(compressed).use{it.write(ByteArray(16*(1+16*4)))}
        chunk("IDAT",compressed.toByteArray());chunk("IEND",ByteArray(0))
        return bytes.toByteArray()
    }
    @Test fun pngRejectsOversizeDimensionsAnimationCorruptionAndTrailingPayload() {
        val valid=png()
        assertEquals(HayalThemeAssetPolicy.Png(16,16),p.png(valid))
        assertNull(p.png(png(513,16)))
        assertNull(p.png(png(extra=true)))
        assertNull(p.png(valid.copyOf().also{it[20]=(it[20].toInt() xor 1).toByte()}))
        assertNull(p.png(valid+byteArrayOf(0)))
        assertNull(p.png("PNG disguised text".toByteArray()))
    }
    /** Structural SFNT fixture only, deliberately not represented as a usable Android typeface. */
    private fun sfnt():Pair<ByteArray,Map<String,Int>> {
        val tables=linkedMapOf("head" to ByteArray(54),"maxp" to ByteArray(6),"cmap" to ByteArray(28),
            "name" to ByteArray(20),"hhea" to ByteArray(36),"hmtx" to ByteArray(4),"OS/2" to ByteArray(10),
            "glyf" to ByteArray(1),"loca" to ByteArray(4))
        fun buffer(name:String)=ByteBuffer.wrap(tables.getValue(name)).order(ByteOrder.BIG_ENDIAN)
        buffer("head").putInt(12,0x5f0f3cf5).putShort(18,1000.toShort()).putShort(50,0)
        buffer("maxp").putShort(4,1)
        buffer("cmap").putShort(2,1).putShort(4,3).putShort(6,1).putInt(8,12).putShort(12,4).putShort(14,16)
        buffer("name").putShort(2,1).putShort(4,18).putShort(14,2)
        buffer("hhea").putShort(34,1)
        var offset=12+16*tables.size
        val offsets=linkedMapOf<String,Int>()
        for((name,data)in tables){offsets[name]=offset;offset=(offset+data.size+3) and -4}
        val raw=ByteArray(maxOf(256,offset))
        val out=ByteBuffer.wrap(raw).order(ByteOrder.BIG_ENDIAN)
        out.putInt(0,0x00010000);out.putShort(4,tables.size.toShort())
        tables.entries.forEachIndexed{i,(name,data)->
            val at=12+i*16
            name.toByteArray(Charsets.US_ASCII).copyInto(raw,at)
            out.putInt(at+8,offsets.getValue(name));out.putInt(at+12,data.size)
            data.copyInto(raw,offsets.getValue(name))
        }
        return raw to offsets
    }
    @Test fun staticSfntStructuralBoundsAndRestrictedLicenseFlag() {
        val (raw,offsets)=sfnt()
        assertEquals(HayalThemeAssetPolicy.Kind.TRUE_TYPE,p.font(raw))
        val restricted=raw.copyOf().also{ByteBuffer.wrap(it).putShort(offsets.getValue("OS/2")+8,2)}
        assertNull(p.font(restricted))
        val overlap=raw.copyOf().also{ByteBuffer.wrap(it).putInt(12+16+8,offsets.getValue("head"))}
        assertNull(p.font(overlap))
        val outside=raw.copyOf().also{ByteBuffer.wrap(it).putInt(20,Int.MAX_VALUE)}
        assertNull(p.font(outside))
        val svg=raw.copyOf().also{"SVG ".toByteArray().copyInto(it,12)}
        assertNull(p.font(svg))
        assertNull(p.font("ttcf".toByteArray()+ByteArray(512)))
    }
    @Test fun onlyKnownSlotsStrictMimeAndUserAttestedProvenance() {
        val proof=HayalThemeAssetPolicy.Provenance("Icon","Author","Permission record",HayalThemeAssetPolicy.License.CC_BY)
        assertTrue(p.validProvenance(proof,HayalThemeAssetPolicy.Kind.PNG))
        assertFalse(p.validProvenance(proof.copy(creator=""),HayalThemeAssetPolicy.Kind.PNG))
        assertFalse(p.validProvenance(proof.copy(license=HayalThemeAssetPolicy.License.OFL),HayalThemeAssetPolicy.Kind.PNG))
        assertFalse(p.validProvenance(proof.copy(source="bad\npath"),HayalThemeAssetPolicy.Kind.PNG))
        assertEquals("tv",p.canonicalSlot("haytv"))
        assertNull(p.canonicalSlot("../secret"))
        assertNull(p.canonicalSlot("settings"))
        assertFalse(p.validSlot("home",HayalThemeAssetPolicy.Kind.TRUE_TYPE))
        assertTrue(p.acceptsMime(HayalThemeAssetPolicy.Kind.TRUE_TYPE,"font/ttf"))
        assertFalse(p.acceptsMime(HayalThemeAssetPolicy.Kind.PNG,"application/vnd.android.package-archive"))
        assertFalse(p.acceptsMime(HayalThemeAssetPolicy.Kind.PNG,null))
    }
}
