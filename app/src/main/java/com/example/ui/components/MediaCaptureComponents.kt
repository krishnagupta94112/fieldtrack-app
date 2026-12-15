package com.example.ui.components

import android.Manifest
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.ui.theme.*
import com.example.util.TimeAndGeoUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

@Composable
fun PhotoProofPickerCard(
    label: String,
    photoPath: String?,
    geoTagLat: Double?,
    geoTagLng: Double?,
    timezone: String,
    allowPdf: Boolean = false,
    onPhotoSelected: (String?) -> Unit
) {
    val context = LocalContext.current
    val glass = LocalGlassColors.current
    val scope = rememberCoroutineScope()
    var showCamera by remember { mutableStateOf(false) }
    var isProcessingPhoto by remember { mutableStateOf(false) }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) showCamera = true
    }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isProcessingPhoto = true
            scope.launch {
                val compressed = withContext(Dispatchers.IO) {
                    val copied = TimeAndGeoUtils.copyUriToAppUploads(context, uri, "photo")
                    copied?.let {
                        TimeAndGeoUtils.compressPhotoForUpload(
                            sourceFile = it,
                            geoLat = geoTagLat,
                            geoLng = geoTagLng,
                            capturedIso = TimeAndGeoUtils.nowUtcIso()
                        )
                    }
                }
                isProcessingPhoto = false
                if (compressed != null) {
                    onPhotoSelected(compressed.absolutePath)
                }
            }
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            isProcessingPhoto = true
            scope.launch {
                val prepared = withContext(Dispatchers.IO) {
                    val copied = TimeAndGeoUtils.copyUriToAppUploads(context, uri, "doc")
                    copied?.let {
                        TimeAndGeoUtils.compressPhotoForUpload(
                            sourceFile = it,
                            geoLat = geoTagLat,
                            geoLng = geoTagLng,
                            capturedIso = TimeAndGeoUtils.nowUtcIso()
                        )
                    }
                }
                isProcessingPhoto = false
                if (prepared != null) onPhotoSelected(prepared.absolutePath)
            }
        }
    }

    val openCamera = {
        if (TimeAndGeoUtils.hasCameraPermission(context)) showCamera = true
        else cameraPermLauncher.launch(Manifest.permission.CAMERA)
    }

    DashedUploadBox(
        accentColor = if (!photoPath.isNullOrBlank()) StatusWorkingGreen else AuroraCyan
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            if (geoTagLat != null && geoTagLng != null) {
                StatusPill(
                    label = "GPS Ready",
                    color = AuroraTeal,
                    icon = Icons.Filled.GpsFixed
                )
            }
        }

        if (geoTagLat != null && geoTagLng != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "GPS: ${String.format("%.4f, %.4f", geoTagLat, geoTagLng)}",
                style = MaterialTheme.typography.labelSmall,
                color = AuroraCyan,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.height(12.dp))

        if (isProcessingPhoto) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(glass.glassInput)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp, color = AuroraCyan)
                Text(
                    text = "Compressing & geo-tagging photo...",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textPrimary
                )
            }
        } else if (!photoPath.isNullOrBlank()) {
            val file = File(photoPath)
            val kbSize = (file.length() / 1024L).coerceAtLeast(1L)
            val isPdf = file.extension.equals("pdf", ignoreCase = true)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(glass.glassInput)
                    .border(1.dp, glass.glassBorderTop.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isPdf) {
                    GlassIconBadge(
                        icon = Icons.Filled.PictureAsPdf,
                        contentDescription = "PDF attached",
                        colors = listOf(StatusAmber, Color(0xFFEA580C)),
                        size = 56.dp
                    )
                } else {
                    AsyncImage(
                        model = file,
                        contentDescription = "Captured photo preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = file.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isPdf) "${kbSize} KB · Ready to upload" else "${kbSize} KB · Compressed & geo-tagged",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusWorkingGreen
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                CompactGradientPillButton(
                    text = "Retake",
                    icon = Icons.Filled.CameraAlt,
                    onClick = openCamera,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = { onPhotoSelected(null) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp), tint = StatusDangerRed)
                    Spacer(Modifier.width(6.dp))
                    Text("Remove", color = StatusDangerRed)
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(AuroraBlue, AuroraViolet)))
                    .border(1.2.dp, Color.White.copy(alpha = 0.50f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Tap Camera for live geo-tagged proof or pick from Gallery",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CompactGradientPillButton(
                    text = "Camera",
                    icon = Icons.Filled.CameraAlt,
                    onClick = openCamera,
                    modifier = Modifier.weight(1f),
                    tag = "camera_capture_button"
                )
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("gallery_pick_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(17.dp), tint = AuroraCyan)
                    Spacer(Modifier.width(6.dp))
                    Text("Gallery", color = glass.textPrimary)
                }
            }
            if (allowPdf) {
                Spacer(Modifier.height(6.dp))
                TextButton(
                    onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf", "image/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp), tint = AuroraCyan)
                    Spacer(Modifier.width(6.dp))
                    Text("Attach PDF / Receipt Document", color = AuroraCyan)
                }
            }
        }
    }

    if (showCamera) {
        CameraXCaptureDialog(
            geoLat = geoTagLat,
            geoLng = geoTagLng,
            timezone = timezone,
            onCaptured = { path ->
                showCamera = false
                onPhotoSelected(path)
            },
            onDismiss = { showCamera = false }
        )
    }
}

