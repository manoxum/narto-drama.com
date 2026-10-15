package studio.narto.android.offline

import android.content.Context
import androidx.work.*
import java.util.concurrent.TimeUnit

@androidx.media3.common.util.UnstableApi
object OfflineRetention {
    fun watched(context: Context, slug: String, number: Int, now: Long = System.currentTimeMillis()) {
        if (!OfflineStore(context).watched(slug, number, now)) return
        val request = OneTimeWorkRequestBuilder<CleanupWorker>()
            .setInputData(workDataOf("slug" to slug))
            .setInitialDelay(DownloadPolicy.WATCHED_RETENTION_MS, TimeUnit.MILLISECONDS).build()
        WorkManager.getInstance(context).enqueueUniqueWork("expire-preload:$slug:$number", ExistingWorkPolicy.KEEP, request)
    }
    fun schedule(context: Context) {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("expire-preloads", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<CleanupWorker>(1, TimeUnit.HOURS).build())
        Downloads.cleanup(context.applicationContext)
    }
}

@androidx.media3.common.util.UnstableApi
class CleanupWorker(context: Context, parameters: WorkerParameters) : Worker(context, parameters) {
    override fun doWork(): Result = try { Downloads.cleanup(applicationContext, slug = inputData.getString("slug")).get(); Result.success() }
        catch (_: Exception) { Result.retry() }
}
