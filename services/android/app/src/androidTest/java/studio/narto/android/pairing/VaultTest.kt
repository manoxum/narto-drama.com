package studio.narto.android.pairing

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class VaultTest {
    @Test fun staleSyncCannotConfirmANewPendingPairing() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val vault = DeviceVault(context, "vault-test-${UUID.randomUUID()}")
        try {
            val old = "a".repeat(64); val replacement = "b".repeat(64)
            vault.save("https://narto.local.com", old, "111111", "192.168.100.249")
            vault.save("https://sync.narto.local.com", replacement, "222222", "192.168.100.248")
            vault.confirmed(old)
            assertEquals("222222", vault.code())
            val credentials = vault.credentials()!!
            assertEquals("https://sync.narto.local.com", credentials.origin)
            assertEquals(replacement, credentials.token)
            assertEquals("192.168.100.248", credentials.address)
            vault.confirmed(replacement)
            assertEquals("", vault.code())
        } finally { vault.forget() }
    }
}
