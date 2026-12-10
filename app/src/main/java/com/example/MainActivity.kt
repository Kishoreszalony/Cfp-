package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.CfpDatabase
import com.example.data.CfpPreferences
import com.example.data.CfpRepository
import com.example.ui.CfpDeskScreen
import com.example.ui.CfpViewModel
import com.example.ui.theme.CfpDeskTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        val db = CfpDatabase.getInstance(applicationContext)
        val prefs = CfpPreferences(applicationContext)
        val repository = CfpRepository(dao = db.cfpDao(), preferences = prefs)

        setContent {
            CfpDeskTheme {
                val vm: CfpViewModel = viewModel(factory = CfpViewModel.Factory(repository))
                CfpDeskScreen(viewModel = vm)
            }
        }
    }
}
