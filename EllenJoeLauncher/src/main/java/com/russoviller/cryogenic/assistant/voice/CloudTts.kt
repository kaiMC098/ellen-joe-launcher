package com.russoviller.cryogenic.assistant.voice

import android.media.MediaCodec
import android.media.MediaDataSource
import android.media.MediaExtractor
import android.media.MediaFormat
import org.json.JSONObject
import com.russoviller.cryogenic.assistant.Lang
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import java.nio.ByteOrder

/**
 * Vozes realistas na nuvem (a chave é da própria pessoa e fica só no aparelho; nada vem embutido no app).
 * Cada frase vira um MP3 que é decodificado para PCM e toca no mesmo caminho da voz do aparelho
 * (assim a boca da Hyoka continua mexendo com o volume da voz).
 */
enum class CloudVoiceProvider(
    val label: String,
    /** Voz sugerida (vazio = a pessoa escolhe no site). */
    val defaultVoice: String,
    val defaultModel: String,
    val keyUrl: String
) {
    /** Fish Audio: a voz oficial da Hyoka (modelo ba6bc3c8...). Plano grátis de desenvolvedor: s3-pro-free. */
    FISH("Fish Audio", HYOKA_FISH_VOICE, "s3-pro-free", "https://fish.audio/app/api-keys/"),
    /** ElevenLabs: vozes muito naturais; "Elli" é jovem e fofa. Tem plano grátis. */
    ELEVENLABS("ElevenLabs", "MF3mGyEYCl7XYWbV9V6O", "eleven_multilingual_v2", "https://elevenlabs.io/app/settings/api-keys"),
    /** OpenAI: o modelo segue instruções de jeito de falar (doce, fofa). */
    OPENAI("OpenAI", "shimmer", "gpt-4o-mini-tts", "https://platform.openai.com/api-keys"),
    /** Pollinations: vozes ElevenLabs por uma chave grátis do pollinations.ai. */
    POLLINATIONS("Pollinations", "elli", "elevenlabs", "https://enter.pollinations.ai");
}

/** Voz oficial da Hyoka no Fish Audio. */
const val HYOKA_FISH_VOICE = "ba6bc3c80bc3400895f77f8f18b21a2c"

data class CloudVoiceConfig(val provider: CloudVoiceProvider, val key: String, val voice: String, val model: String) {
    val usable get() = key.isNotBlank()
}

object CloudTts {
    private const val AGENT = "EllenJoeLauncher (Android; EllenJoe)"

    /** Jeito de falar pedido à OpenAI. */
    private fun instructions(lang: Lang) = lang.of(
        "Fale em português do Brasil com voz de garota jovem de anime: doce, fofa, carinhosa e animada, com sorriso na voz, calma e natural.",
        "Speak with the voice of a young anime girl: sweet, cute, caring and cheerful, smiling while you talk, calm and natural.",
        "请用标准普通话，以年轻动漫少女的声音说话：甜美、可爱、温柔又开朗，带着微笑，语速从容自然。")

    /** Aceita o ID puro ou o link da voz no site (fish.audio/m/<id>). */
    fun voiceIdFrom(input: String): String {
        val t = input.trim()
        Regex("fish\\.audio/(?:[a-z-]+/)?m/([0-9a-fA-F]{32})").find(t)?.let { return it.groupValues[1] }
        Regex("/([0-9a-fA-F]{32})/?$").find(t)?.let { return it.groupValues[1] }
        return t
    }

    /** O serviço pediu calma (muitas frases ao mesmo tempo): dá para tentar de novo daqui a pouco. */
    class Busy : IOException(Lang.say("limite da voz atingido", "voice limit reached", "语音请求已达上限", "đã đạt giới hạn giọng nói"))

    /** Quando a conexão com o serviço foi usada pela última vez. */
    @Volatile private var usedAt = 0L

