package com.example.virtualhuman.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.virtualhuman.model.AcademyLanguage
import java.util.Locale
import java.util.UUID

interface VoiceCallbacks {
    fun onTtsStatusChanged(status: String)
    fun onTtsStart(utteranceId: String)
    fun onTtsWordRange(utteranceId: String, start: Int, end: Int)
    fun onTtsDone(utteranceId: String, interrupted: Boolean)
    fun onAsrStatusChanged(status: String)
    fun onAsrPartialResult(text: String)
    fun onAsrFinalResult(text: String)
    fun onAsrError(message: String)
}

class VoiceController(
    context: Context,
    private val callbacks: VoiceCallbacks,
) : TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var speechRecognizer: SpeechRecognizer? = null
    private var activeUtteranceId: String? = null

    init {
        tts = TextToSpeech(appContext, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isTtsReady = true
            callbacks.onTtsStatusChanged("Ready")
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    val id = utteranceId ?: return
                    mainHandler.post {
                        callbacks.onTtsStatusChanged("Speaking")
                        callbacks.onTtsStart(id)
                    }
                }

                override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                    val id = utteranceId ?: return
                    mainHandler.post {
                        callbacks.onTtsWordRange(id, start, end)
                    }
                }

                override fun onDone(utteranceId: String?) {
                    val id = utteranceId ?: return
                    mainHandler.post {
                        if (activeUtteranceId == id) activeUtteranceId = null
                        callbacks.onTtsStatusChanged("Ready")
                        callbacks.onTtsDone(id, interrupted = false)
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    val id = utteranceId ?: return
                    mainHandler.post {
                        if (activeUtteranceId == id) activeUtteranceId = null
                        callbacks.onTtsStatusChanged("Error")
                        callbacks.onTtsDone(id, interrupted = true)
                    }
                }

                override fun onStop(utteranceId: String?, interrupted: Boolean) {
                    val id = utteranceId ?: return
                    mainHandler.post {
                        if (activeUtteranceId == id) activeUtteranceId = null
                        callbacks.onTtsStatusChanged("Interrupted")
                        callbacks.onTtsDone(id, interrupted = true)
                    }
                }
            })
        } else {
            isTtsReady = false
            callbacks.onTtsStatusChanged("Unavailable")
        }
    }

    fun speak(
        text: String,
        language: AcademyLanguage,
        rate: Float,
        pitch: Float,
        volume: Float,
    ): String {
        val utteranceId = UUID.randomUUID().toString()
        activeUtteranceId = utteranceId
        if (!isTtsReady || text.isBlank()) {
            callbacks.onTtsStatusChanged("Simulated Subtitles")
            return utteranceId
        }
        val locale = Locale.forLanguageTag(language.code)
        val langRes = tts?.setLanguage(locale)
        if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts?.setLanguage(Locale.US)
            Log.w("VoiceController", "Locale ${language.code} unavailable on device TTS; falling back to en-US")
        }
        tts?.setSpeechRate(rate.coerceIn(0.6f, 1.5f))
        tts?.setPitch(pitch.coerceIn(0.75f, 1.35f))

        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0.1f, 1.0f))
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
        }
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        return utteranceId
    }

    fun stopSpeaking() {
        val prevId = activeUtteranceId
        activeUtteranceId = null
        tts?.stop()
        callbacks.onTtsStatusChanged("Stopped")
        if (prevId != null) {
            callbacks.onTtsDone(prevId, interrupted = true)
        }
    }

    fun startListening(language: AcademyLanguage) {
        // Barge-in rule: starting user speech stops avatar speaking immediately
        stopSpeaking()
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                callbacks.onAsrStatusChanged("Unavailable")
                callbacks.onAsrError("Speech recognition service is not installed on this device.")
                return@post
            }
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        callbacks.onAsrStatusChanged("Listening...")
                    }

                    override fun onBeginningOfSpeech() {
                        callbacks.onAsrStatusChanged("Capturing Voice...")
                    }

                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit

                    override fun onEndOfSpeech() {
                        callbacks.onAsrStatusChanged("Processing...")
                    }

                    override fun onError(error: Int) {
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH -> "Could not hear clear speech. Please try again."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                            SpeechRecognizer.ERROR_AUDIO -> "Audio recording issue."
                            else -> "Speech recognizer error ($error)."
                        }
                        callbacks.onAsrStatusChanged("Idle")
                        callbacks.onAsrError(msg)
                    }

                    override fun onResults(results: Bundle?) {
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val best = matches?.firstOrNull().orEmpty()
                        callbacks.onAsrStatusChanged("Idle")
                        if (best.isNotBlank()) {
                            callbacks.onAsrFinalResult(best)
                        } else {
                            callbacks.onAsrError("No transcript recognized.")
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                        if (!partial.isNullOrBlank()) {
                            callbacks.onAsrPartialResult(partial)
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.code)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            speechRecognizer?.startListening(intent)
        }
    }

    fun stopListening() {
        mainHandler.post {
            speechRecognizer?.stopListening()
            callbacks.onAsrStatusChanged("Idle")
        }
    }

    fun release() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        mainHandler.post {
            speechRecognizer?.destroy()
            speechRecognizer = null
        }
    }
}
