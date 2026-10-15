package studio.narto.android.pairing

import android.content.Context
import androidx.work.*
import java.util.concurrent.TimeUnit

class SyncWork(context: Context, parameters: WorkerParameters) : Worker(context, parameters) {
    override fun doWork(): Result {
        if (DeviceVault(applicationContext).origin() == null) return Result.success()
        return try { SyncClient(applicationContext).sync(); Result.success() }
        catch (_: Exception) { if (runAttemptCount < 3) Result.retry() else Result.failure() }
    }
    companion object {
        private fun constraints() = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("narto-history", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<SyncWork>(15, TimeUnit.MINUTES).setConstraints(constraints()).build())
        }
        fun now(context: Context) {
            if (DeviceVault(context).origin() != null) WorkManager.getInstance(context).enqueueUniqueWork("narto-history-now",
                ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<SyncWork>().setConstraints(constraints()).build())
        }
        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork("narto-history")
            WorkManager.getInstance(context).cancelUniqueWork("narto-history-now")
        }
    }
}
