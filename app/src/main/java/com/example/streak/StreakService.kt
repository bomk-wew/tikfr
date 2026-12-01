package com.example.streak

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE
import android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK
import android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
import android.view.accessibility.AccessibilityNodeInfo.ACTION_SET_TEXT
import java.time.LocalDate
import java.time.LocalTime

class StreakService : AccessibilityService() {
    private val h = Handler(Looper.getMainLooper())
    private val tiktok = listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill")
    // По чему узнаём чат с серией. Если TikTok покажет иначе — добавьте сюда.
    private val flame = listOf("🔥", "streak", "серия")
    private val prefs by lazy { getSharedPreferences("p", MODE_PRIVATE) }
    private val visited = mutableSetOf<String>()
    private var running = false
    private var ticks = 0
    private var empty = 0
    private var stage = 0

    override fun onServiceConnected() { h.post(scheduler) }
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onDestroy() { h.removeCallbacksAndMessages(null); super.onDestroy() }

    // Каждые 10 секунд проверяем: не пора ли запускаться.
    private val scheduler = object : Runnable {
        override fun run() {
            val due = LocalTime.now().hour >= prefs.getInt("hour", 12) &&
                prefs.getString("last", "") != LocalDate.now().toString() &&
                System.currentTimeMillis() > prefs.getLong("wait", 0)
            if (!running && (due || prefs.getBoolean("now", false))) start()
            h.postDelayed(this, 10_000)
        }
    }

    private fun start() {
        prefs.edit().putBoolean("now", false).apply()
        val intent = tiktok.firstNotNullOfOrNull { packageManager.getLaunchIntentForPackage(it) } ?: return
        running = true; ticks = 0; empty = 0; stage = 0; visited.clear()
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        h.postDelayed(step, 5_000)
    }

    private val step = object : Runnable {
        override fun run() {
            if (!running) return
            if (++ticks > 120) return finish(false)   // защита от зависания
            val root = rootInActiveWindow
            if (root != null && root.packageName?.toString() in tiktok) act(root)
            if (running) h.postDelayed(this, 1_500)
        }
    }

    private fun act(root: AccessibilityNodeInfo) {
        val input = root.all { it.className == "android.widget.EditText" }.firstOrNull()
        if (input != null) {                                  // открыт чат
            when (stage) {
                0 -> {
                    input.performAction(ACTION_SET_TEXT, Bundle().apply {
                        putCharSequence(ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, prefs.getString("msg", "🔥"))
                    }); stage = 1
                }
                1 -> {
                    root.all { it !== input && it.txt().trim().lowercase() in listOf("send", "отправить") }
                        .firstOrNull()?.clickable()?.performAction(ACTION_CLICK)
                    stage = 2
                }
                else -> performGlobalAction(GLOBAL_ACTION_BACK)  // клавиатура, затем выход из чата
            }
            return
        }
        stage = 0                                             // список чатов
        val row = root.all { n -> flame.any { n.txt().contains(it, true) } }
            .mapNotNull { it.clickable() }
            .firstOrNull { it.key() !in visited }
        if (row != null) { visited += row.key(); empty = 1; row.performAction(ACTION_CLICK); return }
        when (++empty) {
            1 -> root.all { it.txt().trim().lowercase() in listOf("inbox", "входящие") }
                .firstOrNull()?.clickable()?.performAction(ACTION_CLICK)
            in 2..5 -> root.all { it.isScrollable }.firstOrNull()?.performAction(ACTION_SCROLL_FORWARD)
            else -> finish(true)
        }
    }

    private fun finish(ok: Boolean) {
        running = false
        prefs.edit().apply {
            if (ok) putString("last", LocalDate.now().toString())
            else putLong("wait", System.currentTimeMillis() + 30 * 60_000)
        }.apply()
        performGlobalAction(GLOBAL_ACTION_HOME)
    }

    private fun AccessibilityNodeInfo.all(p: (AccessibilityNodeInfo) -> Boolean): List<AccessibilityNodeInfo> {
        val out = mutableListOf<AccessibilityNodeInfo>()
        fun go(n: AccessibilityNodeInfo) {
            if (p(n)) out += n
            for (i in 0 until n.childCount) n.getChild(i)?.let { go(it) }
        }
        go(this); return out
    }
    private fun AccessibilityNodeInfo.txt() = "${text ?: ""} ${contentDescription ?: ""}"
    private fun AccessibilityNodeInfo.key() = all { true }.joinToString("|") { it.txt() }
    private fun AccessibilityNodeInfo.clickable(): AccessibilityNodeInfo? {
        var n: AccessibilityNodeInfo? = this
        while (n != null && !n.isClickable) n = n.parent
        return n
    }
}
