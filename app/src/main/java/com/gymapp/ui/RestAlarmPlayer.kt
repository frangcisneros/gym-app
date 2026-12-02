package com.gymapp.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Reproduce un aviso sonoro breve interrumpiendo/atenuando la música cuando termina el descanso. */
object RestAlarmPlayer {

    fun playRestFinished(context: Context) {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.Main).launch {
            val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return@launch
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attrs)
                .setOnAudioFocusChangeListener { }
                .build()

            val granted = audioManager.requestAudioFocus(focusRequest)
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            var player: MediaPlayer? = null
            try {
                if (uri != null) {
                    player = MediaPlayer().apply {
                        setAudioAttributes(attrs)
                        setDataSource(appContext, uri)
                        isLooping = false
                        prepare()
                        start()
                    }
                    delay(2000L)
                }
            } catch (_: Exception) {
                // Ignorar si el dispositivo bloquea audio en segundo plano
            } finally {
                runCatching {
                    player?.stop()
                    player?.release()
                }
                if (granted == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                    audioManager.abandonAudioFocusRequest(focusRequest)
                }
            }
        }
    }
}
