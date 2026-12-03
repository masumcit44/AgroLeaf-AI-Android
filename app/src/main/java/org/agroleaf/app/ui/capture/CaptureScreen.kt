package org.agroleaf.app.ui.capture

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import android.util.Log
import android.view.Surface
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.agroleaf.app.R
import org.agroleaf.app.capture.AndroidImageSource
import org.agroleaf.app.capture.CaptureFiles
import org.agroleaf.app.capture.ImageInput
import org.agroleaf.app.capture.SampleImages

private const val TAG = "CaptureScreen"

/** Test tags for UI tests. */
object CaptureTags {
    const val SHUTTER = "capture_shutter"
    const val GALLERY = "capture_gallery"
    const val ALLOW_CAMERA = "capture_allow_camera"
    const val OPEN_SETTINGS = "capture_open_settings"
    const val ERROR = "capture_error"
    fun sample(id: String) = "capture_sample_$id"
}

/**
 * APP-CAM-001 image input screen: CameraX preview + capture (to app cache), Photo Picker
 * (no storage permission) and bundled sample photos.
 *
 * [onImage] receives one of:
 *  - `file://.../cache/captures/leaf_*.jpg` (camera),
 *  - a `content://` Photo Picker URI (already format/size-checked),
 *  - `file:///android_asset/samples/<file>.jpg` (sample).
 * Decode any of them with `container.imageSource.load(uri)` (AndroidImageSource): it downsamples
 * and applies EXIF, returning an upright bitmap.
 *
 * The CAMERA permission is requested only on this screen, after a rationale. If it is denied,
 * gallery and samples still work.
 */
@Composable
fun CaptureScreen(
    onImage: (Uri) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val validator = remember(context) { AndroidImageSource(context) }
    var error by remember { mutableStateOf<Int?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            when (validator.validate(uri)) {
                null -> {
                    error = null
                    onImage(uri)
                }
                ImageInput.Problem.UNSUPPORTED_FORMAT -> error = R.string.capture_err_invalid_format
                ImageInput.Problem.TOO_LARGE -> error = R.string.capture_err_file_too_large
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = onBack,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.capture_back)) }
            Text(
                text = stringResource(R.string.capture_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
        }

        CameraSection(
            onCaptured = {
                error = null
                onImage(it)
            },
            onCaptureFailed = { error = R.string.capture_failed },
        )

        OutlinedButton(
            onClick = {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(CaptureTags.GALLERY),
        ) {
            Text(stringResource(R.string.capture_gallery_btn))
        }

        error?.let {
            Text(
                text = stringResource(it),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .testTag(CaptureTags.ERROR)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        SampleRow(onSample = { sample -> onImage(SampleImages.uriString(sample.file).toUri()) })
    }
}

private enum class CameraPermission { UNKNOWN, GRANTED, DENIED }

@Composable
private fun CameraSection(onCaptured: (Uri) -> Unit, onCaptureFailed: () -> Unit) {
    val context = LocalContext.current
    val hasCamera = remember(context) {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    }
    if (!hasCamera) {
        Text(stringResource(R.string.capture_no_camera))
        return
    }

    fun granted() = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED

    var permission by rememberSaveable {
        mutableStateOf(if (granted()) CameraPermission.GRANTED else CameraPermission.UNKNOWN)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        permission = if (ok) CameraPermission.GRANTED else CameraPermission.DENIED
    }

    // Re-check on resume (the user may have granted it in system settings).
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (granted()) {
                    permission = CameraPermission.GRANTED
                } else if (permission == CameraPermission.GRANTED) {
                    permission = CameraPermission.DENIED
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    when (permission) {
        CameraPermission.GRANTED -> CameraPreviewWithShutter(onCaptured, onCaptureFailed)
        CameraPermission.UNKNOWN -> PermissionCard(
            text = stringResource(R.string.capture_permission_rationale),
            buttonText = stringResource(R.string.capture_permission_allow),
            buttonTag = CaptureTags.ALLOW_CAMERA,
            onClick = { launcher.launch(Manifest.permission.CAMERA) },
        )
        CameraPermission.DENIED -> {
            val activity = context.findActivity()
            val canAskAgain = activity?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) == true
            if (canAskAgain) {
                PermissionCard(
                    text = stringResource(R.string.capture_permission_denied),
                    buttonText = stringResource(R.string.capture_permission_allow),
                    buttonTag = CaptureTags.ALLOW_CAMERA,
                    onClick = { launcher.launch(Manifest.permission.CAMERA) },
                )
            } else {
                PermissionCard(
                    text = stringResource(R.string.capture_permission_denied),
                    buttonText = stringResource(R.string.capture_permission_open_settings),
                    buttonTag = CaptureTags.OPEN_SETTINGS,
                    onClick = {
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null),
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(intent) }
                    },
                )
            }
        }
    }
}

