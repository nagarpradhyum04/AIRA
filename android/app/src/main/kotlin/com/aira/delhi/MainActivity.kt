package com.aira.delhi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import com.aira.delhi.core.theme.AiraTheme
import com.aira.delhi.ui.navigation.AiraAppRoot
import com.aira.delhi.ui.viewmodel.SessionViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val sessionVm: SessionViewModel = hiltViewModel()
            val isDark by sessionVm.isDarkTheme.collectAsState()
            AiraTheme(darkTheme = isDark) {
                AiraAppRoot(sessionVm = sessionVm)
            }
        }
    }
}
