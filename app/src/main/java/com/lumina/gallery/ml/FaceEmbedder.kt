package com.lumina.gallery.ml

import android.content.Context
import android.graphics.Bitmap
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.sqrt

/**
 * On-device face embedding with MobileFaceNet (112x112 RGB -> 192-d vector).
 * Embeddings are L2-normalised so cosine similarity == dot product.
 */
class FaceEmbedder(context: Context) : AutoCloseable {

    private val interpreter: Interpreter
    val inputSize: Int
    private val embDim: Int
    private val input: ByteBuffer
    private val pixels: IntArray

    init {
        val model = loadModel(context, "mobilefacenet.tflite")
        interpreter = Interpreter(model, Interpreter.Options().apply {
            setNumThreads(2)
            setUseXNNPACK(true)
        })
        val inShape = interpreter.getInputTensor(0).shape() // [1,112,112,3]
        if (inShape[0] != 1) {
            interpreter.resizeInput(0, intArrayOf(1, inShape[1], inShape[2], inShape[3]))
            interpreter.allocateTensors()
        }
        inputSize = inShape[1]
        embDim = interpreter.getOutputTensor(0).shape().last()
        input = ByteBuffer.allocateDirect(4 * inputSize * inputSize * 3).order(ByteOrder.nativeOrder())
        pixels = IntArray(inputSize * inputSize)
    }

    /** [face] must already be cropped/aligned and scaled to [inputSize]x[inputSize]. */
    @Synchronized
    fun embed(face: Bitmap): FloatArray {
        require(face.width == inputSize && face.height == inputSize)
        face.getPixels(pixels, 0, inputSize, 0, 0, inputSize, inputSize)
        input.rewind()
        for (p in pixels) {
            input.putFloat((((p shr 16) and 0xFF) - 128f) / 128f)
            input.putFloat((((p shr 8) and 0xFF) - 128f) / 128f)
            input.putFloat(((p and 0xFF) - 128f) / 128f)
        }
        input.rewind()
        val out = Array(1) { FloatArray(embDim) }
        interpreter.run(input, out)
        return normalize(out[0])
    }

    override fun close() = interpreter.close()

    companion object {
        fun normalize(v: FloatArray): FloatArray {
            var s = 0f
            for (x in v) s += x * x
            val n = sqrt(s).coerceAtLeast(1e-6f)
            for (i in v.indices) v[i] /= n
            return v
        }

        fun dot(a: FloatArray, b: FloatArray): Float {
            var s = 0f
            for (i in a.indices) s += a[i] * b[i]
            return s
        }

        private fun loadModel(context: Context, name: String): MappedByteBuffer {
            context.assets.openFd(name).use { fd ->
                FileInputStream(fd.fileDescriptor).use { fis ->
                    return fis.channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
                }
            }
        }
    }
}
