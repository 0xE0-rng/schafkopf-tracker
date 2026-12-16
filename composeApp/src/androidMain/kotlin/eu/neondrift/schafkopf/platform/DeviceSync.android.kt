package eu.neondrift.schafkopf.platform

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.Base64
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.Deflater
import java.util.zip.Inflater
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Composable
actual fun rememberDeviceSyncFactory(): (() -> DeviceSyncConnection)? {
    val appContext = LocalContext.current.applicationContext
    return remember { { AndroidDeviceSyncConnection(appContext) } }
}

/**
 * Manual-signaling WebRTC connection: ICE candidates are gathered up front and
 * embedded in the SDP, so offer and answer are each a single copyable code and
 * no signaling server is needed. Works on the same LAN and, via the public
 * STUN server, across networks without symmetric NAT.
 */
private class AndroidDeviceSyncConnection(context: Context) : DeviceSyncConnection {

    companion object {
        private const val CODE_PREFIX = "SKS1:"
        private const val CHUNK_SIZE = 16_000
        private const val MAX_SDP_BYTES = 64 * 1024
        private const val BUFFER_HIGH_WATER_BYTES = 256L * 1024L

        @Volatile
        private var factoryInitialized = false

        private fun ensureInitialized(context: Context) {
            if (!factoryInitialized) {
                synchronized(this) {
                    if (!factoryInitialized) {
                        PeerConnectionFactory.initialize(
                            PeerConnectionFactory.InitializationOptions.builder(context)
                                .createInitializationOptions()
                        )
                        factoryInitialized = true
                    }
                }
            }
        }
    }

    private val _state = MutableStateFlow(DeviceSyncState.IDLE)
    override val state: StateFlow<DeviceSyncState> = _state

    // replay buffers messages that arrive before the consumer subscribes —
    // both peers send immediately on OPEN, so the payload can beat the collector
    private val _incoming = MutableSharedFlow<String>(
        replay = 4,
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    override val incoming: Flow<String> = _incoming

    private val iceGatheringComplete = CompletableDeferred<Unit>()
    private val receiveBuffer = ByteArrayOutputStream()
    private val closed = AtomicBoolean(false)

    private val factory: PeerConnectionFactory
    private val peerConnection: PeerConnection
    private var dataChannel: DataChannel? = null
    private var dataChannelObserver: DataChannel.Observer? = null

    init {
        ensureInitialized(context)
        factory = PeerConnectionFactory.builder().createPeerConnectionFactory()

        val rtcConfig = PeerConnection.RTCConfiguration(
            listOf(
                PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            )
        ).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
        }

        val createdPc = factory.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) {
                if (newState == PeerConnection.IceGatheringState.COMPLETE) {
                    iceGatheringComplete.complete(Unit)
                }
            }

            override fun onConnectionChange(newState: PeerConnection.PeerConnectionState?) {
                when (newState) {
                    PeerConnection.PeerConnectionState.FAILED -> _state.value = DeviceSyncState.FAILED
                    PeerConnection.PeerConnectionState.CLOSED -> _state.value = DeviceSyncState.CLOSED
                    else -> {}
                }
            }

            override fun onDataChannel(channel: DataChannel?) {
                channel?.let { attachDataChannel(it) }
            }

