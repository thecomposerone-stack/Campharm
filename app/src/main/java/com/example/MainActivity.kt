package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.example.data.PharmacyDatabase
import com.example.data.PharmacyRepository
import com.example.ui.PharmacyApp
import com.example.ui.PharmacyViewModel
import com.example.ui.theme.PharmacyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        val database = PharmacyDatabase.getInstance(applicationContext)
        val repository = PharmacyRepository(database)
        val prefs = getSharedPreferences("pharmacy_erp_prefs", MODE_PRIVATE)
        val viewModel = ViewModelProvider(
            this,
            PharmacyViewModel.Factory(repository, prefs),
        )[PharmacyViewModel::class.java]

        setContent {
            PharmacyTheme {
                PharmacyApp(viewModel = viewModel)
            }
        }
    }
}
