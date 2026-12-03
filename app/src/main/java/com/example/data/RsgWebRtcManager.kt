package com.example.data

import android.content.Context
import android.media.AudioManager
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera1Enumerator
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoCapturer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.concurrent.ConcurrentHashMap

class RsgWebRtcManager(private val context: Context) {

    var isNativeSupported: Boolean = true
        private set

    private var eglBase: EglBase? = null
    private var factory: PeerConnectionFactory? = null
    private var audioDeviceModule: JavaAudioDeviceModule? = null

    private var localAudioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var localVideoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var videoCapturer: VideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null

    private var activeCallPeerConnection: PeerConnection? = null
    private val pendingRemoteCallIce = mutableListOf<IceCandidate>()
    private var callRemoteDescriptionSet = false

    private val meshConnections = ConcurrentHashMap<String, PeerConnection>()
    private val meshRemoteDescSet = ConcurrentHashMap<String, Boolean>()
    private val meshPendingIce = ConcurrentHashMap<String, MutableList<IceCandidate>>()
    private var meshLocalUid: String = ""
    private var meshSignalCallback: ((String, String, String, String, Int) -> Unit)? = null

    private val _localVideoTrackFlow = MutableStateFlow<VideoTrack?>(null)
    val localVideoTrackFlow: StateFlow<VideoTrack?> = _localVideoTrackFlow.asStateFlow()

    private val _remoteVideoTrackFlow = MutableStateFlow<VideoTrack?>(null)
    val remoteVideoTrackFlow: StateFlow<VideoTrack?> = _remoteVideoTrackFlow.asStateFlow()

    private val _meetingRemoteTracksFlow = MutableStateFlow<Map<String, VideoTrack>>(emptyMap())
    val meetingRemoteTracksFlow: StateFlow<Map<String, VideoTrack>> = _meetingRemoteTracksFlow.asStateFlow()

    private val _connectionStateFlow = MutableStateFlow("IDLE")
    val connectionStateFlow: StateFlow<String> = _connectionStateFlow.asStateFlow()

    private val _isMicMutedFlow = MutableStateFlow(false)
    val isMicMutedFlow: StateFlow<Boolean> = _isMicMutedFlow.asStateFlow()

    private val _isSpeakerOnFlow = MutableStateFlow(false)
    val isSpeakerOnFlow: StateFlow<Boolean> = _isSpeakerOnFlow.asStateFlow()

    private val _isCameraEnabledFlow = MutableStateFlow(true)
    val isCameraEnabledFlow: StateFlow<Boolean> = _isCameraEnabledFlow.asStateFlow()

    private var previousAudioMode: Int = AudioManager.MODE_NORMAL
    private var previousSpeakerState: Boolean = false

    fun eglContext(): EglBase.Context? {
        ensureInitialized()
        return eglBase?.eglBaseContext
    }

