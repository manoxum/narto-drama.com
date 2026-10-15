package studio.narto.android.playback

import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.TimeUnit
import studio.narto.android.source.Policy

object MediaClient {
    fun create() = OkHttpClient.Builder().callTimeout(30, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            if (!Policy.media(chain.request().url.toString())) throw IOException("Media host denied")
            var response = chain.proceed(chain.request())
            var retries = 0
            while (response.code in setOf(500, 502, 503, 504, 520, 522, 524, 525) && retries < 2 && !chain.call().isCanceled()) {
                response.close()
                try { TimeUnit.MILLISECONDS.sleep(500L * ++retries) }
                catch (e: InterruptedException) { Thread.currentThread().interrupt(); throw IOException("Media request interrupted", e) }
                if (chain.call().isCanceled()) throw IOException("Media request cancelled")
                response = chain.proceed(chain.request())
            }
            response
        }.addNetworkInterceptor { chain ->
            if (!Policy.media(chain.request().url.toString())) throw IOException("Media redirect denied")
            chain.proceed(chain.request())
        }.build()
}