    /**
     * Uma conexão parada por um tempo pode ter caído sem avisar ninguém (a rede do celular faz isso): o pedido sai, a resposta nunca
     * chega e ela ficava muda esperando. As conexões guardadas são separadas por fábrica: com uma nova, o Android abre outra.
     */
    @Volatile private var sockets: SSLSocketFactory? = null
    private const val STALE_MS = 45_000L
    private fun HttpURLConnection.secure(fresh: Boolean) = apply {
        if (this !is HttpsURLConnection) return@apply
        if (fresh || sockets == null || System.currentTimeMillis() - usedAt > STALE_MS) sockets = SSLContext.getInstance("TLS").apply { init(null, null, null) }.socketFactory
        sslSocketFactory = sockets
    }

    private fun host(p: CloudVoiceProvider) = when (p) {
        CloudVoiceProvider.FISH -> "https://api.fish.audio/"
        CloudVoiceProvider.ELEVENLABS -> "https://api.elevenlabs.io/"
        CloudVoiceProvider.OPENAI -> "https://api.openai.com/"
        CloudVoiceProvider.POLLINATIONS -> "https://gen.pollinations.ai/"
    }

    /**
     * Deixa a conexão segura aberta antes da primeira frase. Com a internet cheia (uma live enviando vídeo) só esse aperto de mão
     * levava segundos, e era refeito a cada frase. Não manda a chave nem texto nenhum.
     */
    fun warm(cfg: CloudVoiceConfig) {
        if (System.currentTimeMillis() - usedAt < STALE_MS) return
        runCatching {
            val c = (URL(host(cfg.provider)).openConnection() as HttpURLConnection).secure(false)
            usedAt = System.currentTimeMillis()
            c.requestMethod = "HEAD"; c.connectTimeout = 8_000; c.readTimeout = 8_000
            c.setRequestProperty("User-Agent", AGENT)
            c.responseCode
            runCatching { (c.errorStream ?: c.inputStream)?.use { it.readBytes() } }
        }
    }

    /**
     * Baixa o áudio de uma frase, como o serviço mandou. Lança IOException com uma mensagem curta se falhar. A conexão fica
     * aberta para a próxima frase; [onOpen] entrega ela, para quem pediu poder cortar no meio. [fresh] = por uma conexão nova.
     */
    fun fetch(cfg: CloudVoiceConfig, text: String, lang: Lang, fresh: Boolean = false, onOpen: (HttpURLConnection) -> Unit = {}): ByteArray {
        val voice = voiceIdFrom(cfg.voice.ifBlank { cfg.provider.defaultVoice })
        val model = cfg.model.ifBlank { cfg.provider.defaultModel }
        val (url, headers, body) = when (cfg.provider) {
            CloudVoiceProvider.FISH -> Triple(
                "https://api.fish.audio/v1/tts",
                mapOf("Authorization" to "Bearer ${cfg.key.trim()}", "model" to model),
                JSONObject().put("text", text).put("format", "mp3").put("mp3_bitrate", 128).put("latency", "balanced")
                    .apply { if (voice.isNotBlank()) put("reference_id", voice) }
            )
            CloudVoiceProvider.ELEVENLABS -> Triple(
                "https://api.elevenlabs.io/v1/text-to-speech/$voice?output_format=mp3_44100_128",
                mapOf("xi-api-key" to cfg.key.trim()),
                JSONObject().put("text", text).put("model_id", model)
                    .put("voice_settings", JSONObject().put("stability", 0.45).put("similarity_boost", 0.8).put("style", 0.35).put("use_speaker_boost", true))
            )
            CloudVoiceProvider.OPENAI -> Triple(
                "https://api.openai.com/v1/audio/speech",
                mapOf("Authorization" to "Bearer ${cfg.key.trim()}"),
                JSONObject().put("model", model).put("input", text).put("voice", voice).put("response_format", "mp3")
                    .apply { if (model.contains("tts") && !model.startsWith("tts-1")) put("instructions", instructions(lang)) }
            )
            CloudVoiceProvider.POLLINATIONS -> Triple(
                "https://gen.pollinations.ai/v1/audio/speech",
                mapOf("Authorization" to "Bearer ${cfg.key.trim()}"),
                JSONObject().put("model", model).put("input", text).put("voice", voice)
            )
        }
        val c = (URL(url).openConnection() as HttpURLConnection).secure(fresh)
        onOpen(c)
        var clean = false
        try {
            c.requestMethod = "POST"
            c.connectTimeout = 10_000
            c.readTimeout = 25_000
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("Accept", "audio/mpeg")
            c.setRequestProperty("User-Agent", AGENT)
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = c.responseCode
            if (code !in 200..299) {
                clean = runCatching { c.errorStream?.use { it.readBytes() } }.isSuccess
                if (code == 429) throw Busy()
                throw IOException(when (code) {
                    401, 403 -> Lang.say("chave da voz recusada", "voice key refused", "语音密钥被拒绝", "khóa giọng nói bị từ chối")
                    402 -> Lang.say("créditos da voz acabaram", "voice credits ran out", "语音额度用完了", "hết hạn mức giọng nói")
                    else -> Lang.say("a voz na nuvem respondeu HTTP $code", "the cloud voice answered HTTP $code", "云端语音返回 HTTP $code", "giọng nói đám mây trả về HTTP $code")
                })
            }
            val bytes = c.inputStream.use { it.readBytes() }
            clean = true
            usedAt = System.currentTimeMillis()
            if (bytes.size < 256) throw IOException(Lang.say("a voz na nuvem não mandou áudio", "the cloud voice sent no audio", "云端语音没有返回音频", "dịch vụ giọng nói không trả về âm thanh"))
            return bytes
        } finally {
            //lida até o fim, a conexão volta para a reserva e serve a próxima frase
            if (!clean) c.disconnect()
        }
    }

