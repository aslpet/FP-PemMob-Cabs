package com.example.fp_cabs.ui.trip

import com.example.fp_cabs.ui.components.pressScale
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.LocalIndication
import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.camera.core.ImageCapture
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import com.example.fp_cabs.ui.components.rememberCabsHaptics
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.fp_cabs.R
import com.example.fp_cabs.data.local.TripPhotoEntity
import com.example.fp_cabs.sensor.CameraCaptureManager
import com.example.fp_cabs.ui.theme.LocalCabsColors
import com.example.fp_cabs.util.ResultCallback
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun CameraCaptureScreen(
    cameraManager: CameraCaptureManager,
    uid: String,
    itineraryId: String,
    dayNumber: Int,
    stopId: String?,
    stopName: String,
    lat: Double,
    lng: Double,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = rememberCabsHaptics()

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val previewView = remember { PreviewView(context) }
    var flashMode by remember { mutableIntStateOf(cameraManager.flashMode) }
    var isCapturing by remember { mutableStateOf(false) }

    DisposableEffect(hasPermission, lifecycleOwner) {
        if (hasPermission) {
            cameraManager.bindCamera(lifecycleOwner, previewView, object : ResultCallback<Boolean> {
                override fun onSuccess(result: Boolean) {}
                override fun onError(errorMessage: String) {
                    Toast.makeText(context, errorMessage, Toast.LENGTH_SHORT).show()
                }
            })
        }
        onDispose {
            cameraManager.unbind()
        }
    }

    // Latar kamera selalu hitam: ikon status bar dibuat terang selama layar ini terbuka.
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val wasLight = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = false
        onDispose { if (wasLight != null) controller.isAppearanceLightStatusBars = wasLight }
    }

    // Figma: kamera tetap terbuka setelah memotret; toast singkat + thumbnail foto terakhir.
    var lastPhotoPath by remember { mutableStateOf<String?>(null) }
    var savedToastKey by remember { mutableIntStateOf(0) }
    var showSavedToast by remember { mutableStateOf(false) }
    LaunchedEffect(savedToastKey) {
        if (savedToastKey > 0) {
            showSavedToast = true
            delay(2200)
            showSavedToast = false
        }
    }

    val onCameraColor = Color.White
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Text(
            text = stopName.ifBlank { "Dalam perjalanan" },
            style = MaterialTheme.typography.labelMedium,
            color = onCameraColor.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 72.dp, vertical = 6.dp)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 6.dp)
        ) {
            if (hasPermission) {
                AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Izin kamera diperlukan untuk mengambil foto kenangan perjalanan.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = onCameraColor,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text("Izinkan Kamera", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CameraCircleButton(onClick = onNavigateBack, size = 44.dp) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "Tutup kamera",
                        tint = onCameraColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                CameraCircleButton(onClick = { flashMode = cameraManager.cycleFlashMode() }, size = 44.dp) {
                    Icon(
                        imageVector = when (flashMode) {
                            ImageCapture.FLASH_MODE_ON -> Icons.Rounded.FlashOn
                            ImageCapture.FLASH_MODE_OFF -> Icons.Rounded.FlashOff
                            else -> Icons.Rounded.FlashAuto
                        },
                        contentDescription = "Ubah mode flash",
                        tint = onCameraColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = showSavedToast,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 40.dp)
            ) {
                Row(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.inverseSurface, CircleShape)
                        .padding(start = 16.dp, end = 18.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        tint = LocalCabsColors.current.success,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Foto tersimpan ke Album Recap",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.inverseOnSurface
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 40.dp, end = 40.dp, top = 32.dp, bottom = 40.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Thumbnail foto terakhir yang diambil di sesi ini.
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(MaterialTheme.shapes.small)
                    .border(1.5.dp, onCameraColor.copy(alpha = 0.6f), MaterialTheme.shapes.small)
                    .background(onCameraColor.copy(alpha = 0.12f))
            ) {
                lastPhotoPath?.let { path ->
                    AsyncImage(
                        model = File(path),
                        contentDescription = "Foto terakhir",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Tombol rana: cincin putih 76 dp dengan lingkaran 62 dp di dalamnya.
            val shutterPress = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .pressScale(shutterPress, pressedScale = 0.88f)
                    .size(76.dp)
                    .border(3.dp, onCameraColor, CircleShape)
                    .padding(7.dp)
                    .clip(CircleShape)
                    .background(if (hasPermission) onCameraColor else onCameraColor.copy(alpha = 0.4f))
                    .clickable(
                        interactionSource = shutterPress,
                        indication = LocalIndication.current,
                        enabled = hasPermission && !isCapturing,
                        onClickLabel = "Ambil foto",
                        role = Role.Button
                    ) {
                        haptics.tick()
                        isCapturing = true
                        cameraManager.capturePhoto(
                            uid,
                            itineraryId,
                            dayNumber,
                            stopId,
                            stopName,
                            lat,
                            lng,
                            object : ResultCallback<TripPhotoEntity> {
                                override fun onSuccess(result: TripPhotoEntity) {
                                    isCapturing = false
                                    haptics.success()
                                    lastPhotoPath = result.filePath
                                    savedToastKey++
                                }

                                override fun onError(errorMessage: String) {
                                    isCapturing = false
                                    Toast.makeText(context, errorMessage, Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                if (isCapturing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.dp,
                        color = Color.Black
                    )
                }
            }

            CameraCircleButton(
                onClick = { cameraManager.toggleLensFacing(lifecycleOwner, previewView) },
                size = 48.dp,
                enabled = hasPermission
            ) {
                Icon(
                    imageVector = Icons.Rounded.Cameraswitch,
                    contentDescription = "Ganti kamera",
                    tint = onCameraColor,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun CameraCircleButton(
    onClick: () -> Unit,
    size: Dp,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.16f))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
