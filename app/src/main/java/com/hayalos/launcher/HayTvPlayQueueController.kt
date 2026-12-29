package com.hayalos.launcher

import android.content.Context
import androidx.compose.runtime.*

/** Runtime queue session is armed only by explicit queue playback, never ordinary catalog playback. */
internal class HayTvPlayQueueController(private val context:Context){
    data class Request(
        val snapshot:HayTvPlayQueuePolicy.State,
        val selected:HayTvPlayQueueStore.Candidate,
        val resolved:List<HayTvPlayQueueStore.Candidate>,
        val arm:Boolean
    )
    private data class Session(
        val queue:HayTvPlayQueuePolicy.State,
        val active:String,
        val generation:Long,
        val resolved:Map<String,HayTvPlayQueueStore.Candidate>
    )
    private var running:Session?=null
    var status by mutableStateOf("Sıra başlatılmadı");private set
    fun stop(){running=null;status="Otomatik sıra durdu; mevcut oynatım değişmedi"}
    fun selectionChanged(generation:Long){running?.let{if(generation>it.generation||generation<0)stop()}}
    fun start(request:Request,entries:List<IptvEntry>,sources:List<IptvSource>,openedGeneration:Long,
        familyAllowed:(IptvEntry)->Boolean):IptvEntry?{
        running=null
        val fresh=HayTvPlayQueueStore.read(context)?:return null
        if(fresh!=request.snapshot||!fresh.enabled||request.selected.key !in fresh.keys||openedGeneration<0)return null
        val current=HayTvPlayQueueStore.resolveFresh(context,request.selected,entries,sources,familyAllowed)?:return null
        if(HayTvPlayQueueStore.read(context)!=fresh)return null
        val resolved=request.resolved.filter{it.key in fresh.keys}.groupBy{it.key}.mapNotNull{(key,candidates)->candidates.singleOrNull()?.let{key to it}}.toMap()
        if(request.arm&&fresh.autoNext){
            running=Session(fresh,current.key,openedGeneration,resolved+(current.key to current))
            status="Sıra etkin • yalnız biten öğeden sonra sıradaki"
        }else status="Yalnız seçilen öğe açılıyor"
        return current.entry
    }
    /** The caller checks real native STATE_ENDED, exact media preparation tag, foreground/modal,
     * playback request, owner profile and selection generation before passing eligible=true. */
    fun nextOnEnded(ended:IptvEntry,entries:List<IptvEntry>,sources:List<IptvSource>,
        actualGeneration:Long,eligible:Boolean,familyAllowed:(IptvEntry)->Boolean):IptvEntry?{
        val run=running?:return null
        if(actualGeneration<run.generation)return null // late callback from the previous preparation
        // Every current event consumes the old session; repeated or stale callbacks cannot dispatch twice.
        running=null
        val fresh=HayTvPlayQueueStore.read(context)
        val old=run.resolved[run.active]
        if(fresh==null||old==null||old.entry.id!=ended.id||old.entry.sourceId!=ended.sourceId||old.entry.kind!=ended.kind||
            !HayTvPlayQueuePolicy.canAdvance(run.queue,fresh,run.active,old.key,run.generation,actualGeneration,eligible)||
            actualGeneration==Long.MAX_VALUE){
            status="Sıra değişti veya oynatım uygun değil";return null
        }
        val endedFresh=HayTvPlayQueueStore.resolveFresh(context,old,entries,sources,familyAllowed)
        if(endedFresh?.entry!=ended){status="Önceki öğenin kimliği değişti; sıra durdu";return null}
        val nextKey=HayTvPlayQueuePolicy.next(fresh,run.active)?:return null
        val expected=run.resolved[nextKey]
        if(expected==null){status="Sıradaki öğe şu anda erişilemiyor; atlanmadı";return null}
        val next=HayTvPlayQueueStore.resolveFresh(context,expected,entries,sources,familyAllowed)
        if(next==null||HayTvPlayQueueStore.read(context)!=fresh){status="Kaynak veya izin değişti; sıra durdu";return null}
        running=run.copy(active=next.key,generation=actualGeneration+1,resolved=run.resolved+(next.key to next))
        status="Sıradaki öğe açılıyor"
        return next.entry
    }
}

@Composable internal fun rememberHayTvPlayQueue(context:Context):HayTvPlayQueueController{
    val controller=remember(context){HayTvPlayQueueController(context)}
    val lifecycle=androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val owner=AdvancedPrefs.get(context).profile==HayalProfile.MAIN
    DisposableEffect(controller,lifecycle,owner){
        val observer=androidx.lifecycle.LifecycleEventObserver{_,event->
            if(event==androidx.lifecycle.Lifecycle.Event.ON_STOP)controller.stop()
        }
        if(!owner)controller.stop()
        lifecycle.addObserver(observer)
        onDispose{lifecycle.removeObserver(observer);controller.stop()}
    }
    return controller
}
