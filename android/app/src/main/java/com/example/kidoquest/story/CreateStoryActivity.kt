package com.example.kidoquest.story

import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import com.example.kidoquest.R

class CreateStoryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_create_story)

        findViewById<View>(R.id.back_create).setOnClickListener {
            finish()
        }
    }
}
