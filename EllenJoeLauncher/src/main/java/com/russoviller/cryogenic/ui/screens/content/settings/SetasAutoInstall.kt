package com.russoviller.cryogenic.ui.screens.content.settings

import android.app.DownloadManager
import android.content.Context
import android.os.ParcelFileDescriptor
import androidx.compose.runtime.mutableStateMapOf
import com.russoviller.cryogenic.bridge.CursorShape
import com.russoviller.cryogenic.setting.AllSettings
import com.russoviller.cryogenic.setting.unit.ParcelableSettingUnit
import com.russoviller.cryogenic.ui.control.mouse.CursorHotspot
import com.russoviller.cryogenic.ui.control.mouse.arrowPointerFile
import com.russoviller.cryogenic.ui.control.mouse.crossHairPointerFile
import com.russoviller.cryogenic.ui.control.mouse.iBeamPointerFile
import com.russoviller.cryogenic.ui.control.mouse.linkPointerFile
import com.russoviller.cryogenic.ui.control.mouse.notAllowedPointerFile
import com.russoviller.cryogenic.ui.control.mouse.resizeAllPointerFile
import com.russoviller.cryogenic.ui.control.mouse.resizeEWPointerFile
import com.russoviller.cryogenic.ui.control.mouse.resizeNSPointerFile
import com.russoviller.cryogenic.utils.logging.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** O arquivo e a ponta (hotspot) de cada tipo de setinha. */
internal class PointerSlot(val shape: CursorShape, val file: File, val hotspot: ParcelableSettingUnit<CursorHotspot>)

internal val pointerSlots: List<PointerSlot>
    get() = listOf(
        PointerSlot(CursorShape.Arrow, arrowPointerFile, AllSettings.arrowMouseHotspot),
        PointerSlot(CursorShape.Hand, linkPointerFile, AllSettings.linkMouseHotspot),
        PointerSlot(CursorShape.IBeam, iBeamPointerFile, AllSettings.iBeamMouseHotspot),
        PointerSlot(CursorShape.CrossHair, crossHairPointerFile, AllSettings.crossHairMouseHotspot),
        PointerSlot(CursorShape.ResizeNS, resizeNSPointerFile, AllSettings.resizeNSMouseHotspot),
        PointerSlot(CursorShape.ResizeEW, resizeEWPointerFile, AllSettings.resizeEWMouseHotspot),
        PointerSlot(CursorShape.ResizeAll, resizeAllPointerFile, AllSettings.resizeAllMouseHotspot),
        PointerSlot(CursorShape.NotAllowed, notAllowedPointerFile, AllSettings.notAllowedMouseHotspot)
    )

/**
 * Pack de setas baixado pelo site do RussoViller dentro do Launcher: assim que o download termina, as setas entram no mouse
 * virtual, sem precisar importar o .zip. Continua mesmo que a pessoa saia da tela do site.
 */
object SetasAutoInstall {
    private const val TAG = "SetasAutoInstall"
    private const val REPO = "/setinhas-animadas/"
    private const val WAIT_LIMIT_MS = 30 * 60_000L

    class Result(val applied: Int, val entries: List<SetasEntry>, val recognized: Map<CursorShape, SetasEntry>)

    /** o que aconteceu com cada download de pack (pelo id do download) */
    val results = mutableStateMapOf<Long, Result>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** [link] = o endereço tocado no site, antes dos desvios do GitHub; [section] = a seção aberta no site */
    fun isPack(fileName: String, url: String, link: String?, section: String): Boolean =
        fileName.endsWith(".zip", ignoreCase = true) &&
            (section == "setas" || listOfNotNull(link, url).any { it.contains(REPO, ignoreCase = true) })

    fun watch(context: Context, id: Long) {
        val app = context.applicationContext
        scope.launch {
            val manager = app.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            if (!finished(manager, id)) return@launch
            runCatching {
                val entries = ParcelFileDescriptor.AutoCloseInputStream(manager.openDownloadedFile(id)).use { readSetasZip(it) }
                val recognized = classifySetas(entries)
                Result(install(recognized), entries, recognized)
            }.onSuccess { result ->
                Logger.info(TAG, "Cursor pack: ${result.entries.size} images, ${result.applied} applied")
                withContext(Dispatchers.Main) { results[id] = result }
            }.onFailure { Logger.warning(TAG, "Cursor pack could not be applied", it) }
        }
    }

    /** A pessoa conferiu o pack e trocou alguma seta. */
    fun reinstall(map: Map<CursorShape, SetasEntry>) { scope.launch { install(map) } }

    /** Põe cada seta no seu tipo e guarda todas na lista de salvas. */
    private fun install(map: Map<CursorShape, SetasEntry>): Int {
        val slots = pointerSlots
        //a seta que estava em uso continua na lista de salvas, com a ponta dela
        slots.filter { it.shape in map.keys }.forEach { CursorLibrary.saveCurrent(it.shape, it.file, it.hotspot.getValue()) }
        val count = applySetas(map, slots.map { SetasTarget(it.shape, "", it.file) })
        slots.filter { it.shape in map.keys }.forEach { CursorLibrary.saveCurrent(it.shape, it.file, it.hotspot.getValue()) }
        CursorLibrary.changed()
        return count
    }

    private suspend fun finished(manager: DownloadManager, id: Long): Boolean {
        var waited = 0L
        while (waited < WAIT_LIMIT_MS) {
            val status = manager.query(DownloadManager.Query().setFilterById(id))?.use { c ->
                if (c.moveToFirst()) c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) else null
            } ?: return false
            if (status == DownloadManager.STATUS_SUCCESSFUL) return true
            if (status == DownloadManager.STATUS_FAILED) return false
            delay(400); waited += 400
        }
        return false
    }
}
