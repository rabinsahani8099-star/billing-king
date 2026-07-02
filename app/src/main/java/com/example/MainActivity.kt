package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.*
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.AppViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                val viewModel: AppViewModel = viewModel()
                var currentScreen by remember { mutableStateOf(0) } 
                // Screens mapping:
                // 0 -> Dashboard
                // 1 -> Billing Screen
                // 2 -> Products Directory
                // 3 -> Contact Directory (Customers & Suppliers)
                // 4 -> Expense Tracker
                // 5 -> Wireless Scanner Link
                // 6 -> Settings Profile

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    val modifier = Modifier.padding(innerPadding)
                    
                    when (currentScreen) {
                        0 -> DashboardScreen(
                            viewModel = viewModel,
                            onNavigateToBilling = { currentScreen = 1 },
                            onNavigateToProducts = { currentScreen = 2 },
                            onNavigateToContacts = { currentScreen = 3 },
                            onNavigateToExpenses = { currentScreen = 4 },
                            onNavigateToWirelessScan = { currentScreen = 5 },
                            onNavigateToSettings = { currentScreen = 6 }
                        )
                        1 -> BillingScreen(
                            viewModel = viewModel,
                            onDismiss = { currentScreen = 0 }
                        )
                        2 -> ProductScreen(
                            viewModel = viewModel,
                            onDismiss = { currentScreen = 0 }
                        )
                        3 -> ContactScreen(
                            viewModel = viewModel,
                            onDismiss = { currentScreen = 0 }
                        )
                        4 -> ExpenseScreen(
                            viewModel = viewModel,
                            onDismiss = { currentScreen = 0 }
                        )
                        5 -> WirelessScannerScreen(
                            viewModel = viewModel,
                            onDismiss = { currentScreen = 0 }
                        )
                        6 -> SettingsScreen(
                            viewModel = viewModel,
                            onDismiss = { currentScreen = 0 }
                        )
                    }
                }
            }
        }
    }
}
