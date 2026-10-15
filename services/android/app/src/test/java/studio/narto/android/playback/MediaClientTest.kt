package studio.narto.android.playback

import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test

class MediaClientTest {
    @Test fun persistentGatewayFailuresHaveABoundedRequestCount() {
        var calls = 0
        val client = MediaClient.create().newBuilder().addInterceptor { chain ->
            calls++
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(525).message("Fixture")
                .body("failure".toResponseBody()).build()
        }.build()
        client.newCall(Request.Builder().url("https://stream-e1.narto-drama.com/public/segment.mp4").build()).execute().use {
            assertEquals(525, it.code); assertEquals(3, calls)
        }
    }
    @Test fun upstreamTlsGatewayFailureRetriesTheSamePublicResource() {
        var calls = 0
        val client = MediaClient.create().newBuilder().addInterceptor { chain ->
            calls++
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(if (calls == 1) 525 else 200).message("Fixture")
                .body("media".toResponseBody()).build()
        }.build()
        client.newCall(Request.Builder().url("https://stream-e1.narto-drama.com/public/segment.mp4").build()).execute().use {
            assertEquals("Transient source TLS failure stopped media loading", 200, it.code)
            assertEquals(2, calls)
        }
    }
    @Test fun authorizationResponsesAreNotRetriedAndHostsStayRestricted() {
        var calls = 0
        val client = MediaClient.create().newBuilder().addInterceptor { chain ->
            calls++
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(403)
                .message("Forbidden").body("denied".toResponseBody()).build()
        }.build()
        client.newCall(Request.Builder().url("https://stream-e1.narto-drama.com/public/segment.mp4").build()).execute().use {
            assertEquals(403, it.code); assertEquals(1, calls)
        }
        val denied = runCatching { client.newCall(Request.Builder().url("https://ads.example/media.mp4").build()).execute() }
        assertTrue(denied.isFailure); assertEquals(1, calls)
    }
}
