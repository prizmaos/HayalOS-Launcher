package com.hayalos.launcher

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/** Latest scoped Drive backup list. A malformed or incomplete response must
 * surface as an error, not as an apparently empty backup history. */
internal object DriveBackupListPolicy {
    const val LIMIT=20
    private const val MAX_PAGES=8
    private val idPattern=Regex("^[A-Za-z0-9_-]{8,128}$")
    data class Page(val files:List<DriveBackupFile>,val nextToken:String?)
    private fun fail():Nothing=error("Google Drive yedek listesi doğrulanamadı.")
    private fun asText(element:JsonElement?):String {
        if(element==null||!element.isJsonPrimitive||!element.asJsonPrimitive.isString)fail()
        return element.asString
    }
    private fun optionalText(row:JsonObject,name:String):String =
        if(row.has(name)&&!row.get(name).isJsonNull)asText(row.get(name)) else ""
    fun parsePage(raw:String):Page {
        val root=runCatching{JsonParser.parseString(raw)}.getOrNull()?.takeIf{it.isJsonObject}?.asJsonObject?:fail()
        if(root.has("incompleteSearch")){
            val value=root.get("incompleteSearch")
            if(!value.isJsonPrimitive||!value.asJsonPrimitive.isBoolean||value.asBoolean)fail()
        }
        if(!root.has("files")&&!root.has("nextPageToken")&&!root.has("incompleteSearch"))fail()
        val elements=if(root.has("files"))root.get("files").takeIf{it.isJsonArray}?.asJsonArray?:fail()
            else com.google.gson.JsonArray()
        if(elements.size()>LIMIT)fail()
        val files=elements.map { el ->
            val row=el.takeIf{it.isJsonObject}?.asJsonObject?:fail()
            val id=asText(row.get("id"))
            val name=asText(row.get("name"))
            if(!idPattern.matches(id)||name.isBlank()||name.length>512||name.any{it.isISOControl()})fail()
            val size=if(row.has("size")&&!row.get("size").isJsonNull){
                val value=row.get("size")
                if(!value.isJsonPrimitive||value.asJsonPrimitive.isBoolean)fail()
                value.asString.toLongOrNull()?.takeIf{it>=0}?:fail()
            }else 0L
            val modified=optionalText(row,"modifiedTime")
            if(modified.length>128||modified.any{it.isISOControl()})fail()
            DriveBackupFile(id,name,size,modified)
        }
        return Page(files,optionalText(root,"nextPageToken").takeIf{it.isNotEmpty()})
    }
    fun collect(fetch:(String?)->Page):List<DriveBackupFile> {
        val rows=ArrayList<DriveBackupFile>()
        val ids=HashSet<String>()
        val seenTokens=HashSet<String>()
        var token:String?=null
        repeat(MAX_PAGES){
            val page=fetch(token)
            if(page.files.size>LIMIT)fail()
            page.files.forEach{file->if(!ids.add(file.id))fail();rows.add(file)}
            if(rows.size>=LIMIT)return rows.take(LIMIT)
            val next=page.nextToken?:return rows
            if(next.isBlank()||next.length>4096||next.any{it.isISOControl()}||!seenTokens.add(next))fail()
            token=next
        }
        fail()
    }
}
