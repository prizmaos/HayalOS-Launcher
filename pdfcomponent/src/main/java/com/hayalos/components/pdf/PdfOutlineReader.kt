package com.hayalos.components.pdf

import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSString
import com.tom_roush.pdfbox.pdmodel.PDDocument
import org.json.JSONArray
import org.json.JSONObject
import java.util.ArrayDeque
import java.util.Collections
import java.util.IdentityHashMap

/** Reads only local outline destination dictionaries. Never follows PDF actions, URI or remote files.
 * Iterative traversal avoids PDFBox recursive page/name/outline traversal on malformed trees. */
internal object PdfOutlineReader {
    private const val MAX_PAGES=100_000
    private const val MAX_PAGE_NODES=120_000
    private const val MAX_PAGE_DEPTH=64
    private const val MAX_NAME_NODES=4096
    private const val MAX_NAME_PAIRS=8192
    private const val MAX_OUTLINE_NODES=2048
    private const val MAX_DEPTH=12
    private const val MAX_ROWS=256
    private const val MAX_WIRE_BYTES=192*1024
    private const val MAX_TITLE=180
    private data class Node(val value:COSDictionary,val depth:Int)
    private fun visited():MutableSet<COSDictionary> = Collections.newSetFromMap(IdentityHashMap<COSDictionary,Boolean>())
    private fun dict(base:COSBase?)=base as? COSDictionary
    private fun text(base:COSBase?,limit:Int):String?=when(base){
        is COSString->if(base.bytes.size<=4096)base.string.takeIf{it.length<=limit}else null
        is COSName->base.name.takeIf{it.length<=limit}
        else->null
    }
    private fun title(node:COSDictionary):String? {
        val raw=node.getDictionaryObject(COSName.TITLE) as? COSString ?: return null
        if(raw.bytes.size>4096)return null
        return raw.string.take(MAX_TITLE).map{
            if(it.isISOControl()||it in '\u202A'..'\u202E'||it in '\u2066'..'\u2069')' 'else it
        }.joinToString("").trim().takeIf{it.isNotBlank()}
    }
    private fun wire(pages:Int,partial:Boolean,skipped:Int,rows:JSONArray)=JSONObject().put("version",1)
        .put("pageCount",pages).put("partial",partial).put("skipped",skipped).put("entries",rows).toString()
    private fun pages(catalog:COSDictionary,expected:Int):IdentityHashMap<COSDictionary,Int>? {
        val root=dict(catalog.getDictionaryObject(COSName.PAGES))?:return null
        val found=IdentityHashMap<COSDictionary,Int>()
        val seen=visited()
        val pending=ArrayDeque<Node>();pending.add(Node(root,0))
        var traversed=0
        while(pending.isNotEmpty()){
            val (node,depth)=pending.removeLast()
            if(++traversed>MAX_PAGE_NODES||depth>MAX_PAGE_DEPTH||!seen.add(node))return null
            val type=node.getDictionaryObject(COSName.TYPE)
            val kids=node.getDictionaryObject(COSName.KIDS) as? COSArray
            if(type==COSName.PAGE){
                if(kids!=null||found.size>=expected)return null
                found[node]=found.size
            }else if(type==COSName.PAGES||type==null&&kids!=null){
                if(kids==null||kids.size()+pending.size+traversed>MAX_PAGE_NODES)return null
                for(i in kids.size()-1 downTo 0){
                    val child=dict(kids.getObject(i))?:return null
                    pending.add(Node(child,depth+1))
                }
            }else return null
        }
        // Do not return wrong page positions from a malformed/incomplete page tree.
        return found.takeIf{it.size==expected}
    }
    private fun localPage(base:COSBase?,map:IdentityHashMap<COSDictionary,Int>):Int? {
        val dest=if(base is COSDictionary)base.getDictionaryObject(COSName.D)else base
        val array=dest as? COSArray?:return null
        if(array.size()<2)return null
        val mode=array.getObject(1) as? COSName?:return null
        if(mode.name !in setOf("XYZ","Fit","FitH","FitV","FitR","FitB","FitBH","FitBV"))return null
        // A number is a remote destination, not an authenticated local page object.
        val target=dict(array.getObject(0))?:return null
        return map[target]
    }
    private data class Names(val values:Map<String,Int>,val partial:Boolean)
    private fun names(catalog:COSDictionary,map:IdentityHashMap<COSDictionary,Int>):Names {
        val values=hashMapOf<String,Int>()
        val ambiguous=hashSetOf<String>()
        var partial=false;var pairs=0
        fun add(name:String?,value:COSBase?) {
            if(++pairs>MAX_NAME_PAIRS){partial=true;return}
            if(name.isNullOrBlank()||name.length>256){partial=true;return}
            val page=localPage(value,map)?:return
            val old=values[name]
            if(name in ambiguous)return
            if(old!=null&&old!=page){ambiguous.add(name);values.remove(name);partial=true}
            else values[name]=page
        }
        val old=dict(catalog.getDictionaryObject(COSName.DESTS))
        if(old!=null){
            var read=0
            for((key,_) in old.entrySet()){
                if(++read>MAX_NAME_PAIRS){partial=true;break}
                add(key.name,old.getDictionaryObject(key))
            }
        }
        val root=dict(dict(catalog.getDictionaryObject(COSName.NAMES))?.getDictionaryObject(COSName.DESTS))
        if(root!=null){
            val seen=visited();val stack=ArrayDeque<Node>();stack.add(Node(root,0))
            var nodes=0
            while(stack.isNotEmpty()){
                val (node,depth)=stack.removeLast()
                if(++nodes>MAX_NAME_NODES){partial=true;break}
                if(depth>MAX_PAGE_DEPTH||!seen.add(node)){partial=true;continue}
                val entries=node.getDictionaryObject(COSName.NAMES) as? COSArray
                if(entries!=null){
                    if(entries.size()%2!=0)partial=true
                    val limit=minOf(entries.size()/2,MAX_NAME_PAIRS-pairs)
                    if(limit<entries.size()/2)partial=true
                    for(i in 0 until limit)add(text(entries.getObject(i*2),256),entries.getObject(i*2+1))
                }
                val kids=node.getDictionaryObject(COSName.KIDS) as? COSArray
                if(kids!=null){
                    val limit=minOf(kids.size(),MAX_NAME_NODES-nodes-stack.size)
                    if(limit<kids.size())partial=true
                    for(i in limit-1 downTo 0){val child=dict(kids.getObject(i));if(child!=null)stack.add(Node(child,depth+1))else partial=true}
                }
            }
        }
        return Names(values,partial)
    }
    private fun destination(node:COSDictionary,pages:IdentityHashMap<COSDictionary,Int>,named:Names):Int? {
        val actionValue=node.getDictionaryObject(COSName.A)
        val action=dict(actionValue)
        // Explicit local GoTo destinations only. Never dereference URI, Launch, JavaScript, GoToR, etc.
        if(actionValue!=null&&(action==null||action.getDictionaryObject(COSName.S)!=COSName.getPDFName("GoTo")))return null
        val target=node.getDictionaryObject(COSName.DEST)?:action?.getDictionaryObject(COSName.D)
        return when(target){
            is COSArray->localPage(target,pages)
            is COSString,is COSName->text(target,256)?.let{named.values[it]}
            else->null
        }
    }
    fun read(doc:PDDocument):String {
        val pageCount=doc.numberOfPages
        val rows=JSONArray()
        if(pageCount !in 1..MAX_PAGES)return wire(pageCount,true,0,rows)
        val catalog=doc.documentCatalog.cosObject
        val outline=dict(catalog.getDictionaryObject(COSName.OUTLINES))?:return wire(pageCount,false,0,rows)
        val first=dict(outline.getDictionaryObject(COSName.FIRST))?:return wire(pageCount,false,0,rows)
        val nativePages=pages(catalog,pageCount)?:return wire(pageCount,true,0,rows)
        val named=names(catalog,nativePages)
        val stack=ArrayDeque<Node>();stack.add(Node(first,0))
        val seen=visited()
        var count=0;var skipped=0;var partial=named.partial
        while(stack.isNotEmpty()){
            val (node,depth)=stack.removeLast()
            if(++count>MAX_OUTLINE_NODES||rows.length()>=MAX_ROWS){partial=true;break}
            if(!seen.add(node)){partial=true;continue}
            val next=dict(node.getDictionaryObject(COSName.NEXT))
            if(next!=null)stack.add(Node(next,depth))
            val child=dict(node.getDictionaryObject(COSName.FIRST))
            if(child!=null){
                if(depth<MAX_DEPTH)stack.add(Node(child,depth+1))else partial=true
            }
            val name=title(node)
            val page=destination(node,nativePages,named)
            if(name==null||page==null||page !in 0 until pageCount){skipped++;continue}
            rows.put(JSONObject().put("title",name).put("page",page).put("depth",depth))
            if(wire(pageCount,partial,skipped,rows).toByteArray(Charsets.UTF_8).size>MAX_WIRE_BYTES-64){
                rows.remove(rows.length()-1);partial=true;break
            }
        }
        return wire(pageCount,partial,skipped,rows)
    }
}
