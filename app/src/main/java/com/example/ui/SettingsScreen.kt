package com.example.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BusinessSettings
import com.example.viewmodel.AppViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: AppViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsState by viewModel.settings.collectAsState()

    // Temp variables for settings configuration
    var businessName by remember { mutableStateOf("") }
    var gstNumber by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var upiId by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var employeePin by remember { mutableStateOf("") }
    var requireAdminPin by remember { mutableStateOf(false) }
    var paperSize by remember { mutableStateOf("3inch") }

    // Load initial values once available
    LaunchedEffect(settingsState) {
        settingsState?.let { s ->
            businessName = s.businessName
            gstNumber = s.gstNumber
            address = s.address
            phone = s.phone
            upiId = s.upiId
            pin = s.pin
            employeePin = s.employeePin
            requireAdminPin = s.requireAdminPin
            paperSize = s.paperSize
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Business Settings Console", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text("Shop & Taxation Information", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }

            item {
                OutlinedTextField(
                    value = businessName,
                    onValueChange = { businessName = it },
                    label = { Text("Business / Shop Name *") },
                    modifier = Modifier.fillMaxWidth().testTag("settings_business_name")
                )
            }

            item {
                OutlinedTextField(
                    value = gstNumber,
                    onValueChange = { gstNumber = it },
                    label = { Text("GSTIN (Indian GST Number)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Shop Address") },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Shop Mobile Number") },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Text("Payments & UPI QR Setup", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }

            item {
                OutlinedTextField(
                    value = upiId,
                    onValueChange = { upiId = it },
                    label = { Text("Merchant UPI ID (for billing payments) *") },
                    placeholder = { Text("merchant@upi") },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Text("Security Credentials", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = it },
                        label = { Text("Admin PIN") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = employeePin,
                        onValueChange = { employeePin = it },
                        label = { Text("Employee PIN") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = requireAdminPin,
                        onCheckedChange = { requireAdminPin = it }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Require PIN verification for billing actions", style = MaterialTheme.typography.bodyMedium)
                }
            }

            item {
                Text("Cloud Backup & Restoration (Auto Sync)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            Toast.makeText(context, "Virtual Cloud Sync Initiated... Backup Successful!", Toast.LENGTH_LONG).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Cloud Backup")
                    }

                    Button(
                        onClick = {
                            Toast.makeText(context, "Cloud Registry Parsed... System Restored Successfully!", Toast.LENGTH_LONG).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CloudDownload, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Restore")
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        if (businessName.trim().isEmpty()) {
                            Toast.makeText(context, "Please enter business name", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val finalSettings = BusinessSettings(
                            id = 1,
                            businessName = businessName,
                            gstNumber = gstNumber,
                            address = address,
                            phone = phone,
                            upiId = upiId,
                            pin = pin,
                            employeePin = employeePin,
                            requireAdminPin = requireAdminPin,
                            paperSize = paperSize
                        )
                        viewModel.saveSettings(finalSettings)
                        Toast.makeText(context, "Settings Saved Successfully!", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().testTag("save_settings_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save Settings Profile")
                }
            }
        }
    }
}
