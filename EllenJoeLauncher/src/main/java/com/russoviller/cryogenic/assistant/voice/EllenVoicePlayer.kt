package com.russoviller.cryogenic.assistant.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.russoviller.cryogenic.utils.logging.Logger
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random

/**
 * Default Ellen Joe voice engine:
 * - Plays authentic Ellen Joe Ogg Vorbis voice clips bundled in assets/companion/ellen_voice/
 *   for greetings (obtain_*), taps/pokes (select_*), and confirmations (confirm_*).
 * - Speaks dynamic Vietnamese responses using Android TextToSpeech configured for vi-VN
 *   with a slightly cool, relaxed anime-girl pitch and natural pace.
 */
class EllenVoicePlayer(
    private val context: Context,
    private val onSpeaking: (Boolean) -> Unit
) {
    private val tag = "EllenVoicePlayer"
    private val selectClips = listOf("companion/ellen_voice/select_01.ogg", "companion/ellen_voice/select_02.ogg")
    private val confirmClips = listOf("companion/ellen_voice/confirm_01.ogg", "companion/ellen_voice/confirm_02.ogg")
    private val obtainClips = listOf(
        "companion/ellen_voice/obtain_01.ogg",
        "companion/ellen_voice/obtain_02.ogg",
        "companion/ellen_voice/obtain_03.ogg"
    )
    private var lastObtain = -1
    private var lastSelect = -1
    private var lastConfirm = -1

    @Volatile private var player: MediaPlayer? = null
    @Volatile private var tts: TextToSpeech? = null
    @Volatile private var ttsReady = false
    @Volatile private var ttsViAvailable = false
    @Volatile private var released = false
    private val playToken = AtomicInteger(0)

    private fun ensureTts() {
        if (tts != null || released) return
        runCatching {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status != TextToSpeech.SUCCESS || released) return@TextToSpeech
                val engine = tts ?: return@TextToSpeech
                val vi = Locale("vi", "VN")
                val res = engine.setLanguage(vi)
                ttsViAvailable = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
                if (!ttsViAvailable) {
                    // Fallback to generic "vi" or device default so it still tries gracefully.
                    val vi2 = Locale("vi")
                    val res2 = engine.setLanguage(vi2)
                    ttsViAvailable = res2 != TextToSpeech.LANG_MISSING_DATA && res2 != TextToSpeech.LANG_NOT_SUPPORTED
                }
                engine.setPitch(1.10f)
                engine.setSpeechRate(0.98f)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) { onSpeaking(true) }
                    override fun onDone(utteranceId: String?) { onSpeaking(false) }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { onSpeaking(false) }
                    override fun onError(utteranceId: String?, errorCode: Int) { onSpeaking(false) }
                })
                ttsReady = true
                Logger.info(tag, "Android TTS ready (vi=$ttsViAvailable)")
            }
        }.onFailure { Logger.warning(tag, "Android TTS unavailable", it) }
    }

    fun warmup() { ensureTts() }

    private fun pickNext(list: List<String>, last: Int): Int {
        if (list.size <= 1) return 0
        var i = Random.nextInt(list.size)
        if (i == last) i = (i + 1) % list.size
        return i
    }

    fun playGreeting() {
        val i = pickNext(obtainClips, lastObtain)
        lastObtain = i
        playAsset(obtainClips[i])
    }

    fun playSelect() {
        val i = pickNext(selectClips, lastSelect)
        lastSelect = i
        playAsset(selectClips[i])
    }

    fun playConfirm() {
        val i = pickNext(confirmClips, lastConfirm)
        lastConfirm = i
        playAsset(confirmClips[i])
    }

    private fun playAsset(assetPath: String) {
        if (released) return
        stop()
        val token = playToken.incrementAndGet()
        runCatching {
            val afd = context.assets.openFd(assetPath)
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                setOnPreparedListener { m ->
                    if (playToken.get() != token || released) {
                        runCatching { m.release() }
                        return@setOnPreparedListener
                    }
                    onSpeaking(true)
                    m.start()
                }
                setOnCompletionListener { m ->
                    if (playToken.get() == token) onSpeaking(false)
                    runCatching { m.release() }
                    if (player === m) player = null
                }
                setOnErrorListener { m, _, _ ->
                    if (playToken.get() == token) onSpeaking(false)
                    runCatching { m.release() }
                    if (player === m) player = null
                    true
                }
                prepareAsync()
            }
            player = mp
        }.onFailure {
            Logger.warning(tag, "Failed to play $assetPath", it)
            if (playToken.get() == token) onSpeaking(false)
        }
    }

    fun speakVietnamese(text: String): Boolean {
        val clean = text.trim()
        if (clean.isEmpty() || released) return false
        ensureTts()
        val engine = tts ?: return false
        if (!ttsReady) return false
        stopClip()
        return runCatching {
            val id = UUID.randomUUID().toString()
            engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, id) == TextToSpeech.SUCCESS
        }.onFailure { Logger.warning(tag, "TTS speak failed", it) }.getOrDefault(false)
    }

    private fun stopClip() {
        playToken.incrementAndGet()
        player?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        player = null
    }

    fun stop() {
        stopClip()
        runCatching { tts?.stop() }
        onSpeaking(false)
    }

    fun release() {
        released = true
        stop()
        runCatching { tts?.shutdown() }
        tts = null
        ttsReady = false
    }
}
