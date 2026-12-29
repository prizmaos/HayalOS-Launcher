package com.hayalos.launcher

import android.content.Context
import androidx.work.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

internal object CatalogMaintenancePolicy {
    val intervals=listOf(0,1,3,7)
    val quotasMb=listOf(0,8,16,32,64)
    fun permits(cap:Long,current:Long,extra:Long):Boolean =
        StorageCategoryQuotaPolicy.permits(cap,current,0,extra)
    fun due(days:Int,last:Long,now:Long):Boolean =
        days in intervals&&days>0&&now>0&&(last<=0||last>now||now-last>=days*86_400_000L)
}
internal object CatalogMaintenance {
    private const val KEY="hayalos_catalog_maintenance"
    private const val WORK="hayalos_verified_catalog_refresh"
    private fun prefs(c:Context)=c.getSharedPreferences(KEY,Context.MODE_PRIVATE)
    private fun owner(c:Context)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN
    fun days(c:Context)=prefs(c).getInt("days",0).takeIf{it in CatalogMaintenancePolicy.intervals}?:0
    fun quotaMb(c:Context)=prefs(c).getInt("quota_mb",0).takeIf{it in CatalogMaintenancePolicy.quotasMb}?:0
    fun quota(c:Context)=quotaMb(c)*1024L*1024L
    internal fun persistQuota(c:Context,mb:Int):Boolean=owner(c)&&mb in CatalogMaintenancePolicy.quotasMb&&prefs(c).edit().putInt("quota_mb",mb).commit()
    suspend fun configureQuota(c:Context,mb:Int):Boolean=StorageCategoryQuota.configureCatalogQuota(c,mb)
    fun configure(c:Context,days:Int):Boolean=runCatching{
        require(owner(c)&&days in CatalogMaintenancePolicy.intervals&&(days==0||CatalogSourcePolicy.source(c)!=null))
        val prior=this.days(c)
        require(prefs(c).edit().putInt("days",days).commit())
        try{
            val wm=WorkManager.getInstance(c)
            if(days==0)wm.cancelUniqueWork(WORK)
            else {
                val work=PeriodicWorkRequestBuilder<CatalogRefreshWorker>(days.toLong(),TimeUnit.DAYS)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).setRequiresBatteryNotLow(true).build())
                    .setInitialDelay(days.toLong(),TimeUnit.DAYS).build()
                wm.enqueueUniquePeriodicWork(WORK,ExistingPeriodicWorkPolicy.UPDATE,work)
            }
        }catch(e:Exception){prefs(c).edit().putInt("days",prior).commit();throw e}
        true
    }.getOrDefault(false)
    fun authorized(c:Context)=owner(c)&&days(c)>0&&CatalogSourcePolicy.source(c)!=null
    fun status(c:Context)=if(owner(c))prefs(c).getString("status","Henüz otomatik deneme yok").orEmpty() else "Ana kullanıcı gerekli"
    suspend fun refreshIfDue(c:Context):Boolean=withContext(Dispatchers.IO){
        if(!authorized(c)||!CatalogMaintenancePolicy.due(days(c),RemoteContentUpdates.lastCheck(c),System.currentTimeMillis()))return@withContext true
        if(!HayalBackgroundTasks.tryStart("content_refresh"))return@withContext true
        try{
            if(!authorized(c))return@withContext true
            val result=RemoteContentUpdates.checkAndInstall(c){authorized(c)}
            if(authorized(c))prefs(c).edit().putString("status",result.message).apply()
            true
        }catch(cancel:CancellationException){throw cancel}
        catch(error:Exception){if(authorized(c))prefs(c).edit().putString("status",if(error is CatalogQuotaUnavailableException)"Katalog kotası dolu veya alan tam ölçülemedi. Depolama ayarlarını inceleyin."else "İçerik doğrulama / bağlantı başarısız; tekrar kontrol edin.").apply();false}
        finally{HayalBackgroundTasks.finish("content_refresh")}
    }
}
class CatalogRefreshWorker(context:Context,params:WorkerParameters):CoroutineWorker(context,params){
    override suspend fun doWork():Result=if(CatalogMaintenance.refreshIfDue(applicationContext))Result.success()else Result.retry()
}