@Composable
fun CameraXCaptureDialog(
    geoLat: Double?,
    geoLng: Double?,
    timezone: String,
    onCaptured: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var captureError by remember { mutableStateOf<String?>(null) }
    var isCapturing by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AndroidView(
                factory = { ctx ->
                    val previewView = PreviewView(ctx)
                    val providerFuture = ProcessCameraProvider.getInstance(ctx)
                    providerFuture.addListener({
                        runCatching {
                            val provider = providerFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }
                            val capture = ImageCapture.Builder()
                                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                .build()
                            imageCapture = capture
                            provider.unbindAll()
                            provider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                capture
                            )
                        }.onFailure {
                            captureError = "Camera unavailable: ${it.message}"
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                },
                modifier = Modifier.fillMaxSize()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close camera", tint = Color.White)
                }
                if (geoLat != null && geoLng != null) {
                    StatusPill(
                        label = "GPS ${String.format("%.4f, %.4f", geoLat, geoLng)}",
                        color = StatusWorkingGreen
                    )
                }
            }

            if (captureError != null) {
                Text(
                    text = captureError!!,
                    color = StatusDangerRed,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                        .padding(16.dp)
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 32.dp)
            ) {
                FilledIconButton(
                    onClick = {
                        val cap = imageCapture ?: return@FilledIconButton
                        if (isCapturing) return@FilledIconButton
                        isCapturing = true
                        val dir = File(context.filesDir, "uploads").apply { mkdirs() }
                        val photoFile = File(dir, "capture-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(6)}.jpg")
                        val options = ImageCapture.OutputFileOptions.Builder(photoFile).build()
                        cap.takePicture(
                            options,
                            ContextCompat.getMainExecutor(context),
                            object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                    scope.launch {
                                        val compressed = withContext(Dispatchers.IO) {
                                            TimeAndGeoUtils.compressPhotoForUpload(
                                                sourceFile = photoFile,
                                                geoLat = geoLat,
                                                geoLng = geoLng,
                                                capturedIso = TimeAndGeoUtils.nowUtcIso()
                                            )
                                        }
                                        isCapturing = false
                                        onCaptured(compressed.absolutePath)
                                    }
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    isCapturing = false
                                    captureError = "Capture failed: ${exception.message}"
                                }
                            }
                        )
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White),
                    modifier = Modifier
                        .size(76.dp)
                        .border(4.dp, AuroraBlue, CircleShape)
                        .testTag("camera_shutter_button")
                ) {
                    if (isCapturing) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), color = AuroraBlue)
                    } else {
                        Icon(Icons.Filled.Camera, contentDescription = "Take Photo", tint = MidnightCanvas, modifier = Modifier.size(34.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun SignaturePadDialog(
    onSigned: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Capture Signature", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Sign inside the pad below.", style = MaterialTheme.typography.bodySmall)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White)
                        .border(1.5.dp, AuroraBlue.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { start ->
                                    currentStroke = listOf(start)
                                },
                                onDragEnd = {
                                    if (currentStroke.isNotEmpty()) {
                                        strokes.add(currentStroke)
                                        currentStroke = emptyList()
                                    }
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    currentStroke = currentStroke + change.position
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val allStrokes = strokes + listOf(currentStroke)
                        allStrokes.forEach { pts ->
                            if (pts.size > 1) {
                                val path = Path().apply {
                                    moveTo(pts.first().x, pts.first().y)
                                    for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                                }
                                drawPath(
                                    path = path,
                                    color = Color(0xFF0F172A),
                                    style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bmp = Bitmap.createBitmap(720, 360, Bitmap.Config.ARGB_8888)
                    val canvas = AndroidCanvas(bmp)
                    canvas.drawColor(android.graphics.Color.WHITE)
                    val paint = AndroidPaint().apply {
                        color = android.graphics.Color.rgb(15, 23, 42)
                        strokeWidth = 7f
                        style = AndroidPaint.Style.STROKE
                        strokeCap = AndroidPaint.Cap.ROUND
                        strokeJoin = AndroidPaint.Join.ROUND
                        isAntiAlias = true
                    }
                    strokes.forEach { pts ->
                        if (pts.size > 1) {
                            val p = AndroidPath().apply {
                                moveTo(pts.first().x, pts.first().y)
                                for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                            }
                            canvas.drawPath(p, paint)
                        }
                    }
                    val dir = File(context.filesDir, "uploads").apply { mkdirs() }
                    val out = File(dir, "sig-${System.currentTimeMillis()}.png")
                    FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
                    onSigned(out.absolutePath)
                },
                enabled = strokes.isNotEmpty()
            ) {
                Text("Save Signature")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { strokes.clear(); currentStroke = emptyList() }) { Text("Clear") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
