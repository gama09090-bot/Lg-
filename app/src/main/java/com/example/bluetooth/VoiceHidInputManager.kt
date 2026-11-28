package com.example.bluetooth

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.model.VoiceCaptureUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

/**
 * Captures real microphone speech via Android's native SpeechRecognizer with
 * strict preference for on-device offline speech recognition (API 31+ on-device API
 * with EXTRA_PREFER_OFFLINE fallback) and delivers recognized text for USB HID Keyboard reports.
 */
class VoiceHidInputManager(
    private val context: Context,
    private val onFinalTranscript: (String) -> Unit
) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var speechRecognizer: SpeechRecognizer? = null

    private val _state = MutableStateFlow(inspectAvailability())
    val state: StateFlow<VoiceCaptureUiState> = _state.asStateFlow()

    fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun refreshAvailability() {
        val checked = inspectAvailability()
        _state.update { current ->
            current.copy(
                hasMicrophoneHardware = checked.hasMicrophoneHardware,
                hasRecordAudioPermission = checked.hasRecordAudioPermission,
                isOnDeviceRecognizerAvailable = checked.isOnDeviceRecognizerAvailable,
                isRecognizerAvailable = checked.isRecognizerAvailable
            )
        }
    }

    fun startListening() {
        mainHandler.post {
            refreshAvailability()
            val snapshot = _state.value

            if (!snapshot.hasMicrophoneHardware) {
                _state.update {
                    it.copy(
                        isListening = false,
                        lastError = "No microphone hardware detected on this Android device."
                    )
                }
                return@post
            }

            if (!snapshot.hasRecordAudioPermission) {
                _state.update {
                    it.copy(
                        isListening = false,
                        lastError = "Microphone permission (RECORD_AUDIO) is required for Voice Command."
                    )
                }
                return@post
            }

            if (!snapshot.isOnDeviceRecognizerAvailable && !snapshot.isRecognizerAvailable) {
                _state.update {
                    it.copy(
                        isListening = false,
                        lastError = "No on-device or system SpeechRecognizer service is installed on this phone."
                    )
                }
                return@post
            }

            try {
                destroyRecognizerLocked()

                val useOnDevice = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext)

                val recognizer = if (useOnDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
                } else {
                    SpeechRecognizer.createSpeechRecognizer(appContext)
                }

                recognizer.setRecognitionListener(createListener())
                speechRecognizer = recognizer

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.US.toLanguageTag())
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                    // Request offline recognition to honor the offline Bluetooth-only architecture
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                }

                _state.update {
                    it.copy(
                        isListening = true,
                        usingOnDeviceEngine = useOnDevice,
                        partialTranscript = "",
                        rmsDb = 0f,
                        lastError = null
                    )
                }

                recognizer.startListening(intent)
            } catch (e: SecurityException) {
                Log.e(TAG, "SecurityException starting SpeechRecognizer", e)
                _state.update {
                    it.copy(
                        isListening = false,
                        lastError = "Microphone permission was denied by the OS."
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start SpeechRecognizer", e)
                _state.update {
                    it.copy(
                        isListening = false,
                        lastError = "Unable to start speech capture: ${e.message ?: "Unknown error"}"
                    )
                }
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            try {
                speechRecognizer?.stopListening()
            } catch (e: Exception) {
                Log.w(TAG, "Error stopping SpeechRecognizer", e)
            }
            _state.update { it.copy(isListening = false, rmsDb = 0f) }
        }
    }

    fun cancelListening() {
        mainHandler.post {
            try {
                speechRecognizer?.cancel()
            } catch (e: Exception) {
                Log.w(TAG, "Error cancelling SpeechRecognizer", e)
            }
            _state.update { it.copy(isListening = false, rmsDb = 0f, partialTranscript = "") }
        }
    }

    fun destroy() {
        mainHandler.post {
            destroyRecognizerLocked()
            _state.update { it.copy(isListening = false, rmsDb = 0f) }
        }
    }

    private fun destroyRecognizerLocked() {
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (e: Exception) {
            Log.w(TAG, "Error destroying SpeechRecognizer", e)
        } finally {
            speechRecognizer = null
        }
    }

    private fun inspectAvailability(): VoiceCaptureUiState {
        val hasMic = appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)
        val hasPerm = hasRecordAudioPermission()
        val onDevice = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            try {
                SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext)
            } catch (_: Exception) {
                false
            }
        val standard = try {
            SpeechRecognizer.isRecognitionAvailable(appContext)
        } catch (_: Exception) {
            false
        }

        return VoiceCaptureUiState(
            hasMicrophoneHardware = hasMic,
            hasRecordAudioPermission = hasPerm,
            isOnDeviceRecognizerAvailable = onDevice,
            isRecognizerAvailable = standard
        )
    }

    private fun createListener(): RecognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _state.update { it.copy(isListening = true, lastError = null) }
        }

        override fun onBeginningOfSpeech() {
            _state.update { it.copy(isListening = true) }
        }

        override fun onRmsChanged(rmsdB: Float) {
            _state.update { it.copy(rmsDb = rmsdB.coerceIn(0f, 12f)) }
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            _state.update { it.copy(isListening = false, rmsDb = 0f) }
        }

        override fun onError(error: Int) {
            val message = mapSpeechError(error)
            Log.w(TAG, "SpeechRecognizer error=$error: $message")
            _state.update {
                it.copy(
                    isListening = false,
                    rmsDb = 0f,
                    partialTranscript = "",
                    lastError = message
                )
            }
        }

        override fun onResults(results: Bundle?) {
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val transcript = matches?.firstOrNull()?.trim().orEmpty()
            _state.update {
                it.copy(
                    isListening = false,
                    rmsDb = 0f,
                    partialTranscript = "",
                    lastTranscript = transcript.ifEmpty { it.lastTranscript },
                    lastError = if (transcript.isEmpty()) "No speech recognized. Try speaking closer to the microphone." else null
                )
            }
            if (transcript.isNotEmpty()) {
                onFinalTranscript(transcript)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (partial.isNotEmpty()) {
                _state.update { it.copy(partialTranscript = partial) }
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun mapSpeechError(errorCode: Int): String = when (errorCode) {
        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error on microphone."
        SpeechRecognizer.ERROR_CLIENT -> "Voice capture stopped."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission (RECORD_AUDIO) is required."
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "Offline speech pack unavailable on this phone. Install an offline English voice pack in Android Settings → System → Languages → Speech."
        SpeechRecognizer.ERROR_NO_MATCH -> "Could not recognize speech. Speak clearly and try again."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Wait a moment and retry."
        SpeechRecognizer.ERROR_SERVER -> "Speech recognizer service rejected request. Ensure an offline speech pack is installed."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected before timeout."
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
            "Offline speech language pack is not installed on this device."
        else -> "Speech recognition error (code $errorCode)."
    }

    companion object {
        private const val TAG = "VoiceHidInputManager"
    }
}
