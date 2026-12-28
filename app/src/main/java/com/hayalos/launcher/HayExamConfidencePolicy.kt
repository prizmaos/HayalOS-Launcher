package com.hayalos.launcher

/** Self-reported confidence, never included in the official-format practice score. */
internal object HayExamConfidencePolicy {
    data class Summary(val level:Int,val rated:Int,val correct:Int)
    fun summarize(correct:List<Int>,answers:List<Int>,confidence:List<Int>):List<Summary>{
        if(correct.size!=answers.size||correct.size!=confidence.size)return emptyList()
        return (1..3).mapNotNull{level->
            val indices=correct.indices.filter{confidence[it]==level&&answers[it]>=0}
            if(indices.isEmpty())null else Summary(level,indices.size,indices.count{answers[it]==correct[it]})
        }
    }
}