    private fun buildIceServers(): List<PeerConnection.IceServer> {
        val list = mutableListOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun.cloudflare.com:3478").createIceServer()
        )
        val turnUrl = runCatching { BuildConfig.WEBRTC_TURN_URL }.getOrDefault("").trim()
        val turnUser = runCatching { BuildConfig.WEBRTC_TURN_USERNAME }.getOrDefault("").trim()
        val turnCred = runCatching { BuildConfig.WEBRTC_TURN_CREDENTIAL }.getOrDefault("").trim()
        if (turnUrl.startsWith("turn:", ignoreCase = true) || turnUrl.startsWith("turns:", ignoreCase = true)) {
            val builder = PeerConnection.IceServer.builder(turnUrl)
            if (turnUser.isNotBlank() && !turnUser.equals("NONE", ignoreCase = true)) builder.setUsername(turnUser)
            if (turnCred.isNotBlank() && !turnCred.equals("NONE", ignoreCase = true)) builder.setPassword(turnCred)
            list.add(builder.createIceServer())
        }
        return list
    }

    private fun ensureInitialized(): Boolean {
        if (!isNativeSupported) return false
        if (factory != null) return true
        return try {
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(context.applicationContext)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
            )
            val egl = EglBase.create()
            val adm = JavaAudioDeviceModule.builder(context.applicationContext)
                .setUseHardwareAcousticEchoCanceler(true)
                .setUseHardwareNoiseSuppressor(true)
                .createAudioDeviceModule()
            val encoderFactory = DefaultVideoEncoderFactory(egl.eglBaseContext, true, true)
            val decoderFactory = DefaultVideoDecoderFactory(egl.eglBaseContext)
            val pcf = PeerConnectionFactory.builder()
                .setAudioDeviceModule(adm)
                .setVideoEncoderFactory(encoderFactory)
                .setVideoDecoderFactory(decoderFactory)
                .createPeerConnectionFactory()
            eglBase = egl
            audioDeviceModule = adm
            factory = pcf
            true
        } catch (t: Throwable) {
            Log.w("RsgWebRtc", "WebRTC native initialization unavailable: ${t.message}")
            isNativeSupported = false
            false
        }
    }

    private fun prepareAudioFocus(speakerOn: Boolean) {
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            previousAudioMode = am.mode
            previousSpeakerState = am.isSpeakerphoneOn
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = speakerOn
            _isSpeakerOnFlow.value = speakerOn
        }
    }

    private fun restoreAudioFocus() {
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = previousSpeakerState
            am.mode = previousAudioMode
        }
    }

    private fun ensureLocalTracks(enableVideo: Boolean): Boolean {
        val pcf = factory ?: return false
        if (localAudioTrack == null) {
            val audioOk = runCatching {
                val audioConstraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
                }
                localAudioSource = pcf.createAudioSource(audioConstraints)
                localAudioTrack = pcf.createAudioTrack("RSG_AUDIO_0", localAudioSource).apply {
                    setEnabled(!_isMicMutedFlow.value)
                }
            }.onFailure {
                Log.e("RsgWebRtc", "Failed to initialize audio track: ${it.message}", it)
            }.isSuccess
            if (!audioOk) return false
        }

        if (enableVideo && localVideoTrack == null) {
            runCatching {
                val capturer = createCameraCapturer()
                if (capturer != null && eglBase != null) {
                    val helper = SurfaceTextureHelper.create("RsgCaptureThread", eglBase!!.eglBaseContext)
                    val vSource = pcf.createVideoSource(capturer.isScreencast)
                    capturer.initialize(helper, context.applicationContext, vSource.capturerObserver)
                    capturer.startCapture(640, 480, 24)
                    val vTrack = pcf.createVideoTrack("RSG_VIDEO_0", vSource).apply {
                        setEnabled(_isCameraEnabledFlow.value)
                    }
                    videoCapturer = capturer
                    surfaceTextureHelper = helper
                    localVideoSource = vSource
                    localVideoTrack = vTrack
                    _localVideoTrackFlow.value = vTrack
                }
            }.onFailure {
                Log.w("RsgWebRtc", "Video capture setup failed (continuing with audio): ${it.message}", it)
            }
        }
        return true
    }

    private fun createCameraCapturer(): VideoCapturer? {
        return try {
            val enumerator = if (Camera2Enumerator.isSupported(context)) {
                Camera2Enumerator(context)
            } else {
                Camera1Enumerator(true)
            }
            val frontName = enumerator.deviceNames.firstOrNull { enumerator.isFrontFacing(it) }
                ?: enumerator.deviceNames.firstOrNull()
                ?: return null
            enumerator.createCapturer(frontName, null)
        } catch (t: Throwable) {
            Log.w("RsgWebRtc", "Camera capturer unavailable: ${t.message}")
            null
        }
    }

    fun startOutgoingCall(
        isVideo: Boolean,
        onOfferCreated: (String) -> Unit,
        onLocalIceCandidate: (IceCandidate) -> Unit,
        onStateChanged: (String) -> Unit
    ) {
        endCall()
        _isMicMutedFlow.value = false
        _isCameraEnabledFlow.value = isVideo
        prepareAudioFocus(speakerOn = isVideo)

        if (!ensureInitialized()) {
            _connectionStateFlow.value = "CONNECTING"
            onOfferCreated("UNAVAILABLE_NATIVE_WEBRTC")
            return
        }

        if (!ensureLocalTracks(enableVideo = isVideo)) {
            _connectionStateFlow.value = "FAILED"
            onStateChanged("FAILED")
            return
        }
        callRemoteDescriptionSet = false
        pendingRemoteCallIce.clear()
        _connectionStateFlow.value = "CONNECTING"

        val pc = createCallPeerConnection(onLocalIceCandidate, onStateChanged) ?: run {
            _connectionStateFlow.value = "FAILED"
            onStateChanged("FAILED")
            return
        }
        activeCallPeerConnection = pc
        attachLocalTracksToPeerConnection(pc, isVideo)

        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideo) "true" else "false"))
        }
        pc.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(desc: SessionDescription?) {
                if (desc == null) {
                    _connectionStateFlow.value = "FAILED"
                    onStateChanged("FAILED")
                    return
                }
                pc.setLocalDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        onOfferCreated(desc.description)
                    }

                    override fun onSetFailure(err: String?) {
                        Log.e("RsgWebRtc", "setLocalDescription offer failed: $err")
                        _connectionStateFlow.value = "FAILED"
                        onStateChanged("FAILED")
                    }
                }, desc)
            }

            override fun onCreateFailure(err: String?) {
                Log.e("RsgWebRtc", "createOffer failed: $err")
                _connectionStateFlow.value = "FAILED"
                onStateChanged("FAILED")
            }
        }, constraints)
    }

    fun acceptIncomingCall(
        isVideo: Boolean,
        remoteOfferSdp: String,
        onAnswerCreated: (String) -> Unit,
        onLocalIceCandidate: (IceCandidate) -> Unit,
        onStateChanged: (String) -> Unit
    ) {
        endCall()
        _isMicMutedFlow.value = false
        _isCameraEnabledFlow.value = isVideo
        prepareAudioFocus(speakerOn = isVideo)

        if (!ensureInitialized()) {
            _connectionStateFlow.value = "CONNECTING"
            onAnswerCreated("UNAVAILABLE_NATIVE_WEBRTC")
            return
        }

        if (!ensureLocalTracks(enableVideo = isVideo)) {
            _connectionStateFlow.value = "FAILED"
            onStateChanged("FAILED")
            return
        }
        callRemoteDescriptionSet = false
        pendingRemoteCallIce.clear()
        _connectionStateFlow.value = "CONNECTING"

        val pc = createCallPeerConnection(onLocalIceCandidate, onStateChanged) ?: run {
            _connectionStateFlow.value = "FAILED"
            onStateChanged("FAILED")
            return
        }
        activeCallPeerConnection = pc
        attachLocalTracksToPeerConnection(pc, isVideo)

        val remoteOffer = SessionDescription(SessionDescription.Type.OFFER, remoteOfferSdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                callRemoteDescriptionSet = true
                flushPendingCallIce(pc)
                val constraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideo) "true" else "false"))
                }
                pc.createAnswer(object : SimpleSdpObserver() {
                    override fun onCreateSuccess(answerDesc: SessionDescription?) {
                        if (answerDesc == null) {
                            _connectionStateFlow.value = "FAILED"
                            onStateChanged("FAILED")
                            return
                        }
                        pc.setLocalDescription(object : SimpleSdpObserver() {
                            override fun onSetSuccess() {
                                onAnswerCreated(answerDesc.description)
                            }

                            override fun onSetFailure(err: String?) {
                                Log.e("RsgWebRtc", "setLocalDescription answer failed: $err")
                                _connectionStateFlow.value = "FAILED"
                                onStateChanged("FAILED")
                            }
                        }, answerDesc)
                    }

                    override fun onCreateFailure(err: String?) {
                        Log.e("RsgWebRtc", "createAnswer failed: $err")
                        _connectionStateFlow.value = "FAILED"
                        onStateChanged("FAILED")
                    }
                }, constraints)
            }

            override fun onSetFailure(err: String?) {
                Log.e("RsgWebRtc", "setRemoteDescription offer failed: $err")
                _connectionStateFlow.value = "FAILED"
                onStateChanged("FAILED")
            }
        }, remoteOffer)
    }

    fun applyRemoteAnswer(sdpAnswer: String) {
        val pc = activeCallPeerConnection ?: return
        if (sdpAnswer.isBlank() || sdpAnswer == "UNAVAILABLE_NATIVE_WEBRTC") return
        val answer = SessionDescription(SessionDescription.Type.ANSWER, sdpAnswer)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                callRemoteDescriptionSet = true
                flushPendingCallIce(pc)
            }

            override fun onSetFailure(err: String?) {
                Log.e("RsgWebRtc", "applyRemoteAnswer failed: $err")
            }
        }, answer)
    }

    fun addRemoteIceCandidate(sdpMid: String, sdpMLineIndex: Int, candidate: String) {
        val ice = IceCandidate(sdpMid, sdpMLineIndex, candidate)
        val pc = activeCallPeerConnection ?: return
        if (callRemoteDescriptionSet) {
            runCatching { pc.addIceCandidate(ice) }
        } else {
            pendingRemoteCallIce.add(ice)
        }
    }

    private fun flushPendingCallIce(pc: PeerConnection) {
        pendingRemoteCallIce.forEach { runCatching { pc.addIceCandidate(it) } }
        pendingRemoteCallIce.clear()
    }

    private fun attachLocalTracksToPeerConnection(pc: PeerConnection, includeVideo: Boolean) {
        val streamId = listOf("RSG_STREAM")
        localAudioTrack?.let { pc.addTrack(it, streamId) }
        if (includeVideo) {
            localVideoTrack?.let { pc.addTrack(it, streamId) }
        }
    }

    private fun createCallPeerConnection(
        onLocalIceCandidate: (IceCandidate) -> Unit,
        onStateChanged: (String) -> Unit
    ): PeerConnection? {
        val pcf = factory ?: return null
        val rtcConfig = PeerConnection.RTCConfiguration(buildIceServers()).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            iceTransportsType = PeerConnection.IceTransportsType.ALL
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }
        return pcf.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onSignalingChange(newState: PeerConnection.SignalingState?) {}
            override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {
                when (newState) {
                    PeerConnection.IceConnectionState.CONNECTED,
                    PeerConnection.IceConnectionState.COMPLETED -> {
                        _connectionStateFlow.value = "CONNECTED"
                        onStateChanged("CONNECTED")
                    }
                    PeerConnection.IceConnectionState.DISCONNECTED -> {
                        _connectionStateFlow.value = "RECONNECTING"
                        onStateChanged("RECONNECTING")
                    }
                    PeerConnection.IceConnectionState.FAILED -> {
                        _connectionStateFlow.value = "FAILED"
                        onStateChanged("FAILED")
                    }
                    PeerConnection.IceConnectionState.CLOSED -> {
                        _connectionStateFlow.value = "CLOSED"
                        onStateChanged("CLOSED")
                    }
                    else -> {}
                }
            }

            override fun onConnectionChange(newState: PeerConnection.PeerConnectionState?) {
                when (newState) {
                    PeerConnection.PeerConnectionState.CONNECTED -> {
                        _connectionStateFlow.value = "CONNECTED"
                        onStateChanged("CONNECTED")
                    }
                    PeerConnection.PeerConnectionState.DISCONNECTED -> {
                        _connectionStateFlow.value = "RECONNECTING"
                        onStateChanged("RECONNECTING")
                    }
                    PeerConnection.PeerConnectionState.FAILED -> {
                        _connectionStateFlow.value = "FAILED"
                        onStateChanged("FAILED")
                    }
                    PeerConnection.PeerConnectionState.CLOSED -> {
                        _connectionStateFlow.value = "CLOSED"
                        onStateChanged("CLOSED")
                    }
                    else -> {}
                }
            }

            override fun onIceConnectionReceivingChange(receiving: Boolean) {}
            override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) {}
            override fun onIceCandidate(candidate: IceCandidate?) {
                if (candidate != null) onLocalIceCandidate(candidate)
            }

            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
            override fun onAddStream(stream: MediaStream?) {
                stream?.videoTracks?.firstOrNull()?.let { track ->
                    _remoteVideoTrackFlow.value = track
                }
            }

            override fun onRemoveStream(stream: MediaStream?) {
                _remoteVideoTrackFlow.value = null
            }

            override fun onDataChannel(dc: DataChannel?) {}
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                val track = receiver?.track()
                if (track is VideoTrack) {
                    _remoteVideoTrackFlow.value = track
                }
            }

            override fun onTrack(transceiver: RtpTransceiver?) {
                val track = transceiver?.receiver?.track()
                if (track is VideoTrack) {
                    _remoteVideoTrackFlow.value = track
                }
            }
        })
    }

    // ==================== MULTI-PEER MEETING MESH (UP TO 6 PEERS) ====================

    fun startMeetingMesh(
        localUid: String,
        enableVideo: Boolean,
        audioMuted: Boolean,
        onSignalRequired: (toUid: String, signalType: String, sdpOrCandidate: String, sdpMid: String, sdpMLineIndex: Int) -> Unit
    ) {
        endMeetingMesh()
        meshLocalUid = localUid
        meshSignalCallback = onSignalRequired
        _isMicMutedFlow.value = audioMuted
        _isCameraEnabledFlow.value = enableVideo
        prepareAudioFocus(speakerOn = true)
        if (!ensureInitialized()) return
        ensureLocalTracks(enableVideo = true)
        localVideoTrack?.setEnabled(enableVideo)
        localAudioTrack?.setEnabled(!audioMuted)
    }

    fun syncMeetingPeers(activeRemoteUids: Set<String>) {
        if (!isNativeSupported || factory == null || meshLocalUid.isBlank()) return
        val cappedRemote = activeRemoteUids.filter { it.isNotBlank() && it != meshLocalUid }
            .take(CommunicationConstants.MAX_MESH_PEERS - 1)
            .toSet()

        // Remove left peers
        val currentPeers = meshConnections.keys.toList()
        currentPeers.filter { it !in cappedRemote }.forEach { leftUid ->
            meshConnections.remove(leftUid)?.let { pc ->
                runCatching { pc.close() }
                runCatching { pc.dispose() }
            }
            meshRemoteDescSet.remove(leftUid)
            meshPendingIce.remove(leftUid)
            _meetingRemoteTracksFlow.value = _meetingRemoteTracksFlow.value - leftUid
        }

        // Connect new peers (polite-peer rule: lexicographically smaller UID creates OFFER)
        cappedRemote.filter { !meshConnections.containsKey(it) }.forEach { remoteUid ->
            val pc = createMeshPeerConnection(remoteUid) ?: return@forEach
            meshConnections[remoteUid] = pc
            meshRemoteDescSet[remoteUid] = false
            attachLocalTracksToPeerConnection(pc, includeVideo = true)
            if (meshLocalUid < remoteUid) {
                val constraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
                }
                pc.createOffer(object : SimpleSdpObserver() {
                    override fun onCreateSuccess(desc: SessionDescription?) {
                        if (desc == null) return
                        pc.setLocalDescription(object : SimpleSdpObserver() {
                            override fun onSetSuccess() {
                                meshSignalCallback?.invoke(remoteUid, "OFFER", desc.description, "", 0)
                            }
                        }, desc)
                    }
                }, constraints)
            }
        }
    }

    fun handleMeetingSignal(
        fromUid: String,
        signalType: String,
        sdpOrCandidate: String,
        sdpMid: String,
        sdpMLineIndex: Int
    ) {
        if (!ensureInitialized()) return
        var pc = meshConnections[fromUid]
        if (pc == null) {
            pc = createMeshPeerConnection(fromUid) ?: return
            meshConnections[fromUid] = pc
            meshRemoteDescSet[fromUid] = false
            attachLocalTracksToPeerConnection(pc, includeVideo = true)
        }
        when (signalType) {
            "OFFER" -> {
                val offer = SessionDescription(SessionDescription.Type.OFFER, sdpOrCandidate)
                pc.setRemoteDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        meshRemoteDescSet[fromUid] = true
                        meshPendingIce.remove(fromUid)?.forEach { runCatching { pc.addIceCandidate(it) } }
                        val constraints = MediaConstraints().apply {
                            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
                        }
                        pc.createAnswer(object : SimpleSdpObserver() {
                            override fun onCreateSuccess(ans: SessionDescription?) {
                                if (ans == null) return
                                pc.setLocalDescription(object : SimpleSdpObserver() {
                                    override fun onSetSuccess() {
                                        meshSignalCallback?.invoke(fromUid, "ANSWER", ans.description, "", 0)
                                    }
                                }, ans)
                            }
                        }, constraints)
                    }
                }, offer)
            }
            "ANSWER" -> {
                val ans = SessionDescription(SessionDescription.Type.ANSWER, sdpOrCandidate)
                pc.setRemoteDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        meshRemoteDescSet[fromUid] = true
                        meshPendingIce.remove(fromUid)?.forEach { runCatching { pc.addIceCandidate(it) } }
                    }
                }, ans)
            }
            "ICE" -> {
                val ice = IceCandidate(sdpMid, sdpMLineIndex, sdpOrCandidate)
                if (meshRemoteDescSet[fromUid] == true) {
                    runCatching { pc.addIceCandidate(ice) }
                } else {
                    meshPendingIce.getOrPut(fromUid) { mutableListOf() }.add(ice)
                }
            }
        }
    }

    private fun createMeshPeerConnection(remoteUid: String): PeerConnection? {
        val pcf = factory ?: return null
        val rtcConfig = PeerConnection.RTCConfiguration(buildIceServers()).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            iceTransportsType = PeerConnection.IceTransportsType.ALL
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }
        return pcf.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onSignalingChange(newState: PeerConnection.SignalingState?) {}
            override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {}
            override fun onIceConnectionReceivingChange(receiving: Boolean) {}
            override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) {}
            override fun onIceCandidate(candidate: IceCandidate?) {
                if (candidate != null) {
                    meshSignalCallback?.invoke(
                        remoteUid,
                        "ICE",
                        candidate.sdp,
                        candidate.sdpMid.orEmpty(),
                        candidate.sdpMLineIndex
                    )
                }
            }

            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
            override fun onAddStream(stream: MediaStream?) {
                stream?.videoTracks?.firstOrNull()?.let { track ->
                    _meetingRemoteTracksFlow.value = _meetingRemoteTracksFlow.value + (remoteUid to track)
                }
            }

            override fun onRemoveStream(stream: MediaStream?) {
                _meetingRemoteTracksFlow.value = _meetingRemoteTracksFlow.value - remoteUid
            }

            override fun onDataChannel(dc: DataChannel?) {}
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                val track = receiver?.track()
                if (track is VideoTrack) {
                    _meetingRemoteTracksFlow.value = _meetingRemoteTracksFlow.value + (remoteUid to track)
                }
            }
            override fun onTrack(transceiver: RtpTransceiver?) {
                val track = transceiver?.receiver?.track()
                if (track is VideoTrack) {
                    _meetingRemoteTracksFlow.value = _meetingRemoteTracksFlow.value + (remoteUid to track)
                }
            }
        })
    }

    fun setMicMuted(muted: Boolean) {
        _isMicMutedFlow.value = muted
        runCatching { localAudioTrack?.setEnabled(!muted) }
    }

    fun setSpeakerphone(enabled: Boolean) {
        _isSpeakerOnFlow.value = enabled
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = enabled
        }
    }

    fun setCameraEnabled(enabled: Boolean) {
        _isCameraEnabledFlow.value = enabled
        runCatching { localVideoTrack?.setEnabled(enabled) }
    }

    fun switchCamera() {
        val cap = videoCapturer as? CameraVideoCapturer ?: return
        runCatching { cap.switchCamera(null) }
    }

    fun endCall() {
        callRemoteDescriptionSet = false
        pendingRemoteCallIce.clear()
        runCatching { activeCallPeerConnection?.close() }
        runCatching { activeCallPeerConnection?.dispose() }
        activeCallPeerConnection = null
        _remoteVideoTrackFlow.value = null
        if (meshConnections.isEmpty()) {
            releaseLocalMedia()
            restoreAudioFocus()
        }
        _connectionStateFlow.value = "IDLE"
    }

    fun endMeetingMesh() {
        meshSignalCallback = null
        meshLocalUid = ""
        meshConnections.values.forEach { pc ->
            runCatching { pc.close() }
            runCatching { pc.dispose() }
        }
        meshConnections.clear()
        meshRemoteDescSet.clear()
        meshPendingIce.clear()
        _meetingRemoteTracksFlow.value = emptyMap()
        if (activeCallPeerConnection == null) {
            releaseLocalMedia()
            restoreAudioFocus()
        }
    }

    private fun releaseLocalMedia() {
        _localVideoTrackFlow.value = null
        runCatching { videoCapturer?.stopCapture() }
        runCatching { videoCapturer?.dispose() }
        videoCapturer = null
        runCatching { localVideoTrack?.dispose() }
        localVideoTrack = null
        runCatching { localVideoSource?.dispose() }
        localVideoSource = null
        runCatching { surfaceTextureHelper?.dispose() }
        surfaceTextureHelper = null
        runCatching { localAudioTrack?.dispose() }
        localAudioTrack = null
        runCatching { localAudioSource?.dispose() }
        localAudioSource = null
    }

    fun releaseEngine() {
        endCall()
        endMeetingMesh()
        runCatching { audioDeviceModule?.release() }
        audioDeviceModule = null
        runCatching { factory?.dispose() }
        factory = null
        runCatching { eglBase?.release() }
        eglBase = null
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(err: String?) {}
        override fun onSetFailure(err: String?) {}
    }
}