@Composable
private fun PermissionCard(text: String, buttonText: String, buttonTag: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.capture_permission_rationale_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(text, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Button(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp).testTag(buttonTag)) {
            Text(buttonText)
        }
    }
}

@Composable
private fun CameraPreviewWithShutter(onCaptured: (Uri) -> Unit, onCaptureFailed: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val imageCapture = remember {
        ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
    }
    var capturing by remember { mutableStateOf(false) }
    var cameraReady by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        var disposed = false
        future.addListener({
            if (disposed) return@addListener
            runCatching {
                val p = future.get()
                provider = p
                val preview = Preview.Builder().build()
                preview.setSurfaceProvider(previewView.surfaceProvider)
                val selector = if (p.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                    CameraSelector.DEFAULT_BACK_CAMERA
                } else {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                }
                p.unbindAll()
                p.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
                cameraReady = true
            }.onFailure {
                Log.w(TAG, "camera bind failed", it)
                onCaptureFailed()
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            disposed = true
            provider?.unbindAll()
        }
    }

    val previewCd = stringResource(R.string.capture_camera_preview)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black),
    ) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize().semantics { contentDescription = previewCd },
        )
        LeafFramingOverlay(Modifier.fillMaxSize())
        Text(
            text = stringResource(R.string.capture_framing_hint),
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
        )
        if (capturing) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        }
    }

    Button(
        enabled = cameraReady && !capturing,
        onClick = {
            capturing = true
            val file = CaptureFiles.newCaptureFile(context)
            imageCapture.targetRotation = previewView.display?.rotation ?: Surface.ROTATION_0
            imageCapture.takePicture(
                ImageCapture.OutputFileOptions.Builder(file).build(),
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                        capturing = false
                        onCaptured(Uri.fromFile(file))
                    }

                    override fun onError(exception: ImageCaptureException) {
                        capturing = false
                        Log.w(TAG, "capture failed", exception)
                        onCaptureFailed()
                    }
                },
            )
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(CaptureTags.SHUTTER),
    ) {
        Text(
            stringResource(if (capturing) R.string.capture_capturing else R.string.capture_take_photo),
        )
    }
}

/** Dims everything outside a tall rounded frame, where the user places one rice leaf. */
@Composable
private fun LeafFramingOverlay(modifier: Modifier = Modifier) {
    val cd = stringResource(R.string.capture_framing_overlay)
    Canvas(modifier = modifier.semantics { contentDescription = cd }) {
        val frameW = size.width * 0.72f
        val frameH = size.height * 0.78f
        val left = (size.width - frameW) / 2f
        val top = (size.height - frameH) / 2f - size.height * 0.04f
        val radius = CornerRadius(24.dp.toPx())
        val frame = RoundRect(left, top, left + frameW, top + frameH, radius)
        val dim = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(androidx.compose.ui.geometry.Rect(Offset.Zero, size))
            addRoundRect(frame)
        }
        drawPath(dim, Color.Black.copy(alpha = 0.45f))
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(left, top),
            size = Size(frameW, frameH),
            cornerRadius = radius,
            style = Stroke(width = 3.dp.toPx()),
        )
    }
}

@Composable
private fun SampleRow(onSample: (SampleImages.Sample) -> Unit) {
    Text(
        text = stringResource(R.string.capture_sample_heading),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
    )
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(SampleImages.all, key = { it.id }) { sample ->
            SampleThumb(sample, onClick = { onSample(sample) })
        }
    }
    Text(
        text = stringResource(R.string.capture_sample_credit),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SampleThumb(sample: SampleImages.Sample, onClick: () -> Unit) {
    val context = LocalContext.current
    val thumb by produceState<Bitmap?>(initialValue = null, sample.file) {
        value = withContext(Dispatchers.IO) { loadThumbnail(context, sample.file) }
    }
    val cd = stringResource(R.string.capture_sample_cd, sample.id.replace('_', ' '))
    Box(
        modifier = Modifier
            .size(88.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .testTag(CaptureTags.sample(sample.id))
            .semantics { contentDescription = cd },
    ) {
        thumb?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private fun loadThumbnail(context: Context, file: String): Bitmap? = runCatching {
    context.assets.open(SampleImages.assetPath(file)).use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 4 })
    }
}.getOrNull()

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
