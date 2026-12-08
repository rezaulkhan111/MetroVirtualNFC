package machine.code.metrovirtualnfc.nfc.parser

import machine.code.metrovirtualnfc.nfc.ByteParser

data class TransactionData(
    val fromStation: String,
    val toStation: String,
    val balance: Int
)

object TransactionParser {

    private const val BLOCK_SIZE = 16

    fun parseTransactionBlock(block: ByteArray): TransactionData? {
        if (block.size != BLOCK_SIZE) return null

        val fromStationCode = ByteParser.extractByte(block, 8)
        val toStationCode = ByteParser.extractByte(block, 10)
        val balance = ByteParser.extractInt24(block, 11)

        val fromStation = StationService.getStationName(fromStationCode)
        val toStation = StationService.getStationName(toStationCode)

        return TransactionData(
            fromStation = fromStation,
            toStation = toStation,
            balance = balance
        )
    }
}
