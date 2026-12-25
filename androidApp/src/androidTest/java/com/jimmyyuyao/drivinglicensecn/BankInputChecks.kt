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
        val limit = SystemClock.elapsedRealtime() + 12000
        do {
            var result = false
            runOnMainSync { result = check(root.childrenAndSelf().filter { it.isShown }) }
            if (result) return
            SystemClock.sleep(120)
        } while (SystemClock.elapsedRealtime() < limit)
        error(label)
    }
    try {
        // Kuikly listens for gestures. View.performClick does not dispatch a gesture to its renderer.
        until("directory") { views ->
            val tab = views.firstOrNull { it.contentDescription?.toString() == "题库" && it.height > 0 }
                ?: return@until false
            val position = IntArray(2)
            tab.getLocationInWindow(position)
            val now = SystemClock.uptimeMillis()
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                val event = MotionEvent.obtain(now, now + action * 30L, action,
                    position[0] + tab.width / 2f, position[1] + tab.height / 2f, 0)
                try { activity.dispatchTouchEvent(event) } finally { event.recycle() }
            }
            true
        }
        lateinit var editor: EditText
        until("field") { views ->
            val field = views.filterIsInstance<EditText>().firstOrNull() ?: return@until false
            editor = field
            field.requestFocus()
        }
        fun enter(text: String) {
            runOnMainSync {
                val connection = checkNotNull(editor.onCreateInputConnection(EditorInfo()))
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
            val input = checkNotNull(editor.onCreateInputConnection(EditorInfo()))
            input.setSelection(0, editor.length())
            input.setComposingText("shixiqi", 1)
        }
        SystemClock.sleep(350)
        runOnMainSync {
            check(editor.hasFocus() && editor.text.toString() == "shixiqi")
            val input = checkNotNull(editor.onCreateInputConnection(EditorInfo()))
            input.commitText("实习期", 1)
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
