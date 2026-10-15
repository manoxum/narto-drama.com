package studio.narto.android.pairing

import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID
import studio.narto.android.model.Series
import studio.narto.android.model.Progress
import studio.narto.android.storage.LocalDatabase
import studio.narto.android.storage.EpisodeStore
import studio.narto.android.storage.HistoryStore

@RunWith(AndroidJUnit4::class)
class LiveSyncTest {
    @Test fun actualWebQrApprovalAndBidirectionalHistoryExchange() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("live_sync") == "1")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val png = File(context.filesDir, "pairing-test-qr.png")
        val bitmap = BitmapFactory.decodeFile(png.path)
        assertNotNull("Install the private test QR before running", bitmap)
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val decoded = MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(bitmap.width, bitmap.height, pixels)))).text
        val qr = PairingQr.parse(decoded)
        val database = "sync-test-${UUID.randomUUID()}.db"
        val vaultName = "sync-test-${UUID.randomUUID()}"
        val local = LocalDatabase(context, database)
        try {
            local.save(listOf(Series("rejeitando-as-cinco-destinadas", "Rejeitando as Cinco Destinadas")))
            HistoryStore(local, EpisodeStore(local)).record(Progress("rejeitando-as-cinco-destinadas", 1, 37.0, 100.0, false, System.currentTimeMillis() - 60000))
            SyncClient(context, database, vaultName).pair(qr)
            val deadline = System.currentTimeMillis() + 30000
            var approved = false
            while (!approved && System.currentTimeMillis() < deadline) {
                try { SyncClient(context, database, vaultName).sync(); approved = true }
                catch (e: SyncFailure) { if (!e.message.orEmpty().startsWith("Confirma o código")) throw e; Thread.sleep(1000) }
            }
            assertTrue("Web must approve the matching code", approved)
            val history = HistoryStore(local, EpisodeStore(local))
            assertTrue(history.progress().any { it.slug == "o-marido-rejeitado-e-o-rei-oculto" && it.position == 58.0 })
            assertTrue(history.progress().any { it.slug == "rejeitando-as-cinco-destinadas" && it.position == 37.0 })
            SyncClient(context, database, vaultName).sync()
            assertEquals(2, history.progress().size)
        } finally {
            local.close(); context.deleteDatabase(database)
            DeviceVault(context, vaultName).forget(); png.delete()
        }
    }
}
