package com.example.kidoquest.story

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.kidoquest.R

internal class QuestionVoiceInput(private val activity: Activity) {
    val available = activity.packageManager.hasSystemFeature(PackageManager.FEATURE_MICROPHONE) &&
        SpeechRecognizer.isRecognitionAvailable(activity)
    var listening by mutableStateOf(false)
        private set
    var processing by mutableStateOf(false)
        private set
    var draft by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<Int?>(null)
        private set
    private var recognizer: SpeechRecognizer? = null

    fun start() {
        if (listening || processing || !available) return
        clearDraft()
        try {
            val service = SpeechRecognizer.createSpeechRecognizer(activity)
            recognizer = service
            service.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
                override fun onEndOfSpeech() { if (recognizer === service) pending() }
                override fun onPartialResults(results: Bundle?) {
                    if (recognizer === service) result(results)?.let { draft = it }
                }
                override fun onResults(results: Bundle?) {
                    if (recognizer !== service) return
                    val text = result(results) ?: draft
                    finish(if (text == null) R.string.story_voice_failed else null)
                    draft = text
                }
                override fun onError(error: Int) {
                    if (recognizer !== service) return
                    finish(when (error) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> R.string.story_voice_denied
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> R.string.story_voice_unavailable
                        else -> R.string.story_voice_failed
                    })
                }
            })
            listening = true
            message = R.string.story_voice_listening
            service.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            })
        } catch (_: SecurityException) {
            finish(R.string.story_voice_denied)
        } catch (_: IllegalStateException) {
            finish(R.string.story_voice_unavailable)
        }
    }

    fun stop() {
        val service = recognizer ?: return
        pending()
        service.stopListening()
    }

    fun cancel() {
        val service = recognizer
        recognizer = null
        service?.cancel()
        service?.destroy()
        listening = false
        processing = false
        message = null
        draft = null
    }

    fun deny() { message = R.string.story_voice_denied }
    fun clearDraft() { draft = null }

    private fun pending() {
        listening = false
        processing = true
        message = R.string.story_voice_processing
    }

    private fun finish(error: Int?) {
        val service = recognizer
        recognizer = null
        service?.destroy()
        listening = false
        processing = false
        message = error
    }

    private fun result(bundle: Bundle?): String? = bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
        ?.firstOrNull()?.trim()?.takeIf(String::isNotBlank)
}