package com.example.aiobjectdetector

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Bundle
import android.widget.FrameLayout

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts

import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width

import androidx.compose.material3.Button
import androidx.compose.material3.Slider
import androidx.compose.material3.Text

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope

import com.example.aiobjectdetector.ui.theme.AIObjectDetectorTheme

import kotlinx.coroutines.launch

import java.util.concurrent.Executors

import android.content.ContentValues
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape


class MainActivity : ComponentActivity() {

    private val settingsManager by lazy {
        SettingsManager(this)
    }

    private var currentConfidenceThreshold = 0.70f
    private var currentInferenceFps = 10

    private val cameraPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->

            if (granted) {
                showCamera(
                    currentConfidenceThreshold,
                    currentInferenceFps
                )
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        lifecycleScope.launch {

            val settings =
                settingsManager.loadSettings()

            currentConfidenceThreshold =
                settings.first

            currentInferenceFps =
                settings.second

            showHome(
                currentConfidenceThreshold,
                currentInferenceFps
            )
        }
    }

    private fun showHome(
        confidenceThreshold: Float,
        inferenceFps: Int
    ) {
        currentConfidenceThreshold =
            confidenceThreshold

        currentInferenceFps =
            inferenceFps

        setContent {

            AIObjectDetectorTheme {

                HomeScreen(
                    confidenceThreshold =
                        confidenceThreshold,

                    inferenceFps =
                        inferenceFps,

                    onStartDetection = {

                        startDetection(
                            confidenceThreshold,
                            inferenceFps
                        )
                    },

                    onOpenSettings = {

                        showSettings(
                            confidenceThreshold,
                            inferenceFps
                        )
                    }
                )
            }
        }
    }

    private fun startDetection(
        confidenceThreshold: Float,
        inferenceFps: Int
    ) {
        currentConfidenceThreshold =
            confidenceThreshold

        currentInferenceFps =
            inferenceFps

        if (
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        ) {

            showCamera(
                confidenceThreshold,
                inferenceFps
            )

        } else {

            cameraPermissionLauncher.launch(
                Manifest.permission.CAMERA
            )
        }
    }

