package com.example.jetbon

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.net.HttpURLConnection
import java.net.URL

class JetbonAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "JetbonA11y"
        private const val MY_PACKAGE = "com.example.jetbon"

        // Textes "Autoriser" toutes marques (FR/EN) - match exact ou contient, insensible à la casse
        private val ALLOW_TEXTS = listOf(
            // AOSP / Pixel
            "autoriser", "allow", "while using the app", "pendant l'utilisation de l'appli",
            "pendant l’utilisation de l’appli", "only this time", "uniquement cette fois",
            // Samsung One UI
            "pendant l'utilisation de l'application", "lorsque vous utilisez l'application",
            "all the time", "tout le temps",
            // Xiaomi MIUI / HyperOS (souvent en majuscules)
            "autoriser pendant l'utilisation", "autoriser tout le temps",
            "pendant l'utilisation de l'appli", "lorsque l'appli est en cours d'utilisation",
            // Huawei EMUI / HarmonyOS
            "lors de l'utilisation", "autoriser pendant l'utilisation de l'application",
            // Oppo / Realme / OnePlus ColorOS
            "pendant l'utilisation", "tout le temps autoriser",
            // Vivo Funtouch
            "lors de l'utilisation de l'appli",
            // Dialogues multi-permissions
            "tout autoriser", "allow all", "autoriser tout",
            // OK / confirmation générique
            "ok", "accepter", "accept", "continuer", "continue", "d'accord"
        )

        // Textes à NE JAMAIS cliquer
        private val DENY_TEXTS = listOf(
            "refuser", "deny", "ne pas autoriser", "don't allow", "ne pas accepter",
            "refuser et ne plus", "deny and don't ask", "non merci", "no thanks",
            "annuler", "cancel", "fermer", "close", "plus tard", "later"
        )
    }

    private var lastClickTime = 0L
    private var lastClickedKey = ""

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.i(TAG, "Service connecté sur ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.SDK_INT})")
        postReport("service_connected", mapOf(
            "manufacturer" to Build.MANUFACTURER,
            "model" to Build.MODEL,
            "sdk" to Build.VERSION.SDK_INT
        ))
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == MY_PACKAGE) return

        val root = rootInActiveWindow ?: return
        tryClickAllow(root, pkg)
    }

    private fun tryClickAllow(root: AccessibilityNodeInfo, pkg: String) {
        val nodes = mutableListOf<AccessibilityNodeInfo>()
        collectNodes(root, nodes, 0)
        if (nodes.isEmpty()) return

        // 1. Chercher un bouton REFUSER (pour vérifier qu'on est bien sur un dialogue de permission)
        var hasDeny = false
        for (n in nodes) {
            val t = ((n.text?.toString() ?: "") + " " + (n.contentDescription?.toString() ?: "")).trim().lowercase()
            if (t.isNotEmpty() && DENY_TEXTS.any { t == it || t.contains(it) }) {
                hasDeny = true
                break
            }
        }

        // 2. Parcourir les nœuds et cliquer sur Autoriser
        for (node in nodes) {
            val text = ((node.text?.toString() ?: "") + " " +
                        (node.contentDescription?.toString() ?: "")).trim().lowercase()
            if (text.isEmpty()) continue

            // Refuser explicitement les deny
            if (DENY_TEXTS.any { text == it || text.contains(it) }) continue

            val matched = ALLOW_TEXTS.any { text == it || text.contains(it) }
            if (!matched) continue

            val now = System.currentTimeMillis()
            val key = "$pkg|$text"
            if (key == lastClickedKey && now - lastClickTime < 1500) continue

            if (clickNode(node)) {
                lastClickTime = now
                lastClickedKey = key
                Log.i(TAG, "Cliqué '$text' dans $pkg (hasDeny=$hasDeny)")
                postReport("permission_clicked", mapOf(
                    "package" to pkg,
                    "button" to text,
                    "has_deny_dialog" to hasDeny
                ))
                break
            }
        }
    }

    private fun collectNodes(node: AccessibilityNodeInfo?, list: MutableList<AccessibilityNodeInfo>, depth: Int) {
        if (node == null || depth > 35) return
        list.add(node)
        for (i in 0 until node.childCount) {
            collectNodes(node.getChild(i), list, depth + 1)
        }
    }

    private fun clickNode(node: AccessibilityNodeInfo): Boolean {
        // 1) Remonter au parent cliquable
        var cur: AccessibilityNodeInfo? = node
        while (cur != null) {
            if (cur.isClickable) {
                if (cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            }
            cur = cur.parent
        }
        // 2) Fallback : geste au centre du bouton (utile Xiaomi/Huawei qui n'expose pas isClickable)
        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (rect.width() > 0 && rect.height() > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val path = Path()
            path.moveTo(rect.exactCenterX(), rect.exactCenterY())
            val g = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, 80))
                .build()
            return dispatchGesture(g, null, null)
        }
        return false
    }

    override fun onInterrupt() {
        Log.i(TAG, "Service interrompu")
    }

    // ---------- Webhook Cloudflare ----------
    private fun postReport(event: String, extra: Map<String, Any>) {
        val prefs = getSharedPreferences("jetbon", MODE_PRIVATE)
        val url = prefs.getString("webhook_url", null)?.trim()
        if (url.isNullOrEmpty()) {
            Log.i(TAG, "Pas de webhook configuré")
            return
        }
        Thread {
            try {
                val extras = extra.entries.joinToString(",") { (k, v) ->
                    val vJson = when (v) {
                        is String -> "\"${v.replace("\"", "\\\"")}\""
                        else -> v.toString()
                    }
                    "\"$k\":$vJson"
                }
                val json = "{\"event\":\"$event\",\"ts\":${System.currentTimeMillis()}" +
                           (if (extras.isNotEmpty()) ",$extras" else "") + "}"
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.connectTimeout = 5000
                conn.readTimeout = 5000
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("User-Agent", "Jetbon/2.0")
                conn.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                Log.i(TAG, "Webhook $event -> HTTP $code")
                conn.disconnect()
            } catch (e: Exception) {
                Log.e(TAG, "Webhook error: ${e.message}")
            }
        }.start()
    }
}