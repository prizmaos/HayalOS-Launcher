package com.hayalos.launcher

/** Compact shelf labels use genuine flags and progress only, never invented completion. */
internal object MediaShelfStatusPolicy {
    data class Label(val text:String,val description:String)
    fun label(favorite:Boolean,watchlisted:Boolean,position:Long,duration:Long,recording:Boolean=false):Label?{
        val percent=MediaDetailWatchPolicy.progressPercent(position,duration)
        val progress=MediaDetailWatchPolicy.badge(position,duration)
        val description=listOfNotNull("Kayıt sürüyor".takeIf{recording},"Favori".takeIf{favorite},"İzleme listemde".takeIf{watchlisted},progress).joinToString(" • ")
        if(description.isEmpty())return null
        val text=when{
            recording->"● Kayıt"
            percent!=null&&favorite->"★ %$percent"
            percent!=null&&watchlisted->"+ %$percent"
            percent!=null->"%$percent"
            favorite&&watchlisted->"★ Listemde"
            favorite->"Favori"
            else->"Listemde"
        }
        return Label(text,description)
    }
}