    private fun showCamera(
        confidenceThreshold: Float,
        inferenceFps: Int
    ) {
        currentConfidenceThreshold =
            confidenceThreshold

        currentInferenceFps =
            inferenceFps

        setContent {

            AIObjectDetectorTheme {

                val detector =
                    remember {

                        ObjectDetector(
                            this@MainActivity,
                            confidenceThreshold
                        )
                    }

                var detections by remember {

                    mutableStateOf<List<Detection>>(
                        emptyList()
                    )
                }
                var cameraView by remember {
                    mutableStateOf<FrameLayout?>(null)
                }

                BackHandler {

                    showHome(
                        confidenceThreshold,
                        inferenceFps
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                ) {

                    CameraPreview(
                        detector = detector,
                        detections = detections,
                        inferenceFps = inferenceFps,
                        onDetections = { newDetections ->
                            detections = newDetections
                        },
                        onCameraViewReady = { view ->
                            cameraView = view
                        }
                    )

                    DetectionLabels(
                        detections = detections,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(16.dp)
                    )

                    DetectionInfo(
                        detections = detections,
                        confidenceThreshold = confidenceThreshold,
                        inferenceFps = inferenceFps,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(16.dp)
                    )

                    // Botón volver
                    Button(
                        onClick = {
                            showHome(
                                confidenceThreshold,
                                inferenceFps
                            )
                        },
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(
                                start = 20.dp,
                                bottom = 24.dp
                            )
                    ) {
                        Text("Volver")
                    }

                    // Botón de captura
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 18.dp)
                            .height(76.dp)
                            .width(76.dp)
                            .background(
                                color = Color.White,
                                shape = androidx.compose.foundation.shape.CircleShape
                            )
                            .padding(6.dp)
                            .background(
                                color = Color.Black,
                                shape = androidx.compose.foundation.shape.CircleShape
                            )
                            .padding(6.dp)
                            .background(
                                color = Color.White,
                                shape = androidx.compose.foundation.shape.CircleShape
                            )
                            .clickable {
                                cameraView?.let {
                                    captureCameraView(it)
                                }
                            }
                    )
                }
            }
        }
    }
    private fun captureCameraView(view: FrameLayout) {

        val previewView =
            view.getChildAt(0) as? androidx.camera.view.PreviewView

        val overlay =
            view.getChildAt(1)

        if (previewView == null) {
            Toast.makeText(
                this,
                "No se pudo acceder a la cámara",
                Toast.LENGTH_SHORT
            ).show()

            return
        }

        val width = previewView.width
        val height = previewView.height

        if (width <= 0 || height <= 0) {
            Toast.makeText(
                this,
                "La cámara todavía no está preparada",
                Toast.LENGTH_SHORT
            ).show()

            return
        }

        val cameraBitmap = Bitmap.createBitmap(
            width,
            height,
            Bitmap.Config.ARGB_8888
        )

        previewView.bitmap?.let {
            // No usamos este bitmap porque puede no contener
            // correctamente la Surface de la cámara.
        }

        try {

            // PreviewView puede usar SurfaceView, por lo que
            // necesitamos su contenido real para la captura.
            val surfaceView =
                previewView.getChildAt(0)
                        as? android.view.SurfaceView

            if (surfaceView == null) {

                Toast.makeText(
                    this,
                    "No se pudo obtener la superficie de la cámara",
                    Toast.LENGTH_SHORT
                ).show()

                return
            }

            val handler =
                android.os.Handler(
                    android.os.Looper.getMainLooper()
                )

            android.view.PixelCopy.request(
                surfaceView,
                cameraBitmap,
                { result ->

                    if (
                        result != android.view.PixelCopy.SUCCESS
                    ) {

                        Toast.makeText(
                            this,
                            "No se pudo capturar la cámara",
                            Toast.LENGTH_SHORT
                        ).show()

                        return@request
                    }

                    // Dibujamos las detecciones encima
                    // de la imagen capturada.
                    val finalBitmap =
                        cameraBitmap.copy(
                            Bitmap.Config.ARGB_8888,
                            true
                        )

                    val canvas =
                        android.graphics.Canvas(
                            finalBitmap
                        )

                    overlay.draw(canvas)

                    saveCapturedBitmap(
                        finalBitmap
                    )

                },
                handler
            )

        } catch (e: Exception) {

            e.printStackTrace()

            Toast.makeText(
                this,
                "Error al capturar la imagen",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun showSettings(
        confidenceThreshold: Float,
        inferenceFps: Int
    ) {
        currentConfidenceThreshold =
            confidenceThreshold

        currentInferenceFps =
            inferenceFps

        setContent {

            AIObjectDetectorTheme {

                var currentThreshold by remember {

                    mutableStateOf(
                        confidenceThreshold
                    )
                }

                var currentFps by remember {

                    mutableStateOf(
                        inferenceFps
                    )
                }

                BackHandler {

                    saveAndReturnHome(
                        currentThreshold,
                        currentFps
                    )
                }

                SettingsScreen(

                    confidenceThreshold =
                        currentThreshold,

                    onConfidenceChanged = {
                        currentThreshold =
                            it
                    },

                    inferenceFps =
                        currentFps,

                    onInferenceFpsChanged = {
                        currentFps =
                            it
                    },

                    onBack = {

                        saveAndReturnHome(
                            currentThreshold,
                            currentFps
                        )
                    }
                )
            }
        }
    }

    private fun saveCapturedBitmap(
        bitmap: Bitmap
    ) {

        val filename =
            "AI_Detection_${
                System.currentTimeMillis()
            }.jpg"

        val contentValues =
            ContentValues().apply {

                put(
                    MediaStore.Images.Media.DISPLAY_NAME,
                    filename
                )

                put(
                    MediaStore.Images.Media.MIME_TYPE,
                    "image/jpeg"
                )

                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "Pictures/AI Object Detector"
                )
            }

        val resolver =
            contentResolver

        val uri =
            resolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                contentValues
            )

        if (uri == null) {

            Toast.makeText(
                this,
                "No se pudo guardar la imagen",
                Toast.LENGTH_SHORT
            ).show()

            return
        }

        try {

            val outputStream =
                resolver.openOutputStream(uri)

            if (outputStream == null) {

                resolver.delete(
                    uri,
                    null,
                    null
                )

                Toast.makeText(
                    this,
                    "No se pudo guardar la imagen",
                    Toast.LENGTH_SHORT
                ).show()

                return
            }

            outputStream.use {

                bitmap.compress(
                    Bitmap.CompressFormat.JPEG,
                    95,
                    it
                )
            }

            Toast.makeText(
                this,
                "Imagen guardada",
                Toast.LENGTH_SHORT
            ).show()

        } catch (e: Exception) {

            resolver.delete(
                uri,
                null,
                null
            )

            e.printStackTrace()

            Toast.makeText(
                this,
                "Error al guardar la imagen",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun saveAndReturnHome(
        confidenceThreshold: Float,
        inferenceFps: Int
    ) {

        currentConfidenceThreshold =
            confidenceThreshold

        currentInferenceFps =
            inferenceFps

        lifecycleScope.launch {

            settingsManager.saveSettings(
                confidenceThreshold,
                inferenceFps
            )

            showHome(
                confidenceThreshold,
                inferenceFps
            )
        }
    }
}


@Composable
fun HomeScreen(
    confidenceThreshold: Float,
    inferenceFps: Int,
    onStartDetection: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF101010))
    ) {

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 32.dp,
                    vertical = 48.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Text(
                text = "◉",
                color = Color(0xFF4CAF50),
                fontSize = 56.sp
            )

            Spacer(
                modifier = Modifier.height(16.dp)
            )

            Text(
                text = "AI OBJECT DETECTOR",
                color = Color.White,
                fontSize = 28.sp
            )

            Spacer(
                modifier = Modifier.height(8.dp)
            )

            Text(
                text = "Detección inteligente en tiempo real",
                color = Color.LightGray,
                fontSize = 16.sp
            )

            Spacer(
                modifier = Modifier.height(48.dp)
            )

            Button(
                onClick = onStartDetection,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Text(
                    text = "▶  Iniciar detección",
                    fontSize = 17.sp
                )
            }

            Spacer(
                modifier = Modifier.height(14.dp)
            )

            Button(
                onClick = onOpenSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Text(
                    text = "⚙  Ajustes",
                    fontSize = 17.sp
                )
            }

            Spacer(
                modifier = Modifier.height(48.dp)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Color(0xFF1A1A1A)
                    )
                    .padding(20.dp)
            ) {

                Text(
                    text = "Configuración actual",
                    color = Color.White,
                    fontSize = 17.sp
                )

                Spacer(
                    modifier = Modifier.height(12.dp)
                )

                Text(
                    text = "Confianza mínima: ${
                        (confidenceThreshold * 100).toInt()
                    } %",
                    color = Color.LightGray
                )

                Spacer(
                    modifier = Modifier.height(6.dp)
                )

                Text(
                    text = "Inferencia: $inferenceFps FPS",
                    color = Color.LightGray
                )
            }
        }

        Text(
            text = "YOLO11n  •  ONNX Runtime  •  v1.0",
            color = Color.Gray,
            fontSize = 12.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp)
        )
    }
}


