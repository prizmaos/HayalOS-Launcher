package com.hayalos.launcher

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock

internal object HayBookFamilyClubStore{
    fun prefs(c:Context):SharedPreferences=c.getSharedPreferences("haybook_family_club_v1",Context.MODE_PRIVATE)
    private fun main(c:Context)=HayalSections.enabled(c,"book")&&HayBookChildMode.isOwner(c)
    private fun child(c:Context)=HayalSections.enabled(c,"book")&&HayBookChildMode.restricted(c)
    @Synchronized fun read(c:Context):HayBookFamilyClubPolicy.Plan?{
        if(!main(c)&&!child(c))return null
        return runCatching{
            val p=prefs(c)
            val plan=HayBookFamilyClubPolicy.Plan(p.getInt("goal",3),p.getStringSet("stories",emptySet()).orEmpty().toSet(),
                p.getStringSet("marked",emptySet()).orEmpty().toSet())
            plan.takeIf{HayBookFamilyClubPolicy.valid(it)&&(main(c)||child(c))}
        }.getOrNull()
    }
    private fun write(c:Context,next:HayBookFamilyClubPolicy.Plan)=HayBookFamilyClubPolicy.valid(next)&&
        prefs(c).edit().putInt("goal",next.goal).putStringSet("stories",next.stories).putStringSet("marked",next.marked).commit()&&read(c)==next
    private fun approved(c:Context,s:ChildStory):Boolean{
        val current=HayBookChildMode.read(c)
        return HayBookChildPolicy.approved(HayBookChildMode.story(s),current.maxAge,current.approved)
    }
    @Synchronized fun toggle(c:Context,expected:HayBookFamilyClubPolicy.Plan,s:ChildStory):Boolean{
        if(!main(c)||read(c)!=expected)return false
        val id=HayBookChildPolicy.fingerprint(HayBookChildMode.story(s))
        val next=HayBookFamilyClubPolicy.toggle(expected,id,approved(c,s))?:return false
        return main(c)&&read(c)==expected&&(id in expected.stories||approved(c,s))&&write(c,next)
    }
    @Synchronized fun remove(c:Context,expected:HayBookFamilyClubPolicy.Plan,id:String):Boolean{
        if(!main(c)||read(c)!=expected||id !in expected.stories)return false
        val next=HayBookFamilyClubPolicy.toggle(expected,id,false)?:return false
        return main(c)&&read(c)==expected&&write(c,next)
    }
    @Synchronized fun goal(c:Context,expected:HayBookFamilyClubPolicy.Plan,goal:Int):Boolean=
        main(c)&&read(c)==expected&&goal in HayBookFamilyClubPolicy.goals&&write(c,expected.copy(goal=goal))
    @Synchronized fun mark(c:Context,expected:HayBookFamilyClubPolicy.Plan,s:ChildStory,deadline:Long,reachedLast:Boolean):Boolean{
        if(!child(c)||read(c)!=expected||HayBookChildPolicy.secondsLeft(deadline,SystemClock.elapsedRealtime())<=0)return false
        val id=HayBookChildPolicy.fingerprint(HayBookChildMode.story(s))
        val next=HayBookFamilyClubPolicy.mark(expected,id,approved(c,s),reachedLast)?:return false
        return child(c)&&approved(c,s)&&read(c)==expected&&HayBookChildPolicy.secondsLeft(deadline,SystemClock.elapsedRealtime())>0&&write(c,next)
    }
}
