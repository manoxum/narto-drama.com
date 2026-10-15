package studio.narto.android.pairing

import android.content.Context
import android.os.Build
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import studio.narto.android.storage.LocalDatabase
import studio.narto.android.storage.EpisodeStore
import studio.narto.android.storage.HistoryStore

class SyncClient(context: Context, databaseName: String = "narto.db", vaultName: String = "paired-device") {
    val vault = DeviceVault(context, vaultName)
    private val local = LocalDatabase(context, databaseName)
    private val history = HistoryStore(local, EpisodeStore(local))
    private var http: OkHttpClient? = null
    private var route: Pair<String, String?>? = null
    private fun client(origin: String, address: String?): OkHttpClient {
        val key = origin to address
        if (route == key) http?.let { return it }
        val host = java.net.URI(origin).host
        return OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
            .dns(PairingDns(host.lowercase(), address)).callTimeout(30, TimeUnit.SECONDS).build()
            .also { http = it; route = key }
    }
    private fun post(origin: String, path: String, data: JSONObject, token: String? = null, address: String? = vault.address()): JSONObject {
        require(PairingQr.validOrigin(origin))
        val payload = data.toString(); require(payload.toByteArray().size <= 1024 * 1024)
        val request = Request.Builder().url(origin.removeSuffix("/") + path)
            .post(payload.toRequestBody("application/json".toMediaType()))
        if (token != null) request.header("Authorization", "Bearer $token")
        try {
            client(origin, address).newCall(request.build()).execute().use {
                if (it.code == 401) throw SyncFailure("Confirma o código na web; se já estava emparelhado, volta a emparelhar.")
                if (!it.isSuccessful) throw SyncFailure("Sincronização indisponível (HTTP ${it.code})")
                val body = it.body ?: throw SyncFailure("Resposta vazia")
                val source = body.source(); source.request(4L * 1024 * 1024 + 1)
                require(source.buffer.size <= 4L * 1024 * 1024) { "Histórico demasiado grande" }
                return JSONObject(source.buffer.readUtf8())
            }
        } catch (e: javax.net.ssl.SSLHandshakeException) {
            throw SyncFailure("Instala a CA do Bindnet no Android para confiar no HTTPS de narto.local.com.")
        } catch (e: java.io.IOException) { throw SyncFailure("A web está sem ligação. O histórico continua guardado neste dispositivo.") }
    }
    fun pair(qr: PairingQr): String {
        try {
            val response = post(qr.origin, "/api/pairing/claim", JSONObject().put("ticket", qr.ticket).put("name", "${Build.MANUFACTURER} ${Build.MODEL}".take(80)), address = qr.address)
            val code = response.getJSONObject("device").getString("code")
            vault.save(qr.origin, response.getString("token"), code, qr.address)
            return code
        } finally { close() }
    }
    fun sync() {
        try {
            val credentials = vault.credentials() ?: return
            val origin = credentials.origin
            val token = credentials.token
            val progress = history.progress(); val follows = history.follows()
            val batches = maxOf(1, (progress.size + 999) / 1000, (follows.size + 499) / 500)
            var response = JSONObject()
            for (i in 0 until batches) response = post(origin, "/api/devices/sync",
                ExchangeCodec.snapshot(local, progress.drop(i * 1000).take(1000), follows.drop(i * 500).take(500)), token, credentials.address)
            ExchangeCodec.merge(response, local, history)
            vault.confirmed(token)
        } finally { close() }
    }
    private fun close() {
        local.close()
        http?.connectionPool?.evictAll()
        http?.dispatcher?.executorService?.shutdown()
    }

}
class SyncFailure(message: String) : Exception(message)
