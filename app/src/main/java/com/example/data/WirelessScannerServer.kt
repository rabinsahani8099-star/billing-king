package com.example.data

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections

object WirelessScannerManager {
    private const val TAG = "WirelessScanner"
    private const val DEFAULT_PORT = 9999

    // --- SERVER SIDE (Main Billing Phone) ---
    private var serverSocket: ServerSocket? = null
    private var isServerRunning = false
    private val _scannedBarcodes = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val scannedBarcodes: SharedFlow<String> = _scannedBarcodes

    private val _serverStatus = MutableSharedFlow<String>(extraBufferCapacity = 5)
    val serverStatus: SharedFlow<String> = _serverStatus

    fun startServer(scope: CoroutineScope) {
        if (isServerRunning) return
        isServerRunning = true
        scope.launch(Dispatchers.IO) {
            try {
                serverSocket = ServerSocket(DEFAULT_PORT)
                val ip = getLocalIpAddress() ?: "127.0.0.1"
                _serverStatus.emit("Server running at $ip:$DEFAULT_PORT")
                Log.d(TAG, "Server started at $ip:$DEFAULT_PORT")

                while (isServerRunning) {
                    val clientSocket = serverSocket?.accept() ?: break
                    Log.d(TAG, "Client connected: ${clientSocket.inetAddress}")
                    _serverStatus.emit("Client connected: ${clientSocket.inetAddress.hostAddress}")
                    
                    scope.launch(Dispatchers.IO) {
                        handleClient(clientSocket)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Server error", e)
                _serverStatus.emit("Server stopped: ${e.message}")
            } finally {
                isServerRunning = false
            }
        }
    }

    private suspend fun handleClient(socket: Socket) {
        try {
            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
            while (isServerRunning) {
                val line = reader.readLine() ?: break
                if (line.isNotEmpty()) {
                    Log.d(TAG, "Received barcode from wireless client: $line")
                    _scannedBarcodes.emit(line)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Client handling error", e)
        } finally {
            try { socket.close() } catch (ignored: Exception) {}
            _serverStatus.emit("Client disconnected")
        }
    }

    fun stopServer() {
        isServerRunning = false
        try { serverSocket?.close() } catch (ignored: Exception) {}
        serverSocket = null
    }

    // --- CLIENT SIDE (Second Phone - Scanner Mode) ---
    private var clientSocket: Socket? = null
    private var clientWriter: PrintWriter? = null
    private var isClientConnected = false
    private val _clientStatus = MutableSharedFlow<String>(extraBufferCapacity = 5)
    val clientStatus: SharedFlow<String> = _clientStatus

    fun connectToServer(ip: String, port: Int, scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            _clientStatus.emit("Connecting to $ip:$port...")
            var attempt = 1
            while (!isClientConnected) {
                try {
                    clientSocket = Socket(ip, port)
                    clientWriter = PrintWriter(clientSocket!!.getOutputStream(), true)
                    isClientConnected = true
                    _clientStatus.emit("Connected to $ip:$port")
                    Log.d(TAG, "Client connected successfully to $ip:$port")
                } catch (e: Exception) {
                    Log.e(TAG, "Client connection failed (attempt $attempt)", e)
                    _clientStatus.emit("Connection failed, retrying in 3s... (Attempt $attempt)")
                    attempt++
                    kotlinx.coroutines.delay(3000)
                }
            }
        }
    }

    fun sendBarcode(barcode: String, scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            val writer = clientWriter
            if (writer != null && isClientConnected) {
                try {
                    writer.println(barcode)
                    Log.d(TAG, "Sent barcode to server: $barcode")
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to send barcode, resetting client", e)
                    disconnectClient()
                    _clientStatus.emit("Connection lost. Scan pairing code to reconnect.")
                }
            } else {
                _clientStatus.emit("Not connected. Can't send barcode.")
            }
        }
    }

    fun disconnectClient() {
        isClientConnected = false
        try { clientSocket?.close() } catch (ignored: Exception) {}
        clientSocket = null
        clientWriter = null
    }

    // --- IP UTILITIES ---
    fun getLocalIpAddress(): String? {
        try {
            val interfaces = Collections.list(NetworkInterface.getNetworkInterfaces())
            for (networkInterface in interfaces) {
                val addresses = Collections.list(networkInterface.inetAddresses)
                for (address in addresses) {
                    if (!address.isLoopbackAddress) {
                        val sAddr = address.hostAddress
                        val isIPv4 = sAddr.indexOf(':') < 0
                        if (isIPv4) {
                            return sAddr
                        }
                    }
                }
            }
        } catch (ex: Exception) {
            Log.e(TAG, "Failed to get local IP", ex)
        }
        return null
    }
}