    /** MP3 (ou outro formato que o Android abra) → PCM float mono. */
    fun decode(bytes: ByteArray): Pair<FloatArray, Int> {
        val ex = MediaExtractor()
        ex.setDataSource(object : MediaDataSource() {
            override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
                if (position >= bytes.size) return -1
                val n = minOf(size.toLong(), bytes.size - position).toInt()
                System.arraycopy(bytes, position.toInt(), buffer, offset, n)
                return n
            }
            override fun getSize(): Long = bytes.size.toLong()
            override fun close() {}
        })
        var codec: MediaCodec? = null
        try {
            val track = (0 until ex.trackCount).firstOrNull { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true }
                ?: throw IOException(Lang.say("áudio da nuvem sem faixa de som", "cloud audio has no sound track", "云端音频里没有声音", "âm thanh đám mây không có kênh tiếng"))
            ex.selectTrack(track)
            val fmt = ex.getTrackFormat(track)
            var rate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val dec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
            codec = dec
            dec.configure(fmt, null, null, 0)
            dec.start()
            val out = FloatList()
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            while (!outputDone) {
                if (!inputDone) {
                    val i = dec.dequeueInputBuffer(10_000)
                    if (i >= 0) {
                        val buf = dec.getInputBuffer(i)!!
                        val n = ex.readSampleData(buf, 0)
                        if (n < 0) { dec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inputDone = true }
                        else { dec.queueInputBuffer(i, 0, n, ex.sampleTime, 0); ex.advance() }
                    }
                }
                val o = dec.dequeueOutputBuffer(info, 10_000)
                when {
                    o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val of = dec.outputFormat
                        rate = of.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channels = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                    o >= 0 -> {
                        val buf = dec.getOutputBuffer(o)!!
                        buf.position(info.offset); buf.limit(info.offset + info.size)
                        val sb = buf.order(ByteOrder.nativeOrder()).asShortBuffer()
                        val frames = sb.remaining() / channels.coerceAtLeast(1)
                        for (f in 0 until frames) {
                            var acc = 0f
                            for (ch in 0 until channels) acc += sb.get() / 32768f
                            out.add(acc / channels)
                        }
                        dec.releaseOutputBuffer(o, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                    }
                }
            }
            return out.toArray() to rate
        } finally {
            runCatching { codec?.stop() }; runCatching { codec?.release() }
            ex.release()
        }
    }

    private class FloatList {
        private var a = FloatArray(1 shl 16)
        private var n = 0
        fun add(v: Float) { if (n == a.size) a = a.copyOf(n * 2); a[n++] = v }
        fun toArray() = a.copyOf(n)
    }
}
