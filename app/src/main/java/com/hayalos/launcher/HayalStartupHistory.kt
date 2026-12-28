package com.hayalos.launcher

import android.content.Context
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import java.util.concurrent.atomic.AtomicBoolean
import org.json.JSONArray
import org.json.JSONObject

/** Opt-in device-local first content draw callback latency; not a rendered frame/fully usable or cold/warm system benchmark. */
internal object HayalStartupHistory{
    private val seenActivity=AtomicBoolean(false)
    private fun prefs(c:Context)=c.getSharedPreferences("hayal_startup_history_v1",Context.MODE_PRIVATE)
    fun allowed(c:Context)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN
    fun enabled(c:Context)=prefs(c).getBoolean("enabled",false)&&allowed(c)
    @Synchronized fun changeEnabled(c:Context,enabled:Boolean):Boolean=allowed(c)&&prefs(c).edit().putBoolean("enabled",enabled).commit()
    fun begin(c:Context,started:Long,onMeasured:(HayalStartupHistoryPolicy.Sample)->Unit):Capture?{
        val kind=if(seenActivity.compareAndSet(false,true))HayalStartupHistoryPolicy.Kind.PROCESS_FIRST else HayalStartupHistoryPolicy.Kind.ACTIVITY_LATER
        return if(runCatching{enabled(c)}.getOrDefault(false))Capture(started,kind,onMeasured) else null
    }
    class Capture(private val started:Long,private val kind:HayalStartupHistoryPolicy.Kind,private val measured:(HayalStartupHistoryPolicy.Sample)->Unit){
        private var root:View?=null
        private var observer:ViewTreeObserver?=null
        private var listener:ViewTreeObserver.OnDrawListener?=null
        private var done=false
        private var closed=false
        fun attach(view:View?){
            if(view==null||closed||root!=null)return
            root=view
            val tree=view.viewTreeObserver
            if(!tree.isAlive){close();return}
            observer=tree
            val l=ViewTreeObserver.OnDrawListener{
                if(!done&&!closed&&view.isShown&&view.width>0&&view.height>0){
                    done=true
                    val elapsed=SystemClock.elapsedRealtime()-started
                    val sample=HayalStartupHistoryPolicy.Sample(System.currentTimeMillis(),elapsed,kind)
                    view.post{
                        if(!closed){
                            close()
                            if(elapsed in 1..60_000L)measured(sample)
                        }
                    }
                }
            }
            listener=l
            runCatching{tree.addOnDrawListener(l)}.onFailure{close()}
        }
        fun close(){
            closed=true
            val l=listener;val old=observer;val current=root?.viewTreeObserver
            if(l!=null)runCatching{if(old?.isAlive==true)old.removeOnDrawListener(l) else if(current?.isAlive==true)current.removeOnDrawListener(l)}
            root=null;observer=null;listener=null
        }
    }
    private fun decode(c:Context):List<HayalStartupHistoryPolicy.Sample>?=runCatching{
        val raw=prefs(c).getString("samples","[]").orEmpty();require(raw.length<=8192)
        val a=JSONArray(raw);require(a.length()<=30)
        (0 until a.length()).map{i->val j=a.getJSONObject(i);HayalStartupHistoryPolicy.Sample(j.getLong("at"),j.getLong("ms"),HayalStartupHistoryPolicy.Kind.valueOf(j.getString("kind")))}
    }.getOrNull()
    @Synchronized fun read(c:Context):List<HayalStartupHistoryPolicy.Sample>?=
        if(!allowed(c))null else decode(c)?.let{HayalStartupHistoryPolicy.bounded(it,System.currentTimeMillis())}
    @Synchronized fun record(c:Context,sample:HayalStartupHistoryPolicy.Sample):Boolean{
        if(!enabled(c))return false
        val now=System.currentTimeMillis();val prior=decode(c)?:return false
        val next=HayalStartupHistoryPolicy.bounded(prior+sample,now)
        if(sample !in next||!enabled(c))return false
        val data=JSONArray().apply{next.forEach{put(JSONObject().put("at",it.at).put("ms",it.durationMs).put("kind",it.kind.name))}}
        return enabled(c)&&prefs(c).edit().putString("samples",data.toString()).commit()
    }
    @Synchronized fun clear(c:Context):Boolean=allowed(c)&&prefs(c).edit().remove("samples").commit()
}
