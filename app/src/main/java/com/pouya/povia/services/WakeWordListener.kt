package com.pouya.povia.services

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.pouya.povia.AssistantController
import com.pouya.povia.utils.TextUtils

/**
 * Experimental "say Povia" detection: restarts the phone's speech recognizer in a loop and reacts when the
 * word "پویا" appears. It is NOT a real low-power hotword engine: it uses more battery, needs the Google
 * speech service, and some phones beep on every restart. Runs only while the standby service is on.
 */
class WakeWordListener(
    context: Context,
    private val controller: AssistantController,
    private val language: () -> String
) : SpeechManager.Listener {

    private val speech = SpeechManager(context, this)
    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var failures = 0
    private val wakeWords = listOf("پویا", "پوویا", "پوییا", "povia", "poya", "pouya", "پوی یا", "پو یا")
        .map { TextUtils.normalize(it) }

    private fun hasWake(text: String): Boolean {
        val t = TextUtils.normalize(text)
        return wakeWords.any { t.contains(it) }
    }

    fun setActive(on: Boolean) {
        if (on == running) return
        running = on
        if (on) {
            failures = 0
            begin()
        } else {
            handler.removeCallbacksAndMessages(null)
            speech.release()
        }
    }

    private fun begin() {
        if (running) speech.start(language())
    }

    private fun restart(delayMs: Long) {
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ begin() }, delayMs)
    }

    override fun onPartial(text: String) {}

    override fun onFinal(alternatives: List<String>) {
        failures = 0
        val hit = alternatives.firstOrNull { hasWake(it) }
        if (hit != null) controller.onWake(hit) else restart(200)
    }

    override fun onFailure(message: String) {
        failures++
        if (failures > 10) {
            running = false
            controller.report("گوش‌به‌زنگ «پویا» متوقف شد: $message")
        } else {
            restart(if (failures > 3) 3000 else 800)
        }
    }

    override fun onEngineFailure() {
        running = false
        controller.report("گوش‌به‌زنگ «پویا» کار نکرد؛ سرویس تشخیص گفتار گوشی در دسترس نیست.")
    }
}
