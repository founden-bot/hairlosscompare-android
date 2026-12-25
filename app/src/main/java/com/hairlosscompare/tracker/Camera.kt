package com.hairlosscompare.tracker

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FlashlightOff
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.max

@Composable
fun insets() = WindowInsets.safeDrawing.asPaddingValues()

/** Black, with a square in the middle: the camera's screen and the one that lines a photo up. */
@Composable
private fun Darkroom(content: @Composable ColumnScope.() -> Unit) = AppTheme(dark = true) {
    Surface(Modifier.fillMaxSize(), color = Color.Black, contentColor = Color.White) {
        Column(Modifier.padding(insets()).padding(16.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally, content)
    }
}

@Composable
private fun Round(icon: ImageVector, words: String, enabled: Boolean = true, onClick: () -> Unit) =
    Surface(onClick = onClick, enabled = enabled, shape = CircleShape, color = Color.White.copy(alpha = 0.14f), contentColor = Color.White.copy(alpha = if (enabled) 1f else 0.35f)) {
        Box(Modifier.size(48.dp), Alignment.Center) { Icon(icon, words) }
    }

/** How strongly the first photo shows over the new one. */
@Composable
private fun Faintness(value: Float, set: (Float) -> Unit) = Slider(
    value, set, Modifier.fillMaxWidth().semantics { contentDescription = "How strongly your first photo shows" }, valueRange = 0f..0.8f,
    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = 0.3f)),
)

