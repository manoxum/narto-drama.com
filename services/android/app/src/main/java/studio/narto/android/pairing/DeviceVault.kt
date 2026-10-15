package studio.narto.android.pairing

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class DeviceVault(context: Context, name: String = "paired-device") {
    private val preferences = context.getSharedPreferences(name, Context.MODE_PRIVATE)
    companion object { private val lock = Any() }
    data class Credentials(val origin: String, val token: String, val address: String?)
    private val alias = "narto-pairing-token"
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    fun save(origin: String, token: String, code: String, address: String? = null) = synchronized(lock) {
        require(address == null || PairingQr.privateAddress(address))
        require(PairingQr.validOrigin(origin) && token.matches(Regex("[0-9a-f]{64}")))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val encrypted = cipher.doFinal(token.toByteArray())
        preferences.edit().putString("origin", origin.removeSuffix("/"))
            .putString("secret", Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)).putString("code", code).putString("address", address).apply()
    }
    private fun token(): String? {
        val encoded = preferences.getString("secret", null) ?: return null
        val bytes = Base64.decode(encoded, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12))) }
        return cipher.doFinal(bytes.copyOfRange(12, bytes.size)).toString(Charsets.UTF_8)
    }
    fun origin() = preferences.getString("origin", null)
    fun address() = preferences.getString("address", null)
    fun code() = preferences.getString("code", "").orEmpty()
    fun credentials(): Credentials? = synchronized(lock) {
        val origin = origin() ?: return@synchronized null
        val token = token() ?: return@synchronized null
        Credentials(origin, token, address())
    }
    fun confirmed(expectedToken: String) = synchronized(lock) {
        if (expectedToken == token()) preferences.edit().remove("code").putLong("synced", System.currentTimeMillis()).apply()
    }
    fun synced() = preferences.getLong("synced", 0)
    fun forget() = synchronized(lock) { preferences.edit().clear().apply() }
}
