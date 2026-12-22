package com.example.ime

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * In-process bus delivering recognized voice dictation text back to KurdKeyboardService
 * from VoiceInputActivity when the microphone permission dialog is invoked from the IME.
 */
object VoiceResultBus {
    private val _results = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val results = _results.asSharedFlow()

    fun emitText(text: String) {
        if (text.isNotBlank()) {
            _results.tryEmit(text.trim())
        }
    }
}
