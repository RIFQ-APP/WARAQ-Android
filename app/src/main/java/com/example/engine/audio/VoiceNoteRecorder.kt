package com.example.engine.audio

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import java.io.File
import java.util.UUID

class VoiceNoteRecorder(private val context: Context, private val audioDir: File) {

    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var startTimeMs: Long = 0L
    private var player: MediaPlayer? = null

    fun startRecording(): Result<File> = runCatching {
        stopPlayback()
        val outFile = File(audioDir, "voice_${UUID.randomUUID()}.m4a")
        val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        rec.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioEncodingBitRate(96000)
            setAudioSamplingRate(44100)
            setOutputFile(outFile.absolutePath)
            prepare()
            start()
        }
        recorder = rec
        currentFile = outFile
        startTimeMs = System.currentTimeMillis()
        outFile
    }

    fun stopRecording(): Pair<File?, Long> {
        val duration = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(0L)
        runCatching {
            recorder?.stop()
        }
        runCatching {
            recorder?.release()
        }
        recorder = null
        val file = currentFile
        currentFile = null
        return file to duration
    }

    fun playAudio(filePath: String, onCompleted: () -> Unit) {
        stopPlayback()
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(filePath)
                setOnCompletionListener {
                    stopPlayback()
                    onCompleted()
                }
                prepare()
                start()
            }
            player = mp
        }.onFailure {
            onCompleted()
        }
    }

    fun stopPlayback() {
        runCatching {
            player?.stop()
        }
        runCatching {
            player?.release()
        }
        player = null
    }

    fun release() {
        stopRecording()
        stopPlayback()
    }
}
