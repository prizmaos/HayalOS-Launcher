package com.hayalos.launcher

import android.content.Context

internal object HayBookOwnerFamilyStore {
    private const val FILE="haybook_owner_family_v1"
    private fun prefs(c:Context)=c.getSharedPreferences(FILE,Context.MODE_PRIVATE)
    fun allowed(c:Context)=HayBookLibrary.progressTransferAllowed(c)
    @Synchronized fun read(c:Context):HayBookOwnerFamilyPolicy.Plan? {
        if(!allowed(c))return null
        return runCatching{
            val p=prefs(c)
            val now=HayBookOwnerFamilyPolicy.week()
            val raw=HayBookOwnerFamilyPolicy.Plan(p.getString("week",now)?:now,p.getInt("goal",3),
                p.getStringSet("selected",emptySet()).orEmpty().toSet(),p.getStringSet("marked",emptySet()).orEmpty().toSet())
            HayBookOwnerFamilyPolicy.normalizeWeek(raw,now)?.takeIf{allowed(c)}
        }.getOrNull()
    }
    private fun eligible(c:Context)=if(allowed(c))HayBookLibrary.books(c).map{it.id}.toSet()else emptySet()
    private fun write(c:Context,expected:HayBookOwnerFamilyPolicy.Plan,next:HayBookOwnerFamilyPolicy.Plan):Boolean {
        if(!allowed(c)||read(c)!=expected||!HayBookOwnerFamilyPolicy.valid(next)||next.week!=HayBookOwnerFamilyPolicy.week())return false
        val p=prefs(c)
        val keys=setOf("week","goal","selected","marked")
        val before=p.all.filterKeys{it in keys}
        if(!allowed(c)||read(c)!=expected)return false
        val ok=runCatching{p.edit().putString("week",next.week).putInt("goal",next.goal)
            .putStringSet("selected",next.selected).putStringSet("marked",next.marked).commit()&&read(c)==next}.getOrDefault(false)
        if(!ok){
            val rollback=p.edit()
            keys.forEach{key->when(val old=before[key]){null->rollback.remove(key);is String->rollback.putString(key,old);is Int->rollback.putInt(key,old);is Set<*>->rollback.putStringSet(key,old.filterIsInstance<String>().toSet());else->Unit}}
            runCatching{rollback.commit()}
        }
        return ok
    }
    @Synchronized fun goal(c:Context,expected:HayBookOwnerFamilyPolicy.Plan,goal:Int)=
        goal in HayBookOwnerFamilyPolicy.goals&&write(c,expected,expected.copy(goal=goal))
    @Synchronized fun toggle(c:Context,expected:HayBookOwnerFamilyPolicy.Plan,key:String):Boolean{
        if(!allowed(c)||read(c)!=expected)return false
        val next=HayBookOwnerFamilyPolicy.toggle(expected,key,eligible(c))?:return false
        if(key !in expected.selected&&key !in eligible(c))return false
        return write(c,expected,next)
    }
    @Synchronized fun mark(c:Context,expected:HayBookOwnerFamilyPolicy.Plan,key:String,done:Boolean):Boolean{
        if(!allowed(c)||read(c)!=expected)return false
        val next=HayBookOwnerFamilyPolicy.mark(expected,key,eligible(c),done)?:return false
        if(key !in eligible(c))return false
        return write(c,expected,next)
    }
}
