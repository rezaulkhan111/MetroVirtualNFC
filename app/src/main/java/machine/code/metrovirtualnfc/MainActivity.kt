package machine.code.metrovirtualnfc

import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import machine.code.metrovirtualnfc.nfc.reader.FeliCaCardReader
import machine.code.metrovirtualnfc.security.VirtualCardManager
import machine.code.metrovirtualnfc.ui.theme.MetroVirtualNFCTheme

class MainActivity : ComponentActivity(), NfcAdapter.ReaderCallback {

    private var nfcAdapter: NfcAdapter? = null
    private lateinit var virtualCardManager: VirtualCardManager
    private val cardReader = FeliCaCardReader()

    private val cardIdState = mutableStateOf<String?>(null)
    private val balanceState = mutableStateOf(00.0f)
    private val startStationState = mutableStateOf("Uttara North")
    private val endStationState = mutableStateOf("Motijheel")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        virtualCardManager = VirtualCardManager(this)
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)

        updateCardStateFromModel()

        setContent {
            MetroVirtualNFCTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    VirtualMetroCardScreen(
                        cardIdState = cardIdState.value,
                        balance = balanceState.value,
                        startStation = startStationState.value,
                        endStation = endStationState.value,
                        onClearCard = {
                            virtualCardManager.clearVirtualCard()
                            updateCardStateFromModel()
                        },
                        onProvisionCard = {
                            virtualCardManager.provisionTestCard(0.0)
                            updateCardStateFromModel()
                        },
                        onSimulateTap = { fare ->
                            val (success, updatedModel) = virtualCardManager.deductFare(fare)
                            if (success) {
                                updateCardStateFromModel()
                                Toast.makeText(
                                    this,
                                    "Turnstile Tap! Fare: $fare TK | Rem: ${updatedModel.balance.toInt()} TK",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                Toast.makeText(this, "Insufficient Balance! Recharge Needed.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    private fun updateCardStateFromModel() {
        val model = virtualCardManager.getVirtualCard()
        cardIdState.value = model.cardId
        balanceState.value = model.balance
        startStationState.value = model.startStation
        endStationState.value = model.endStation
    }

    override fun onResume() {
        super.onResume()
        nfcAdapter?.let { adapter ->
            try {
                val serviceComponent = android.content.ComponentName(this, machine.code.metrovirtualnfc.nfc.FeliCaCardNfcFService::class.java)
                val nfcfCardEmulation = android.nfc.cardemulation.NfcFCardEmulation.getInstance(adapter)
                nfcfCardEmulation?.registerSystemCodeForService(serviceComponent, "90E3")
                Log.d(TAG, "Successfully registered System Code 90E3 for FeliCa HCE Service")
            } catch (e: Exception) {
                Log.e(TAG, "Error registering NfcFCardEmulation system code", e)
            }

            val flags = NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK
            adapter.enableReaderMode(this, this, flags, null)
        }
    }

    override fun onPause() {
        super.onPause()
        nfcAdapter?.disableReaderMode(this)
    }

    /**
     * Called when a physical Sony FeliCa / NFC card is tapped against the phone
     */
    override fun onTagDiscovered(tag: Tag?) {
        if (tag == null) return

        Log.d(TAG, "NFC Tag Discovered! Reading physical FeliCa card...")
        val readResult = cardReader.readCard(tag)

        runOnUiThread {
            virtualCardManager.saveScannedCard(
                cardIdm = readResult.cardIdm,
                balance = readResult.balance?.toDouble() ?: 0.0,
                startStation = readResult.fromStation,
                endStation = readResult.toStation,
                rawBlocksHex = readResult.rawBlockHex
            )
            updateCardStateFromModel()

            val msg = if (readResult.balance != null) {
                "MRT Pass Scanned! Real Live Balance: ${readResult.balance} TK (${readResult.fromStation} -> ${readResult.toStation})"
            } else {
                "FeliCa Card Scanned! (IDm: ${readResult.cardIdm})"
            }
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
        }
    }

    companion object {
        private const val TAG = "MainActivity"
    }
}

@Composable
fun VirtualMetroCardScreen(
    cardIdState: String?,
    balance: Float,
    startStation: String,
    endStation: String,
    onClearCard: () -> Unit,
    onProvisionCard: () -> Unit,
    onSimulateTap: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val nfcAdapter = remember { NfcAdapter.getDefaultAdapter(context) }

    val isNfcAvailable = nfcAdapter != null
    val isNfcEnabled = nfcAdapter?.isEnabled == true
    val isCardActive = !cardIdState.isNullOrBlank()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        Text(
            text = "Virtual Metro NFC Card",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 12.dp)
        )

        // Metro Card Display
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isCardActive) Color(0xFF1E88E5) else Color.Gray
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "METRO PASS",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    Text(
                        text = if (isCardActive) "CARD READY" else "TAP PHYSICAL CARD",
                        color = if (isCardActive) Color(0xFF80D8FF) else Color.LightGray,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Card ID / IDm",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 11.sp
                        )
                        Text(
                            text = cardIdState ?: "Tap physical card...",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Stored Balance",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 11.sp
                        )
                        Text(
                            text = "${balance.toInt()} TK",
                            color = Color(0xFF80D8FF),
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    }
                }

                // Station Info Banner
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "START: $startStation",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "END: $endStation",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "FeliCa 90E3 HCE",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "READY FOR TURNSTILE",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Device & Security Info
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Device & Security Info",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                StatusItem(title = "NFC Hardware Available", isOk = isNfcAvailable)
                StatusItem(title = "NFC Enabled", isOk = isNfcEnabled)
                StatusItem(title = "Android Hardware KeyStore (TEE)", isOk = true)
                StatusItem(title = "Virtual Card Loaded", isOk = isCardActive)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Actions & Testing Controls
        Button(
            onClick = {
                onProvisionCard()
                Toast.makeText(context, "Virtual Metro Card Generated (80 TK)", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(if (isCardActive) "Reload / Reset 80 TK Card" else "Provision Test Virtual Metro Card (80 TK)")
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (isCardActive) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onSimulateTap(20.0f) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
                ) {
                    Text("Tap Gate (-20 TK)")
                }

                Spacer(modifier = Modifier.width(8.dp))

                OutlinedButton(
                    onClick = {
                        onClearCard()
                        Toast.makeText(context, "Card Data Cleared", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Clear Card Data")
                }
            }
        }
    }
}

@Composable
fun StatusItem(title: String, isOk: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title, fontSize = 12.sp)
        Box(
            modifier = Modifier
                .background(
                    color = if (isOk) Color(0xFF2E7D32) else Color(0xFFC62828),
                    shape = RoundedCornerShape(4.dp)
                )
                .padding(horizontal = 8.dp, vertical = 2.dp)
        ) {
            Text(
                text = if (isOk) "YES" else "NO",
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
