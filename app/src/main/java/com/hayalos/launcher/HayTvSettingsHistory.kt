package com.hayalos.launcher

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date
import java.util.UUID

/** History contains only declared safe typed values; unknown or malformed prefs are never captured. */
internal object HayTvSettingsHistoryPolicy{
    const val LIMIT=64
    data class Observation(val value:Any?,val valid:Boolean=true)
    data class Entry(val id:String,val at:Long,val key:String,val before:Any?,val after:Any?)
    fun accepted(key:String,value:Any?)=HayTvSettingsDiagnosticsPolicy.descriptors.any{it.key==key&&(value==null||it.valid(value))}
    fun add(history:List<Entry>,entry:Entry,coalesce:Boolean=true):List<Entry>{
        if(entry.id.isBlank()||entry.at<0L||entry.before==entry.after||!accepted(entry.key,entry.before)||!accepted(entry.key,entry.after))return history
        val default=HayTvSettingsDiagnosticsPolicy.descriptors.first{it.key==entry.key}.default
        if((entry.before?:default)==(entry.after?:default))return history
        val last=history.firstOrNull()
        if(coalesce&&last!=null&&last.key==entry.key&&last.after==entry.before&&entry.at>=last.at&&entry.at-last.at<=750L){
            if((last.before?:default)==(entry.after?:default))return history.drop(1)
            return (listOf(last.copy(at=entry.at,after=entry.after))+history.drop(1)).take(LIMIT)
        }
        return (listOf(entry)+history).take(LIMIT)
    }
    fun canRestore(history:List<Entry>,entry:Entry,current:Observation)=current.valid&&current.value==entry.after&&
        history.firstOrNull{it.key==entry.key}==entry&&entry.before!=entry.after&&accepted(entry.key,entry.before)&&accepted(entry.key,entry.after)
}
internal object HayTvSettingsHistoryStore{
    private const val KEY="history"
    private val restoring=mutableSetOf<String>()
    private fun player(ctx:Context)=ctx.getSharedPreferences("haytv_player",Context.MODE_PRIVATE)
    fun prefs(ctx:Context)=ctx.getSharedPreferences("haytv_settings_history_v1",Context.MODE_PRIVATE)
    fun observe(prefs:SharedPreferences,key:String):HayTvSettingsHistoryPolicy.Observation{
        val d=HayTvSettingsDiagnosticsPolicy.descriptors.firstOrNull{it.key==key}?:return HayTvSettingsHistoryPolicy.Observation(null,false)
        if(!prefs.contains(key))return HayTvSettingsHistoryPolicy.Observation(null)
        return runCatching{
            val value=when(val def=d.default){
                is Int->prefs.getInt(key,def)
                is Float->prefs.getFloat(key,def)
                is String->prefs.getString(key,def)
                is Boolean->prefs.getBoolean(key,def)
                else->null
            }
            HayTvSettingsHistoryPolicy.Observation(value,value!=null&&d.valid(value))
        }.getOrDefault(HayTvSettingsHistoryPolicy.Observation(null,false))
    }
    private fun decode(raw:String?):List<HayTvSettingsHistoryPolicy.Entry>{
        if(raw==null)return emptyList()
        require(raw.length<=64*1024)
        val array=JSONArray(raw);require(array.length()<=HayTvSettingsHistoryPolicy.LIMIT)
        val result=ArrayList<HayTvSettingsHistoryPolicy.Entry>()
        for(i in 0 until array.length()){
            val obj=array.getJSONObject(i);val key=obj.getString("key")
            val d=HayTvSettingsDiagnosticsPolicy.descriptors.firstOrNull{it.key==key}?:continue
            fun value(name:String):Any?=if(obj.isNull(name))null else when(d.default){
                is Int->obj.getInt(name);is Float->obj.getDouble(name).toFloat();is String->obj.getString(name);is Boolean->obj.getBoolean(name);else->error("Invalid setting type")
            }
            val item=HayTvSettingsHistoryPolicy.Entry(obj.getString("id"),obj.getLong("at"),key,value("before"),value("after"))
            if(item.at>=0L&&item.id.isNotBlank()&&item.before!=item.after&&HayTvSettingsHistoryPolicy.accepted(key,item.before)&&HayTvSettingsHistoryPolicy.accepted(key,item.after))result.add(item)
        }
        return result
    }
    fun read(ctx:Context):List<HayTvSettingsHistoryPolicy.Entry> = if(!canManageHayTvSources(ctx))emptyList()
        else runCatching{decode(prefs(ctx).getString(KEY,null))}.getOrDefault(emptyList())
    @Synchronized fun record(ctx:Context,key:String,before:HayTvSettingsHistoryPolicy.Observation,after:HayTvSettingsHistoryPolicy.Observation){
        if(!canManageHayTvSources(ctx)||!before.valid||!after.valid||before.value==after.value)return
        runCatching{
            val p=prefs(ctx);val history=decode(p.getString(KEY,null))
            val next=HayTvSettingsHistoryPolicy.add(history,HayTvSettingsHistoryPolicy.Entry(UUID.randomUUID().toString(),System.currentTimeMillis(),key,before.value,after.value),key !in restoring)
            if(next==history)return
            val array=JSONArray()
            next.forEach{item->array.put(JSONObject().put("id",item.id).put("at",item.at).put("key",item.key)
                .put("before",item.before?:JSONObject.NULL).put("after",item.after?:JSONObject.NULL))}
            p.edit().putString(KEY,array.toString()).apply()
        }
    }
    @Synchronized fun restore(ctx:Context,entry:HayTvSettingsHistoryPolicy.Entry):Boolean{
        if(!canManageHayTvSources(ctx))return false
        val prefs=player(ctx)
        if(!HayTvSettingsHistoryPolicy.canRestore(read(ctx),entry,observe(prefs,entry.key)))return false
        val editor=prefs.edit()
        when(val v=entry.before){
            null->editor.remove(entry.key)
            is Int->editor.putInt(entry.key,v)
            is Float->editor.putFloat(entry.key,v)
            is Boolean->editor.putBoolean(entry.key,v)
            is String->editor.putString(entry.key,v)
            else->return false
        }
        restoring.add(entry.key)
        return try{editor.commit()&&observe(prefs,entry.key)==HayTvSettingsHistoryPolicy.Observation(entry.before)}finally{restoring.remove(entry.key)}
    }
}

