package org.agroleaf.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.util.Log
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import org.agroleaf.app.R
import org.agroleaf.app.core.contracts.Tier

/**
 * Plays the bundled offline Bangla clips (res/raw, no network).
 *
 * - One clip at a time: a new play() (second tap) stops the previous clip first.
 * - Stops on ON_STOP (screen leaves) and releases everything on ON_DESTROY.
 * - Requests transient audio focus and stops when focus is lost (e.g. a phone call).
 * - Never throws for a missing/broken clip: play() returns false and the UI keeps
 *   the on-screen text as the fallback.
 *
 * Clip provenance: synthetic speech generated offline with Microsoft Edge neural TTS
 * (voice bn-BD-NabanitaNeural) via edge-tts, copied byte-identical from the AgroLeaf web
 * app (web/public/audio). No recordings of real people.
 *
 * Main-thread use only.
 */
class AudioPlayer(context: Context, lifecycleOwner: LifecycleOwner) : AutoCloseable {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager?
    private val lifecycle = lifecycleOwner.lifecycle
    private var player: MediaPlayer? = null
    private var closed = false

    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            stop()
        }
    }

    private val focusRequest: AudioFocusRequest? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(audioAttributes)
                .setOnAudioFocusChangeListener(focusListener)
                .build()
        } else {
            null
        }

    private val lifecycleObserver = LifecycleEventObserver { _, event ->
        when (event) {
            Lifecycle.Event.ON_STOP -> stop()
            Lifecycle.Event.ON_DESTROY -> close()
            else -> Unit
        }
    }

    init {
        lifecycle.addObserver(lifecycleObserver)
    }

    val isPlaying: Boolean get() = player != null

    /** Returns true if the clip started; false if it is unknown, missing or failed to start. */
    fun play(tier: Tier, classId: String): Boolean {
        if (closed) return false
        stop()
        val clipName = runCatching { ClipMapper.clipName(tier, classId) }.getOrElse {
            Log.w(TAG, "No clip for $tier/$classId", it)
            return false
        }
        val resourceId = resourceIdFor(clipName) ?: run {
            Log.w(TAG, "No raw audio resource registered for '$clipName'")
            return false
        }
        val newPlayer = MediaPlayer.create(
            appContext,
            resourceId,
            audioAttributes,
            AudioManager.AUDIO_SESSION_ID_GENERATE,
        ) ?: run {
            Log.w(TAG, "Unable to create audio player for '$clipName'")
            return false
        }
        newPlayer.setOnCompletionListener { finished -> releaseIfCurrent(finished) }
        newPlayer.setOnErrorListener { failed, what, extra ->
            Log.w(TAG, "Playback error $what/$extra for '$clipName'")
            releaseIfCurrent(failed)
            true
        }
        player = newPlayer
        requestFocus()
        return try {
            newPlayer.start()
            true
        } catch (error: IllegalStateException) {
            Log.w(TAG, "Unable to start '$clipName'", error)
            stop()
            false
        }
    }

    fun stop() {
        val activePlayer = player ?: return
        player = null
        try {
            if (activePlayer.isPlaying) {
                activePlayer.stop()
            }
        } catch (error: IllegalStateException) {
            Log.w(TAG, "Stop failed", error)
        } finally {
            activePlayer.release()
            abandonFocus()
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        try {
            stop()
        } finally {
            lifecycle.removeObserver(lifecycleObserver)
        }
    }

    private fun releaseIfCurrent(mediaPlayer: MediaPlayer) {
        if (player === mediaPlayer) {
            stop()
        } else {
            mediaPlayer.release()
        }
    }

    private fun requestFocus() {
        val manager = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { manager.requestAudioFocus(it) }
        } else {
            @Suppress("DEPRECATION")
            manager.requestAudioFocus(
                focusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
            )
        }
    }

    private fun abandonFocus() {
        val manager = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { manager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            manager.abandonAudioFocus(focusListener)
        }
    }

    private fun resourceIdFor(clipName: String): Int? = when (clipName) {
        "high_blast" -> R.raw.high_blast
        "high_brown_spot" -> R.raw.high_brown_spot
        "high_healthy" -> R.raw.high_healthy
        "high_leaf_smut" -> R.raw.high_leaf_smut
        "high_sheath_blight" -> R.raw.high_sheath_blight
        "high_tungro" -> R.raw.high_tungro
        "medium_blast" -> R.raw.medium_blast
        "medium_brown_spot" -> R.raw.medium_brown_spot
        "medium_healthy" -> R.raw.medium_healthy
        "medium_leaf_smut" -> R.raw.medium_leaf_smut
        "medium_pair" -> R.raw.medium_pair
        "medium_sheath_blight" -> R.raw.medium_sheath_blight
        "medium_tungro" -> R.raw.medium_tungro
        "low" -> R.raw.low
        "not_rice" -> R.raw.not_rice
        else -> null
    }

    private companion object {
        const val TAG = "AgroLeafAudio"
    }
}
