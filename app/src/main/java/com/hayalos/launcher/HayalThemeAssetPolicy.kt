package com.hayalos.launcher

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.CRC32

/** Local user-authorized assets only. No archives, SVG/XML, APK, scripts, URLs or remote fetch. */
internal object HayalThemeAssetPolicy {
    const val MAX_FONT_BYTES=4*1024*1024
    const val MAX_ICON_BYTES=1024*1024
    const val MAX_TOTAL_BYTES=24L*1024*1024
    const val MAX_RECORDS=48
    const val MIN_ICON=16
    const val MAX_ICON=512
    enum class Kind(val ext:String) { PNG("png"),TRUE_TYPE("ttf"),OPEN_TYPE("otf") }
    enum class License(val label:String){OWN("Kendi eserim"),LOCAL_PERMISSION("Yerel kullanım iznim var"),
        CC0("CC0-1.0"),CC_BY("CC-BY-4.0"),OFL("OFL-1.1"),APACHE("Apache-2.0")}
    val slots=linkedMapOf("font" to "Tema yazı tipi","home" to "Ana Sayfa","tv" to "HayPlayer / Canlı TV",
        "haybook" to "HayBook","haycast" to "HayCast","apps" to "Uygulamalar","movies" to "Filmler",
        "series" to "Diziler","radio" to "Radyo")
    fun canonicalSlot(raw:String)=when(raw.lowercase(Locale.ROOT)){
        "live","haytv","channels","nav_hayplayer","nav_tv","nav_canl_tv","nav_canli_tv"->"tv"
        "ana","nav_ana","nav_home","nav_ana_sayfa"->"home"
        "nav_haybook"->"haybook";"nav_haycast"->"haycast";"nav_uygulamalar","nav_hayapps","nav_apps"->"apps"
        "nav_filmler"->"movies";"nav_diziler"->"series";"nav_radyo","nav_hayradyo"->"radio"
        else->raw.lowercase(Locale.ROOT)
    }.takeIf{it in slots&&it!="font"}
    data class Provenance(val name:String,val creator:String,val source:String,val license:License)
    fun validProvenance(value:Provenance,kind:Kind):Boolean {
        fun clean(v:String,max:Int)=v==v.trim()&&v.length in 1..max&&v.none{it.isISOControl()||it in '\u202A'..'\u202E'||it in '\u2066'..'\u2069'}
        return clean(value.name,80)&&clean(value.creator,100)&&clean(value.source,180)&&
            (kind!=Kind.PNG||value.license!=License.OFL)
    }
    fun validSlot(slot:String,kind:Kind)=slot in slots&&((slot=="font")== (kind!=Kind.PNG))
    fun acceptsMime(kind:Kind,mime:String?):Boolean {
        val m=mime?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
        return m in setOf("application/octet-stream","binary/octet-stream")||when(kind){
            Kind.PNG->m=="image/png"
            Kind.TRUE_TYPE->m in setOf("font/ttf","application/x-font-ttf","application/x-truetype-font","application/font-sfnt","font/sfnt")
            Kind.OPEN_TYPE->m in setOf("font/otf","application/x-font-opentype","application/vnd.ms-opentype","application/font-sfnt","font/sfnt")
        }
    }
    fun sha256(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(Locale.ROOT,it.toInt() and 255)}
    private fun u32(bytes:ByteArray,off:Int)=ByteBuffer.wrap(bytes,off,4).order(ByteOrder.BIG_ENDIAN).int.toLong() and 0xffffffffL
    private fun u16(bytes:ByteArray,off:Int)=ByteBuffer.wrap(bytes,off,2).order(ByteOrder.BIG_ENDIAN).short.toInt() and 0xffff
    private fun tag(bytes:ByteArray,offset:Int)=String(bytes,offset,4,Charsets.US_ASCII)
    data class Png(val width:Int,val height:Int)
    fun png(bytes:ByteArray):Png?=runCatching{
        val magic=byteArrayOf(0x89.toByte(),0x50,0x4e,0x47,0x0d,0x0a,0x1a,0x0a)
        if(bytes.size !in 45..MAX_ICON_BYTES||!bytes.copyOfRange(0,8).contentEquals(magic))return@runCatching null
        val allowed=setOf("IHDR","PLTE","tRNS","IDAT","IEND","gAMA","cHRM","sRGB","pHYs","sBIT","bKGD")
        var offset=8;var count=0;var image:Png?=null;var data=false;var end=false
        while(offset<bytes.size){
            require(++count<=128&&bytes.size-offset>=12)
            val length=u32(bytes,offset)
            require(length<=MAX_ICON_BYTES&&length<=bytes.size-offset-12L)
            val n=length.toInt();val type=tag(bytes,offset+4)
            require(type in allowed)
            val dataStart=offset+8
            val crc=CRC32().apply{update(bytes,offset+4,4+n)}.value
            require(crc==u32(bytes,dataStart+n))
            if(count==1)require(type=="IHDR")
            when(type){
                "IHDR"->{
                    require(image==null&&n==13)
                    val w=u32(bytes,dataStart);val h=u32(bytes,dataStart+4)
                    require(w in MIN_ICON.toLong()..MAX_ICON.toLong()&&h in MIN_ICON.toLong()..MAX_ICON.toLong())
                    val depth=bytes[dataStart+8].toInt() and 255;val color=bytes[dataStart+9].toInt() and 255
                    require(depth==8&&color in setOf(0,2,3,4,6)&&bytes[dataStart+10].toInt()==0&&bytes[dataStart+11].toInt()==0&&bytes[dataStart+12].toInt() in 0..1)
                    image=Png(w.toInt(),h.toInt())
                }
                "IDAT"->{require(image!=null&&!end&&n>0);data=true}
                "IEND"->{require(image!=null&&data&&n==0);end=true}
            }
            offset=dataStart+n+4
            if(end){require(offset==bytes.size);break}
        }
        image.takeIf{end&&data}
    }.getOrNull()
    private data class Table(val offset:Int,val size:Int)
    private val tags=setOf("head","maxp","cmap","name","hhea","hmtx","OS/2","glyf","loca","CFF ","post","kern",
        "GPOS","GSUB","GDEF","BASE","STAT","vhea","vmtx","VORG","DSIG","fpgm","prep","cvt ","gasp","LTSH","hdmx","VDMX","meta","PCLT","FFTM")
    /** Single static SFNT only; reject collections, webfont archives, embedded SVG/bitmap/Graphite/variable tables. */
    fun font(bytes:ByteArray):Kind?=runCatching{
        if(bytes.size !in 256..MAX_FONT_BYTES)return@runCatching null
        val magic=u32(bytes,0)
        val kind=when(magic){0x00010000L->Kind.TRUE_TYPE;0x4f54544fL->Kind.OPEN_TYPE;else->return@runCatching null}
        val num=u16(bytes,4)
        require(num in 7..128&&12+16*num<=bytes.size)
        val tables=linkedMapOf<String,Table>()
        for(i in 0 until num){
            val at=12+i*16;val name=tag(bytes,at)
            val offset=u32(bytes,at+8);val length=u32(bytes,at+12)
            require(name in tags&&name !in tables&&offset%4L==0L&&offset>=12L+16L*num&&
                length>0&&offset+length<=bytes.size.toLong())
            tables[name]=Table(offset.toInt(),length.toInt())
        }
        val ordered=tables.values.sortedBy{it.offset}
        require(ordered.zipWithNext().all{(a,b)->a.offset.toLong()+a.size<=b.offset.toLong()})
        fun table(name:String,min:Int):Table=tables[name]?.takeIf{it.size>=min}?:error("Font tablosu eksik")
        val head=table("head",54);val maxp=table("maxp",6);val cmap=table("cmap",4)
        val nameTable=table("name",6);val hhea=table("hhea",36);val hmtx=table("hmtx",4)
        val os=table("OS/2",10)
        require(u32(bytes,head.offset+12)==0x5f0f3cf5L&&u16(bytes,head.offset+18) in 16..16384)
        val glyphs=u16(bytes,maxp.offset+4)
        require(glyphs in 1..20_000)
        val metrics=u16(bytes,hhea.offset+34)
        require(metrics in 1..glyphs&&hmtx.size>=4*metrics+2*(glyphs-metrics))
        val nameCount=u16(bytes,nameTable.offset+2);val nameStrings=u16(bytes,nameTable.offset+4)
        require(nameCount in 1..2048&&6+12*nameCount<=nameStrings&&nameStrings<=nameTable.size)
        for(i in 0 until nameCount){val at=nameTable.offset+6+i*12;val length=u16(bytes,at+8);val off=u16(bytes,at+10);require(nameStrings+off+length<=nameTable.size)}
        // Restricted-license embedding flag is not accepted, even for a private imported asset.
        require((u16(bytes,os.offset+8) and 0x0002)==0)
        val maps=u16(bytes,cmap.offset+2)
        require(u16(bytes,cmap.offset)==0&&maps in 1..64&&4+8*maps<=cmap.size)
        var unicodeMap=false
        for(i in 0 until maps){
            val at=cmap.offset+4+i*8
            val platform=u16(bytes,at);val encoding=u16(bytes,at+2)
            val off=u32(bytes,at+4);require(off>=4L+8L*maps&&off+4<=cmap.size.toLong())
            val sub=cmap.offset+off.toInt();val format=u16(bytes,sub)
            val length=when(format){
                0,4,6->u16(bytes,sub+2).toLong()
                10,12,13->{require(off+8<=cmap.size);u32(bytes,sub+4)}
                14->{require(off+6<=cmap.size);u32(bytes,sub+2)}
                else->error("Unsupported cmap")
            }
            require(length>=4&&off+length<=cmap.size.toLong())
            if((platform==0||(platform==3&&encoding in setOf(1,10)))&&format in setOf(4,12))unicodeMap=true
        }
        require(unicodeMap)
        if(kind==Kind.TRUE_TYPE){
            val glyf=table("glyf",1);val loca=table("loca",2)
            require("CFF " !in tables)
            val shift=u16(bytes,head.offset+50);require(shift in 0..1)
            val stride=if(shift==0)2 else 4
            require((glyphs+1)*stride<=loca.size)
            var prior=0L
            for(i in 0..glyphs){
                val at=loca.offset+i*stride
                val value=if(stride==2)u16(bytes,at)*2L else u32(bytes,at)
                require(value>=prior&&value<=glyf.size.toLong());prior=value
            }
        }else{
            table("CFF ",4)
            require("glyf" !in tables&&"loca" !in tables)
        }
        kind
    }.getOrNull()
}
