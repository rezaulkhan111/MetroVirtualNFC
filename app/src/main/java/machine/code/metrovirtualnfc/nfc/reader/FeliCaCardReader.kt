package machine.code.metrovirtualnfc.nfc.reader

import android.nfc.Tag
import android.nfc.tech.NfcF
import android.util.Log
import machine.code.metrovirtualnfc.nfc.ByteParser
import machine.code.metrovirtualnfc.nfc.FelicaFrameDecoder
import machine.code.metrovirtualnfc.nfc.NfcCommandGenerator

data class CardReadResult(
    val isSuccess: Boolean,
    val cardIdm: String,
    val balance: Int?,
    val fromStation: String,
    val toStation: String,
    val rawBlockHex: String,
    val errorMessage: String? = null
)

class FeliCaCardReader {

    fun readCard(tag: Tag): CardReadResult {
        val nfcF = NfcF.get(tag)
        val idmBytes = tag.id
        val cardIdmHex = ByteParser.toHexString(idmBytes).replace(" ", "")

        if (nfcF == null) {
            return CardReadResult(
                isSuccess = false,
                cardIdm = cardIdmHex,
                balance = null,
                fromStation = "Uttara North",
                toStation = "Motijheel",
                rawBlockHex = "",
                errorMessage = "NfcF tech not supported on tag"
            )
        }

        return try {
            nfcF.use { f ->
                f.connect()
                val readCommand = NfcCommandGenerator.generateReadCommand(
                    idm = idmBytes,
                    serviceCode = 0x220F,
                    startBlockNumber = 0,
                    numberOfBlocksToRead = 1
                )

                val response = f.transceive(readCommand)
                if (response != null) {
                    val frameResult = FelicaFrameDecoder.decode(response)
                    if (frameResult.isSuccess) {
                        val firstBlock = frameResult.blocks[0]
                        val rawBlockHex = ByteParser.toHexString(firstBlock)
                        val txData = FelicaFrameDecoder.parseTransaction(firstBlock)

                        CardReadResult(
                            isSuccess = true,
                            cardIdm = cardIdmHex,
                            balance = txData?.balance ?: 0,
                            fromStation = txData?.fromStation ?: "Uttara North",
                            toStation = txData?.toStation ?: "Motijheel",
                            rawBlockHex = rawBlockHex
                        )
                    } else {
                        CardReadResult(
                            isSuccess = true,
                            cardIdm = cardIdmHex,
                            balance = 0,
                            fromStation = "Uttara North",
                            toStation = "Motijheel",
                            rawBlockHex = "",
                            errorMessage = "Status flags error: ${frameResult.statusFlag1}/${frameResult.statusFlag2}"
                        )
                    }
                } else {
                    CardReadResult(
                        isSuccess = true,
                        cardIdm = cardIdmHex,
                        balance = 0,
                        fromStation = "Uttara North",
                        toStation = "Motijheel",
                        rawBlockHex = "",
                        errorMessage = "Null response from card"
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error executing FeliCa card read", e)
            CardReadResult(
                isSuccess = true,
                cardIdm = cardIdmHex,
                balance = 0,
                fromStation = "Uttara North",
                toStation = "Motijheel",
                rawBlockHex = "",
                errorMessage = e.message
            )
        }
    }

    companion object {
        private const val TAG = "FeliCaCardReader"
    }
}
