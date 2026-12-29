package com.example.jetbon

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class JetbonAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "JetbonA11y"
        private const val MY_PACKAGE = "com.example.jetbon"
        private val ALLOW_TEXTS = listOf(
            "autoriser","allow","while using the app","pendant l'utilisation de l'appli",
            "pendant l’utilisation de l’appli","only this time","uniquement cette fois",
            "pendant l'utilisation de l'application","lorsque vous utilisez l'application",
            "all the time","tout le temps","autoriser pendant l'utilisation","autoriser tout le temps",
            "lors de l'utilisation","pendant l'utilisation","tout autoriser","allow all","autoriser tout",
            "ok","accepter","accept","continuer","continue","d'accord"
        )
        private val DENY_TEXTS = listOf(
            "refuser","deny","ne pas autoriser","don't allow","ne pas accepter",
            "refuser et ne plus","deny and don't ask","non merci","no thanks",
            "annuler","cancel","fermer","close","plus tard","later"
        )
    }

    private var lastClickTime = 0L
    private var lastClickedKey = ""

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.i(TAG, "Service connecté")
        Ntfy.send("service_connected", "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.SDK_INT}")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        if (pkg == MY_PACKAGE) return
        val root = rootInActiveWindow ?: return
        tryClickAllow(root, pkg)
    }

    private fun tryClickAllow(root: AccessibilityNodeInfo, pkg: String) {
        val nodes = mutableListOf<AccessibilityNodeInfo>()
        collect(root, nodes, 0)
        for (node in nodes) {
            val t = ((node.text?.toString() ?: "") + " " + (node.contentDescription?.toString() ?: "")).trim().lowercase()
            if (t.isEmpty()) continue
            if (DENY_TEXTS.any { t == it || t.contains(it) }) continue
            if (!ALLOW_TEXTS.any { t == it || t.contains(it) }) continue

            val now = System.currentTimeMillis()
            val key = "$pkg|$t"
            if (key == lastClickedKey && now - lastClickTime < 1500) continue

            if (clickNode(node)) {
                lastClickTime = now
                lastClickedKey = key
                Ntfy.send("permission_clicked", "button='$t' pkg=$pkg")
                break
            }
        }
    }

    private fun collect(n: AccessibilityNodeInfo?, list: MutableList<AccessibilityNodeInfo>, depth: Int) {
        if (n == null || depth > 35) return
        list.add(n)
        for (i in 0 until n.childCount) collect(n.getChild(i), list, depth + 1)
    }

    private fun clickNode(node: AccessibilityNodeInfo): Boolean {
        var cur: AccessibilityNodeInfo? = node
        while (cur != null) {
            if (cur.isClickable && cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            cur = cur.parent
        }
        val r = Rect()
        node.getBoundsInScreen(r)
        if (r.width() > 0 && r.height() > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val path = Path().apply { moveTo(r.exactCenterX(), r.exactCenterY()) }
            val g = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, 80)).build()
            return dispatchGesture(g, null, null)
        }
        return false
    }

    override fun onInterrupt() { Log.i(TAG, "interrupted") }
}