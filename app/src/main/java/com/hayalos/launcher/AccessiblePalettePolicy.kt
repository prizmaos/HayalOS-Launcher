package com.hayalos.launcher

/** High-distinction, contrast-checked semantic swatches; not a medical simulation or photo filter. */
object AccessiblePalettePolicy {
    enum class Mode(val label:String){ORIGINAL("Tema renkleri"),BLUE_ORANGE("Mavi / turuncu"),CYAN_MAGENTA("Camgöbeği / mor"),MONO("Yüksek kontrast siyah-beyaz")}
    data class Palette(val base:Int,val panel:Int,val ink:Int,val muted:Int,val focus:Int,val secondary:Int,val border:Int,val rails:List<Int>)
    private fun rgb(value:Long)=value.toInt()
    private fun colors(vararg values:Long)=values.map(::rgb)
    private val palettes:Map<Pair<Mode,Boolean>,Palette> by lazy {
        Mode.entries.filter{it!=Mode.ORIGINAL}.flatMap{mode->listOf(false,true).map{light->(mode to light) to buildPalette(mode,light)!!}}.toMap()
    }
    fun palette(mode:Mode,light:Boolean):Palette?=if(mode==Mode.ORIGINAL)null else palettes[mode to light]
    private fun buildPalette(mode:Mode,light:Boolean):Palette?{
        if(mode==Mode.ORIGINAL)return null
        val darkBase=rgb(0xFF0A111B);val darkPanel=rgb(0xFF142131)
        val lightBase=rgb(0xFFF5F7FA);val lightPanel=rgb(0xFFFFFFFF)
        val ink=if(light)rgb(0xFF101821)else rgb(0xFFF7F9FC)
        val muted=if(light)rgb(0xFF3C4B59)else rgb(0xFFCAD5E0)
        val focus=when(mode){
            Mode.BLUE_ORANGE->if(light)rgb(0xFF00538D)else rgb(0xFF82CEFF)
            Mode.CYAN_MAGENTA->if(light)rgb(0xFF00656A)else rgb(0xFF79E8EA)
            Mode.MONO->if(light)rgb(0xFF111111)else rgb(0xFFFFFFFF)
            else->return null
        }
        val secondary=when(mode){
            Mode.BLUE_ORANGE->if(light)rgb(0xFF854200)else rgb(0xFFFFC67D)
            Mode.CYAN_MAGENTA->if(light)rgb(0xFF7B245D)else rgb(0xFFFFAFE4)
            Mode.MONO->if(light)rgb(0xFF444444)else rgb(0xFFBDBDBD)
            else->return null
        }
        val rails=when(mode){
            Mode.BLUE_ORANGE->if(light)colors(0xFFBDDFFE,0xFFFFDABC,0xFFC4D5E9,0xFFF1E5CB,0xFFD0DFEC,0xFFE8CBAA,0xFFDBE9F8,0xFFF5D4A7,0xFFDFE5EB,0xFFF5E9D9)
                else colors(0xFF164568,0xFF683D10,0xFF25445D,0xFF684B23,0xFF153B4E,0xFF593A18,0xFF2B4865,0xFF6A4922,0xFF374351,0xFF544A3B)
            Mode.CYAN_MAGENTA->if(light)colors(0xFFC4E9E9,0xFFF1CDE7,0xFFD6E8E8,0xFFEAD8EF,0xFFCCE9EC,0xFFF5DCE4,0xFFD7E4E6,0xFFE0D5EE,0xFFDFE5EB,0xFFEDE3EA)
                else colors(0xFF12505A,0xFF683752,0xFF254D50,0xFF533C65,0xFF18464D,0xFF633646,0xFF314B51,0xFF534266,0xFF374351,0xFF51404B)
            Mode.MONO->if(light)colors(0xFFFFFFFF,0xFFE8E8E8,0xFFF1F1F1,0xFFD5D5D5,0xFFE0E0E0,0xFFFAFAFA,0xFFDDDDDD,0xFFECECEC,0xFFF5F5F5,0xFFDADADA)
                else colors(0xFF101010,0xFF292929,0xFF202020,0xFF353535,0xFF171717,0xFF2D2D2D,0xFF252525,0xFF323232,0xFF1D1D1D,0xFF393939)
            else->return null
        }
        return Palette(if(light)lightBase else darkBase,if(light)lightPanel else darkPanel,ink,muted,focus,secondary,focus,rails)
    }
}
