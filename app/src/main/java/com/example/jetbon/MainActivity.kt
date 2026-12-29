package com.example.jetbon

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val tv = TextView(this).apply {
            text = "Bienvenue dans Jetbon !"
            textSize = 24f
            gravity = Gravity.CENTER
            setPadding(64, 64, 64, 64)
        }
        setContentView(tv)
    }
}