/** The camera with the first photo of this place faintly over it. */
@Composable
fun CameraScreen(model: AppModel, page: Page.Camera) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val habits = remember { context.getSharedPreferences("camera", Context.MODE_PRIVATE) }
    val first = model.diary.shots(page.view).firstOrNull()
    val ghost by shotImage(model.diary, first?.id)
    val drawn = remember { if (storePictures) Photo.crown(0.42) else null }
    var allowed by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var trouble by remember { mutableStateOf<String?>(null) }
    var front by remember { mutableStateOf(false) }
    var lamp by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var faint by remember { mutableFloatStateOf(habits.getFloat("ghost", 0.35f)) }
    var wait by remember { mutableIntStateOf(habits.getInt("timer", 0)) }
    var left by remember { mutableIntStateOf(0) }
    var working by remember { mutableStateOf(false) }
    val square = remember { ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy(AspectRatio.RATIO_4_3, AspectRatioStrategy.FALLBACK_RULE_AUTO)).build() }
    val shutter = remember { ImageCapture.Builder().setResolutionSelector(square).setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build() }
    val screen = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER; implementationMode = PreviewView.ImplementationMode.COMPATIBLE } }

    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = it
        if (!it) trouble = "The camera is off for this app. Turn it on in your phone's settings: Apps, Hair Tracker, Permissions."
    }
    LaunchedEffect(Unit) {
        if (storePictures) return@LaunchedEffect
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) trouble = "This phone has no camera. Close this and add a photo from your library."
        else if (!allowed) ask.launch(Manifest.permission.CAMERA)
    }
    LaunchedEffect(allowed, front) {
        if (!allowed || storePictures) return@LaunchedEffect
        camera = null
        lamp = false
        runCatching {
            val provider = ProcessCameraProvider.awaitInstance(context)
            provider.unbindAll()
            val view = Preview.Builder().setResolutionSelector(square).build().also { it.surfaceProvider = screen.surfaceProvider }
            val wanted = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
            val side = if (provider.hasCamera(wanted)) wanted else provider.availableCameraInfos.first().cameraSelector
            camera = provider.bindToLifecycle(owner, side, view, shutter)
        }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; trouble = "The camera did not start. Close this and try again." }
    }
    DisposableEffect(Unit) { onDispose { runCatching { ProcessCameraProvider.getInstance(context).let { if (it.isDone) it.get().unbindAll() } } } }

    fun shoot() {
        if (working) return
        working = true
        scope.launch {
            if (wait > 0) {
                val sound = runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 60) }.getOrNull()
                for (second in wait downTo 1) { left = second; sound?.startTone(ToneGenerator.TONE_PROP_BEEP, 90); delay(1000) }
                left = 0
                sound?.release()
            }
            val image = shutter.shoot(context, mirrored = front)
            working = false
            if (image == null) trouble = "The photo was not taken. Close this and try again." else model.swap(Page.Align(page.view, image, Day.today, taken = true))
        }
    }

    Darkroom {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Round(Icons.Outlined.Close, "Close", onClick = model::back)
            Round(if (lamp) Icons.Outlined.FlashlightOn else Icons.Outlined.FlashlightOff, if (lamp) "Light off" else "Light on", enabled = camera?.cameraInfo?.hasFlashUnit() == true || storePictures) { lamp = !lamp; camera?.cameraControl?.enableTorch(lamp) }
            Surface(onClick = { wait = when (wait) { 0 -> 3; 3 -> 10; else -> 0 }; habits.edit { putInt("timer", wait) } }, shape = CircleShape, color = Color.White.copy(alpha = 0.14f), contentColor = Color.White) {
                val says = if (wait == 0) "Timer off" else "Timer $wait seconds"
                Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp).semantics(mergeDescendants = true) { contentDescription = says }, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Timer, null, Modifier.padding(end = 8.dp).size(20.dp))
                    Text(if (wait == 0) "Off" else "$wait s", fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Box(Modifier.weight(1f), Alignment.Center) {
            Box(Modifier.aspectRatio(1f).fillMaxSize().clipToBounds().background(Color(0xFF111414)).border(1.dp, Color.White.copy(alpha = 0.25f)), Alignment.Center) {
                val words = trouble
                when {
                    drawn != null -> Image(drawn.asImageBitmap(), null, Modifier.fillMaxSize().graphicsLayer { scaleX = 1.05f; scaleY = 1.05f; translationX = 24f; translationY = -18f }, contentScale = ContentScale.Crop)
                    words != null -> Text(words, Modifier.padding(28.dp), textAlign = TextAlign.Center)
                    allowed -> { AndroidView({ screen }, Modifier.fillMaxSize()); if (camera == null) CircularProgressIndicator(color = Color.White) }
                }
                ghost?.let { Image(it.asImageBitmap(), "Your first photo, faintly", Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = faint) }
                if (left > 0) Text("$left", fontSize = 110.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (first != null) Faintness(faint) { faint = it; habits.edit { putFloat("ghost", it) } }
        Text(if (first != null) "Move until it matches your first photo" else "Fill the square with the part you are treating", color = Color.White.copy(alpha = 0.8f), textAlign = TextAlign.Center)
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Spacer(Modifier.size(48.dp))
            val can = (camera != null && !working) || storePictures
            Surface(onClick = ::shoot, Modifier.semantics { contentDescription = "Take the photo" }, enabled = can, shape = CircleShape, color = Color.Transparent, border = androidx.compose.foundation.BorderStroke(4.dp, Color.White.copy(alpha = if (can) 1f else 0.35f))) {
                Box(Modifier.padding(8.dp).size(64.dp).background(Color.White.copy(alpha = if (can) 1f else 0.35f), CircleShape))
            }
            Round(Icons.Outlined.Cameraswitch, "Turn the camera", enabled = camera != null || storePictures) { front = !front }
        }
    }
}

private suspend fun ImageCapture.shoot(context: Context, mirrored: Boolean): Bitmap? {
    val raw = suspendCancellableCoroutine<Pair<ByteArray, Int>?> { answer ->
        takePicture(ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val bytes = image.planes[0].buffer.let { buffer -> ByteArray(buffer.remaining()).also(buffer::get) }
                val turned = image.imageInfo.rotationDegrees
                image.close()
                answer.resume(bytes to turned)
            }
            override fun onError(exception: ImageCaptureException) = answer.resume(null)
        })
    } ?: return null
    return withContext(Dispatchers.Default) {
        // The picture's own note of which way is up is read by Photo.open; a phone that leaves it out says so here.
        val noted = runCatching { androidx.exifinterface.media.ExifInterface(raw.first.inputStream()).rotationDegrees }.getOrDefault(0)
        val open = Photo.open(raw.first, mirrored = false) ?: return@withContext null
        val turn = android.graphics.Matrix().apply { if (raw.second != noted) postRotate((raw.second - noted).toFloat()); if (mirrored) postScale(-1f, 1f) }
        if (turn.isIdentity) open else Bitmap.createBitmap(open, 0, 0, open.width, open.height, turn, true)
    }
}

