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

    internal data class SeriesKey(val series:String,val author:String,val publisher:String)
    internal data class SeriesEntry(val record:HayBookRecord,val volume:Int?)
    internal data class SeriesGroup(val key:SeriesKey,val label:String,val author:String,val publisher:String,val entries:List<SeriesEntry>)

    /** Explicit local labels only; differently labelled authors/publishers do not silently merge. */
    fun series(records:List<Pair<HayBookRecord,HayBookBibliographic>>):List<SeriesGroup>{
        val counts=records.groupingBy{it.first.id}.eachCount()
        val collator=Collator.getInstance(turkish)
        fun key(v:String)=label(v).lowercase(turkish)
        val valid=records.mapNotNull{(record,raw)->
            val meta=HayBookBibliographicPolicy.normalize(raw)?:return@mapNotNull null
            if(meta.series.isBlank()||record.id.isBlank()||counts[record.id]!=1)return@mapNotNull null
            Triple(SeriesKey(key(meta.series),key(record.author),key(meta.publisher)),record,meta)
        }
        return valid.groupBy{it.first}.map{(id,rows)->
            val first=rows.first()
            val entries=rows.map{SeriesEntry(it.second,it.third.volume.toIntOrNull())}.sortedWith{a,b->
                val order=(a.volume?:Int.MAX_VALUE).compareTo(b.volume?:Int.MAX_VALUE)
                if(order!=0)order else collator.compare(a.record.title,b.record.title).takeIf{it!=0}?:a.record.id.compareTo(b.record.id)
            }
            SeriesGroup(id,label(first.third.series),label(first.second.author),label(first.third.publisher),entries)
        }.sortedWith{a,b->
            collator.compare(a.label,b.label).takeIf{it!=0}?:collator.compare(a.author,b.author).takeIf{it!=0}?:
                collator.compare(a.publisher,b.publisher).takeIf{it!=0}?:compareValuesBy(a.key,b.key,{it.series},{it.author},{it.publisher})
        }
    }
    fun filterSeries(groups:List<SeriesGroup>,query:String):List<SeriesGroup>{
        if(query.isBlank())return groups
        val needles=terms(query)
        if(needles.isEmpty())return emptyList()
        return groups.filter{group->
            val common=fold(group.label+" "+group.author+" "+group.publisher)
            // A one-character token such as a publisher's "A" is a standalone
            // label, not a match for every series containing the letter a.
            fun matches(haystack:String,needle:String):Boolean =
                if(needle.length==1)haystack.split(Regex("[^\\p{L}\\p{N}]+")).any{it==needle}
                else haystack.contains(needle)
            needles.all{matches(common,it)}||group.entries.any{entry->
                val title=fold(entry.record.title)
                needles.all{matches(common,it)||matches(title,it)}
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
