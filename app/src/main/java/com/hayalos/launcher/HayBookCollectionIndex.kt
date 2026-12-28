package com.hayalos.launcher

import java.text.Collator
import java.text.Normalizer
import java.util.Locale

/** Local metadata collections: a group is an author label, not a resolved author identity. */
internal object HayBookCollectionIndex {
    internal data class AuthorGroup(val key:String,val label:String,val books:List<HayBookRecord>)
    private val whitespace=Regex("\\s+")
    private val accents=Regex("\\p{M}+")
    private val turkish=Locale.forLanguageTag("tr-TR")
    private fun label(value:String)=Normalizer.normalize(value.trim().replace(whitespace," "),Normalizer.Form.NFC)
    private fun fold(value:String)=Normalizer.normalize(value.lowercase(Locale.ROOT).replace('ı','i'),Normalizer.Form.NFD).replace(accents,"")
    private fun terms(query:String)=fold(query.trim().take(100)).split(whitespace).filter{it.isNotBlank()}

    fun authors(books:List<HayBookRecord>):List<AuthorGroup>{
        val collator=Collator.getInstance(turkish)
        return books.groupBy{label(it.author).lowercase(turkish)}.map{(key,records)->
            val name=if(key.isEmpty())"Yazarı bilinmiyor" else label(records.first().author)
            AuthorGroup(key,name,records.sortedWith{a,b->collator.compare(a.title,b.title).takeIf{it!=0}?:a.id.compareTo(b.id)})
        }.sortedWith{a,b->
            when{
                a.key.isEmpty()&&b.key.isNotEmpty()->1
                b.key.isEmpty()&&a.key.isNotEmpty()->-1
                else->collator.compare(a.label,b.label).takeIf{it!=0}?:a.key.compareTo(b.key)
            }
        }
    }

    fun filterAuthors(groups:List<AuthorGroup>,query:String):List<AuthorGroup>{
        if(query.isBlank())return groups
        val needles=terms(query)
        if(needles.isEmpty())return emptyList()
        return groups.filter{group->
            val author=fold(group.label)
            needles.all{author.contains(it)}||group.books.any{book->
                val title=fold(book.title)
                needles.all{author.contains(it)||title.contains(it)}
            }
        }
    }

    fun filterNotes(notes:List<HayBookNote>,query:String,checkCancelled:()->Unit={}):List<IndexedValue<HayBookNote>>{
        if(query.isBlank())return notes.withIndex().toList()
        val needles=terms(query)
        if(needles.isEmpty())return emptyList()
        return notes.withIndex().filter{indexed->
            checkCancelled()
            val text=fold(indexed.value.text)
            needles.all{text.contains(it)}
        }
    }
}
