package machine.code.metrovirtualnfc.security

import android.content.Context
import java.util.UUID
import kotlin.random.Random

data class VirtualCardModel(
    val cardId: String?,
    val sessionToken: String?,
    val balance: Float,
    val startStation: String,
    val endStation: String,
    val rawBlocksHex: String,
    val isProvisioned: Boolean
)

class VirtualCardManager(private val context: Context) {

    private val cardStorage = CardStorage(context)

    fun getVirtualCard(): VirtualCardModel {
        val cardId = cardStorage.getVirtualCardId()
        val token = cardStorage.getSessionToken()
        val balance = cardStorage.getBalance()
        val startStation = cardStorage.getStartStation()
        val endStation = cardStorage.getEndStation()
        val rawBlocksHex = cardStorage.getRawBlocksHex()

        return VirtualCardModel(
            cardId = cardId,
            sessionToken = token,
            balance = balance,
            startStation = startStation,
            endStation = endStation,
            rawBlocksHex = rawBlocksHex,
            isProvisioned = !cardId.isNullOrBlank()
        )
    }

    /**
     * Provisions a Virtual Metro Card formatted with a Sony FeliCa IDm hexadecimal structure
     * Example format: 012E5512B5115A37 (16 hex characters / 8 bytes matching physical FeliCa cards)
     */
    fun provisionTestCard(initialBalance: Double = 0.0): VirtualCardModel {
        KeyStoreManager.getOrCreateHardwareKey(context)

        val randomBytes = ByteArray(6)
        Random.nextBytes(randomBytes)
        val randomHex = randomBytes.joinToString("") { "%02X".format(it) }
        val felicaStyleCardId = "012E$randomHex" // e.g. 012E5512B5115A37

        val newToken = "SESSION-" + UUID.randomUUID().toString()

        cardStorage.saveVirtualCard(
            cardId = felicaStyleCardId,
            sessionToken = newToken,
            balance = initialBalance,
            startStation = "Uttara North",
            endStation = "Motijheel",
            rawBlocksHex = ""
        )

        return getVirtualCard()
    }

    fun saveScannedCard(
        cardIdm: String,
        balance: Double,
        startStation: String,
        endStation: String,
        rawBlocksHex: String = ""
    ): VirtualCardModel {
        KeyStoreManager.getOrCreateHardwareKey(context)
        val sessionToken = "SESSION-TOKEN-$cardIdm"

        cardStorage.saveVirtualCard(
            cardId = cardIdm,
            sessionToken = sessionToken,
            balance = balance,
            startStation = startStation,
            endStation = endStation,
            rawBlocksHex = rawBlocksHex
        )

        return getVirtualCard()
    }

    fun deductFare(fareAmount: Float): Pair<Boolean, VirtualCardModel> {
        val currentCard = getVirtualCard()
        val currentBalance = currentCard.balance

        return if (currentBalance >= fareAmount) {
            val newBalance = currentBalance - fareAmount
            cardStorage.updateBalance(newBalance)
            Pair(true, getVirtualCard())
        } else {
            Pair(false, currentCard)
        }
    }

    fun clearVirtualCard(): VirtualCardModel {
        cardStorage.clearVirtualCard()
        return getVirtualCard()
    }
}