/** Observer follows actual Player preference commits rather than inventing changes from button clicks. */
@Composable internal fun HayTvObserveSettingsHistory(ctx:Context,profile:String){
    val prefs=remember(ctx){ctx.getSharedPreferences("haytv_player",Context.MODE_PRIVATE)}
    DisposableEffect(prefs,profile){
        val keys=HayTvSettingsDiagnosticsPolicy.descriptors.map{it.key}.toSet()
        val previous=keys.associateWith{HayTvSettingsHistoryStore.observe(prefs,it)}.toMutableMap()
        val listener=SharedPreferences.OnSharedPreferenceChangeListener{_,changed->
            val selected=if(changed==null)keys else setOf(changed).intersect(keys)
            selected.forEach{key->
                val current=HayTvSettingsHistoryStore.observe(prefs,key)
                val old=previous.put(key,current)
                if(profile=="MAIN"&&old!=null)HayTvSettingsHistoryStore.record(ctx,key,old,current)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose{prefs.unregisterOnSharedPreferenceChangeListener(listener)}
    }
}
@Composable internal fun HayTvSettingsHistoryPanel(ctx:Context,rows:List<HayTvSettingsDiagnosticsPolicy.Row>){
    var revision by remember{mutableIntStateOf(0)}
    var armed by remember{mutableStateOf<HayTvSettingsHistoryPolicy.Entry?>(null)}
    var message by remember{mutableStateOf("")}
    val prefs=remember(ctx){HayTvSettingsHistoryStore.prefs(ctx)}
    DisposableEffect(prefs){
        val listener=SharedPreferences.OnSharedPreferenceChangeListener{_,_->revision++}
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose{prefs.unregisterOnSharedPreferenceChangeListener(listener)}
    }
    val history=remember(revision){HayTvSettingsHistoryStore.read(ctx)}
    LaunchedEffect(history,rows,armed){val pending=armed;if(pending!=null&&
        !HayTvSettingsHistoryPolicy.canRestore(history,pending,HayTvSettingsHistoryPolicy.Observation(rows.firstOrNull{it.key==pending.key}?.raw))){
        armed=null;message="Değer veya geçmiş değişti; üzerine yazılmadı."
    }}
    val descriptors=HayTvSettingsDiagnosticsPolicy.descriptors.associateBy{it.key}
    Text("Kalıcı Player ayar geçmişi",fontWeight=FontWeight.Bold)
    Text("Player açıkken ana kullanıcının gerçek izinli ayar değişiklikleri, son ${HayTvSettingsHistoryPolicy.LIMIT} kayıt. Kaynak/PIN/hesap verisi yok.",fontSize=11.sp)
    if(history.isEmpty())Text("Henüz gözlenen değişiklik yok.",fontSize=11.sp)
    history.take(20).forEach{item->key(item.id){
        val d=descriptors[item.key]
        if(d!=null){
            Text(d.name+" • "+DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(Date(item.at)),fontSize=11.sp,fontWeight=FontWeight.SemiBold)
            Text(d.label(item.before?:d.default)+" → "+d.label(item.after?:d.default),fontSize=11.sp)
            val row=rows.firstOrNull{it.key==item.key}
            val canUndo=HayTvSettingsHistoryPolicy.canRestore(history,item,HayTvSettingsHistoryPolicy.Observation(row?.raw,row!=null))
            if(armed==item){
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    HayTvTextButton(modifier=Modifier.weight(1f),enabled=canUndo,onClick={
                        message=if(HayTvSettingsHistoryStore.restore(ctx,item))"Ayar önceki değerine geri döndü."else "Değer değişti; üzerine yazılmadı."
                        armed=null;revision++
                    }){Text("Geri almayı onayla")}
                    HayTvTextButton(modifier=Modifier.weight(1f),onClick={armed=null}){Text("Vazgeç")}
                }
            }else if(canUndo)HayTvTextButton(onClick={armed=item;message=""}){Text("Bu değişikliği geri al")}
        }
    }}
    if(message.isNotBlank())Text(message,fontSize=11.sp)
}
