package com.hayalos.launcher

internal object HayExamReviewPolicy {
    fun preferenceName(profile:String):String?=when(profile){
        "MAIN"->"haybook_exams"
        "CHILD"->"haybook_exams_child"
        else->null
    }
    fun canAccess(profile:String,group:String):Boolean=when(profile){
        "MAIN"->true
        "CHILD","GUEST"->group!="İçe aktarılan"&&group!=HayBookQuestionPolicy.GROUP
        else->false
    }
    /** Last completed attempt's wrong or unanswered questions, only from current filtered bank. */
    fun missed(available:List<HayExamQuestion>,ids:Set<String>,limit:Int):List<HayExamQuestion> =
        available.asSequence().filter{it.id in ids}.distinctBy{it.id}.take(limit.coerceIn(0,5000)).toList()
}
