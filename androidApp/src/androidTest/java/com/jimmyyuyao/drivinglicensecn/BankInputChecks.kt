package com.jimmyyuyao.drivinglicensecn

import android.app.Instrumentation
import android.content.Intent
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText

/** Opt-in on an isolated test device. Exercise the real Kuikly editor without a clipboard or network. */
internal fun Instrumentation.checkBankInput() {
    val intent = Intent(targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val activity = startActivitySync(intent)
    fun View.childrenAndSelf(): Sequence<View> = sequence {
        yield(this@childrenAndSelf)
        if (this@childrenAndSelf is ViewGroup) {
            for (i in 0 until childCount) yieldAll(getChildAt(i).childrenAndSelf())
        }
    }
    val root = activity.window.decorView
    fun until(label: String, check: (Sequence<View>) -> Boolean) {
        val limit = SystemClock.elapsedRealtime() + 18000
        do {
            var result = false
            runOnMainSync { result = check(root.childrenAndSelf().filter { it.isShown }) }
            if (result) return
            SystemClock.sleep(120)
        } while (SystemClock.elapsedRealtime() < limit)
        error(label)
    }
    try {
        // Kuikly routes touch events. A synthetic View.performClick bypasses its recognizer.
        fun tap(label: String) {
            // A label can be attached while the first layout is still moving the bottom bar.
            until(label) { views -> views.any { it.contentDescription?.toString() == label && it.isLaidOut } }
            SystemClock.sleep(850)
            val point = IntArray(2)
            until(label) { views ->
                val target = views.firstOrNull { it.contentDescription?.toString() == label && it.height > 0 }
                    ?: return@until false
                target.getLocationOnScreen(point)
                point[0] += target.width / 2
                point[1] += target.height / 2
                activity.hasWindowFocus() && (label != "题库" || point[1] > root.height / 2)
            }
            waitForIdleSync()
            val now = SystemClock.uptimeMillis()
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                val event = MotionEvent.obtain(now, SystemClock.uptimeMillis(), action,
                    point[0].toFloat(), point[1].toFloat(), 0)
                event.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
                try { sendPointerSync(event) } finally { event.recycle() }
                SystemClock.sleep(75)
            }
        }
        tap("题库")
        // This test is the IME. Do not let a second system IME concurrently finish its composition.
        until("input") { views ->
            val field = views.filterIsInstance<EditText>().firstOrNull() ?: return@until false
            field.showSoftInputOnFocus = false
            true
        }
        tap("搜题号、考点或题干")
        SystemClock.sleep(800)
        lateinit var editor: EditText
        until("field") { views ->
            editor = views.filterIsInstance<EditText>().firstOrNull() ?: return@until false
            editor.hasFocus()
        }
        // Keep one composing session. Starting a second connection can end the first composition.
        lateinit var connection: android.view.inputmethod.InputConnection
        runOnMainSync { connection = checkNotNull(editor.onCreateInputConnection(EditorInfo())) }
        fun enter(text: String) {
            runOnMainSync {
                connection.setSelection(0, editor.length())
                connection.commitText(text, 1)
            }
        }
        fun matched(text: String, expected: String) {
            until(expected) { views ->
                editor.isAttachedToWindow && editor.hasFocus() && editor.text.toString() == text &&
                    editor.selectionStart == text.length && editor.selectionEnd == text.length &&
                    views.any { it.contentDescription?.startsWith(expected) == true }
            }
        }
        enter("  ｔ１６２  ")
        matched("  ｔ１６２  ", "T162，")
        runOnMainSync {
            connection.setSelection(0, editor.length())
            connection.setComposingText("shixiqi", 1)
        }
        SystemClock.sleep(350)
        runOnMainSync {
            check(editor.hasFocus() && editor.text.toString() == "shixiqi")
            check(android.view.inputmethod.BaseInputConnection.getComposingSpanStart(editor.text) == 0) {
                "composition ended before commit"
            }
            connection.commitText("实习期", 1)
        }
        matched("实习期", "找到 12 题")
        for (query in listOf("t", "t1", "t10", "t107", "c2", "ｃ１")) enter(query)
        matched("ｃ１", "找到 5 题")
        enter("JS024")
        matched("JS024", "当前范围没有匹配")
        enter("")
        matched("", "按范围浏览")
    } finally {
        runOnMainSync { activity.finish() }
    }
}