            override fun onSignalingChange(state: PeerConnection.SignalingState?) {}
            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {}
            override fun onIceConnectionReceivingChange(receiving: Boolean) {}
            override fun onIceCandidate(candidate: IceCandidate?) {}
            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
            override fun onAddStream(stream: MediaStream?) {}
            override fun onRemoveStream(stream: MediaStream?) {}
            override fun onRenegotiationNeeded() {}
        })
        if (createdPc == null) {
            runCatching { factory.dispose() }
            error("PeerConnection konnte nicht erstellt werden")
        }
        peerConnection = createdPc
    }

    private fun attachDataChannel(channel: DataChannel) {
        dataChannel = channel
        val observer = object : DataChannel.Observer {
            override fun onStateChange() {
                when (channel.state()) {
                    DataChannel.State.OPEN -> _state.value = DeviceSyncState.CONNECTED
                    DataChannel.State.CLOSED -> {
                        if (_state.value != DeviceSyncState.FAILED) {
                            _state.value = DeviceSyncState.CLOSED
                        }
                    }
                    else -> {}
                }
            }

            override fun onMessage(buffer: DataChannel.Buffer?) {
                val data = buffer?.data ?: return
                val bytes = ByteArray(data.remaining()).also { data.get(it) }
                if (bytes.isEmpty()) return
                val marker = bytes[0].toInt().toChar()
                receiveBuffer.write(bytes, 1, bytes.size - 1)
                if (marker == 'E') {
                    val message = receiveBuffer.toByteArray().decodeToString()
                    receiveBuffer.reset()
                    _incoming.tryEmit(message)
                }
            }

            override fun onBufferedAmountChange(previousAmount: Long) {}
        }
        dataChannelObserver = observer
        channel.registerObserver(observer)
        // Incoming data channels on the Guest frequently arrive already OPEN
        if (channel.state() == DataChannel.State.OPEN) {
            _state.value = DeviceSyncState.CONNECTED
        }
    }

    override suspend fun createOffer(): String {
        _state.value = DeviceSyncState.CONNECTING
        attachDataChannel(peerConnection.createDataChannel("sync", DataChannel.Init()))
        val offer = peerConnection.createSessionDescription { obs -> createOffer(obs, MediaConstraints()) }
        peerConnection.setDescription { obs -> setLocalDescription(obs, offer) }
        awaitIceGathering()
        return encodeCode(peerConnection.localDescription.description)
    }

    override suspend fun acceptOffer(offerCode: String): String {
        _state.value = DeviceSyncState.CONNECTING
        val remote = SessionDescription(SessionDescription.Type.OFFER, decodeCode(offerCode))
        peerConnection.setDescription { obs -> setRemoteDescription(obs, remote) }
        val answer = peerConnection.createSessionDescription { obs -> createAnswer(obs, MediaConstraints()) }
        peerConnection.setDescription { obs -> setLocalDescription(obs, answer) }
        awaitIceGathering()
        return encodeCode(peerConnection.localDescription.description)
    }

    override suspend fun acceptAnswer(answerCode: String) {
        val remote = SessionDescription(SessionDescription.Type.ANSWER, decodeCode(answerCode))
        peerConnection.setDescription { obs -> setRemoteDescription(obs, remote) }
    }

    override suspend fun send(message: String) {
        val channel = dataChannel ?: error("Keine Verbindung")
        val bytes = message.encodeToByteArray()
        var offset = 0
        while (offset < bytes.size) {
            while (!closed.get() && channel.state() == DataChannel.State.OPEN &&
                channel.bufferedAmount() > BUFFER_HIGH_WATER_BYTES
            ) {
                delay(10)
            }
            if (closed.get() || channel.state() != DataChannel.State.OPEN) {
                error("Verbindung während der Übertragung getrennt")
            }
            val end = minOf(offset + CHUNK_SIZE, bytes.size)
            val marker = if (end == bytes.size) 'E' else 'C'
            val frame = ByteArray(end - offset + 1)
            frame[0] = marker.code.toByte()
            bytes.copyInto(frame, 1, offset, end)
            val ok = channel.send(DataChannel.Buffer(ByteBuffer.wrap(frame), true))
            if (!ok) error("Senden fehlgeschlagen")
            offset = end
        }
        // Wait for the SCTP send buffer to drain before reporting sent
        withTimeoutOrNull(5_000) {
            while (!closed.get() && channel.state() == DataChannel.State.OPEN && channel.bufferedAmount() > 0L) {
                delay(15)
            }
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        val dc = dataChannel
        dataChannel = null
        dataChannelObserver = null
        runCatching { dc?.unregisterObserver() }
        runCatching { dc?.close() }
        runCatching { dc?.dispose() }
        runCatching { peerConnection.close() }
        runCatching { peerConnection.dispose() }
        runCatching { factory.dispose() }
        if (_state.value != DeviceSyncState.FAILED) {
            _state.value = DeviceSyncState.CLOSED
        }
    }

    // Wait for all ICE candidates so the SDP code is self-contained; a timeout
    // falls back to whatever was gathered (enough on a shared LAN).
    private suspend fun awaitIceGathering() {
        withTimeoutOrNull(4_000) { iceGatheringComplete.await() }
    }

    private suspend fun PeerConnection.createSessionDescription(
        invoke: PeerConnection.(SdpObserver) -> Unit,
    ): SessionDescription = suspendCancellableCoroutine { cont ->
        invoke(object : SdpObserver {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                if (sdp != null) cont.resume(sdp)
                else cont.resumeWithException(IllegalStateException("SDP ist leer"))
            }

            override fun onCreateFailure(error: String?) {
                cont.resumeWithException(IllegalStateException(error ?: "SDP-Erstellung fehlgeschlagen"))
            }

            override fun onSetSuccess() {}
            override fun onSetFailure(error: String?) {}
        })
    }

    private suspend fun PeerConnection.setDescription(
        invoke: PeerConnection.(SdpObserver) -> Unit,
    ): Unit = suspendCancellableCoroutine { cont ->
        invoke(object : SdpObserver {
            override fun onSetSuccess() {
                cont.resume(Unit)
            }

            override fun onSetFailure(error: String?) {
                cont.resumeWithException(IllegalStateException(error ?: "SDP konnte nicht gesetzt werden"))
            }

            override fun onCreateSuccess(sdp: SessionDescription?) {}
            override fun onCreateFailure(error: String?) {}
        })
    }

    private suspend fun encodeCode(sdp: String): String = withContext(Dispatchers.Default) {
        val input = sdp.encodeToByteArray()
        val deflater = Deflater(Deflater.BEST_COMPRESSION)
        try {
            deflater.setInput(input)
            deflater.finish()
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            while (!deflater.finished()) {
                val n = deflater.deflate(buf)
                if (n > 0) out.write(buf, 0, n)
            }
            CODE_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())
        } finally {
            deflater.end()
        }
    }

    private suspend fun decodeCode(code: String): String = withContext(Dispatchers.Default) {
        val cleaned = code.filterNot { it.isWhitespace() }
        require(cleaned.startsWith(CODE_PREFIX)) { "Ungültiger Sync-Code" }
        val compressed = Base64.getUrlDecoder().decode(cleaned.removePrefix(CODE_PREFIX))
        val inflater = Inflater()
        try {
            inflater.setInput(compressed)
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            var totalBytes = 0
            while (!inflater.finished()) {
                val n = inflater.inflate(buf)
                if (n == 0) {
                    if (inflater.needsDictionary()) error("Ungültiger Sync-Code (Wörterbuch nicht unterstützt)")
                    if (inflater.needsInput()) break
                    error("Ungültiger oder beschädigter Sync-Code")
                }
                totalBytes += n
                require(totalBytes <= MAX_SDP_BYTES) { "Sync-Code überschreitet maximale Größe" }
                out.write(buf, 0, n)
            }
            out.toByteArray().decodeToString()
        } finally {
            inflater.end()
        }
    }
}
