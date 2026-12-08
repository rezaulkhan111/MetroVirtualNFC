package machine.code.metrovirtualnfc.nfc

object NfcCommandGenerator {

    /**
     * Generates a FeliCa Read Without Encryption (0x06) command packet for a given IDm and Service Code
     */
    fun generateReadCommand(
        idm: ByteArray,
        serviceCode: Int = 0x220F,
        startBlockNumber: Int = 0,
        numberOfBlocksToRead: Int = 1
    ): ByteArray {
        val serviceCodeList = byteArrayOf(
            (serviceCode and 0xFF).toByte(),
            ((serviceCode shr 8) and 0xFF).toByte()
        )

        val blockListElements = ByteArray(numberOfBlocksToRead * 2)
        for (i in 0 until numberOfBlocksToRead) {
            blockListElements[i * 2] = 0x80.toByte() // 2-byte block list element
            blockListElements[i * 2 + 1] = (startBlockNumber + i).toByte()
        }

        val totalLength = 14 + blockListElements.size
        val command = ByteArray(totalLength)

        command[0] = totalLength.toByte()
        command[1] = 0x06.toByte() // Command Code: Read Without Encryption
        System.arraycopy(idm, 0, command, 2, 8)
        command[10] = 0x01.toByte() // 1 Service Code
        System.arraycopy(serviceCodeList, 0, command, 11, 2)
        command[13] = numberOfBlocksToRead.toByte()
        System.arraycopy(blockListElements, 0, command, 14, blockListElements.size)

        return command
    }
}
