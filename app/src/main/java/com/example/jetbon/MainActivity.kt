package com.example.jetbon

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var statusView: TextView

    private val runtimePermissions = arrayOf(
        Manifest.permission.CAMERA,
        Manifest.permission.RECORD_AUDIO,
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.READ_CONTACTS,
        Manifest.permission.READ_SMS,
        Manifest.permission.CALL_PHONE,
        Manifest.permission.READ_CALL_LOG
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 64, 48, 64)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val title = TextView(this).apply {
            text = "Jetbon"
            textSize = 28f
            gravity = Gravity.CENTER
        }

        statusView = TextView(this).apply {
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 32)
        }

        val btnAccessibility = Button(this).apply {
            text = "1. Activer l'accessibilité"
            setOnClickListener { openAccessibilitySettings() }
        }

        val btnRestricted = Button(this).apply {
            text = "2. Autoriser les paramètres restreints"
            setOnClickListener { openAppDetailsSettings() }
        }

        val btnAsk = Button(this).apply {
            text = "3. Demander toutes les autorisations"
            setOnClickListener { requestAllPermissions() }
        }

        layout.addView(title)
        layout.addView(statusView)
        layout.addView(btnAccessibility)
        layout.addView(btnRestricted)
        layout.addView(btnAsk)

        setContentView(layout)
        updateStatus()
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun updateStatus() {
        val enabled = isAccessibilityServiceEnabled()
        statusView.text = if (enabled)
            "✅ Service d'accessibilité activé — les pop-ups seront cliqués automatiquement."
        else
            "❌ Service d'accessibilité désactivé — active-le via le bouton 1 (et 2 si Android 13+)."
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val expected = "$packageName/${JetbonAccessibilityService::class.java.name}"
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabled)
        while (splitter.hasNext()) {
            if (splitter.next().equals(expected, ignoreCase = true)) return true
        }
        return false
    }

    private fun openAccessibilitySettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        Toast.makeText(this, "Cherche 'Jetbon Auto-Autoriser' et active-le", Toast.LENGTH_LONG).show()
    }

    private fun openAppDetailsSettings() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
        })
        Toast.makeText(this, "Menu ⋮ → Autoriser les paramètres restreints", Toast.LENGTH_LONG).show()
    }

    private fun requestAllPermissions() {
        if (!isAccessibilityServiceEnabled()) {
            Toast.makeText(this, "Active d'abord l'accessibilité (bouton 1)", Toast.LENGTH_LONG).show()
            return
        }
        requestPermissions(runtimePermissions, 1001)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1001) {
            val granted = grantResults.count { it == android.content.pm.PackageManager.PERMISSION_GRANTED }
            Toast.makeText(this, "$granted / ${permissions.size} autorisations accordées", Toast.LENGTH_LONG).show()
        }
    }
}