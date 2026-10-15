package studio.narto.android.screen

import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.Series
import studio.narto.android.pairing.DeviceVault
import java.io.File
import java.util.UUID

@androidx.media3.common.util.UnstableApi
class CompactScreensTest {
    private fun views(root: View): List<View> = listOf(root) + if (root is ViewGroup)
        (0 until root.childCount).flatMap { views(root.getChildAt(it)) } else emptyList()
    private fun capture(name: String) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.waitForIdleSync()
        instrumentation.uiAutomation.waitForIdle(300, 4000)
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        File(instrumentation.targetContext.cacheDir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }
    @Test fun catalogHasCompactCountAndKeepsSearchAndLoadActions() {
        val images = Images(); var loaded = 0; var query = ""
        try {
            ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val screen = CatalogScreen(activity, images, "", "discover", { query = it }, {}, {}, {}, { loaded++ })
                    activity.setContentView(screen.root)
                    screen.display(listOf(Series("story", "Uma História", episodeCount = 59)), "", true, total = 423)
                    val all = views(screen.root)
                    assertTrue(all.filterIsInstance<TextView>().any { it.text.toString() == "423" })
                    assertTrue(all.filterIsInstance<TextView>().none { it.text.toString().contains("Mil emoções") })
                    assertTrue(all.single { it.contentDescription == "59 episódios" }.isShown)
                    all.single { it.contentDescription == "Carregar mais séries" }.performClick()
                    all.filterIsInstance<EditText>().single().setText("amor")
                    assertEquals(1, loaded); assertEquals("amor", query)
                }
                capture("catalog-compact")
            }
        } finally { images.close() }
    }
    @Test fun pairingKeepsInstructionsBehindHelpAndScanAvailable() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "compact-ui-${UUID.randomUUID()}"
        val vault = DeviceVault(context, name)
        var scanned = 0
        try {
            ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val screen = PairingScreen(activity, vault, {}, { scanned++ }, {}, {})
                    activity.setContentView(screen.root)
                    val all = views(screen.root)
                    assertTrue(all.filterIsInstance<TextView>().none { it.text.toString().contains("Confirma o código nos dois ecrãs") })
                    all.single { it.contentDescription == "Ler QR" }.performClick()
                    assertEquals(1, scanned)
                }
                capture("pairing-compact")
                scenario.onActivity { activity ->
                    views(activity.findViewById(android.R.id.content)).single { it.contentDescription == "Ajuda para emparelhar" }.performClick()
                }
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                assertTrue(InstrumentationRegistry.getInstrumentation().uiAutomation.rootInActiveWindow
                    .findAccessibilityNodeInfosByText("Confirma o código nos dois ecrãs").isNotEmpty())
            }
        } finally { vault.forget(); context.deleteSharedPreferences(name) }
    }
}
