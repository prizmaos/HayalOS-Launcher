package com.hayalos.launcher

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.util.UUID

internal object HayBookChildCustomStore{
    fun prefs(c:Context):SharedPreferences=c.getSharedPreferences("haybook_child_local_text_v1",Context.MODE_PRIVATE)
    private fun owner(c:Context)=HayalSections.enabled(c,"book")&&HayBookChildMode.isOwner(c)
    private fun valid(story:ChildStory)=
        story.id.startsWith("local-child-")&&runCatching{UUID.fromString(story.id.removePrefix("local-child-")).toString()==story.id.removePrefix("local-child-")}.getOrDefault(false)&&
        story.url.isEmpty()&&story.category=="Hikâye"&&story.level==1&&HayBookChildCustomPolicy.valid(story.title,story.author,story.age,story.text)
    private fun readAll(c:Context):List<ChildStory>?=runCatching{
        val raw=prefs(c).getString("stories","[]")?:"[]";require(raw.toByteArray(Charsets.UTF_8).size<=4_000_000)
        val a=JSONArray(raw);require(a.length()<=HayBookChildCustomPolicy.MAX_STORIES)
        val entries=(0 until a.length()).map{i->
            val j=a.getJSONObject(i)
            require(j.keys().asSequence().toSet()==setOf("id","title","author","age","text"))
            ChildStory(j.get("id") as String,j.get("title") as String,1,"Hikâye",j.get("age") as String,"",j.get("author") as String,j.get("text") as String)
        }
        require(entries.all(::valid)&&entries.map{it.id}.distinct().size==entries.size)
        entries
    }.getOrNull()
    @Synchronized fun read(c:Context):List<ChildStory>?{
        if(owner(c))return readAll(c)?.takeIf{owner(c)}
        if(!HayalSections.enabled(c,"book")||!HayBookChildMode.restricted(c))return emptyList()
        val cfg=HayBookChildMode.read(c)
        return readAll(c)?.filter{HayBookChildPolicy.approved(HayBookChildMode.story(it),cfg.maxAge,cfg.approved)}
            ?.takeIf{HayBookChildMode.restricted(c)&&HayBookChildMode.read(c)==cfg}
    }
    fun selectedText(c:Context,uri:Uri):String?=runCatching{
        if(!owner(c)||uri.scheme!="content")return@runCatching null
        val text=c.contentResolver.openInputStream(uri)?.use{input->
            val out=ByteArrayOutputStream();val b=ByteArray(8192)
            while(true){val n=input.read(b,0,minOf(b.size,HayBookChildCustomPolicy.MAX_BYTES+1-out.size()))
                if(n<0)break
                require(n>0);out.write(b,0,n);require(out.size()<=HayBookChildCustomPolicy.MAX_BYTES)}
            Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(out.toByteArray())).toString().trim()
        }
        text?.takeIf{owner(c)&&HayBookChildCustomPolicy.valid("Metin","","7–9",it)}
    }.getOrNull()
    private fun insideLocal(c:Context,b:HayBookRecord):Boolean=runCatching{
        val root=java.io.File(c.filesDir,"haybook").canonicalFile
        val file=java.io.File(b.file)
        b.origin=="Yerel dosya"&&b.format=="txt"&&file.isFile&&file.canonicalFile.parentFile==root&&
            file.absoluteFile==file.canonicalFile&&file.length() in 1L..HayBookChildCustomPolicy.MAX_BYTES.toLong()
    }.getOrDefault(false)
    fun localBooks(c:Context):List<HayBookRecord>{
        if(!owner(c))return emptyList()
        return HayBookLibrary.books(c).filter{insideLocal(c,it)}.takeIf{owner(c)}.orEmpty()
    }
    fun localText(c:Context,b:HayBookRecord):String?=runCatching{
        if(!owner(c)||!insideLocal(c,b)||HayBookLibrary.books(c).singleOrNull{it.id==b.id}!=b)return@runCatching null
        val file=java.io.File(b.file);val expectedSize=file.length();val expectedMtime=file.lastModified()
        val bytes=file.inputStream().use{input->
            val out=ByteArrayOutputStream();val buffer=ByteArray(8192)
            while(true){val n=input.read(buffer);if(n<0)break;require(out.size()+n<=HayBookChildCustomPolicy.MAX_BYTES);out.write(buffer,0,n)}
            out.toByteArray()
        }
        val text=Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF").trim()
        text.takeIf{owner(c)&&insideLocal(c,b)&&file.length()==expectedSize&&file.lastModified()==expectedMtime&&
            HayBookLibrary.books(c).singleOrNull{it.id==b.id}==b&&HayBookChildCustomPolicy.valid("Metin","","7–9",it)}
    }.getOrNull()
    private fun write(c:Context,entries:List<ChildStory>):Boolean {
        if(!owner(c)||entries.size>HayBookChildCustomPolicy.MAX_STORIES||!entries.all(::valid))return false
        val raw=JSONArray().apply{entries.forEach{put(JSONObject().put("id",it.id).put("title",it.title).put("author",it.author).put("age",it.age).put("text",it.text))}}.toString()
        if(raw.toByteArray(Charsets.UTF_8).size>4_000_000)return false
        return owner(c)&&prefs(c).edit().putString("stories",raw).commit()&&readAll(c)==entries
    }
    @Synchronized fun save(c:Context,title:String,author:String,age:String,text:String):Boolean{
        if(!owner(c)||!HayBookChildCustomPolicy.valid(title,author,age,text))return false
        val old=readAll(c)?:return false
        if(old.size>=HayBookChildCustomPolicy.MAX_STORIES)return false
        val story=ChildStory("local-child-"+UUID.randomUUID(),title,1,"Hikâye",age,"",author,text)
        return owner(c)&&readAll(c)==old&&write(c,old+story)
    }
    @Synchronized fun remove(c:Context,expected:ChildStory):Boolean{
        if(!owner(c)||!valid(expected))return false
        val approval=HayBookChildPolicy.fingerprint(HayBookChildMode.story(expected))
        if(approval in HayBookChildMode.read(c).approved)return false
        val old=readAll(c)?:return false
        if(old.singleOrNull{it.id==expected.id}!=expected)return false
        return owner(c)&&approval !in HayBookChildMode.read(c).approved&&write(c,old.filterNot{it==expected})
    }
}
