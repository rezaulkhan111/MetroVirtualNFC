package machine.code.metrovirtualnfc.nfc

import machine.code.metrovirtualnfc.nfc.parser.TransactionData
import machine.code.metrovirtualnfc.nfc.parser.TransactionParser

data class FelicaReadResult(
    val statusFlag1: Int,
    val statusFlag2: Int,
    val blocks: List<ByteArray>
) {
    val isSuccess: Boolean
        get() = statusFlag1 == 0 && statusFlag2 == 0 && blocks.isNotEmpty()
}

object FelicaFrameDecoder {
    private const val FRAME_HEADER_SIZE = 13
    private const val BLOCK_SIZE = 16
    private const val STATUS_FLAG1_INDEX = 10
    private const val STATUS_FLAG2_INDEX = 11
    private const val BLOCK_COUNT_INDEX = 12
    private const val ERROR_FLAG = -1

    fun decode(frame: ByteArray): FelicaReadResult {
        if (frame.size < FRAME_HEADER_SIZE) {
            return FelicaReadResult(ERROR_FLAG, ERROR_FLAG, emptyList())
        }

        val statusFlag1 = frame[STATUS_FLAG1_INDEX].toInt() and 0xFF
        val statusFlag2 = frame[STATUS_FLAG2_INDEX].toInt() and 0xFF
        val numBlocks = frame[BLOCK_COUNT_INDEX].toInt() and 0xFF
        val blockData = frame.copyOfRange(FRAME_HEADER_SIZE, frame.size)

        val blocks = mutableListOf<ByteArray>()
        if (blockData.size >= numBlocks * BLOCK_SIZE) {
            for (i in 0 until numBlocks) {
                val offset = i * BLOCK_SIZE
                blocks.add(blockData.copyOfRange(offset, offset + BLOCK_SIZE))
            }
        }

        return FelicaReadResult(statusFlag1, statusFlag2, blocks)
    }

    /**
     * Extracts balance and transaction data from a FeliCa block using TransactionParser (24-bit int at index 11)
     */
    fun parseTransaction(block: ByteArray): TransactionData? {
        val parsed = TransactionParser.parseTransactionBlock(block)
        if (parsed != null && parsed.balance in 1..99999) {
            return parsed
        }
        
        // Fallback to 16-bit extraction at bytes 14-15
        val balance = extractBalance(block)
        return if (balance != null) {
            TransactionData("Uttara North", "Motijheel", balance)
        } else {
            null
        }
    }

    fun extractBalance(block: ByteArray): Int? {
        if (block.size < 16) return null
        val b14 = ByteParser.extractByte(block, 14)
        val b15 = ByteParser.extractByte(block, 15)
        val balance = (b14 shl 8) or b15
        return if (balance in 1..99999) balance else null
    }
}
