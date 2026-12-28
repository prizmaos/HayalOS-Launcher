package com.hayalos.launcher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Profile-local, opt-in practice schedule. Never stores question text, titles or actual answers. */
internal object HayBookLeitnerStore {
    private const val PREFS = "haybook_leitner_v1"
    private fun prefs(ctx:Context)=ctx.getSharedPreferences(PREFS,Context.MODE_PRIVATE)
    private fun key(profile:String)="schedule.$profile"

    fun allowed(ctx:Context,profile:String):Boolean =
        HayExamReviewPolicy.preferenceName(profile)!=null&&HayalSections.enabled(ctx,"book")&&
            AdvancedPrefs.get(ctx).profile.name==profile

    fun enabled(ctx:Context,profile:String):Boolean =
        allowed(ctx,profile)&&runCatching{prefs(ctx).getBoolean("enabled.$profile",false)}.getOrDefault(false)

    @Synchronized fun setEnabled(ctx:Context,profile:String,value:Boolean):Boolean{
        if(!allowed(ctx,profile))return false
        return runCatching{
            allowed(ctx,profile)&&prefs(ctx).edit().putBoolean("enabled.$profile",value).commit()&&
                allowed(ctx,profile)&&enabled(ctx,profile)==value
        }.getOrDefault(false)
    }

    fun cardKey(q:HayExamQuestion)=HayBookLeitnerPolicy.cardKey(q.id,q.group,q.section,q.stem,q.options,q.correct,listOf(q.imageUrl,q.videoUrl,q.scene))

    fun sessionKey(questions:List<HayExamQuestion>):String?{
        if(questions.isEmpty()||questions.size>HayBookLeitnerPolicy.MAX_ANSWERS)return null
        val keys=questions.map{cardKey(it)?:return null}
        return HayBookLeitnerPolicy.sessionKey(keys)
    }

    @Synchronized fun read(ctx:Context,profile:String):HayBookLeitnerPolicy.Snapshot?{
        if(!allowed(ctx,profile))return null
        return runCatching{
            val raw=prefs(ctx).getString(key(profile),null)?:return HayBookLeitnerPolicy.Snapshot()
            require(raw.length<=131072)
            val obj=JSONObject(raw);require(obj.length()==2)
            val cards=obj.getJSONArray("cards");val attempts=obj.getJSONArray("attempts")
            require(cards.length()<=HayBookLeitnerPolicy.MAX_RECORDS&&attempts.length()<=HayBookLeitnerPolicy.MAX_ATTEMPTS)
            val state=HayBookLeitnerPolicy.Snapshot(
                (0 until cards.length()).map{i->cards.getJSONObject(i).let{card->
                    require(card.length()==4)
                    HayBookLeitnerPolicy.CardState(card.getString("key"),card.getInt("box"),card.getLong("due"),card.getInt("reviews"))
                }},
                (0 until attempts.length()).map{attempts.getString(it)}
            )
            state.takeIf{HayBookLeitnerPolicy.valid(it)&&allowed(ctx,profile)}
        }.getOrNull()
    }

    /** The caller passes the actual current answered practice session, including its saved fingerprint. */
    @Synchronized fun record(ctx:Context,profile:String,id:String,questions:List<HayExamQuestion>,answers:List<Int>,expectedSession:String,nowMs:Long):HayBookLeitnerPolicy.Outcome?{
        if(!enabled(ctx,profile)||expectedSession.isBlank()||questions.size!=answers.size||
            questions.any{!HayExamReviewPolicy.canAccess(profile,it.group)}||
            sessionKey(questions)!=expectedSession)return null
        val reviewed=questions.mapIndexedNotNull{i,q->
            val answer=answers[i]
            if(answer==-1)null
            else{
                if(answer !in q.options.indices)return null
                val card=cardKey(q)?:return null
                HayBookLeitnerPolicy.Answer(card,answer==q.correct)
            }
        }
        if(reviewed.isEmpty())return null
        val current=read(ctx,profile)?:return null
        val outcome=HayBookLeitnerPolicy.applyAttempt(current,id,reviewed,nowMs)?:return null
        if(outcome.duplicate)return outcome
        val items=JSONArray();outcome.snapshot.cards.forEach{card->
            items.put(JSONObject().put("key",card.cardId).put("box",card.box).put("due",card.nextDueMs).put("reviews",card.reviews))
        }
        val recent=JSONArray();outcome.snapshot.attempts.forEach{recent.put(it)}
        val raw=JSONObject().put("cards",items).put("attempts",recent).toString()
        if(raw.length>131072)return null
        return runCatching{
            outcome.takeIf{enabled(ctx,profile)&&prefs(ctx).edit().putString(key(profile),raw).commit()&&
                read(ctx,profile)==outcome.snapshot}
        }.getOrNull()
    }

    /** Never shows removed/imported-forbidden/changed questions from the saved schedule. */
    fun due(current:List<HayExamQuestion>,snapshot:HayBookLeitnerPolicy.Snapshot?,profile:String,nowMs:Long,limit:Int=20):List<HayExamQuestion>{
        if(snapshot==null||!HayBookLeitnerPolicy.valid(snapshot)||HayExamReviewPolicy.preferenceName(profile)==null)return emptyList()
        val wanted=snapshot.cards.associateBy{it.cardId}
        val available=current.asSequence().filter{HayExamReviewPolicy.canAccess(profile,it.group)}
            .groupBy{it.id}.values.asSequence().mapNotNull{it.singleOrNull()}.mapNotNull{q->cardKey(q)?.takeIf{it in wanted}?.let{it to q}}.toMap()
        return HayBookLeitnerPolicy.dueCards(available.keys.mapNotNull{wanted[it]},nowMs,limit).mapNotNull{available[it.cardId]}
    }

    @Synchronized fun clear(ctx:Context,profile:String):Boolean{
        if(!allowed(ctx,profile))return false
        return runCatching{allowed(ctx,profile)&&prefs(ctx).edit().remove(key(profile)).commit()&&
            allowed(ctx,profile)&&!prefs(ctx).contains(key(profile))}.getOrDefault(false)
    }
}
