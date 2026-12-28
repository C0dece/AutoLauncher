package com.autolauncher.voice

import android.app.Activity
import android.os.Bundle

/**
 * Невидимая точка входа для кнопки на руле (обучатор FYT `com.syu.steer` / `ACTION_VOICE_COMMAND`):
 * сразу переводит [VoiceAssistantService] в режим прослушивания команды.
 */
class VoiceTriggerActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (VoiceAssistantService.hasAudioPermission(this) && VoiceAssistantService.isModelReady(this)) {
            VoiceAssistantService.start(this, listenNow = true)
        }
        finish()
    }
}
