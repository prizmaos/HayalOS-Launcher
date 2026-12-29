package com.hayalos.launcher

import java.util.Locale
import java.text.Normalizer
import java.text.Collator

/** Only existing local records and their real saved metadata. No remote or inferred labels. */
internal object HayBookSmartCollections {
    enum class Status { ALL, OPENED, UNOPENED }
    enum class Sort { TITLE, AUTHOR, RECENT }
    data class Entry(val record: HayBookRecord, val opened: Boolean, val favorite: Boolean, val tags: HayBookTags, val openedAt: Long = 0, val bibliographic: HayBookBibliographic=HayBookBibliographic())

    fun filter(entries: List<Entry>, format: String?, status: Status, genre: String?, language: String?, favoriteOnly: Boolean, age: String? = null, query: String = "", sort: Sort = Sort.TITLE, label: String? = null): List<Entry> {
        val needles=fold(query.take(100)).trim().split(Regex("\\s+")).filter{it.isNotBlank()}
        val collator=Collator.getInstance(Locale.forLanguageTag("tr-TR"))
        val compare=Comparator<Entry>{a,b ->
            val primary=when(sort){
                Sort.TITLE->0
                Sort.AUTHOR->when{a.record.author.isBlank()&&b.record.author.isNotBlank()->1;b.record.author.isBlank()&&a.record.author.isNotBlank()->-1;else->collator.compare(a.record.author,b.record.author)}
                Sort.RECENT->b.openedAt.compareTo(a.openedAt)
            }
            if(primary!=0)primary else collator.compare(a.record.title,b.record.title).takeIf{it!=0}?:a.record.id.compareTo(b.record.id)
        }
        return entries.asSequence().filter { entry ->
            (format == null || entry.record.format.equals(format, ignoreCase = true)) &&
            (status == Status.ALL || entry.opened == (status == Status.OPENED)) &&
            (genre == null || entry.tags.genre == genre) &&
            (language == null || entry.tags.language == language) &&
            (!favoriteOnly || entry.favorite) &&
            (age == null || entry.tags.age == age) &&
            (label == null || entry.bibliographic.labels.any{HayBookBibliographicPolicy.labelKey(it)==HayBookBibliographicPolicy.labelKey(label)}) &&
            (needles.isEmpty()||run{
                val fields=(listOf(entry.record.title,entry.record.author,entry.tags.language,entry.tags.genre,entry.record.format)+entry.bibliographic.searchFields()).map(::fold)
                needles.all{term->
                    fields.any{it.contains(term)} ||
                        (term.matches(Regex("[0-9x-]+"))&&term.any{it in '0'..'9'}&&entry.bibliographic.isbn.lowercase(Locale.ROOT).contains(term.replace("-","")))
                }
            })
        }.distinctBy { it.record.id }
            .sortedWith(compare).toList()
    }
    private fun fold(value:String)=Normalizer.normalize(value.lowercase(Locale.ROOT).replace('ı','i'),Normalizer.Form.NFD).replace(Regex("\\p{M}+"),"")
}
