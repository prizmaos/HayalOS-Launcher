package com.hayalos.launcher

import android.content.Context
import java.io.File

/** Local, opt-in reading durations. Only opaque book keys and bounded page durations are stored. */
internal object HayBookReadingPaceStore {
    private const val PREFS = "haybook_reading_pace_v1"
    private const val LIMIT_PER_PROFILE = 64

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun allowed(ctx: Context, profile: String): Boolean =
        HayBookReadingPacePolicy.profileKey(profile) != null &&
            HayalSections.enabled(ctx, "book") &&
            AdvancedPrefs.get(ctx).profile.name == profile

    fun enabled(ctx: Context, profile: String): Boolean =
        allowed(ctx, profile) && runCatching { prefs(ctx).getBoolean("enabled.$profile", false) }.getOrDefault(false)

    @Synchronized fun setEnabled(ctx: Context, profile: String, value: Boolean): Boolean {
        if (!allowed(ctx, profile)) return false
        return runCatching {
            allowed(ctx, profile) && prefs(ctx).edit().putBoolean("enabled.$profile", value).commit() &&
                allowed(ctx, profile) && enabled(ctx, profile) == value
        }.getOrDefault(false)
    }

    @Synchronized fun read(ctx: Context, profile: String, bookId: String): List<Long>? {
        if (!allowed(ctx, profile)) return null
        val key = HayBookReadingPacePolicy.bookKey(profile, bookId) ?: return null
        return runCatching {
            HayBookReadingPacePolicy.decode(prefs(ctx).getString(key, null)).takeIf { allowed(ctx, profile) }
        }.getOrNull()
    }

    @Synchronized fun append(ctx: Context, profile: String, bookId: String, seconds: Long): Boolean {
        if (!enabled(ctx, profile)) return false
        val key = HayBookReadingPacePolicy.bookKey(profile, bookId) ?: return false
        return runCatching {
            val p = prefs(ctx)
            if (!p.contains(key) && p.all.keys.count { it.startsWith("pace.$profile.") } >= LIMIT_PER_PROFILE) return false
            if (HayBookLibrary.books(ctx).none { it.id == bookId }) return false
            val current = read(ctx, profile, bookId) ?: return false
            val next = HayBookReadingPacePolicy.append(current, seconds) ?: return false
            enabled(ctx, profile) && p.edit().putString(key, next.joinToString(",")).commit() &&
                read(ctx, profile, bookId) == next
        }.getOrDefault(false)
    }

    /** Record only a real opened text page, in the currently opted-in profile. */
    @Synchronized fun recordShelfSnapshot(ctx:Context, profile:String, bookId:String, page:Int, total:Int):Boolean {
        if(profile!="MAIN"||!enabled(ctx,profile))return false
        val key=HayBookReadingPacePolicy.bookKey(profile,bookId)?.replace("pace.","shelf.")?:return false
        return runCatching {
            val record=HayBookLibrary.books(ctx).singleOrNull{it.id==bookId}?:return false
            if(HayBookLibrary.isAudio(record))return false
            val file=File(record.file)
            if(!file.isFile)return false
            val raw=HayBookReadingShelfPolicy.encode(HayBookReadingShelfPolicy.Snapshot(page,total,file.length(),file.lastModified()))?:return false
            val p=prefs(ctx)
            if(!p.contains(key)&&p.all.keys.count{it.startsWith("shelf.$profile.")}>=LIMIT_PER_PROFILE)return false
            if(p.getString(key,null)==raw)return false
            enabled(ctx,profile)&&p.edit().putString(key,raw).commit()&&p.getString(key,null)==raw
        }.getOrDefault(false)
    }

    /** Only current file metadata and existing measured pace; no extraction or network on shelf. */
    @Synchronized fun shelfEta(ctx:Context,profile:String, record:HayBookRecord):Int? {
        if(profile!="MAIN"||!enabled(ctx,profile)||HayBookLibrary.isAudio(record))return null
        val key=HayBookReadingPacePolicy.bookKey(profile,record.id)?.replace("pace.","shelf.")?:return null
        return runCatching {
            val snapshot=HayBookReadingShelfPolicy.decode(prefs(ctx).getString(key,null))?:return null
            val f=File(record.file)
            if(!f.isFile||f.length()!=snapshot.fileBytes||f.lastModified()!=snapshot.modifiedMs)return null
            val samples=read(ctx,profile,record.id)?:return null
            HayBookReadingShelfPolicy.eta(snapshot,samples).takeIf{enabled(ctx,profile)}
        }.getOrNull()
    }

    @Synchronized fun clear(ctx: Context, profile: String, bookId: String): Boolean {
        if (!allowed(ctx, profile)) return false
        val key = HayBookReadingPacePolicy.bookKey(profile, bookId) ?: return false
        // Explicit per-book reset can clear malformed records; never touches other books or profiles.
        return runCatching {
            allowed(ctx, profile) && prefs(ctx).edit().remove(key).remove(key.replace("pace.","shelf.")).commit() &&
                allowed(ctx, profile) && !prefs(ctx).contains(key) && !prefs(ctx).contains(key.replace("pace.","shelf."))
        }.getOrDefault(false)
    }
}
