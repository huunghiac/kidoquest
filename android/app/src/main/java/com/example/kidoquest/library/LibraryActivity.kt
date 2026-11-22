package com.example.kidoquest.library

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import com.example.kidoquest.theme.KidoQuestTheme

class LibraryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KidoQuestTheme {
                LibraryScreen(onBack = { finish() })
            }
        }
    }
}
