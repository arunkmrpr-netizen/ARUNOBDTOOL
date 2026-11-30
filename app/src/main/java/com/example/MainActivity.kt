package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.ArunObdApp
import com.example.ui.DiagnosticViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val diagnosticViewModel: DiagnosticViewModel = viewModel()
            ArunObdApp(viewModel = diagnosticViewModel)
        }
    }
}
