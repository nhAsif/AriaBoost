package com.ariaboost.app.component.system

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import com.ariaboost.app.component.settings.AppSettings

enum class DownloadFeedbackEvent {
    ADDED,
    STARTED,
    ERROR,
    COMPLETE,
    ALL_COMPLETE,
}

object AlertFeedbackHelper {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activePlayer: MediaPlayer? = null

    fun trigger(
        context: Context,
        event: DownloadFeedbackEvent,
        settings: AppSettings,
        toastMessage: String? = null,
    ) {
        val appContext = context.applicationContext
        if (settings.soundEnabled) {
            val uriString = when (event) {
                DownloadFeedbackEvent.STARTED -> settings.soundRingtoneStart
                DownloadFeedbackEvent.ERROR -> settings.soundRingtoneError
                DownloadFeedbackEvent.COMPLETE -> settings.soundRingtoneComplete
                DownloadFeedbackEvent.ALL_COMPLETE -> settings.soundRingtoneCompleteAll
                DownloadFeedbackEvent.ADDED -> ""
            }
            if (uriString.isNotBlank()) {
                playRingtone(appContext, uriString)
            }
        }

        if (settings.vibrationEnabled) {
            val durationMs = when (event) {
                DownloadFeedbackEvent.STARTED -> settings.vibrateStartMs
                DownloadFeedbackEvent.ERROR -> settings.vibrateErrorMs
                DownloadFeedbackEvent.COMPLETE -> settings.vibrateCompleteMs
                DownloadFeedbackEvent.ALL_COMPLETE -> settings.vibrateCompleteAllMs
                DownloadFeedbackEvent.ADDED -> 0
            }
            if (durationMs > 0) {
                vibrate(appContext, durationMs.toLong())
            }
        }

        if (!toastMessage.isNullOrBlank() && shouldShowToast(event, settings)) {
            mainHandler.post {
                Toast.makeText(appContext, toastMessage, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun shouldShowToast(event: DownloadFeedbackEvent, settings: AppSettings): Boolean = when (event) {
        DownloadFeedbackEvent.ADDED,
        DownloadFeedbackEvent.STARTED,
        -> !settings.disableToastDownloadAddedStarted
        DownloadFeedbackEvent.ERROR -> settings.showToastOnError
        DownloadFeedbackEvent.COMPLETE,
        DownloadFeedbackEvent.ALL_COMPLETE,
        -> settings.showToastOnComplete
    }

    fun playRingtone(context: Context, uriString: String) {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return
        val audioManager = context.getSystemService(AudioManager::class.java) ?: return
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attrs)
            .setAcceptsDelayedFocusGain(false)
            .setOnAudioFocusChangeListener { }
            .build()

        runCatching {
            activePlayer?.release()
            activePlayer = null
            if (audioManager.requestAudioFocus(focusRequest) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                return
            }
            val player = MediaPlayer().apply {
                setAudioAttributes(attrs)
                setDataSource(context, uri)
                setOnCompletionListener { mp ->
                    runCatching { mp.release() }
                    if (activePlayer === mp) activePlayer = null
                    audioManager.abandonAudioFocusRequest(focusRequest)
                }
                setOnErrorListener { mp, _, _ ->
                    runCatching { mp.release() }
                    if (activePlayer === mp) activePlayer = null
                    audioManager.abandonAudioFocusRequest(focusRequest)
                    true
                }
                prepareAsync()
                setOnPreparedListener { it.start() }
            }
            activePlayer = player
        }
    }

    fun vibrate(context: Context, durationMs: Long) {
        val clamped = durationMs.coerceIn(1L, 1000L)
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }
        if (vibrator == null || !vibrator.hasVibrator()) return
        runCatching {
            vibrator.vibrate(
                VibrationEffect.createOneShot(clamped, VibrationEffect.DEFAULT_AMPLITUDE),
            )
        }
    }
}
