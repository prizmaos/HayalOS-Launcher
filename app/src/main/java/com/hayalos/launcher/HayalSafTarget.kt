package com.hayalos.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract

/** Android SAF, not a provider-specific OAuth API. Only the directory selected by the user is accessed. */
internal object HayalSafTarget {
    private const val READ=Intent.FLAG_GRANT_READ_URI_PERMISSION
    private const val WRITE=Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    private val directoryLock=Any()
    private fun validTree(uri:Uri):Boolean = uri.scheme=="content" && !uri.authority.isNullOrBlank() &&
        uri.query==null && uri.fragment==null && uri.pathSegments.size==2 && uri.pathSegments[0]=="tree" &&
        DocumentsContract.isTreeUri(uri) && runCatching{DocumentsContract.getTreeDocumentId(uri).isNotBlank()}.getOrDefault(false)
    private fun grants(ctx:Context,uri:Uri):Int = ctx.contentResolver.persistedUriPermissions
        .filter{it.uri==uri}.fold(0){flags,g->flags or (if(g.isReadPermission)READ else 0) or (if(g.isWritePermission)WRITE else 0)}
    fun persist(ctx:Context,uri:Uri):Uri {
        require(validTree(uri)){"Yalnız seçilen Android belge klasörü kullanılabilir."}
        val before=grants(ctx,uri)
        try {
            if((before and (READ or WRITE))!=(READ or WRITE))
                ctx.contentResolver.takePersistableUriPermission(uri,READ or WRITE)
            open(ctx,uri.toString())
            return uri
        }catch(error:Exception){
            val added=grants(ctx,uri) and before.inv() and (READ or WRITE)
            if(added!=0)runCatching{ctx.contentResolver.releasePersistableUriPermission(uri,added)}
            throw error
        }
    }
    fun open(ctx:Context,address:String):Tree {
        require(address.length in 1..32768)
        val tree=Uri.parse(address)
        require(validTree(tree) && (grants(ctx,tree) and (READ or WRITE))==(READ or WRITE)){"Hedef okuma/yazma izni geçersiz."}
        val target=Tree(ctx,tree)
        val root=target.info(target.root)
        require(root.mime==HayalSafVerification.DIRECTORY &&
            (root.flags and DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE)!=0){"Hedef klasörde yazma desteği yok."}
        return target
    }
    internal data class Info(val id:String,val name:String,val mime:String,val flags:Int)
    internal class Tree(private val context:Context,private val tree:Uri) {
        private val resolver=context.contentResolver
        private val treeId=DocumentsContract.getTreeDocumentId(tree)
        private var readRows=0L
        val root:Uri=DocumentsContract.buildDocumentUriUsingTree(tree,treeId)
        private val cols=arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,DocumentsContract.Document.COLUMN_FLAGS)
        fun checkGrant() {
            require((grants(context,tree) and (READ or WRITE))==(READ or WRITE)){"Hedef erişim izni kaldırıldı."}
        }
        fun uri(id:String):Uri {
            require(id.isNotBlank()&&id.length<=8192)
            return DocumentsContract.buildDocumentUriUsingTree(tree,id)
        }
        private fun checked(doc:Uri):String {
            require(doc.scheme=="content"&&doc.authority==tree.authority&&doc.query==null&&doc.fragment==null &&
                DocumentsContract.isTreeUri(doc)&&DocumentsContract.getTreeDocumentId(doc)==treeId&&
                doc.pathSegments.size==4&&doc.pathSegments[2]=="document")
            return DocumentsContract.getDocumentId(doc).also{require(it.isNotBlank()&&it.length<=8192)}
        }
        fun info(doc:Uri):Info {
            checkGrant()
            val id=checked(doc)
            return resolver.query(doc,cols,null,null,null)?.use{c->
                require(c.moveToFirst()){"Belge bulunamadı."}
                val row=Info(c.getString(0).orEmpty(),c.getString(1).orEmpty(),c.getString(2).orEmpty(),c.getInt(3))
                require(row.id==id&&!c.moveToNext()){"Belge kimliği doğrulanamadı."}
                row
            }?:error("Belge okunamadı.")
        }
        fun children(parent:Uri):List<HayalSafVerification.Child> {
            checkGrant()
            val parentId=checked(parent)
            val list=ArrayList<HayalSafVerification.Child>()
            val ids=hashSetOf<String>()
            val childUri=DocumentsContract.buildChildDocumentsUriUsingTree(tree,parentId)
            resolver.query(childUri,cols,null,null,null)?.use{c->
                while(c.moveToNext()){
                    require(++readRows<=2_000_000L){"Hedef sorgu sınırı aşıldı."}
                    require(list.size<HayalSafVerification.MAX_CHILDREN){"Hedef klasör çok büyük. Başka bir klasör seçin."}
                    val id=c.getString(0).orEmpty();val name=c.getString(1).orEmpty();val mime=c.getString(2).orEmpty()
                    require(id.isNotBlank()&&id.length<=8192&&name.length<=512&&mime.length<=256&&ids.add(id))
                    list.add(HayalSafVerification.Child(id,name,mime))
                }
            }?:error("Hedef klasör listelenemedi.")
            return list
        }
        private fun safeName(name:String) {
            require(name.isNotBlank()&&name.length<=255&&name!="."&&name!=".."&&
                name.none{it.isISOControl()||it=='/'||it=='\\'}){"Geçersiz belge adı."}
        }
        /** New IDs are compared against a pre-creation parent listing; no existing file is overwritten. */
        fun create(parent:Uri,name:String,mime:String,before:List<HayalSafVerification.Child> = children(parent)):Uri {
            checkGrant();safeName(name)
            require(HayalSafVerification.named(before,name)==null){"Hedefte aynı adlı dosya/klasör var."}
            checked(parent)
            val created=DocumentsContract.createDocument(resolver,parent,mime,name)?:error("Belge oluşturulamadı.")
            val id=checked(created)
            require(before.none{it.id==id}){"Sağlayıcı var olan belgeyi döndürdü."}
            val actual=info(created)
            require(actual.name==name&& (if(mime==HayalSafVerification.DIRECTORY)actual.mime==mime else
                actual.mime!=HayalSafVerification.DIRECTORY&&(actual.flags and DocumentsContract.Document.FLAG_VIRTUAL_DOCUMENT)==0)){"Sağlayıcı belge adını veya türünü değiştirdi."}
            require(HayalSafVerification.created(before,children(parent),id,name,
                if(mime==HayalSafVerification.DIRECTORY)mime else null)!=null){"Yeni belge konumu doğrulanamadı."}
            return created
        }
        fun directory(parent:Uri,name:String):Uri = synchronized(directoryLock) {
            safeName(name)
            val before=children(parent)
            val existing=HayalSafVerification.named(before,name,HayalSafVerification.DIRECTORY)
            val doc=existing?.let{uri(it.id)}?:create(parent,name,HayalSafVerification.DIRECTORY,before)
            val actual=info(doc)
            require(actual.mime==HayalSafVerification.DIRECTORY&&actual.name==name&&
                (actual.flags and DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE)!=0){"Klasör yazılabilir değil."}
            doc
        }
        fun input(doc:Uri):java.io.InputStream {
            checkGrant();checked(doc)
            return resolver.openInputStream(doc)?:error("Belge okunamadı.")
        }
        fun output(doc:Uri):java.io.OutputStream {
            checkGrant();checked(doc)
            return resolver.openOutputStream(doc,"w")?:error("Belge yazılamadı.")
        }
        /** Only a newly created exact ID still directly inside the known parent may be removed. */
        fun deleteOwned(parent:Uri,doc:Uri,name:String,emptyDirectory:Boolean=false):Boolean = runCatching {
            val id=checked(doc)
            val found=children(parent).singleOrNull{it.id==id&&it.name==name}?:return@runCatching false
            if(emptyDirectory&&(found.mime!=HayalSafVerification.DIRECTORY||children(doc).isNotEmpty()))return@runCatching false
            if(!emptyDirectory&&found.mime==HayalSafVerification.DIRECTORY)return@runCatching false
            val actual=info(doc)
            if(actual.id!=id||actual.name!=name)return@runCatching false
            DocumentsContract.deleteDocument(resolver,doc)
        }.getOrDefault(false)
    }
}
