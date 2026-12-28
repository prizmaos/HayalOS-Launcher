package com.hayalos.launcher

/** A local word-agreement exercise, not a pronunciation or medical assessment. */
internal object HayBookReadAloudPolicy{
    private val words=Regex("\\S+")
    private fun tokens(text:String)=normalizeHayVoice(text.take(1000)).split(' ').filter{it.isNotBlank()}.take(60)
    fun prompt(page:String):String? {
        val text=words.findAll(page.take(2000)).take(18).joinToString(" "){it.value}
        return text.takeIf{it.length<=600&&tokens(it).size in 3..24}
    }
    data class Result(val targetWords:Int,val heardWords:Int,val edits:Int,val agreement:Int)
    fun compare(target:String,heard:String):Result?{
        val expected=tokens(target);val actual=tokens(heard)
        if(expected.size !in 3..24||actual.isEmpty())return null
        var row=IntArray(actual.size+1){it}
        expected.forEachIndexed{i,word->
            val next=IntArray(actual.size+1);next[0]=i+1
            actual.forEachIndexed{j,other->
                next[j+1]=minOf(next[j]+1,row[j+1]+1,row[j]+if(word==other)0 else 1)
            }
            row=next
        }
        val edits=row.last()
        return Result(expected.size,actual.size,edits,((expected.size-edits).coerceAtLeast(0)*100/expected.size).coerceIn(0,100))
    }
}