/** The new photo in a square, moved and zoomed under the first one until they match. */
@Composable
fun AlignScreen(model: AppModel, page: Page.Align) {
    val diary = model.diary
    val scope = rememberCoroutineScope()
    val first = diary.shots(page.view).firstOrNull()
    val ghost by shotImage(diary, first?.id)
    var day by remember { mutableStateOf(page.day) }
    var zoom by remember { mutableFloatStateOf(1f) }
    // How far it is moved, in shares of the square's side.
    var x by remember { mutableFloatStateOf(0f) }
    var y by remember { mutableFloatStateOf(0f) }
    var faint by remember { mutableFloatStateOf(0.4f) }
    var warning by remember { mutableStateOf<String?>(null) }
    var ready by remember { mutableStateOf<Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    val ratio = page.image.width.toFloat() / page.image.height
    val again = { if (page.taken) model.swap(Page.Camera(page.view)) else model.back() }

    fun keep(image: Bitmap) = scope.launch {
        if (diary.add(image, page.view, day) == null) { working = false; failed = true } else model.back()
    }
    fun save() {
        if (working) return
        working = true
        scope.launch {
            val square = withContext(Dispatchers.Default) { Photo.square(page.image, zoom, x, y) }
            val apart = first?.let { withContext(Dispatchers.Default) { Engine.apart(it.measure, Photo.measure(square)) } }
            if (apart == null) keep(square) else { ready = square; warning = apart; working = false }
        }
    }

    Darkroom {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            TextButton(onClick = again) { Text(if (page.taken) "Retake" else "Cancel", color = Color.White) }
            Text(if (first == null) "Your photo" else "Line it up", style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = ::save, enabled = !working) { Text("Save", color = Color.White, fontWeight = FontWeight.Bold) }
        }
        Box(Modifier.weight(1f), Alignment.Center) {
            Box(
                Modifier.aspectRatio(1f).fillMaxSize().clipToBounds().background(Color(0xFF111414)).semantics { contentDescription = "Your new photo" }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, by, _ ->
                            zoom = (zoom * by).coerceIn(1f, 5f)
                            val roomX = (max(1f, ratio) * zoom - 1) / 2
                            val roomY = (max(1f, 1 / ratio) * zoom - 1) / 2
                            x = (x + pan.x / size.width).coerceIn(-roomX, roomX)
                            y = (y + pan.y / size.height).coerceIn(-roomY, roomY)
                        }
                    },
            ) {
                Image(page.image.asImageBitmap(), null, Modifier.fillMaxSize().graphicsLayer {
                    scaleX = zoom * max(1f, ratio)
                    scaleY = zoom * max(1f, 1 / ratio)
                    translationX = x * size.width
                    translationY = y * size.height
                }, contentScale = ContentScale.FillBounds)
                ghost?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = faint) }
                Box(Modifier.fillMaxSize().border(1.dp, Color.White.copy(alpha = 0.25f)))
                if (working) CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
            }
        }
        if (first != null) Faintness(faint) { faint = it }
        Text(if (first != null) "Drag and pinch until it matches your first photo" else "Drag and pinch so the part you are treating fills the square", color = Color.White.copy(alpha = 0.8f), textAlign = TextAlign.Center)
        if (!page.taken) Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("Taken on"); DayButton(day) { day = it } }
    }
    warning?.let {
        AlertDialog(
            onDismissRequest = { warning = null }, title = { Text("Hard to compare") }, text = { Text("$it. The same place and the same light make a fair pair.") },
            confirmButton = { TextButton({ warning = null; again() }) { Text(if (page.taken) "Take it again" else "Back") } },
            dismissButton = { TextButton({ warning = null; working = true; ready?.let(::keep) }) { Text("Keep it anyway") } },
        )
    }
    if (failed) AlertDialog(onDismissRequest = { failed = false }, title = { Text("It could not be saved") }, text = { Text("Is this phone's storage full?") }, confirmButton = { TextButton({ failed = false }) { Text("OK") } })
}
