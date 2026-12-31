package com.haydaybot.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PointF
import android.graphics.Rect
import java.io.File
import java.io.IOException
import org.opencv.android.Utils
import org.opencv.core.*
import org.opencv.imgcodecs.Imgcodecs
import org.opencv.imgproc.Imgproc

/**
 * OpenCV template matching — Android port of the Python image_recognition module.
 *
 * Templates are read from app-specific external storage, then assets as fallback.
 */
class VisionEngine(private val context: Context) {

    data class MatchResult(
        val name: String,
        val confidence: Float,
        val rect: Rect,
    ) {
        val center: PointF get() = PointF(
            (rect.left + rect.width() / 2f),
            (rect.top  + rect.height() / 2f)
        )
    }

    private val templateCache = HashMap<String, Mat>()
    private var cachedBitmap: Bitmap? = null
    private var cachedScreenMat: Mat? = null
    private val confidenceThreshold = 0.80f

    // ── Public API ────────────────────────────────────────────────────────────

    @Synchronized
    fun find(screen: Bitmap, category: String, name: String): MatchResult? {
        val tplMat = loadTemplate(category, name) ?: return null
        val screenMat = screenMat(screen)
        if (tplMat.cols() > screenMat.cols() || tplMat.rows() > screenMat.rows()) return null
        return matchSingle(screenMat, tplMat, name, confidenceThreshold)
    }

    @Synchronized
    fun findAll(screen: Bitmap, category: String, name: String): List<MatchResult> {
        val tplMat = loadTemplate(category, name) ?: return emptyList()
        val screenMat = screenMat(screen)
        if (tplMat.cols() > screenMat.cols() || tplMat.rows() > screenMat.rows()) return emptyList()
        return matchAll(screenMat, tplMat, name, confidenceThreshold)
    }

    @Synchronized
    fun findAny(screen: Bitmap, category: String, names: List<String>): MatchResult? {
        for (name in names) {
            val result = find(screen, category, name)
            if (result != null) return result
        }
        return null
    }

    fun pixelColor(screen: Bitmap, x: Int, y: Int): Triple<Int, Int, Int> {
        val px = screen.getPixel(x, y)
        return Triple(
            android.graphics.Color.red(px),
            android.graphics.Color.green(px),
            android.graphics.Color.blue(px)
        )
    }

    // ── Template loading ──────────────────────────────────────────────────────

    @Synchronized
    private fun loadTemplate(category: String, name: String): Mat? {
        val key = "$category/$name"
        templateCache[key]?.let { return it }

        return try {
            val file = context.getExternalFilesDir(null)?.let {
                File(it, "templates/$category/$name.png")
            }
            val bytes = if (file != null && file.isFile) {
                file.inputStream().use { it.readBytes() }
            } else {
                context.assets.open("templates/$category/$name.png").use { it.readBytes() }
            }
            val buf = MatOfByte(*bytes)
            try {
                val mat = Imgcodecs.imdecode(buf, Imgcodecs.IMREAD_COLOR)
                if (mat.empty()) {
                    mat.release()
                    null
                } else {
                    templateCache[key] = mat
                    mat
                }
            } finally {
                buf.release()
            }
        } catch (e: IOException) {
            null
        }
    }

    // ── Matching ──────────────────────────────────────────────────────────────

    private fun matchSingle(
        screen: Mat, tpl: Mat, name: String, threshold: Float
    ): MatchResult? {
        val result = Mat()
        try {
            Imgproc.matchTemplate(screen, tpl, result, Imgproc.TM_CCOEFF_NORMED)
            val mmr = Core.minMaxLoc(result)
            if (mmr.maxVal >= threshold) {
                val loc = mmr.maxLoc
                val rect = Rect(
                    loc.x.toInt(), loc.y.toInt(),
                    tpl.cols(), tpl.rows()
                )
                return MatchResult(name, mmr.maxVal.toFloat(), rect)
            }
        } finally {
            result.release()
        }
        return null
    }

    private fun matchAll(
        screen: Mat, tpl: Mat, name: String, threshold: Float
    ): List<MatchResult> {
        val result = Mat()
        try {
            Imgproc.matchTemplate(screen, tpl, result, Imgproc.TM_CCOEFF_NORMED)
            val scores = FloatArray(result.rows() * result.cols())
            result.get(0, 0, scores)
            val matches = ArrayList<MatchResult>()
            for (index in scores.indices) {
                val confidence = scores[index]
                if (confidence >= threshold) {
                    val row = index / result.cols()
                    val col = index % result.cols()
                    matches.add(
                        MatchResult(
                            name,
                            confidence,
                            Rect(col, row, tpl.cols(), tpl.rows())
                        )
                    )
                }
            }
            return nms(matches, 0.3f)
        } finally {
            result.release()
        }
    }

    // ── Non-maximum suppression ───────────────────────────────────────────────

    private fun nms(matches: List<MatchResult>, iouThreshold: Float): List<MatchResult> {
        val sorted = matches.sortedByDescending { it.confidence }
        val keep = ArrayList<MatchResult>()
        for (candidate in sorted) {
            if (keep.none { iou(it.rect, candidate.rect) >= iouThreshold }) {
                keep.add(candidate)
            }
        }
        return keep
    }

    private fun iou(a: Rect, b: Rect): Float {
        val inter = Rect(
            maxOf(a.left, b.left), maxOf(a.top, b.top),
            minOf(a.right, b.right), minOf(a.bottom, b.bottom)
        )
        if (inter.width() <= 0 || inter.height() <= 0) return 0f
        val ia = inter.width().toFloat() * inter.height()
        val ua = a.width() * a.height() + b.width() * b.height() - ia
        return ia / ua
    }

    // ── Util ──────────────────────────────────────────────────────────────────

    private fun bitmapToMat(bmp: Bitmap): Mat {
        val mat = Mat()
        Utils.bitmapToMat(bmp, mat)
        Imgproc.cvtColor(mat, mat, Imgproc.COLOR_RGBA2BGR)
        return mat
    }

    @Synchronized
    fun close() {
        cachedScreenMat?.release()
        cachedScreenMat = null
        cachedBitmap = null
        templateCache.values.forEach(Mat::release)
        templateCache.clear()
    }

    private fun screenMat(bitmap: Bitmap): Mat {
        if (cachedBitmap !== bitmap) {
            cachedScreenMat?.release()
            cachedScreenMat = bitmapToMat(bitmap)
            cachedBitmap = bitmap
        }
        return checkNotNull(cachedScreenMat)
    }
}
