package com.hayalos.launcher

import java.security.MessageDigest

internal object HayBookChildPolicy {
    val ages=listOf("0–3","4–6","7–9","10–12","13–17")
    val minutes=listOf(5,10,20,30)
    data class Story(val id:String,val title:String,val author:String,val age:String,val text:String)
    fun fingerprint(s:Story):String{
        val digest=MessageDigest.getInstance("SHA-256")
        for(value in listOf(s.id,s.title,s.author,s.age,s.text)){
            val bytes=value.toByteArray(Charsets.UTF_8)
            digest.update(java.nio.ByteBuffer.allocate(4).putInt(bytes.size).array());digest.update(bytes)
        }
        return digest.digest().joinToString(""){"%02x".format(it)}
    }
    fun eligible(s:Story,maxAge:String):Boolean{
        val rank=ages.indexOf(s.age);val max=ages.indexOf(maxAge)
        return s.id.isNotBlank()&&s.text.isNotBlank()&&s.text.length<=100000&&rank>=0&&max>=rank
    }
    fun approved(s:Story,maxAge:String,approvals:Set<String>)=eligible(s,maxAge)&&fingerprint(s) in approvals
    fun deadline(duration:Int,now:Long):Long?=if(duration in minutes&&now>=0&&now<=Long.MAX_VALUE-duration*60000L)now+duration*60000L else null
    fun secondsLeft(deadline:Long,now:Long):Long=if(now<0||now>=deadline)0L else (deadline-now-1)/1000+1
}
