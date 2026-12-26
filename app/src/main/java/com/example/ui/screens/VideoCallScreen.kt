package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.ToneGenerator
import android.os.Build
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.notifications.AppNotificationHelper
import com.example.ui.AajViewModel
import com.example.ui.AppDestination
import com.example.ui.components.MonogramAvatar
import com.example.ui.theme.CallEndRed
import com.example.ui.theme.EmeraldPrimaryDark
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

private enum class VideoQualityPreset(val label: String, val size: Size?) {
    FHD_1080P("1080p HD", Size(1920, 1080)),
    HD_720P("720p HD", Size(1280, 720)),
    AUTO("Auto", null)
}

@Composable
fun VideoCallScreen(
    call: AppDestination.VideoCall,
    cloudCallStatus: String? = null,
    onSendInCallMessage: (String) -> Unit,
    onEndCall: (durationSeconds: Int, qualityLabel: String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    var isVideoEnabled by remember { mutableStateOf(call.callType == "VIDEO") }
    var isMicMuted by remember { mutableStateOf(false) }
    var isSpeakerOn by remember { mutableStateOf(call.callType == "VIDEO") }
    var useFrontCamera by remember { mutableStateOf(true) }
    var availableCameraCount by remember { mutableIntStateOf(2) }
    var cameraRetryKey by remember { mutableIntStateOf(0) }
    var videoQuality by remember { mutableStateOf(VideoQualityPreset.FHD_1080P) }
    var callPhase by remember { mutableStateOf("Connecting…") }
    var ringbackDone by remember { mutableStateOf(false) }
    var callEnded by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var micLevel by remember { mutableFloatStateOf(0f) }
    var showInCallMessage by remember { mutableStateOf(false) }
    var quickMessageText by remember { mutableStateOf("") }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasCameraPermission = results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        hasAudioPermission = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (hasCameraPermission) {
            cameraError = null
            cameraRetryKey += 1
        }
    }

    val currentQualityLabel = if (isVideoEnabled) videoQuality.label else "48kHz HD Audio"

    fun finishCall() {
        if (callEnded) return
        callEnded = true
        onEndCall(elapsedSeconds, currentQualityLabel)
    }

    BackHandler { finishCall() }

    // Cancel any lingering call ringtone notification when entering the active call screen
    LaunchedEffect(Unit) {
        AppNotificationHelper.cancelCallNotification(context)
    }

    // Re-sync camera/mic permissions if the user grants them from Android Settings and returns
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val camGranted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                val micGranted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (camGranted && !hasCameraPermission) {
                    cameraError = null
                    cameraRetryKey += 1
                }
                hasCameraPermission = camGranted
                hasAudioPermission = micGranted
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Request required permissions for Video or Voice calls
    LaunchedEffect(call.callType) {
        val needed = buildList {
            if (call.callType == "VIDEO" && !hasCameraPermission) add(Manifest.permission.CAMERA)
            if (!hasAudioPermission) add(Manifest.permission.RECORD_AUDIO)
        }
        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    // Configure audio focus + AudioManager for communication mode & speaker/mute routing
    DisposableEffect(Unit) {
        val previousMode = audioManager.mode
        var focusRequest: AudioFocusRequest? = null
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
                focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                    .setAudioAttributes(attrs)
                    .setAcceptsDelayedFocusGain(false)
                    .setOnAudioFocusChangeListener { }
                    .build()
                audioManager.requestAudioFocus(focusRequest)
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(
                    null,
                    AudioManager.STREAM_VOICE_CALL,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
                )
            }
        }
        runCatching {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        }
        onDispose {
            runCatching { audioManager.isMicrophoneMute = false }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    audioManager.clearCommunicationDevice()
                } else {
                    @Suppress("DEPRECATION")
                    audioManager.isSpeakerphoneOn = false
                }
            }
            runCatching { audioManager.mode = previousMode }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
                } else {
                    @Suppress("DEPRECATION")
                    audioManager.abandonAudioFocus(null)
                }
            }
        }
    }

    LaunchedEffect(isMicMuted) {
        runCatching {
            audioManager.isMicrophoneMute = isMicMuted
        }
    }

    LaunchedEffect(isSpeakerOn) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (isSpeakerOn) {
                    val speaker = audioManager.availableCommunicationDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                    }
                    if (speaker != null) {
                        audioManager.setCommunicationDevice(speaker)
                    }
                } else {
                    val earpiece = audioManager.availableCommunicationDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                    }
                    if (earpiece != null) {
                        audioManager.setCommunicationDevice(earpiece)
                    } else {
                        audioManager.clearCommunicationDevice()
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = isSpeakerOn
            }
        }
    }

    // Live Firestore call status sync (for cloud calls) or fast local simulator timer
    LaunchedEffect(call.cloudCallId, cloudCallStatus) {
        if (call.cloudCallId != null) {
            when (cloudCallStatus) {
                "ACCEPTED" -> {
                    ringbackDone = true
                    callPhase = "Connected"
                    while (isActive) {
                        delay(1000)
                        elapsedSeconds += 1
                    }
                }
                "DECLINED" -> {
                    callPhase = "Call declined"
                    delay(900)
                    finishCall()
                }
                "ENDED" -> {
                    callPhase = "Call ended"
                    delay(600)
                    finishCall()
                }
                else -> {
                    callPhase = "Ringing ${call.contactName}…"
                    withContext(Dispatchers.Default) {
                        var tone: ToneGenerator? = null
                        try {
                            tone = ToneGenerator(AudioManager.STREAM_VOICE_CALL, 30)
                            while (isActive && !callEnded) {
                                tone.startTone(ToneGenerator.TONE_SUP_RINGTONE, 450)
                                delay(2200)
                            }
                        } catch (_: Exception) {
                            // Ignore tone failures on headless/muted devices
                        } finally {
                            runCatching { tone?.stopTone() }
                            runCatching { tone?.release() }
                        }
                    }
                }
            }
        } else {
            callPhase = "Connecting…"
            withContext(Dispatchers.Default) {
                var tone: ToneGenerator? = null
                try {
                    tone = ToneGenerator(AudioManager.STREAM_VOICE_CALL, 36)
                    tone.startTone(ToneGenerator.TONE_SUP_RINGTONE, 280)
                    delay(320)
                    tone.stopTone()
                } catch (_: Exception) {
                    delay(200)
                } finally {
                    runCatching { tone?.release() }
                }
            }
            ringbackDone = true
            callPhase = "Connected"
            while (isActive) {
                delay(1000)
                elapsedSeconds += 1
            }
        }
    }

    // Real live microphone RMS amplitude sampling (starts after ringback to avoid audio HAL conflicts)
    LaunchedEffect(hasAudioPermission, isMicMuted, ringbackDone) {
        if (!hasAudioPermission || isMicMuted || !ringbackDone) {
            micLevel = 0f
            return@LaunchedEffect
        }
        withContext(Dispatchers.IO) {
            val sampleRate = 16000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) return@withContext
            val bufferSize = minBuf.coerceAtLeast(2048)

            fun createAudioRecord(source: Int): AudioRecord? {
                return try {
                    val candidate = AudioRecord(
                        source,
                        sampleRate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        bufferSize
                    )
                    if (candidate.state == AudioRecord.STATE_INITIALIZED) {
                        candidate
                    } else {
                        runCatching { candidate.release() }
                        null
                    }
                } catch (_: Exception) {
                    null
                }
            }

            var record: AudioRecord? = null
            try {
                record = createAudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
                    ?: createAudioRecord(MediaRecorder.AudioSource.MIC)
                    ?: return@withContext
                record.startRecording()
                val buffer = ShortArray(256)
                while (isActive) {
                    val read = record.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var sum = 0.0
                        for (i in 0 until read) {
                            val v = buffer[i].toDouble()
                            sum += v * v
                        }
                        val rms = sqrt(sum / read)
                        val normalized = (rms / 7000.0).toFloat().coerceIn(0f, 1f)
                        micLevel = normalized
                    }
                    delay(35)
                }
            } catch (_: SecurityException) {
                micLevel = 0f
            } catch (_: Exception) {
                micLevel = 0f
            } finally {
                runCatching { record?.stop() }
                runCatching { record?.release() }
                micLevel = 0f
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A1D19), Color(0xFF091210), Color(0xFF050A09))
                )
            )
    ) {
        // Real high-resolution CameraX preview when video enabled & permitted
        if (isVideoEnabled && hasCameraPermission && cameraError == null) {
            val previewView = remember {
                PreviewView(context).apply {
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
            }

            DisposableEffect(useFrontCamera, videoQuality, lifecycleOwner, hasCameraPermission, cameraRetryKey) {
                var disposed = false
                var activeProvider: ProcessCameraProvider? = null
                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                val listener = Runnable {
                    if (disposed) return@Runnable
                    try {
                        val cameraProvider = cameraProviderFuture.get()
                        if (disposed) return@Runnable
                        activeProvider = cameraProvider

                        val hasFront = runCatching {
                            cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                        }.getOrDefault(false)
                        val hasBack = runCatching {
                            cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                        }.getOrDefault(false)
                        availableCameraCount = cameraProvider.availableCameraInfos.size

                        val selector = when {
                            useFrontCamera && hasFront -> CameraSelector.DEFAULT_FRONT_CAMERA
                            !useFrontCamera && hasBack -> CameraSelector.DEFAULT_BACK_CAMERA
                            hasFront -> CameraSelector.DEFAULT_FRONT_CAMERA
                            hasBack -> CameraSelector.DEFAULT_BACK_CAMERA
                            else -> cameraProvider.availableCameraInfos.firstOrNull()?.cameraSelector
                        }
                        if (selector == null) {
                            cameraError = "No camera found on this device"
                            return@Runnable
                        }

                        fun buildPreview(useTargetSize: Boolean): Preview {
                            val builder = Preview.Builder()
                            if (useTargetSize) {
                                videoQuality.size?.let { target ->
                                    val resSelector = ResolutionSelector.Builder()
                                        .setResolutionStrategy(
                                            ResolutionStrategy(
                                                target,
                                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
                                            )
                                        )
                                        .build()
                                    builder.setResolutionSelector(resSelector)
                                }
                            }
                            return builder.build().also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }
                        }

                        cameraProvider.unbindAll()
                        val bound = runCatching {
                            cameraProvider.bindToLifecycle(lifecycleOwner, selector, buildPreview(true))
                        }.isSuccess || runCatching {
                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(lifecycleOwner, selector, buildPreview(false))
                        }.isSuccess

                        cameraError = if (bound) null else "Camera unavailable on this device"
                    } catch (_: Exception) {
                        if (!disposed) {
                            cameraError = "Camera unavailable on this device"
                        }
                    }
                }
                cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))
                onDispose {
                    disposed = true
                    runCatching { activeProvider?.unbindAll() }
                }
            }

            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xB8071310), Color.Transparent, Color(0xD806110E))
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    color = Color(0x770B2923),
                    shape = RoundedCornerShape(50.dp),
                    border = BorderStroke(1.dp, EmeraldPrimaryDark.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = EmeraldPrimaryDark,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "E2EE · $currentQualityLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldPrimaryDark
                        )
                    }
                }

                // Video resolution quality switcher
                if (isVideoEnabled && hasCameraPermission && cameraError == null) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VideoQualityPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = videoQuality == preset,
                                onClick = { videoQuality = preset },
                                leadingIcon = if (preset != VideoQualityPreset.AUTO) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Hd,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                } else null,
                                label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color(0x550C1B17),
                                    labelColor = Color(0xFFDDEAE6),
                                    selectedContainerColor = EmeraldPrimaryDark,
                                    selectedLabelColor = Color(0xFF00241F),
                                    selectedLeadingIconColor = Color(0xFF00241F),
                                    iconColor = EmeraldPrimaryDark
                                ),
                                border = BorderStroke(1.dp, Color(0x44FFFFFF))
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                if (!isVideoEnabled || !hasCameraPermission || cameraError != null) {
                    MonogramAvatar(
                        name = call.contactName,
                        colorHex = call.avatarColorHex,
                        size = 112.dp
                    )
                    Spacer(Modifier.height(16.dp))
                }

                Text(
                    text = call.contactName,
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = call.contactPersonalId,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = Color(0xFFBED3CE)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (callPhase == "Connected") {
                        "${if (isVideoEnabled) "HD Video" else "HD Voice"} · ${AajViewModel.formatDuration(elapsedSeconds)}"
                    } else {
                        callPhase
                    },
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = EmeraldPrimaryDark
                )

                // Live microphone voice equalizer waveform
                Spacer(Modifier.height(14.dp))
                LiveVoiceWaveform(
                    level = micLevel,
                    isMuted = isMicMuted,
                    hasAudioPermission = hasAudioPermission
                )

                if ((isVideoEnabled && !hasCameraPermission) || !hasAudioPermission) {
                    Spacer(Modifier.height(16.dp))
                    Surface(
                        color = Color(0xAA162622),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = when {
                                    isVideoEnabled && !hasCameraPermission && !hasAudioPermission ->
                                        "Allow camera & microphone access for HD video & voice."
                                    isVideoEnabled && !hasCameraPermission ->
                                        "Allow camera access to enable HD video preview."
                                    else ->
                                        "Allow microphone access for HD voice & live audio meter."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFDDEAE6),
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = {
                                    val needed = buildList {
                                        if (isVideoEnabled && !hasCameraPermission) add(Manifest.permission.CAMERA)
                                        if (!hasAudioPermission) add(Manifest.permission.RECORD_AUDIO)
                                    }
                                    if (needed.isNotEmpty()) {
                                        permissionLauncher.launch(needed.toTypedArray())
                                    }
                                }
                            ) {
                                Text("Enable Permissions")
                            }
                        }
                    }
                } else if (cameraError != null && isVideoEnabled) {
                    Spacer(Modifier.height(12.dp))
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = cameraError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD5E3DF),
                            textAlign = TextAlign.Center
                        )
                        OutlinedButton(
                            onClick = {
                                cameraError = null
                                cameraRetryKey += 1
                            },
                            border = BorderStroke(1.dp, EmeraldPrimaryDark.copy(alpha = 0.7f)),
                            modifier = Modifier.testTag("retry_camera_button")
                        ) {
                            Text("Retry Camera", color = EmeraldPrimaryDark)
                        }
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Quick encrypted in-call messaging drawer
                AnimatedVisibility(visible = showInCallMessage) {
                    Surface(
                        color = Color(0xDD11221E),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, EmeraldPrimaryDark.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = quickMessageText,
                                onValueChange = { quickMessageText = it },
                                placeholder = {
                                    Text("Send encrypted message…", color = Color.White.copy(0.6f))
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = EmeraldPrimaryDark,
                                    unfocusedBorderColor = Color(0x44FFFFFF)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("in_call_message_input")
                            )
                            IconButton(
                                onClick = {
                                    if (quickMessageText.isNotBlank()) {
                                        onSendInCallMessage(quickMessageText)
                                        quickMessageText = ""
                                        showInCallMessage = false
                                    }
                                },
                                modifier = Modifier.testTag("in_call_send_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send in-call message",
                                    tint = EmeraldPrimaryDark
                                )
                            }
                            IconButton(onClick = { showInCallMessage = false }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close message box",
                                    tint = Color.White.copy(0.75f)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = if (call.cloudCallId != null) {
                        "Live call signaling & messages via Firebase · Camera/mic preview on-device."
                    } else {
                        "On-device HD calling simulator · Live camera, mic & audio routing."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.65f),
                    textAlign = TextAlign.Center
                )

                Surface(
                    color = Color(0xCC142420),
                    shape = RoundedCornerShape(32.dp),
                    border = BorderStroke(1.dp, Color(0x33FFFFFF))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CallControlButton(
                            icon = if (isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            label = if (isMicMuted) "Unmute" else "Mute",
                            isActive = isMicMuted,
                            onClick = { isMicMuted = !isMicMuted }
                        )
                        CallControlButton(
                            icon = if (isVideoEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                            label = "Video",
                            isActive = !isVideoEnabled,
                            onClick = {
                                isVideoEnabled = !isVideoEnabled
                                if (isVideoEnabled && !hasCameraPermission) {
                                    permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                                }
                            }
                        )
                        CallControlButton(
                            icon = Icons.Rounded.Cameraswitch,
                            label = "Flip",
                            isActive = false,
                            onClick = {
                                if (availableCameraCount > 1) {
                                    useFrontCamera = !useFrontCamera
                                } else {
                                    cameraError = null
                                    cameraRetryKey += 1
                                }
                            }
                        )
                        CallControlButton(
                            icon = if (isSpeakerOn) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                            label = "Speaker",
                            isActive = isSpeakerOn,
                            onClick = { isSpeakerOn = !isSpeakerOn }
                        )
                        CallControlButton(
                            icon = Icons.AutoMirrored.Rounded.Chat,
                            label = "Message",
                            isActive = showInCallMessage,
                            onClick = { showInCallMessage = !showInCallMessage }
                        )
                    }
                }

                Surface(
                    color = CallEndRed,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .clickable { finishCall() }
                        .testTag("end_call_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.CallEnd,
                            contentDescription = "End call",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveVoiceWaveform(
    level: Float,
    isMuted: Boolean,
    hasAudioPermission: Boolean
) {
    val multipliers = listOf(0.45f, 0.8f, 1.0f, 0.72f, 0.92f, 0.55f, 0.38f)
    Surface(
        color = Color(0x550E221D),
        shape = RoundedCornerShape(50.dp),
        border = BorderStroke(1.dp, Color(0x28FFFFFF))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = if (isMuted || !hasAudioPermission) Color(0xFF9EB2AC) else EmeraldPrimaryDark,
                modifier = Modifier.size(16.dp)
            )
            multipliers.forEach { mult ->
                val targetHeight = if (isMuted || !hasAudioPermission) {
                    4f
                } else {
                    (4f + level * mult * 18f).coerceIn(4f, 22f)
                }
                val animatedHeight by animateFloatAsState(
                    targetValue = targetHeight,
                    animationSpec = tween(durationMillis = 45),
                    label = "wave_bar"
                )
                Box(
                    modifier = Modifier
                        .width(3.5.dp)
                        .height(animatedHeight.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            if (isMuted || !hasAudioPermission) Color(0x66FFFFFF)
                            else EmeraldPrimaryDark
                        )
                )
            }
            Text(
                text = when {
                    isMuted -> "Muted"
                    !hasAudioPermission -> "Mic off"
                    else -> "48 kHz"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = Color(0xFFD5E6E1)
            )
        }
    }
}

@Composable
private fun CallControlButton(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (isActive) Color.White else Color(0x33FFFFFF),
        shape = CircleShape,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isActive) Color(0xFF0D1412) else Color.White,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}
