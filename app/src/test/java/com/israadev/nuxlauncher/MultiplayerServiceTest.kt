package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.multiplayer.MultiplayerResult
import com.israadev.nuxlauncher.core.multiplayer.MultiplayerService
import com.israadev.nuxlauncher.core.multiplayer.MultiplayerServices
import com.israadev.nuxlauncher.core.multiplayer.RoomConnectionState
import com.israadev.nuxlauncher.core.multiplayer.RoomStatus
import com.israadev.nuxlauncher.core.multiplayer.UnavailableMultiplayerService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiplayerServiceTest {

    @Test
    fun `unavailable service starts idle and is honest about availability`() {
        val service = UnavailableMultiplayerService()
        assertFalse(service.isAvailable)
        assertEquals(RoomConnectionState.IDLE, service.status.value.state)
        assertNull(service.status.value.roomCode)
    }

    @Test
    fun `create and join fail with a friendly message and never fake a connection`() = runBlocking {
        val service = UnavailableMultiplayerService()
        val created = service.createRoom("  Ellen  ")
        assertTrue(created is MultiplayerResult.Error)
        assertTrue((created as MultiplayerResult.Error).message.isNotBlank())
        assertEquals(RoomConnectionState.FAILED, service.status.value.state)
        assertFalse(service.status.value.isConnected)
        assertNull(service.status.value.roomCode)
        assertEquals("Ellen", service.status.value.playerName)

        val joined = service.joinRoom("ABC-DEF", "Joe")
        assertTrue(joined is MultiplayerResult.Error)
        assertEquals(RoomConnectionState.FAILED, service.status.value.state)
        assertNull(service.status.value.roomCode)
    }

    @Test
    fun `leave returns to idle`() = runBlocking {
        val service = UnavailableMultiplayerService()
        service.joinRoom("ABCDEF", "Ellen")
        service.leaveRoom()
        assertEquals(RoomStatus(), service.status.value)
    }

    @Test
    fun `registry defaults to unavailable and can be replaced`() {
        MultiplayerServices.reset()
        assertFalse(MultiplayerServices.current().isAvailable)

        val fake = object : MultiplayerService {
            override val status: StateFlow<RoomStatus> = MutableStateFlow(RoomStatus())
            override val isAvailable = true
            override suspend fun createRoom(playerName: String) = MultiplayerResult.Ok("ABCDEF")
            override suspend fun joinRoom(roomCode: String, playerName: String) =
                MultiplayerResult.Error("tidak dipakai di tes")
            override suspend fun leaveRoom() = Unit
        }
        MultiplayerServices.install(fake)
        assertTrue(MultiplayerServices.current().isAvailable)
        MultiplayerServices.reset()
        assertFalse(MultiplayerServices.current().isAvailable)
    }
}
