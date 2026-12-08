package machine.code.metrovirtualnfc.security

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

@Suppress("DEPRECATION")
class CardStorage(context: Context) {

    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val sharedPreferences = EncryptedSharedPreferences.create(
        context,
        "secure_metro_card_prefs",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun saveVirtualCard(
        cardId: String,
        sessionToken: String,
        balance: Double = 0.0,
        startStation: String = "Uttara North",
        endStation: String = "Motijheel",
        rawBlocksHex: String = ""
    ) {
        sharedPreferences.edit()
            .putString(KEY_CARD_ID, cardId)
            .putString(KEY_SESSION_TOKEN, sessionToken)
            .putFloat(KEY_BALANCE, balance.toFloat())
            .putString(KEY_START_STATION, startStation)
            .putString(KEY_END_STATION, endStation)
            .putString(KEY_RAW_BLOCKS_HEX, rawBlocksHex)
            .apply()
    }

    fun getVirtualCardId(): String? = sharedPreferences.getString(KEY_CARD_ID, null)

    fun getSessionToken(): String? = sharedPreferences.getString(KEY_SESSION_TOKEN, null)

    fun getBalance(): Float = sharedPreferences.getFloat(KEY_BALANCE, 0.0f)

    fun getStartStation(): String = sharedPreferences.getString(KEY_START_STATION, "Uttara North") ?: "Uttara North"

    fun getEndStation(): String = sharedPreferences.getString(KEY_END_STATION, "Motijheel") ?: "Motijheel"

    fun getRawBlocksHex(): String = sharedPreferences.getString(KEY_RAW_BLOCKS_HEX, "") ?: ""

    fun updateBalance(newBalance: Float) {
        sharedPreferences.edit().putFloat(KEY_BALANCE, newBalance).apply()
    }

    fun clearVirtualCard() {
        sharedPreferences.edit()
            .remove(KEY_CARD_ID)
            .remove(KEY_SESSION_TOKEN)
            .remove(KEY_BALANCE)
            .remove(KEY_START_STATION)
            .remove(KEY_END_STATION)
            .remove(KEY_RAW_BLOCKS_HEX)
            .apply()
    }

    fun isCardProvisioned(): Boolean {
        return !getVirtualCardId().isNullOrBlank()
    }

    companion object {
        private const val KEY_CARD_ID = "VIRTUAL_CARD_ID"
        private const val KEY_SESSION_TOKEN = "SESSION_TOKEN"
        private const val KEY_BALANCE = "CARD_BALANCE"
        private const val KEY_START_STATION = "START_STATION"
        private const val KEY_END_STATION = "END_STATION"
        private const val KEY_RAW_BLOCKS_HEX = "RAW_BLOCKS_HEX"
    }
}
