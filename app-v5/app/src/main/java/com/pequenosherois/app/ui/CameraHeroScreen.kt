package com.pequenosherois.app.ui

import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.pequenosherois.app.model.ParentSettings
import com.pequenosherois.app.model.VisionFrameState
import com.pequenosherois.app.vision.VisionAnalyzer
import kotlinx.coroutines.delay
import java.util.concurrent.Executors

@Composable
fun CameraHeroScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var settings by remember { mutableStateOf(ParentSettings()) }
    var frameState by remember { mutableStateOf(VisionFrameState()) }
    var lastHeroActivationMs by remember { mutableLongStateOf(0L) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showParentSheet by remember { mutableStateOf(false) }

    var isHoldingParentButton by remember { mutableStateOf(false) }
    var parentHoldProgress by remember { mutableFloatStateOf(0f) }

    // Atualiza relogio continuamente (suave para a animacao de teia na tela)
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(50L)
        }
    }

    LaunchedEffect(isHoldingParentButton) {
        if (isHoldingParentButton) {
            val start = System.currentTimeMillis()
            while (isHoldingParentButton) {
                val elapsed = System.currentTimeMillis() - start
                parentHoldProgress = (elapsed / 3000f).coerceIn(0f, 1f)
                if (elapsed >= 3000L) {
                    showParentSheet = true
                    isHoldingParentButton = false
                    parentHoldProgress = 0f
                    break
                }
                delay(40L)
            }
        } else {
            parentHoldProgress = 0f
        }
    }

    val timeoutMs = settings.timeoutMinutes * 60_000L
    val remainingMs = (timeoutMs - (nowMs - lastHeroActivationMs)).coerceAtLeast(0L)
    val isHeroModeActive = lastHeroActivationMs > 0L && remainingMs > 0L
    val energyFraction = if (isHeroModeActive) (remainingMs.toFloat() / timeoutMs.toFloat()).coerceIn(0f, 1f) else 0f

    // Distorcao de "ficar grande e musculoso": alarga bastante na horizontal + cresce + perspectiva 3D!
    val isBigActive = isHeroModeActive && frameState.activePowers.isBigStrong
    val strongScaleX by animateFloatAsState(
        targetValue = if (isBigActive) 1.48f else 1.0f,
        animationSpec = spring(dampingRatio = 0.48f, stiffness = 220f),
        label = "strongScaleX"
    )
    val strongScaleY by animateFloatAsState(
        targetValue = if (isBigActive) 1.24f else 1.0f,
        animationSpec = spring(dampingRatio = 0.48f, stiffness = 220f),
        label = "strongScaleY"
    )
    val strongTiltX by animateFloatAsState(
        targetValue = if (isBigActive) -7f else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 220f),
        label = "strongTiltX"
    )

    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val visionAnalyzer = remember {
        VisionAnalyzer(
            context = context,
            getSettings = { settings },
            isHeroModeActive = {
                val currentTimeout = settings.timeoutMinutes * 60_000L
                lastHeroActivationMs > 0L && (System.currentTimeMillis() - lastHeroActivationMs) < currentTimeout
            },
            onFrameAnalyzed = { newState ->
                ContextCompat.getMainExecutor(context).execute {
                    if (newState.isChewingNow) {
                        lastHeroActivationMs = System.currentTimeMillis()
                    }
                    frameState = newState
                }
            }
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            visionAnalyzer.close()
            cameraExecutor.shutdown()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Container da camera + overlay que cresce junto no poder "Ficar grande e musculoso"
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(scaleX = strongScaleX, scaleY = strongScaleY, rotationX = strongTiltX)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    }

                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        try {
                            val cameraProvider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }
                            val imageAnalysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                                .also {
                                    it.setAnalyzer(cameraExecutor, visionAnalyzer)
                                }

                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_FRONT_CAMERA,
                                preview,
                                imageAnalysis
                            )
                        } catch (e: Exception) {
                            Log.e("CameraHeroScreen", "Erro ao iniciar camera", e)
                        }
                    }, ContextCompat.getMainExecutor(ctx))

                    previewView
                }
            )

            HeroOverlayCanvas(
                frameState = frameState,
                selectedHero = settings.selectedHero,
                isHeroModeActive = isHeroModeActive,
                nowMs = nowMs,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Barra superior: Energia de Heroi + Botao discreto dos Pais (segurar 3s)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(top = 42.dp, start = 16.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x990D1B2A))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = if (isHeroModeActive) Color(0xFFFFD600) else Color(0xFFB0BEC5),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isHeroModeActive) {
                            val mins = (remainingMs / 60_000L).toInt()
                            val secs = ((remainingMs % 60_000L) / 1000L).toInt()
                            "${settings.selectedHero.displayName} • %d:%02d".format(mins, secs)
                        } else {
                            "Energia de Herói"
                        },
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                LinearProgressIndicator(
                    progress = { energyFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (isHeroModeActive) settings.selectedHero.accentColor else Color(0xFF546E7A),
                    trackColor = Color(0x55FFFFFF)
                )
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color(0x880D1B2A))
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                isHoldingParentButton = true
                                tryAwaitRelease()
                                isHoldingParentButton = false
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                if (parentHoldProgress > 0f) {
                    CircularProgressIndicator(
                        progress = { parentHoldProgress },
                        modifier = Modifier.size(44.dp),
                        color = Color(0xFFFFD600),
                        strokeWidth = 4.dp
                    )
                }
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Área dos Pais (segure 3 segundos)",
                    tint = Color(0xCCFFFFFF),
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        // Mensagem ludica na base
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 36.dp, start = 20.dp, end = 20.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xAA0D1B2A))
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Text(
                text = frameState.statusMessage,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }

    if (showParentSheet) {
        ParentsSettingsSheet(
            settings = settings,
            onUpdateSettings = { settings = it },
            onTestHeroNow = { lastHeroActivationMs = System.currentTimeMillis() },
            onDismiss = { showParentSheet = false }
        )
    }
}
