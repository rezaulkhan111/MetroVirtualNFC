package machine.code.metrovirtualnfc.nfc

import android.nfc.cardemulation.HostNfcFService
import android.os.Bundle
import android.util.Log
import machine.code.metrovirtualnfc.security.CardStorage

/**
 * HostNfcFService implementation for Sony FeliCa RC-SA01/2 (System Code 0x90E3)
 * Broadcasts Virtual MRT Pass Card Data (Balance & Station Info) via FeliCa Read Without Encryption (0x06)
 */
class FeliCaCardNfcFService : HostNfcFService() {

    override fun processNfcFPacket(commandPacket: ByteArray, extras: Bundle?): ByteArray? {
        if (commandPacket.size < 10) return null

        val commandCode = commandPacket[1].toInt() and 0xFF
        val nfcid2 = commandPacket.copyOfRange(2, 10)

        Log.d(TAG, "FeliCa Reader Command: 0x${"%02X".format(commandCode)} from IDm: ${nfcid2.toHexString()}")

        return when (commandCode) {
            CMD_READ_WITHOUT_ENCRYPTION -> handleReadWithoutEncryption(nfcid2)
            CMD_WRITE_WITHOUT_ENCRYPTION -> handleWriteWithoutEncryption(nfcid2, commandPacket)
            else -> null
        }
    }

    private fun handleReadWithoutEncryption(nfcid2: ByteArray): ByteArray {
        val cardStorage = CardStorage(applicationContext)
        val balance = cardStorage.getBalance().toInt()

        Log.d(TAG, "External Reader Scanning Phone! Returning Virtual Balance = $balance TK")

        // Build 16-byte FeliCa block matching Dhaka Metro MRT Pass (System Code 0x90E3 / Service 0x220F):
        // Bytes 0-3: Header bytes
        // Bytes 4-7: Timestamp / Type bytes
        // Byte 8: From Station (1 = Uttara North)
        // Byte 9: Padding (0x01)
        // Byte 10: To Station (16 = Motijheel)
        // Bytes 11-13: 24-bit Little-Endian Balance Integer
        // Bytes 14-15: 16-bit Big-Endian Balance Backup
        val blockData = ByteArray(16)
        blockData[0] = 0x08.toByte()
        blockData[1] = 0x52.toByte()
        blockData[2] = 0x10.toByte()
        blockData[3] = 0x00.toByte()

        blockData[4] = 0x35.toByte()
        blockData[5] = 0x83.toByte()
        blockData[6] = 0xA0.toByte()
        blockData[7] = 0x01.toByte()

        blockData[8] = 0x01.toByte()  // 1 = Uttara North
        blockData[9] = 0x01.toByte()
        blockData[10] = 0x10.toByte() // 16 = Motijheel

        val balInt = balance and 0xFFFFFF
        blockData[11] = (balInt and 0xFF).toByte()
        blockData[12] = ((balInt shr 8) and 0xFF).toByte()
        blockData[13] = ((balInt shr 16) and 0xFF).toByte()

        // 16-bit Big-Endian backup in bytes 14-15
        blockData[14] = ((balInt shr 8) and 0xFF).toByte()
        blockData[15] = (balInt and 0xFF).toByte()

        val responseList = mutableListOf<Byte>()
        val statusFlag1: Byte = 0x00 // Success
        val statusFlag2: Byte = 0x00 // Success
        val numberOfBlocks: Byte = 0x01

        responseList.add(RES_READ_WITHOUT_ENCRYPTION.toByte())
        responseList.addAll(nfcid2.toList())
        responseList.add(statusFlag1)
        responseList.add(statusFlag2)
        responseList.add(numberOfBlocks)
        responseList.addAll(blockData.toList())

        val totalLength = (responseList.size + 1).toByte()
        responseList.add(0, totalLength)

        return responseList.toByteArray()
    }

    private fun handleWriteWithoutEncryption(nfcid2: ByteArray, packet: ByteArray): ByteArray {
        Log.d(TAG, "External Turnstile Writing Updated Balance to Phone Memory...")

        if (packet.size >= 29) {
            val writtenBlock = packet.copyOfRange(packet.size - 16, packet.size)
            // Parse 24-bit Little-Endian balance integer starting at byte 11
            val updatedBalance = ByteParser.extractInt24(writtenBlock, 11)
            val cardStorage = CardStorage(applicationContext)
            cardStorage.updateBalance(updatedBalance.toFloat())
            Log.d(TAG, "FeliCa Reader Updated Virtual Balance to: $updatedBalance TK")
        }

        val response = ByteArray(13)
        response[0] = 13
        response[1] = RES_WRITE_WITHOUT_ENCRYPTION.toByte()
        System.arraycopy(nfcid2, 0, response, 2, 8)
        response[10] = 0x00 // Success
        response[11] = 0x00 // Success
        response[12] = 0x00

        return response
    }

    override fun onDeactivated(reason: Int) {
        Log.d(TAG, "FeliCa Service Deactivated. Reason: $reason")
    }

    private fun ByteArray.toHexString(): String {
        return joinToString("") { "%02X".format(it) }
    }

    companion object {
        private const val TAG = "FeliCaCardNfcFService"
        private const val CMD_READ_WITHOUT_ENCRYPTION = 0x06
        private const val RES_READ_WITHOUT_ENCRYPTION = 0x07
        private const val CMD_WRITE_WITHOUT_ENCRYPTION = 0x08
        private const val RES_WRITE_WITHOUT_ENCRYPTION = 0x09
    }
}
