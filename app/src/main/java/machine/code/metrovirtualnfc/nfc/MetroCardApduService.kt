package machine.code.metrovirtualnfc.nfc

import android.nfc.cardemulation.HostApduService
import android.os.Bundle
import android.util.Log
import machine.code.metrovirtualnfc.security.CardStorage
import machine.code.metrovirtualnfc.security.KeyStoreManager
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec

class MetroCardApduService : HostApduService() {

    override fun processCommandApdu(commandApdu: ByteArray, extras: Bundle?): ByteArray {
        Log.d(TAG, "Received APDU command: ${commandApdu.toHexString()}")

        val cardStorage = CardStorage(applicationContext)
        val cardId = cardStorage.getVirtualCardId() ?: "012E5512B5115A37"
        val balance = cardStorage.getBalance().toInt()

        // Build 16-byte raw card block (matching physical FeliCa Dhaka Metro card block layout):
        // [0000] 08 52 10 00 35 83 A0 01 01 01 10 BAL_L1 BAL_L2 BAL_L3 BAL_B1 BAL_B2
        val blockData = ByteArray(16)
        blockData[0] = 0x08.toByte()
        blockData[1] = 0x52.toByte()
        blockData[2] = 0x10.toByte()
        blockData[3] = 0x00.toByte()

        blockData[4] = 0x35.toByte()
        blockData[5] = 0x83.toByte()
        blockData[6] = 0xA0.toByte()
        blockData[7] = 0x01.toByte()

        blockData[8] = 0x01.toByte()  // Uttara North
        blockData[9] = 0x01.toByte()
        blockData[10] = 0x10.toByte() // Motijheel

        val balInt = balance and 0xFFFFFF
        // Bytes 11-13: 24-bit Little Endian balance
        blockData[11] = (balInt and 0xFF).toByte()
        blockData[12] = ((balInt shr 8) and 0xFF).toByte()
        blockData[13] = ((balInt shr 16) and 0xFF).toByte()

        // Bytes 14-15: 16-bit Big Endian backup
        blockData[14] = ((balInt shr 8) and 0xFF).toByte()
        blockData[15] = (balInt and 0xFF).toByte()

        if (isSelectNdefAidCommand(commandApdu) || isSelectCcOrNdefFileCommand(commandApdu)) {
            Log.d(TAG, "Responding OK to APDU Select")
            return STATUS_SUCCESS
        }

        if (isReadBinaryCommand(commandApdu) || isSelectAidCommand(commandApdu)) {
            Log.d(TAG, "Responding with Raw Physical-Style 16-byte Card Hex Data: ${blockData.toHexString()}")
            return blockData + STATUS_SUCCESS
        }

        if (isChallengeCommand(commandApdu)) {
            val sessionToken = cardStorage.getSessionToken() ?: "SESSION-TOKEN-$cardId"
            val challengeBytes = if (commandApdu.size > 5) {
                commandApdu.copyOfRange(5, commandApdu.size)
            } else {
                ByteArray(0)
            }
            val macSignature = computeChallengeResponse(sessionToken, challengeBytes)
            return macSignature + STATUS_SUCCESS
        }

        return blockData + STATUS_SUCCESS
    }

    private fun isSelectNdefAidCommand(apdu: ByteArray): Boolean {
        return apdu.size >= 7 &&
                apdu[0] == 0x00.toByte() &&
                apdu[1] == 0xA4.toByte() &&
                apdu[2] == 0x04.toByte() &&
                apdu[6] == 0x07.toByte() &&
                apdu.copyOfRange(7, 14).toHexString().equals("D2760000850101", ignoreCase = true)
    }

    private fun isSelectCcOrNdefFileCommand(apdu: ByteArray): Boolean {
        return apdu.size >= 6 &&
                apdu[0] == 0x00.toByte() &&
                apdu[1] == 0xA4.toByte() &&
                (apdu[2] == 0x00.toByte() || apdu[2] == 0x02.toByte())
    }

    private fun isReadBinaryCommand(apdu: ByteArray): Boolean {
        return apdu.size >= 2 &&
                apdu[0] == 0x00.toByte() &&
                apdu[1] == 0xB0.toByte()
    }

    private fun isSelectAidCommand(apdu: ByteArray): Boolean {
        return apdu.size >= 4 &&
                apdu[0] == 0x00.toByte() &&
                apdu[1] == 0xA4.toByte() &&
                apdu[2] == 0x04.toByte()
    }

    private fun isChallengeCommand(apdu: ByteArray): Boolean {
        return apdu.size >= 2 &&
                apdu[0] == 0x80.toByte() &&
                apdu[1] == 0x10.toByte()
    }

    private fun computeChallengeResponse(sessionToken: String, challenge: ByteArray): ByteArray {
        return try {
            val secretKey = KeyStoreManager.getOrCreateHardwareKey(applicationContext)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val dummyIv = ByteArray(12) { 0x01.toByte() }
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(128, dummyIv))

            val input = sessionToken.toByteArray(Charsets.UTF_8) + challenge
            cipher.doFinal(input).copyOf(16)
        } catch (e: Exception) {
            Log.e(TAG, "Error computing challenge response", e)
            ByteArray(16)
        }
    }

    override fun onDeactivated(reason: Int) {
        Log.d(TAG, "HCE service deactivated. Reason: $reason")
    }

    private fun ByteArray.toHexString(): String {
        return joinToString("") { "%02X".format(it) }
    }

    companion object {
        private const val TAG = "MetroCardApduService"
        private val STATUS_SUCCESS = byteArrayOf(0x90.toByte(), 0x00.toByte())
    }
}
