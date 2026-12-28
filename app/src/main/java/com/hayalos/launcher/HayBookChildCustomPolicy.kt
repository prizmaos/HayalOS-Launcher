package com.hayalos.launcher

/** Owner-reviewed plain-text snapshots. No links, HTML rendering or imported path in child mode. */
internal object HayBookChildCustomPolicy{
    const val MAX_STORIES=8
    const val MAX_BYTES=400_000
    fun valid(title:String,author:String,age:String,text:String)=
        title==title.trim()&&title.length in 1..100&&!title.any(Char::isISOControl)&&
            author==author.trim()&&author.length<=100&&!author.any(Char::isISOControl)&&
            age in HayBookChildPolicy.ages&&text.isNotBlank()&&text.length<=100000&&
            text.toByteArray(Charsets.UTF_8).size<=MAX_BYTES&&text.none{it.isISOControl()&&it!='\n'&&it!='\t'&&it!='\r'}
}
