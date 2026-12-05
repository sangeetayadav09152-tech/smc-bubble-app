package com.smc.copilot

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val textView = TextView(this).apply {
            text = "SMC AI Co-Pilot Ready"
            textSize = 24f
            setPadding(40, 100, 40, 40)
        }

        setContentView(textView)
    }
}
