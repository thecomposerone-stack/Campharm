package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.PharmacyDatabase
import com.example.data.PharmacyRepository
import com.example.ui.PharmacyApp
import com.example.ui.PharmacyViewModel
import com.example.ui.state.AppThemeMode
import com.example.ui.theme.PharmacyTheme
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installLocalCrashCapture(applicationContext.filesDir)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        val crashFile = File(applicationContext.filesDir, CRASH_FILE_NAME)
        val initialCrashLog = runCatching {
            if (crashFile.exists()) crashFile.readText(Charsets.UTF_8).take(4000).ifBlank { null } else null
        }.getOrNull()

        val database = PharmacyDatabase.getInstance(applicationContext)
        val repository = PharmacyRepository(database)
        val prefs = getSharedPreferences("pharmacy_erp_prefs", MODE_PRIVATE)
        val viewModel = ViewModelProvider(
            this,
            PharmacyViewModel.Factory(repository, prefs),
        )[PharmacyViewModel::class.java]

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = when (uiState.themeMode) {
                AppThemeMode.DAY_GLASS -> false
                AppThemeMode.DARK -> true
                AppThemeMode.SYSTEM -> systemDark
            }
            SideEffect {
                val barStyle = if (useDarkTheme) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle,
                )
            }
            PharmacyTheme(darkTheme = useDarkTheme) {
                var pendingCrashLog by remember { mutableStateOf(initialCrashLog) }
                PharmacyApp(viewModel = viewModel)

                pendingCrashLog?.let { logText ->
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        AlertDialog(
                            onDismissRequest = {
                                runCatching { crashFile.delete() }
                                pendingCrashLog = null
                            },
                            title = { Text("تم تسجيل خطأ سابق") },
                            text = {
                                Column(
                                    modifier = Modifier
                                        .heightIn(max = 260.dp)
                                        .verticalScroll(rememberScrollState()),
                                ) {
                                    Text(
                                        text = "توقف التطبيق في الجلسة السابقة. يمكنك نسخ التفاصيل التقنية للمساعدة في حل المشكلة:",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Text(
                                        text = logText,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                            lineHeight = 15.sp,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        runCatching {
                                            val cm = getSystemService(ClipboardManager::class.java)
                                            cm?.setPrimaryClip(ClipData.newPlainText("CamPharma Crash", logText))
                                            Toast.makeText(this@MainActivity, "تم نسخ تفاصيل الخطأ", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                ) {
                                    Text("نسخ التفاصيل")
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    onClick = {
                                        runCatching { crashFile.delete() }
                                        pendingCrashLog = null
                                    },
                                ) {
                                    Text("إغلاق")
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    companion object {
        private const val CRASH_FILE_NAME = "last_crash.txt"

        @Volatile
        private var crashHandlerInstalled = false

        private fun installLocalCrashCapture(filesDir: File) {
            if (crashHandlerInstalled) return
            synchronized(this) {
                if (crashHandlerInstalled) return
                val previous = Thread.getDefaultUncaughtExceptionHandler()
                Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                    runCatching {
                        val header = "Thread: ${thread.name}\n${throwable.stackTraceToString()}".take(4000)
                        File(filesDir, CRASH_FILE_NAME).writeText(header, Charsets.UTF_8)
                    }
                    previous?.uncaughtException(thread, throwable)
                }
                crashHandlerInstalled = true
            }
        }
    }
}
