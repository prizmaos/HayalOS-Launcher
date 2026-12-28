package com.hayalos.launcher

import java.security.MessageDigest

/** 5-box Leitner spaced-repetition scheduler for exam review cards. */
internal object HayBookLeitnerPolicy {
    const val MIN_BOX = 1
    const val MAX_BOX = 5
    const val MAX_RECORDS = 512
    const val MAX_ATTEMPTS = 128
    const val MAX_ANSWERS = 5000
    private fun hex(bytes:ByteArray)=buildString(bytes.size*2){
        val digits="0123456789abcdef"
        bytes.forEach{byte->val value=byte.toInt() and 255;append(digits[value ushr 4]);append(digits[value and 15])}
    }
    private val opaque = Regex("[0-9a-f]{64}")
    private val attemptId = Regex("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}")
    private const val DAY_MS = 86_400_000L

    private val intervalDays = mapOf(
        1 to 1L,
        2 to 3L,
        3 to 7L,
        4 to 14L,
        5 to 30L
    )

    data class CardState(
        val cardId: String,
        val box: Int = MIN_BOX,
        val nextDueMs: Long = 0L,
        val reviews: Int = 0
    )

    fun intervalMs(box: Int): Long = (intervalDays[box.coerceIn(MIN_BOX, MAX_BOX)] ?: 1L) * DAY_MS

    fun review(card: CardState, correct: Boolean, nowMs: Long): CardState {
        val safeNow = nowMs.coerceAtLeast(0L)
        val currentBox = card.box.coerceIn(MIN_BOX, MAX_BOX)
        val nextBox = if (correct) (currentBox + 1).coerceAtMost(MAX_BOX) else MIN_BOX
        return card.copy(
            box = nextBox,
            nextDueMs = safeNow.coerceAtMost(Long.MAX_VALUE - intervalMs(nextBox)) + intervalMs(nextBox),
            reviews = (card.reviews.coerceIn(0, Int.MAX_VALUE - 1)) + 1
        )
    }

    fun dueCards(cards: List<CardState>, nowMs: Long, limit: Int = 20): List<CardState> {
        val safeLimit = limit.coerceIn(0, 500)
        if (safeLimit == 0) return emptyList()
        return cards
            .filter { it.nextDueMs <= nowMs }
            .sortedWith(compareBy<CardState> { it.box.coerceIn(MIN_BOX, MAX_BOX) }.thenBy { it.nextDueMs })
            .take(safeLimit)
    }

    data class Answer(val cardId: String, val correct: Boolean)
    data class Snapshot(val cards: List<CardState> = emptyList(), val attempts: List<String> = emptyList())
    data class Outcome(val snapshot: Snapshot, val updated: Int, val skipped: Int, val duplicate: Boolean)

    /** Opaque fingerprint of the real question and answer choices. Same ID with changed content is a new card. */
    fun cardKey(id:String, group:String, section:String, stem:String, options:List<String>, correct:Int, media:List<String> = emptyList()):String? {
        if(id.isBlank()||id.length>256||group.isBlank()||group.length>200||section.length>200||
            stem.isBlank()||stem.length>4000||options.size !in 2..6||correct !in options.indices||
            options.distinct().size!=options.size||options.any{it.isBlank()||it.length>1500}||media.size>3||media.any{it.length>2048})return null
        val digest=MessageDigest.getInstance("SHA-256")
        (listOf(id,group,section,stem,correct.toString(),options.size.toString())+options+media).forEach{value->
            val bytes=value.toByteArray(Charsets.UTF_8)
            digest.update(bytes.size.toString().toByteArray(Charsets.US_ASCII))
            digest.update(58.toByte());digest.update(bytes)
        }
        return hex(digest.digest())
    }

    fun sessionKey(keys:List<String>):String? {
        if(keys.isEmpty()||keys.size>MAX_ANSWERS||keys.distinct().size!=keys.size||keys.any{!opaque.matches(it)})return null
        val digest=MessageDigest.getInstance("SHA-256")
        keys.forEach{digest.update(it.toByteArray(Charsets.US_ASCII))}
        return hex(digest.digest())
    }

    fun valid(snapshot:Snapshot):Boolean =
        snapshot.cards.size<=MAX_RECORDS&&snapshot.attempts.size<=MAX_ATTEMPTS&&
            snapshot.cards.map{it.cardId}.distinct().size==snapshot.cards.size&&
            snapshot.cards.all{opaque.matches(it.cardId)&&it.box in MIN_BOX..MAX_BOX&&it.nextDueMs>=0&&it.reviews>0}&&
            snapshot.attempts.distinct().size==snapshot.attempts.size&&snapshot.attempts.all{attemptId.matches(it)}

    /** Completed practice only; never interprets blanks as wrong or reviews a previously committed attempt twice. */
    fun applyAttempt(snapshot:Snapshot,id:String,answers:List<Answer>,nowMs:Long):Outcome? {
        if(!valid(snapshot)||!attemptId.matches(id)||nowMs<0||answers.isEmpty()||answers.size>MAX_ANSWERS||
            answers.map{it.cardId}.distinct().size!=answers.size||answers.any{!opaque.matches(it.cardId)})return null
        if(id in snapshot.attempts)return Outcome(snapshot,0,0,true)
        val byId=snapshot.cards.associateBy{it.cardId}.toMutableMap()
        var updated=0;var skipped=0
        answers.forEach{answer->
            val current=byId[answer.cardId]
            if(current==null&&byId.size>=MAX_RECORDS){skipped++}
            else{
                byId[answer.cardId]=review(current?:CardState(answer.cardId),answer.correct,nowMs)
                updated++
            }
        }
        val next=Snapshot(byId.values.toList(),(snapshot.attempts+id).takeLast(MAX_ATTEMPTS))
        return Outcome(next,updated,skipped,false).takeIf{valid(it.snapshot)}
    }
}
