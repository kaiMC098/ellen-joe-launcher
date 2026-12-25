package com.russoviller.cryogenic.game.launch

import android.app.ActivityManager
import android.content.Context
import android.os.Process
import com.russoviller.cryogenic.bridge.LoggerBridge
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Lê os jars do jogo de uma vez, em ordem, antes de o Java pedir.
 *
 * O Java abre os jars aos pedacinhos e fora de ordem, o pior caso para o armazenamento dos celulares simples (cada leitura espera a
 * anterior). Lidos inteiros por fora, eles já estão na memória do sistema quando a classe é procurada. É memória que o Android
 * devolve sozinho se precisar, e mesmo assim só uma parte da que está livre é usada.
 */
internal object FileWarmUp {
    private const val MB = 1024L * 1024L
    private const val MOST = 384 * MB

    /** quantos bytes dá para adiantar com [free] livres (0 = melhor não) */
    fun budget(free: Long, low: Boolean): Long = if (low || free < 600 * MB) 0L else (free / 4).coerceAtMost(MOST)

    /** os que cabem em [budget], na ordem em que o jogo precisa deles; sem repetir */
    fun pick(files: List<File>, budget: Long): List<File> {
        var left = budget
        return files.distinctBy { it.path }.filter { f -> val n = f.length(); if (n in 1..left) { left -= n; true } else false }
    }

    fun start(context: Context, files: List<File>, stop: AtomicBoolean) {
        Thread({
            runCatching {
                Process.setThreadPriority(Process.THREAD_PRIORITY_LESS_FAVORABLE * 3)
                val m = ActivityManager.MemoryInfo().also { (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(it) }
                val list = pick(files, budget(m.availMem, m.lowMemory)); if (list.isEmpty()) return@runCatching
                val began = System.currentTimeMillis(); val buffer = ByteArray(512 * 1024); var total = 0L
                for (f in list) {
                    if (stop.get()) break
                    runCatching { f.inputStream().use { i -> while (!stop.get()) { val n = i.read(buffer); if (n < 0) break; total += n } } }
                }
                LoggerBridge.appendInfo("Warm up: ${list.size} file(s), ${total / MB} MB read ahead in ${System.currentTimeMillis() - began} ms")
            }
        }, "cryo-warmup").start()
    }
}