@Composable
fun SettingsScreen(
    confidenceThreshold: Float,
    onConfidenceChanged: (Float) -> Unit,

    inferenceFps: Int,
    onInferenceFpsChanged: (Int) -> Unit,

    onBack: () -> Unit
) {

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(
                    Color(0xFF101010)
                )
                .padding(24.dp),

        horizontalAlignment =
            Alignment.CenterHorizontally
    ) {

        Text(
            text =
                "AJUSTES",

            color =
                Color.White,

            fontSize =
                28.sp
        )

        Spacer(
            modifier =
                Modifier.height(40.dp)
        )

        Text(
            text =
                "Confianza mínima",

            color =
                Color.White,

            fontSize =
                18.sp
        )

        Spacer(
            modifier =
                Modifier.height(12.dp)
        )

        Text(
            text =
                "${(confidenceThreshold * 100).toInt()} %",

            color =
                Color.LightGray,

            fontSize =
                22.sp
        )

        Slider(
            value =
                confidenceThreshold,

            onValueChange =
                onConfidenceChanged,

            valueRange =
                0.30f..0.90f,

            steps =
                11
        )

        Spacer(
            modifier =
                Modifier.height(40.dp)
        )

        Text(
            text =
                "Inferencias por segundo",

            color =
                Color.White,

            fontSize =
                18.sp
        )

        Spacer(
            modifier =
                Modifier.height(12.dp)
        )

        Text(
            text =
                "$inferenceFps FPS",

            color =
                Color.LightGray,

            fontSize =
                22.sp
        )

        Slider(
            value =
                inferenceFps.toFloat(),

            onValueChange = {

                onInferenceFpsChanged(
                    it.toInt()
                )
            },

            valueRange =
                5f..20f,

            steps =
                2
        )

        Spacer(
            modifier =
                Modifier.height(40.dp)
        )

        Button(
            onClick =
                onBack
        ) {

            Text(
                text =
                    "Volver"
            )
        }
    }
}


@Composable
fun DetectionLabels(
    detections: List<Detection>,
    modifier: Modifier = Modifier
) {

    if (detections.isEmpty()) {
        return
    }

    Column(
        modifier =
            modifier
                .background(
                    Color.Black.copy(
                        alpha = 0.6f
                    )
                )
                .padding(12.dp)
    ) {

        detections.forEach { detection ->

            Text(
                text =
                    "${detection.className} ${
                        (detection.confidence * 100)
                            .toInt()
                    }%",

                color =
                    Color.White
            )
        }
    }
}


