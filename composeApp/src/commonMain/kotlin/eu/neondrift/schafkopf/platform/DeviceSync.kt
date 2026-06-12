package eu.neondrift.schafkopf.platform

import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

enum class DeviceSyncState { IDLE, CONNECTING, CONNECTED, FAILED, CLOSED }

/**
 * A peer-to-peer connection with manual signaling: device A creates an offer
 * code, device B answers it with an answer code, A applies the answer — then
 * both sides can exchange whole text messages over a reliable data channel.
 */
interface DeviceSyncConnection {
    val state: StateFlow<DeviceSyncState>

    /** Complete received messages (chunking is handled internally). */
    val incoming: Flow<String>

    /** Host side: returns the offer code to give to the other device. */
    suspend fun createOffer(): String

    /** Guest side: consumes the host's offer code, returns the answer code. */
    suspend fun acceptOffer(offerCode: String): String

    /** Host side: consumes the guest's answer code; connection establishes afterwards. */
    suspend fun acceptAnswer(answerCode: String)

    suspend fun send(message: String)

    fun close()
}

/** null on platforms without WebRTC support (iOS/wasmJs stubs). */
@Composable
expect fun rememberDeviceSyncFactory(): (() -> DeviceSyncConnection)?
