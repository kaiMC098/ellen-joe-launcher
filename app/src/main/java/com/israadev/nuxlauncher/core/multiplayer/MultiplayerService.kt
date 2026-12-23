package com.israadev.nuxlauncher.core.multiplayer

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Keadaan koneksi room. Hanya [CONNECTED] berarti benar-benar tersambung. */
enum class RoomConnectionState { IDLE, CONNECTING, CONNECTED, FAILED }

/**
 * Keadaan room saat ini untuk ditampilkan di layar.
 *
 * [roomCode] hanya diisi setelah transport benar-benar membuat/menerima room; [message] berisi
 * pesan ramah saat gagal, bukan detail teknis.
 */
data class RoomStatus(
    val state: RoomConnectionState = RoomConnectionState.IDLE,
    val roomCode: String? = null,
    val playerName: String = "",
    val playerCount: Int = 0,
    val message: String? = null
) {
    val isConnected: Boolean get() = state == RoomConnectionState.CONNECTED
}

/** Hasil satu aksi room: kode room saat berhasil, atau pesan yang bisa ditampilkan saat gagal. */
sealed interface MultiplayerResult {
    data class Ok(val roomCode: String) : MultiplayerResult
    data class Error(val message: String) : MultiplayerResult
}

/**
 * Abstraksi transport room multipemain (gaya Terracotta: satu pemain menjadi host, yang lain
 * bergabung lewat kode).
 *
 * Implementasi nyata butuh transport jaringan/native. Launcher ini belum membawanya, jadi
 * bawaannya [UnavailableMultiplayerService]: semua aksi dilaporkan gagal dengan pesan ramah dan
 * tidak pernah berpura-pura tersambung. Implementasi nyata (mis. plugin atau mesin native)
 * cukup memasang dirinya lewat [MultiplayerServices.install] tanpa mengubah layar.
 *
 * Kontrak: [status] selalu jujur - [RoomConnectionState.CONNECTED] hanya boleh muncul setelah
 * koneksi benar-benar terbentuk, dan [createRoom]/[joinRoom] mengembalikan [MultiplayerResult.Error]
 * alih-alih melempar.
 */
interface MultiplayerService {
    val status: StateFlow<RoomStatus>

    /** True hanya bila transport room benar-benar tersedia di perangkat ini. */
    val isAvailable: Boolean

    /** Membuat room sebagai host; [playerName] sudah dinormalkan lewat [RoomCode.normalizeName]. */
    suspend fun createRoom(playerName: String): MultiplayerResult

    /** Bergabung ke room [roomCode] (boleh berspasi/tanda hubung; dinormalkan di sini). */
    suspend fun joinRoom(roomCode: String, playerName: String): MultiplayerResult

    /** Keluar/menutup room dan kembali ke [RoomConnectionState.IDLE]. */
    suspend fun leaveRoom()
}

/**
 * Implementasi jujur saat transport tidak ada: tidak ada socket, tidak ada kode room palsu,
 * dan status tidak pernah [RoomConnectionState.CONNECTED].
 */
class UnavailableMultiplayerService(
    private val reason: String = DEFAULT_REASON
) : MultiplayerService {

    private val _status = MutableStateFlow(RoomStatus())
    override val status: StateFlow<RoomStatus> = _status.asStateFlow()

    override val isAvailable: Boolean = false

    override suspend fun createRoom(playerName: String): MultiplayerResult = fail(playerName)

    override suspend fun joinRoom(roomCode: String, playerName: String): MultiplayerResult = fail(playerName)

    override suspend fun leaveRoom() {
        _status.value = RoomStatus()
    }

    private fun fail(playerName: String): MultiplayerResult {
        // Langsung FAILED (tanpa CONNECTING palsu): tidak ada koneksi yang sedang dicoba.
        _status.value = RoomStatus(
            state = RoomConnectionState.FAILED,
            playerName = RoomCode.normalizeName(playerName),
            message = reason
        )
        return MultiplayerResult.Error(reason)
    }

    companion object {
        const val DEFAULT_REASON =
            "Mode multipemain belum tersedia: launcher ini belum membawa transport room. " +
                "Hubungkan lewat plugin atau mesin room yang mendukung MultiplayerService."
    }
}

/**
 * Pemegang satu [MultiplayerService] yang dipakai layar. Bawaannya tidak tersedia; sebuah
 * transport nyata memasang dirinya dengan [install] (dan tes memakai [reset]).
 */
object MultiplayerServices {
    @Volatile
    private var current: MultiplayerService = UnavailableMultiplayerService()

    fun current(): MultiplayerService = current

    fun install(service: MultiplayerService) {
        current = service
    }

    fun reset() {
        current = UnavailableMultiplayerService()
    }
}
