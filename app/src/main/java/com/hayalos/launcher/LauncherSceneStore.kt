package com.hayalos.launcher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Restricted to launcher appearance: never captures credentials, media, accounts or remote endpoints. */
internal object LauncherSceneStore {
    data class Scene(val id:String,val name:String,val values:Map<String,Any>)
    data class Change(val at:Long,val before:Map<String,Any>,val after:Map<String,Any>)
    private const val PREFS="hayalos_local_scenes"
    private const val MAX_SCENES=12
    private const val MAX_HISTORY=30
    private val ints=setOf("glass","focusGrow","interfaceScale","motionSpeed")
    private val appInts=setOf("appIconSize","appGridSize")
    val labels=ScenePresetPolicy.labels+mapOf("lite" to "Hafif mod","clock24" to "24 saat","showDate" to "Tarih","showStats" to "Sistem göstergeleri","favFirst" to "Favoriler önce","appShowLabels" to "Uygulama adları","appShowFavoriteMarks" to "Favori işareti","appHideSystemApps" to "Sistem uygulamalarını gizle","appShowNewBadge" to "Yeni etiketi","appShowUsageCount" to "Kullanım sayısı","wAppCards" to "Uygulama kartları","interfaceScale" to "Arayüz ölçeği","motionSpeed" to "Hareket hızı","appIconSize" to "Uygulama ikonu boyutu","appGridSize" to "Uygulama ızgara boyutu")
    private val banned=setOf("module.news","module.sports","module.finance","wNews","wSports","wExchange","wWorld","wNote")
    private fun p(c:Context)=c.getSharedPreferences(PREFS,Context.MODE_PRIVATE)
    private fun owner(c:Context)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN
    fun normalize(input:Map<String,Any>,themes:List<String>):Map<String,Any> =
        input.filterKeys{it in labels && it !in banned}.mapNotNull{(key,value)->
            val v=when(key){
                "theme"->when(value){is Int->themes.getOrNull(value);is String->value.takeIf{it in themes};else->null}
                in ints->(value as? Int)?.takeIf{it in 0..2}
                in appInts->(value as? Int)?.takeIf{it in 0..3}
                else->value as? Boolean
            }
            v?.let{key to it}
        }.toMap()
    fun resolve(input:Map<String,Any>,themes:List<String>):Map<String,Any> = normalize(input,themes).mapValues{(k,v)->
        if(k=="theme")themes.indexOf(v as String) else v
    }
    private fun ids()=Themes.map{it.id}
    private fun snapshot(cfg:Cfg)=normalize(cfg.sceneSnapshot(),ids())
    private fun objectOf(v:Map<String,Any>)=JSONObject().apply{v.forEach{(k,x)->put(k,x)}}
    private fun decodeValues(o:JSONObject)=normalize(o.keys().asSequence().associateWith{o.get(it)},ids())
    private fun list(raw:String?):List<JSONObject> = runCatching{
        val a=JSONArray(raw?:"[]");(0 until a.length()).mapNotNull{a.optJSONObject(it)}
    }.getOrDefault(emptyList())
    private fun array(values:List<JSONObject>)=JSONArray().apply{values.forEach{put(it)}}.toString()
    fun scenes(c:Context):List<Scene> {
        if(!owner(c))return emptyList()
        return list(p(c).getString("scenes_v1",null)).mapNotNull{j->
            val id=j.optString("id");val name=j.optString("name");val data=j.optJSONObject("values")?.let(::decodeValues).orEmpty()
            if(id.length in 1..50&&name.length in 1..40&&data.isNotEmpty())Scene(id,name,data)else null
        }.take(MAX_SCENES)
    }
    @Synchronized fun save(c:Context,cfg:Cfg,name:String):Boolean {
        if(!owner(c))return false
        val safe=name.trim().take(40);if(safe.isBlank())return false
        val data=snapshot(cfg);if(data.isEmpty())return false
        val prior=scenes(c)
        if(prior.size>=MAX_SCENES||prior.any{it.name.equals(safe,true)})return false
        val new=Scene(java.util.UUID.randomUUID().toString(),safe,data)
        return p(c).edit().putString("scenes_v1",array((listOf(new)+prior).map{
            JSONObject().put("id",it.id).put("name",it.name).put("values",objectOf(it.values))
        })).commit()
    }
    fun bootId(c:Context):String? = if(owner(c))p(c).getString("boot_scene",null)else null
    fun setBoot(c:Context,id:String?):Boolean {
        if(!owner(c)||id!=null&&scenes(c).none{it.id==id})return false
        val e=p(c).edit();if(id==null)e.remove("boot_scene")else e.putString("boot_scene",id)
        return e.commit()
    }
    data class Schedule(val sceneId:String,val hour:Int,val days:String="daily")
    fun schedule(c:Context):Schedule?{
        if(!owner(c))return null
        val id=p(c).getString("schedule_scene",null)?:return null
        val hour=p(c).getInt("schedule_hour",-1)
        val days=p(c).getString("schedule_days","daily").orEmpty().takeIf{it in setOf("daily","weekdays","weekend")}?:"daily"
        return if(hour in 0..23&&scenes(c).any{it.id==id})Schedule(id,hour,days)else null
    }
    fun configureSchedule(c:Context,scene:Scene?,hour:Int,days:String="daily"):Boolean{
        if(!owner(c)||hour !in 0..23||days !in setOf("daily","weekdays","weekend")||scene!=null&&scenes(c).none{it==scene})return false
        val e=p(c).edit().remove("schedule_last_day")
        if(scene==null)e.remove("schedule_scene").remove("schedule_hour").remove("schedule_days")
        else e.putString("schedule_scene",scene.id).putInt("schedule_hour",hour).putString("schedule_days",days)
        return e.commit()
    }
    fun shouldApply(hour:Int,currentHour:Int,today:String,lastDay:String?):Boolean =
        hour in 0..23&&currentHour==hour&&today.isNotBlank()&&today!=lastDay
    fun validDay(days:String,day:Int):Boolean=day in 1..7&&when(days){"daily"->true;"weekdays"->day in java.util.Calendar.MONDAY..java.util.Calendar.FRIDAY;"weekend"->day==java.util.Calendar.SATURDAY||day==java.util.Calendar.SUNDAY;else->false}
    fun applySchedule(c:Context,cfg:Cfg):Boolean {
        val sc=schedule(c)?:return false
        val now=java.util.Calendar.getInstance()
        val date=now.get(java.util.Calendar.YEAR).toString()+"-"+now.get(java.util.Calendar.DAY_OF_YEAR)
        if(!validDay(sc.days,now.get(java.util.Calendar.DAY_OF_WEEK))||!shouldApply(sc.hour,now.get(java.util.Calendar.HOUR_OF_DAY),date,p(c).getString("schedule_last_day",null)))return false
        val scene=scenes(c).firstOrNull{it.id==sc.sceneId}?:return false
        // Only local appearance while the foreground launcher is on its home screen; no app or OS action.
        if(apply(c,cfg,scene,diff(c,cfg,scene)))return p(c).edit().putString("schedule_last_day",date).commit()
        return false
    }
    fun change(c:Context,before:Map<String,Any>,after:Map<String,Any>):Boolean{
        if(!owner(c))return false
        val b=normalize(before,ids());val a=normalize(after,ids())
        val keys=b.keys.intersect(a.keys).filter{b[it]!=a[it]}.toSet()
        if(keys.isEmpty())return false
        val o=JSONObject().put("at",System.currentTimeMillis()).put("before",objectOf(b.filterKeys{it in keys})).put("after",objectOf(a.filterKeys{it in keys}))
        return p(c).edit().putString("history_v1",array((listOf(o)+list(p(c).getString("history_v1",null))).take(MAX_HISTORY))).commit()
    }
    fun history(c:Context):List<Change> {
        if(!owner(c))return emptyList()
        return list(p(c).getString("history_v1",null)).mapNotNull{j->
            val b=j.optJSONObject("before")?.let(::decodeValues).orEmpty();val a=j.optJSONObject("after")?.let(::decodeValues).orEmpty()
            if(b.isNotEmpty()&&a.keys==b.keys)Change(j.optLong("at"),b,a) else null
        }.take(MAX_HISTORY)
    }
    fun diff(c:Context,cfg:Cfg,scene:Scene):Map<String,Pair<Any,Any>> {
        if(!owner(c))return emptyMap()
        val current=snapshot(cfg)
        return scene.values.mapNotNull{(k,next)->current[k]?.takeIf{it!=next}?.let{k to (it to next)}}.toMap()
    }
    fun selectedValues(preview:Map<String,Pair<Any,Any>>,selected:Set<String>):Map<String,Any>? {
        if(!preview.keys.containsAll(selected))return null
        return selected.associateWith{preview.getValue(it).second}
    }
    fun applySelected(c:Context,cfg:Cfg,scene:Scene,preview:Map<String,Pair<Any,Any>>,selected:Set<String>):Boolean {
        if(!owner(c)||scenes(c).none{it==scene}||diff(c,cfg,scene)!=preview)return false
        val chosen=selectedValues(preview,selected)?:return false
        cfg.applySceneValues(resolve(chosen,ids()))
        val current=snapshot(cfg)
        return chosen.all{(key,value)->current[key]==value}
    }
    fun apply(c:Context,cfg:Cfg,scene:Scene,preview:Map<String,Pair<Any,Any>>):Boolean =
        applySelected(c,cfg,scene,preview,preview.keys)
    fun undo(c:Context,cfg:Cfg,change:Change):Boolean{
        if(!owner(c)||change !in history(c))return false
        val current=snapshot(cfg)
        if(!change.after.all{(k,v)->current[k]==v})return false
        cfg.applySceneValues(resolve(change.before,ids()))
        return change.before.all{(k,v)->snapshot(cfg)[k]==v}
    }
    /** One normal launcher startup; caller must wait for restored settings and skip safe/setup/guest sessions. */
    fun applyBoot(c:Context,cfg:Cfg):Boolean{
        val id=bootId(c)?:return false
        val scene=scenes(c).firstOrNull{it.id==id}?:return false
        return apply(c,cfg,scene,diff(c,cfg,scene))
    }
    fun recordHealthy(c:Context,id:String){if(owner(c)&&id in ids())p(c).edit().putString("last_healthy_theme",id).apply()}
    fun fallback(c:Context):String = p(c).getString("last_healthy_theme",null)?.takeIf{it in ids()}?:ids().first()
}