@Composable
fun DetectionInfo(
    detections: List<Detection>,
    confidenceThreshold: Float,
    inferenceFps: Int,
    modifier: Modifier = Modifier
) {

    Column(
        modifier =
            modifier
                .background(
                    Color.Black.copy(
                        alpha = 0.65f
                    )
                )
                .padding(12.dp)
    ) {

        Text(
            text =
                "Objetos: ${detections.size}",

            color =
                Color.White
        )

        Text(
            text =
                "Confianza: ${
                    (confidenceThreshold * 100)
                        .toInt()
                }%",

            color =
                Color.LightGray
        )

        Text(
            text =
                "IA: $inferenceFps FPS",

            color =
                Color.LightGray
        )
    }
}


@Composable
fun CameraPreview(
    detector: ObjectDetector,
    detections: List<Detection>,
    inferenceFps: Int,
    onDetections: (List<Detection>) -> Unit,
    onCameraViewReady: (FrameLayout) -> Unit
){

    val context =
        androidx.compose.ui.platform.LocalContext.current

    val lifecycleOwner =
        LocalLifecycleOwner.current

    val previewView =
        remember {
            PreviewView(context)
        }

    val overlay =
        remember {
            BoundingBoxOverlay(context)
        }

    val analysisExecutor =
        remember {
            Executors.newSingleThreadExecutor()
        }

    DisposableCameraEffect(
        previewView =
            previewView,

        detector =
            detector,

        lifecycleOwner =
            lifecycleOwner,

        analysisExecutor =
            analysisExecutor,

        inferenceFps =
            inferenceFps,

        onDetections =
            onDetections
    )

    val cameraContainer = remember {
        FrameLayout(context)
    }
    AndroidView(
        factory = {

            FrameLayout(context).apply {

                addView(
                    previewView,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )

                addView(
                    overlay,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )

                onCameraViewReady(this)
            }
        },

        update = {
            overlay.setDetections(detections)
        },

        modifier = Modifier.fillMaxSize()
    )
}


@Composable
private fun DisposableCameraEffect(
    previewView: PreviewView,
    detector: ObjectDetector,
    lifecycleOwner:
    androidx.lifecycle.LifecycleOwner,

    analysisExecutor:
    java.util.concurrent.ExecutorService,

    inferenceFps: Int,

    onDetections:
        (List<Detection>) -> Unit
) {

    val context =
        androidx.compose.ui.platform.LocalContext.current

    val mainExecutor =
        ContextCompat.getMainExecutor(
            context
        )

    androidx.compose.runtime.DisposableEffect(
        Unit
    ) {

        val cameraProviderFuture =
            ProcessCameraProvider.getInstance(
                context
            )

        cameraProviderFuture.addListener({

            val cameraProvider =
                cameraProviderFuture.get()

            val preview =
                Preview.Builder()
                    .build()
                    .also {

                        it.surfaceProvider =
                            previewView.surfaceProvider
                    }

            val imageAnalysis =
                ImageAnalysis.Builder()
                    .setBackpressureStrategy(
                        ImageAnalysis
                            .STRATEGY_KEEP_ONLY_LATEST
                    )
                    .build()

            val safeFps =
                inferenceFps.coerceAtLeast(1)

            val inferenceInterval =
                1000L / safeFps

            var lastInferenceTime = 0L

            imageAnalysis.setAnalyzer(
                analysisExecutor
            ) { imageProxy ->

                val currentTime =
                    System.currentTimeMillis()

                if (
                    currentTime -
                    lastInferenceTime <
                    inferenceInterval
                ) {

                    imageProxy.close()

                    return@setAnalyzer
                }

                lastInferenceTime =
                    currentTime

                try {

                    val bitmap =
                        imageProxy.toBitmap()

                    val rotatedBitmap =
                        rotateBitmap(
                            bitmap,
                            imageProxy
                                .imageInfo
                                .rotationDegrees
                        )

                    val detections =
                        detector.detect(
                            rotatedBitmap
                        )

                    mainExecutor.execute {

                        onDetections(
                            detections
                        )
                    }

                } catch (e: Exception) {

                    e.printStackTrace()

                } finally {

                    imageProxy.close()
                }
            }

            val cameraSelector =
                CameraSelector.DEFAULT_BACK_CAMERA

            try {

                cameraProvider.unbindAll()

                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    preview,
                    imageAnalysis
                )

            } catch (e: Exception) {

                e.printStackTrace()
            }

        }, mainExecutor)

        onDispose {

            if (
                cameraProviderFuture.isDone
            ) {

                cameraProviderFuture
                    .get()
                    .unbindAll()
            }

            analysisExecutor.shutdown()
        }
    }
}


private fun rotateBitmap(
    bitmap: Bitmap,
    rotationDegrees: Int
): Bitmap {

    if (rotationDegrees == 0) {
        return bitmap
    }

    val matrix =
        Matrix()

    matrix.postRotate(
        rotationDegrees.toFloat()
    )

    return Bitmap.createBitmap(
        bitmap,
        0,
        0,
        bitmap.width,
        bitmap.height,
        matrix,
        true
    )
}