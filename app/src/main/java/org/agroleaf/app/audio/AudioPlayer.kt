package org.agroleaf.app.audio

import android.content.Context
import android.media.MediaPlayer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import org.agroleaf.app.R
import org.agroleaf.app.core.contracts.Tier

class AudioPlayer(context: Context, lifecycleOwner: LifecycleOwner) : AutoCloseable {
    private val appContext = context.applicationContext
    private val lifecycle = lifecycleOwner.lifecycle
    private var player: MediaPlayer? = null
    private var closed = false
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

    fun play(tier: Tier, classId: String) {
        check(!closed) { "Audio player is closed" }
        val clipName = ClipMapper.clipName(tier, classId)
        val resourceId = resourceIdFor(clipName)

        stop()
        val newPlayer = MediaPlayer.create(appContext, resourceId)
            ?: throw IllegalStateException("Unable to create audio player for '$clipName'")
        player = newPlayer
        newPlayer.setOnCompletionListener { completedPlayer ->
            if (player === completedPlayer) {
                player = null
            }
            completedPlayer.release()
        }
        try {
            newPlayer.start()
        } catch (error: IllegalStateException) {
            player = null
            newPlayer.release()
            throw error
        }
    }

    fun stop() {
        val activePlayer = player ?: return
        player = null
        try {
            if (activePlayer.isPlaying) {
                activePlayer.stop()
            }
        } finally {
            activePlayer.release()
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

    private fun resourceIdFor(clipName: String): Int = when (clipName) {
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
        else -> error("No raw audio resource registered for '$clipName'")
    }
}
