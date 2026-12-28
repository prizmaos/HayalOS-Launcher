package com.hayalos.launcher

/** Entry effects on existing navigation-page layers, never simultaneous playback compositions. */
internal object ThemeMenuTransitionPolicy {
    enum class Mode(val label:String){OFF("Kapalı"),FADE("Solma"),SLIDE("Kaydırma"),DEPTH("Derinlik")}
    enum class Direction(val label:String){LEFT("Soldan"),RIGHT("Sağdan"),UP("Üstten"),DOWN("Alttan")}
    val durations=listOf(150,250,350)
    data class Config(val mode:Mode=Mode.OFF,val direction:Direction=Direction.RIGHT,val duration:Int=250)
    data class Transform(val alpha:Float=1f,val dx:Float=0f,val dy:Float=0f,val scale:Float=1f)
    fun allowedRoute(route:String)=route in setOf("apps","recent","control","settings","theme_settings","search","notif","guide","about","perf")
    fun transform(config:Config,fraction:Float):Transform{
        val remaining=1f-fraction.takeIf{it.isFinite()}?.coerceIn(0f,1f).let{it?:1f}
        return when(config.mode){
            Mode.OFF->Transform()
            Mode.FADE->Transform(alpha=1f-.22f*remaining)
            Mode.DEPTH->Transform(alpha=1f-.14f*remaining,scale=1f-.025f*remaining)
            Mode.SLIDE->Transform(alpha=1f-.12f*remaining,
                dx=when(config.direction){Direction.LEFT->-12f*remaining;Direction.RIGHT->12f*remaining;else->0f},
                dy=when(config.direction){Direction.UP->-12f*remaining;Direction.DOWN->12f*remaining;else->0f})
        }
    }
    fun encode(c:Config)="${c.mode.name}|${c.direction.name}|${c.duration}"
    fun decode(raw:String?):Config=runCatching{
        val p=raw?.split('|')?:return@runCatching Config()
        require(p.size==3)
        Config(Mode.valueOf(p[0]),Direction.valueOf(p[1]),p[2].toInt()).also{require(it.duration in durations)}
    }.getOrDefault(Config())
}
