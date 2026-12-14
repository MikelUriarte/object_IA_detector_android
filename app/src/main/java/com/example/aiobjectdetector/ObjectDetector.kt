package com.example.aiobjectdetector

import android.content.Context
import android.graphics.Bitmap
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.FloatBuffer
import kotlin.math.max
import kotlin.math.min

data class Detection(
    val classId: Int,
    val className: String,
    val confidence: Float,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

class ObjectDetector(
    context: Context,
    private val confidenceThreshold: Float = 0.70f
) {

    private val environment = OrtEnvironment.getEnvironment()
    private val session: OrtSession

    companion object {
        private const val INPUT_SIZE = 640
        private const val IOU_THRESHOLD = 0.45f

        private val CLASS_NAMES_ES = listOf(
            "persona",
            "bicicleta",
            "coche",
            "motocicleta",
            "avión",
            "autobús",
            "tren",
            "camión",
            "barco",
            "semáforo",
            "boca de incendios",
            "señal de stop",
            "parquímetro",
            "banco",
            "pájaro",
            "gato",
            "perro",
            "caballo",
            "oveja",
            "vaca",
            "elefante",
            "oso",
            "cebra",
            "jirafa",
            "mochila",
            "paraguas",
            "bolso",
            "corbata",
            "maleta",
            "frisbee",
            "esquís",
            "snowboard",
            "pelota",
            "cometa",
            "bate de béisbol",
            "guante de béisbol",
            "monopatín",
            "tabla de surf",
            "raqueta de tenis",
            "botella",
            "copa",
            "taza",
            "tenedor",
            "cuchillo",
            "cuchara",
            "cuenco",
            "plátano",
            "manzana",
            "bocadillo",
            "naranja",
            "brócoli",
            "zanahoria",
            "perrito caliente",
            "pizza",
            "donut",
            "tarta",
            "silla",
            "sofá",
            "planta",
            "cama",
            "mesa de comedor",
            "inodoro",
            "televisión",
            "portátil",
            "ratón",
            "mando",
            "teclado",
            "móvil",
            "microondas",
            "horno",
            "tostadora",
            "fregadero",
            "nevera",
            "libro",
            "reloj",
            "jarrón",
            "tijeras",
            "oso de peluche",
            "secador",
            "cepillo de dientes"
        )
    }

    init {
        val modelBytes = context.assets
            .open("yolo11n.onnx")
            .readBytes()

        session = environment.createSession(modelBytes)
    }

    fun detect(bitmap: Bitmap): List<Detection> {

        // Redimensionar la imagen a 640x640
        val resizedBitmap = Bitmap.createScaledBitmap(
            bitmap,
            INPUT_SIZE,
            INPUT_SIZE,
            true
        )

        // Tensor [1, 3, 640, 640]
        val inputBuffer = FloatBuffer.allocate(
            3 * INPUT_SIZE * INPUT_SIZE
        )

        val pixels = IntArray(
            INPUT_SIZE * INPUT_SIZE
        )

        resizedBitmap.getPixels(
            pixels,
            0,
            INPUT_SIZE,
            0,
            0,
            INPUT_SIZE,
            INPUT_SIZE
        )

        // YOLO espera RGB normalizado entre 0 y 1
        for (channel in 0 until 3) {

            for (i in pixels.indices) {

                val pixel = pixels[i]

                val value = when (channel) {
                    0 -> (pixel shr 16) and 0xFF
                    1 -> (pixel shr 8) and 0xFF
                    else -> pixel and 0xFF
                }

                inputBuffer.put(
                    value / 255.0f
                )
            }
        }

        inputBuffer.rewind()

        val inputName =
            session.inputNames.first()

        val inputTensor = OnnxTensor.createTensor(
            environment,
            inputBuffer,
            longArrayOf(
                1,
                3,
                INPUT_SIZE.toLong(),
                INPUT_SIZE.toLong()
            )
        )

        inputTensor.use { tensor ->

            val results = session.run(
                mapOf(
                    inputName to tensor
                )
            )

            results.use { result ->

                val output =
                    result[0].value as Array<*>

                val data =
                    output[0] as Array<*>

                val detections =
                    mutableListOf<Detection>()

                // YOLO11n devuelve:
                // 4 valores de caja + 80 clases
                // para 8400 predicciones.
                for (prediction in 0 until 8400) {

                    val x =
                        (data[0] as FloatArray)[prediction]

                    val y =
                        (data[1] as FloatArray)[prediction]

                    val w =
                        (data[2] as FloatArray)[prediction]

                    val h =
                        (data[3] as FloatArray)[prediction]

                    var bestClass = -1
                    var bestConfidence = 0f

                    for (
                    classId in CLASS_NAMES_ES.indices
                    ) {

                        val confidence =
                            (data[classId + 4] as FloatArray)[prediction]

                        if (
                            confidence > bestConfidence
                        ) {
                            bestConfidence = confidence
                            bestClass = classId
                        }
                    }

                    // Aplicar la confianza seleccionada
                    // desde los ajustes.
                    if (
                        bestConfidence <
                        confidenceThreshold
                    ) {
                        continue
                    }

                    val left =
                        x - w / 2f

                    val top =
                        y - h / 2f

                    val right =
                        x + w / 2f

                    val bottom =
                        y + h / 2f

                    detections.add(
                        Detection(
                            classId = bestClass,
                            className =
                                CLASS_NAMES_ES[bestClass],
                            confidence =
                                bestConfidence,
                            left =
                                left / INPUT_SIZE,
                            top =
                                top / INPUT_SIZE,
                            right =
                                right / INPUT_SIZE,
                            bottom =
                                bottom / INPUT_SIZE
                        )
                    )
                }

                return nonMaximumSuppression(
                    detections
                )
            }
        }
    }

    private fun nonMaximumSuppression(
        detections: List<Detection>
    ): List<Detection> {

        val result =
            mutableListOf<Detection>()

        val sorted =
            detections
                .sortedByDescending {
                    it.confidence
                }
                .toMutableList()

        while (sorted.isNotEmpty()) {

            val best =
                sorted.removeAt(0)

            result.add(best)

            val iterator =
                sorted.iterator()

            while (iterator.hasNext()) {

                val other =
                    iterator.next()

                // Solo eliminamos cajas de la
                // misma clase que se solapan mucho.
                if (
                    best.classId ==
                    other.classId &&
                    calculateIoU(
                        best,
                        other
                    ) > IOU_THRESHOLD
                ) {
                    iterator.remove()
                }
            }
        }

        return result
    }

    private fun calculateIoU(
        a: Detection,
        b: Detection
    ): Float {

        val intersectionLeft =
            max(a.left, b.left)

        val intersectionTop =
            max(a.top, b.top)

        val intersectionRight =
            min(a.right, b.right)

        val intersectionBottom =
            min(a.bottom, b.bottom)

        val intersectionWidth =
            max(
                0f,
                intersectionRight -
                        intersectionLeft
            )

        val intersectionHeight =
            max(
                0f,
                intersectionBottom -
                        intersectionTop
            )

        val intersection =
            intersectionWidth *
                    intersectionHeight

        val areaA =
            max(
                0f,
                a.right - a.left
            ) *
                    max(
                        0f,
                        a.bottom - a.top
                    )

        val areaB =
            max(
                0f,
                b.right - b.left
            ) *
                    max(
                        0f,
                        b.bottom - b.top
                    )

        val union =
            areaA + areaB - intersection

        if (union <= 0f) {
            return 0f
        }

        return intersection / union
    }
}