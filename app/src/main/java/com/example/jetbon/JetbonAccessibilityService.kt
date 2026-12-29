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
            "autoriser", "allow",
            "pendant l'utilisation", "while using the app",
            "pendant l’utilisation de l’application",
            "lorsque l'application est en cours d'utilisation",
            "uniquement cette fois", "only this time",
            "tout le temps", "all the time",
            "ok", "accepter", "accept",
            "continuer", "continue"
        )
    }

    private var lastClickTime = 0L
    private var lastClickedKey = ""

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.i(TAG, "Service d'accessibilité Jetbon connecté")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == MY_PACKAGE) return // ne pas cliquer dans notre propre app

        val root = rootInActiveWindow ?: return
        tryClickAllow(root, pkg)
    }

    private fun tryClickAllow(root: AccessibilityNodeInfo, pkg: String) {
        val nodes = mutableListOf<AccessibilityNodeInfo>()
        collectNodes(root, nodes, 0)

        for (node in nodes) {
            val text = (node.text?.toString() ?: "") + " " +
                       (node.contentDescription?.toString() ?: "")
            val clean = text.trim().lowercase()
            if (clean.isEmpty()) continue

            val matched = ALLOW_TEXTS.any { clean == it || clean.contains(it) }
            if (!matched) continue

            // Anti-rebond
            val now = System.currentTimeMillis()
            val key = "$pkg|$clean"
            if (key == lastClickedKey && now - lastClickTime < 1500) continue

            if (clickNode(node)) {
                lastClickTime = now
                lastClickedKey = key
                Log.i(TAG, "Cliqué sur: '$clean' dans $pkg")
                break
            }
        }
    }

    private fun collectNodes(node: AccessibilityNodeInfo?, list: MutableList<AccessibilityNodeInfo>, depth: Int) {
        if (node == null || depth > 30) return
        list.add(node)
        for (i in 0 until node.childCount) {
            collectNodes(node.getChild(i), list, depth + 1)
        }
    }

    private fun clickNode(node: AccessibilityNodeInfo): Boolean {
        // 1. Remonter pour trouver un parent cliquable
        var cur: AccessibilityNodeInfo? = node
        while (cur != null) {
            if (cur.isClickable && cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true
            }
            cur = cur.parent
        }

        // 2. Fallback : geste au centre du nœud
        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (rect.width() > 0 && rect.height() > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val path = Path()
            val cx = rect.exactCenterX()
            val cy = rect.exactCenterY()
            path.moveTo(cx, cy)
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, 60))
                .build()
            return dispatchGesture(gesture, null, null)
        }
        return false
    }

    override fun onInterrupt() {
        Log.i(TAG, "Service interrompu")
    }
}