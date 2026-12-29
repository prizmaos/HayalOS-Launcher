package com.hayalos.launcher

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

/** Re-resolve each selection inside current, approved catalog/received-file inventory. */
internal object HayTvPlayQueueStore {
    data class Candidate(val key:String,val entry:IptvEntry,val label:String,val local:Boolean)
    private fun prefs(c:Context)=c.getSharedPreferences("haytv_play_queue_v1",Context.MODE_PRIVATE)
    fun allowed(c:Context)=canManageHayTvSources(c)&&AdvancedPrefs.get(c).profile==HayalProfile.MAIN&&HayalSections.enabled(c,"player")
    @Synchronized fun read(c:Context):HayTvPlayQueuePolicy.State?{
        if(!allowed(c))return null
        return runCatching{
            val raw=prefs(c).getString("state",null)?:return@runCatching HayTvPlayQueuePolicy.State()
            require(raw.length<=8192)
            val json=JSONObject(raw)
            require(json.keys().asSequence().toSet()==setOf("enabled","autoNext","keys"))
            val array=json.getJSONArray("keys")
            require(array.length()<=HayTvPlayQueuePolicy.MAX_ITEMS)
            HayTvPlayQueuePolicy.State(json.get("enabled") as Boolean,json.get("autoNext") as Boolean,
                (0 until array.length()).map{array.get(it) as String}).also{require(HayTvPlayQueuePolicy.valid(it))}
        }.getOrNull()
    }
    @Synchronized fun replace(c:Context,expected:HayTvPlayQueuePolicy.State,next:HayTvPlayQueuePolicy.State):Boolean{
        if(!allowed(c)||!HayTvPlayQueuePolicy.valid(next)||read(c)!=expected)return false
        val json=JSONObject().put("enabled",next.enabled).put("autoNext",next.autoNext).put("keys",JSONArray(next.keys)).toString()
        return runCatching{allowed(c)&&prefs(c).edit().putString("state",json).commit()&&read(c)==next}.getOrDefault(false)
    }
    private fun approved(c:Context,sources:List<IptvSource>):Map<String,IptvSource>{
        if(!allowed(c))return emptyMap()
        val builtins=(HAYALOS_BUILTIN_IPTV_SOURCES+HAYALOS_OPEN_FILMS).associateBy{it.id}
        val saved=IptvVault.load(c).groupBy{it.id}
        return sources.groupBy{it.id}.mapNotNull{(id,rows)->
            val source=rows.singleOrNull()?:return@mapNotNull null
            val builtin=builtins[id]
            val ok=if(builtin!=null)builtin==source&&HayTvSourceConsent.builtInAllowed(c,builtin)
                else saved[id]?.singleOrNull()==source&&HayTvSourceConsent.accepted(c,source.address,source.type)
            if(ok)id to source else null
        }.toMap()
    }
    private fun locks(c:Context)=c.getSharedPreferences("haytv_player",Context.MODE_PRIVATE).getStringSet("locked_channels",emptySet()).orEmpty()
    private fun providerCandidate(entry:IptvEntry,source:IptvSource,blocked:Set<String>):Candidate?{
        if(entry.kind!="movie"||entry.id.isBlank()||entry.sourceId!=source.id||entry.sourceCommand.isNotBlank()||
            source.type in setOf("stalker","stremio")||entry.sourceId+"|"+entry.id in blocked)return null
        // This queue uses direct native playable entries only, not portal commands or embedded web video.
        val uri=runCatching{java.net.URI(entry.streamUrl)}.getOrNull()?:return null
        if(uri.scheme?.lowercase(Locale.ROOT) !in setOf("http","https")||uri.host.isNullOrBlank()||
            extractYouTubeVideoId(entry.streamUrl)!=null)return null
        val key=HayTvPlayQueuePolicy.fingerprint("film",listOf(source.id,source.type,source.address,source.username,source.password,
            source.userAgent,source.referer,source.customHeaders,entry.id,entry.kind,entry.streamUrl))?:return null
        return Candidate(key,entry,source.name.take(120),false)
    }
    private val audioExtensions=setOf("mp3","m4a","aac","ogg","opus","wav","flac")
    private val videoExtensions=setOf("mp4","m4v","mkv","webm","mov","avi","ts","mpeg","mpg")
    private fun localCandidate(file:File,blocked:Set<String>):Candidate?=runCatching{
        val extension=file.extension.lowercase(Locale.ROOT)
        if(extension !in audioExtensions&&extension !in videoExtensions)return@runCatching null
        val detail=HayTvPhoneRemote.transferDetails(file.name)?:return@runCatching null
        val path=file.canonicalFile
        if(detail.file.canonicalFile!=path||path!=file.absoluteFile||!file.isFile||!file.canRead()||
            file.length()<=0||detail.bytes!=file.length()||file.lastModified()<=0)return@runCatching null
        val id="haycast_file:${file.name}"
        if("haycast-received|$id" in blocked)return@runCatching null
        val audio=extension in audioExtensions
        val key=HayTvPlayQueuePolicy.fingerprint(if(audio)"local-audio" else "local-film",listOf(file.name,path.path,
            file.length().toString(),file.lastModified().toString(),detail.completedAt.toString(),detail.verifiedSha256.orEmpty()))?:return@runCatching null
        val item=IptvEntry(id=id,name=detail.name.take(160),streamUrl=Uri.fromFile(file).toString(),
            group="HayCast Gelenler",kind=if(audio)"radio" else "movie",sourceId="haycast-received")
        Candidate(key,item,if(audio)"Yerel ses • $extension" else "Yerel video • $extension",true)
    }.getOrNull()

    /** Uses local memory/catalog and completed transfer metadata only; no stream/provider request. */
    fun candidates(c:Context,entries:List<IptvEntry>,sources:List<IptvSource>):List<Candidate>{
        val source=approved(c,sources);if(!allowed(c))return emptyList()
        val blocked=locks(c)
        val movies=entries.asSequence().filter{it.kind=="movie"}.take(HayTvPlayQueuePolicy.MAX_CATALOG).toList()
            .groupBy{Triple(it.sourceId,it.id,it.kind)}.values.mapNotNull{it.singleOrNull()}.asSequence()
            .mapNotNull{e->source[e.sourceId]?.let{providerCandidate(e,it,blocked)}}.toList()
        val local=HayTvPhoneRemote.receivedMediaFiles().take(256).mapNotNull{localCandidate(it,blocked)}
        // Reject ambiguous exact fingerprints rather than guessing between duplicate entries.
        return (movies+local).groupBy{it.key}.values.mapNotNull{it.singleOrNull()}
    }
    fun resolveFresh(c:Context,expected:Candidate,entries:List<IptvEntry>,sources:List<IptvSource>,familyAllowed:(IptvEntry)->Boolean):Candidate?{
        if(!allowed(c))return null
        val blocked=locks(c)
        val checked=if(expected.local){
            val name=expected.entry.id.removePrefix("haycast_file:")
            HayTvPhoneRemote.receivedMediaFiles().singleOrNull{it.name==name}?.let{localCandidate(it,blocked)}
        }else{
            val entry=entries.singleOrNull{it.id==expected.entry.id&&it.sourceId==expected.entry.sourceId&&it.kind==expected.entry.kind}?:return null
            val source=approved(c,sources)[entry.sourceId]?:return null
            providerCandidate(entry,source,blocked)
        }?:return null
        return checked.takeIf{it.key==expected.key&&allowed(c)&&runCatching{familyAllowed(it.entry)}.getOrDefault(false)}
    }
}
