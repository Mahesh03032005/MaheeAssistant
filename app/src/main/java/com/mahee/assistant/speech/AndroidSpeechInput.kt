package com.mahee.assistant.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

/**
 * SpeechInput implemented with Android's built-in SpeechRecognizer
 * (provided by the Google app on the phone).
 *
 * Note: SpeechRecognizer must be used from the main (UI) thread.
 */
class AndroidSpeechInput(private val context: Context) : SpeechInput {

    // Created the first time we listen, then reused.
    private var recognizer: SpeechRecognizer? = null

    override fun startListening(listener: SpeechInput.Listener) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            listener.onError("Speech recognition is not available on this device.")
            return
        }

        val speech = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context)
            .also { recognizer = it }

        speech.setRecognitionListener(object : RecognitionListener {
            override fun onPartialResults(partialResults: Bundle?) {
                bestText(partialResults)?.let { listener.onPartialText(it) }
            }

            override fun onResults(results: Bundle?) {
                val text = bestText(results)
                if (text.isNullOrBlank()) {
                    listener.onError("I didn't catch that. Please try again.")
                } else {
                    listener.onResult(text)
                }
            }

            override fun onError(error: Int) {
                listener.onError(errorMessage(error))
            }

            // We don't need these yet, but the interface requires them.
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        speech.startListening(intent)
    }

    override fun stopListening() {
        recognizer?.cancel()
    }

    override fun destroy() {
        recognizer?.destroy()
        recognizer = null
    }

    /** The recognizer returns a list of guesses; the first one is the best. */
    private fun bestText(bundle: Bundle?): String? =
        bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()

    /** Turn Android's error numbers into messages a person understands. */
    private fun errorMessage(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_NO_MATCH,
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "I didn't hear anything. Please try again."
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "No internet connection. Please check and try again."
        SpeechRecognizer.ERROR_AUDIO -> "Microphone problem. Please try again."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is needed so I can hear you."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Still busy. Please wait a moment and try again."
        else -> "Something went wrong (error $error). Please try again."
    }
}
