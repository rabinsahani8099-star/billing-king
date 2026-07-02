package com.example.ui

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.QrCodeGenerator
import com.example.data.WirelessScannerManager
import com.example.viewmodel.AppViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WirelessScannerScreen(
    viewModel: AppViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var scanFlowMode by remember { mutableStateOf(0) } // 0: Select, 1: Main Server, 2: Scanner Client
    
    // Server state flows
    val serverStatus by viewModel.wirelessServerStatus.collectAsState()
    var serverLogs by remember { mutableStateOf<List<String>>(emptyList()) }

    // Client state flows
    val clientStatus by WirelessScannerManager.clientStatus.collectAsState("Not Connected")
    var clientIsScanningPairingCode by remember { mutableStateOf(false) }
    var clientIsContinuousScanning by remember { mutableStateOf(false) }

    // Listen to server scans in real time to display logs locally
    LaunchedEffect(Unit) {
        WirelessScannerManager.scannedBarcodes.collect { barcode ->
            serverLogs = listOf("Scanned Barcode: $barcode") + serverLogs
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Wireless Scanner Link", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = {
                        if (scanFlowMode != 0) {
                            // Back to selection
                            scanFlowMode = 0
                            viewModel.stopWirelessServer()
                            WirelessScannerManager.disconnectClient()
                            clientIsContinuousScanning = false
                        } else {
                            onDismiss()
                        }
                    }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (scanFlowMode == 0) {
                // Select Mode
                Text(
                    text = "Use a second Android phone as a wireless barcode reader! Connect both devices to the same local Wi-Fi or Mobile Hotspot.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            scanFlowMode = 1
                            viewModel.startWirelessServer()
                        }
                        .testTag("server_mode_button"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Computer, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Device 1: Main Billing Terminal", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("Generates pairing QR code and receives barcode feeds directly into the billing cart.", fontSize = 12.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(0.7f))
                    }
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            scanFlowMode = 2
                        }
                        .testTag("client_mode_button"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Device 2: Wireless Scan Reader", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        Text("Pairs with billing terminal, opens continuous fast camera scanner, and pipes barcode feeds over Wi-Fi.", fontSize = 12.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(0.7f))
                    }
                }

            } else if (scanFlowMode == 1) {
                // SERVER MODE UI
                Text("Billing Terminal Status", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9))
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Wifi, contentDescription = null, tint = Color(0xFF2E7D32))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(serverStatus, fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32))
                    }
                }

                val pairingCode = remember {
                    val ip = WirelessScannerManager.getLocalIpAddress() ?: "127.0.0.1"
                    "WIFI_SCAN:$ip:9999"
                }

                val qrCodeBitmap = remember(pairingCode) {
                    QrCodeGenerator.generateQrCode(pairingCode, 320)
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Pairing QR Code", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    qrCodeBitmap?.let {
                        Image(
                            bitmap = it.asImageBitmap(),
                            contentDescription = "Pairing Code QR",
                            modifier = Modifier
                                .size(180.dp)
                                .border(1.dp, Color.LightGray)
                        )
                    }
                    Text("Scan this from the second phone in Wireless Scan Reader mode to link instantly.", fontSize = 11.sp, textAlign = TextAlign.Center, color = Color.Gray)
                }

                Divider()

                Text("Activity Log (Incoming scans)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)

                if (serverLogs.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("Waiting for barcode transmissions...", color = Color.Gray)
                    }
                } else {
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(serverLogs) { log ->
                            Card(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text(log, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                }

            } else {
                // CLIENT SCANNER MODE UI
                Text("Scan Reader Console", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Cable, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Link Status: $clientStatus", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                }

                if (!clientIsContinuousScanning) {
                    Column(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Button(
                            onClick = { clientIsScanningPairingCode = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("1. Scan Pairing QR Code")
                        }

                        Button(
                            onClick = {
                                if (clientStatus.startsWith("Connected")) {
                                    clientIsContinuousScanning = true
                                } else {
                                    Toast.makeText(context, "Please scan pairing code first to connect", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(Icons.Default.Scanner, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("2. Start Continuous Scanning")
                        }
                    }
                }

                if (clientIsContinuousScanning) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f).background(Color.Black)) {
                        CameraPreview(onBarcodeScanned = { barcode ->
                            WirelessScannerManager.sendBarcode(barcode, scope)
                            Toast.makeText(context, "Transmitted: $barcode", Toast.LENGTH_SHORT).show()
                        })
                        ScannerOverlay()
                        
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(16.dp)
                        ) {
                            Button(onClick = { clientIsContinuousScanning = false }) {
                                Text("Stop Scan Feed")
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal view for scanning the pairing QR Code
    if (clientIsScanningPairingCode) {
        BarcodeScannerView(
            onDismiss = { clientIsScanningPairingCode = false },
            onBarcodeScanned = { code ->
                clientIsScanningPairingCode = false
                if (code.startsWith("WIFI_SCAN:")) {
                    val parts = code.split(":")
                    if (parts.size >= 3) {
                        val ip = parts[1]
                        val port = parts[2].toIntOrNull() ?: 9999
                        WirelessScannerManager.connectToServer(ip, port, scope)
                        Toast.makeText(context, "Pairing parameters resolved! Connecting...", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(context, "Invalid pairing code scanned!", Toast.LENGTH_LONG).show()
                }
            }
        )
    }
}
