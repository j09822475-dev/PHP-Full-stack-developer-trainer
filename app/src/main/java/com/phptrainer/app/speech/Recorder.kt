package com.phptrainer.app.speech

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/** Records answers to app-private storage (AAC in .m4a) and plays them back. */
class Recorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var file: File? = null
    private var startedAt = 0L

    private val _recording = MutableStateFlow(false)
    val recording: StateFlow<Boolean> = _recording

    private val _playing = MutableStateFlow<String?>(null)
    /** Path of the file being played. */
    val playing: StateFlow<String?> = _playing

    val directory: File get() = File(context.filesDir, "recordings").apply { mkdirs() }

    /** Starts a new recording; returns false if the microphone could not be opened. */
    fun start(name: String): Boolean {
        stopPlayback()
        val target = File(directory, "$name.m4a")
        val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        return try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(64_000)
            r.setAudioSamplingRate(44_100)
            r.setOutputFile(target.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            file = target
            startedAt = SystemClock.elapsedRealtime()
            _recording.value = true
            true
        } catch (e: Exception) {
            r.release()
            target.delete()
            false
        }
    }

    /** Stops recording; returns the file and its duration, or null if nothing usable was recorded. */
    fun stop(): Pair<File, Long>? {
        val r = recorder ?: return null
        val duration = SystemClock.elapsedRealtime() - startedAt
        val ok = runCatching { r.stop() }.isSuccess
        r.release()
        recorder = null
        _recording.value = false
        val f = file
        file = null
        if (!ok || f == null || duration < 500) {
            f?.delete()
            return null
        }
        return f to duration
    }

    fun togglePlayback(path: String) {
        if (_playing.value == path) {
            stopPlayback()
            return
        }
        stopPlayback()
        val p = MediaPlayer()
        try {
            p.setDataSource(path)
            p.setOnCompletionListener { stopPlayback() }
            p.prepare()
            p.start()
            player = p
            _playing.value = path
        } catch (e: Exception) {
            p.release()
        }
    }

    fun stopPlayback() {
        player?.runCatching { stop() }
        player?.release()
        player = null
        _playing.value = null
    }

    fun release() {
        stop()
        stopPlayback()
    }
}
