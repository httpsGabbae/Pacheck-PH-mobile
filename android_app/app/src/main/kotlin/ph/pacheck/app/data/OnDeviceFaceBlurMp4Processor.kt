package ph.pacheck.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Size as Media3Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs

data class TimestampedNormalizedFaces(
  val elapsedMs: Long,
  val normalizedBoxes: List<RectF>,
)

/**
 * Bakes frosted privacy masks directly onto detected bystander faces inside the 3.5-second
 * silent MP4 on-device via Media3 Transformer + ML Kit before any video bytes are uploaded,
 * then deletes the temporary raw recording immediately.
 */
class OnDeviceFaceBlurMp4Processor(private val context: Context) {

  @OptIn(UnstableApi::class)
  suspend fun bakeFaceBlurAndStripAudio(
    rawSilentMp4File: File,
    liveDetectedTimeline: List<TimestampedNormalizedFaces>,
  ): File = withContext(Dispatchers.Default) {
    val combinedTimeline = mergeWithSampledFrameDetections(rawSilentMp4File, liveDetectedTimeline)
    val outputFile = File(context.cacheDir, "pacheck_blurred_${System.currentTimeMillis()}.mp4")
    val hasAnyDetectedFace = combinedTimeline.any { it.normalizedBoxes.isNotEmpty() }

    try {
      runMedia3Export(
        inputFile = rawSilentMp4File,
        outputFile = outputFile,
        faceTimeline = if (hasAnyDetectedFace) combinedTimeline else emptyList(),
      )
      outputFile
    } catch (exportFailure: Throwable) {
      if (outputFile.exists()) {
        outputFile.delete()
      }
      throw exportFailure
    } finally {
      if (rawSilentMp4File.exists()) {
        rawSilentMp4File.delete()
      }
    }
  }

  private suspend fun mergeWithSampledFrameDetections(
    videoFile: File,
    liveTimeline: List<TimestampedNormalizedFaces>,
  ): List<TimestampedNormalizedFaces> {
    val allSamples = liveTimeline.toMutableList()
    val retriever = MediaMetadataRetriever()
    val detector = FaceDetection.getClient(
      FaceDetectorOptions.Builder()
        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
        .build(),
    )
    var inspectedSampleFramesCount = 0
    try {
      retriever.setDataSource(videoFile.absolutePath)
      val durationMs = (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 3500L)
        .coerceIn(1000L, 10_000L)
      val probeTimestampsMs = mutableListOf<Long>()
      var currentProbeMs = 150L
      while (currentProbeMs < durationMs - 100L) {
        probeTimestampsMs.add(currentProbeMs)
        currentProbeMs += 300L
      }
      probeTimestampsMs.add((durationMs - 100L).coerceAtLeast(150L))

      for (sampleMs in probeTimestampsMs.distinct()) {
        val frameBitmap = retriever.getFrameAtTime(sampleMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
          ?: retriever.getFrameAtTime(sampleMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
          ?: continue
        inspectedSampleFramesCount++
        val detectedBoxes = detectNormalizedFaceBoxes(detector, frameBitmap)
        frameBitmap.recycle()
        if (detectedBoxes.isNotEmpty()) {
          allSamples.add(TimestampedNormalizedFaces(elapsedMs = sampleMs, normalizedBoxes = detectedBoxes))
        }
      }
    } catch (scanFailure: Exception) {
      if (liveTimeline.isEmpty() && inspectedSampleFramesCount == 0) {
        throw IllegalStateException(
          "On-device face privacy scan could not inspect this recording. Clip discarded safely.",
          scanFailure,
        )
      }
    } finally {
      detector.close()
      runCatching { retriever.release() }
    }
    if (inspectedSampleFramesCount == 0 && liveTimeline.isEmpty()) {
      throw IllegalStateException("On-device face privacy scan could not read video frames. Clip discarded safely.")
    }
    return allSamples.sortedBy { it.elapsedMs }
  }

  private suspend fun detectNormalizedFaceBoxes(
    detector: com.google.mlkit.vision.face.FaceDetector,
    frameBitmap: Bitmap,
  ): List<RectF> = suspendCancellableCoroutine { continuation ->
    val inputImage = InputImage.fromBitmap(frameBitmap, 0)
    val width = frameBitmap.width.toFloat().coerceAtLeast(1f)
    val height = frameBitmap.height.toFloat().coerceAtLeast(1f)
    detector.process(inputImage)
      .addOnSuccessListener { faces ->
        val normalized = faces.map { face ->
          val box = face.boundingBox
          val padX = box.width() * 0.12f
          val padY = box.height() * 0.14f
          RectF(
            ((box.left - padX) / width).coerceIn(0f, 1f),
            ((box.top - padY) / height).coerceIn(0f, 1f),
            ((box.right + padX) / width).coerceIn(0f, 1f),
            ((box.bottom + padY) / height).coerceIn(0f, 1f),
          )
        }
        if (continuation.isActive) continuation.resume(normalized)
      }
      .addOnFailureListener {
        if (continuation.isActive) continuation.resume(emptyList())
      }
  }

  @OptIn(UnstableApi::class)
  private suspend fun runMedia3Export(
    inputFile: File,
    outputFile: File,
    faceTimeline: List<TimestampedNormalizedFaces>,
  ) = suspendCancellableCoroutine<Unit> { continuation ->
    val mainHandler = Handler(Looper.getMainLooper())
    mainHandler.post {
      val videoEffects = if (faceTimeline.isNotEmpty()) {
        listOf(OverlayEffect(listOf(TimedFaceMaskOverlay(faceTimeline))))
      } else {
        emptyList()
      }

      val editedMediaItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(inputFile)))
        .setRemoveAudio(true)
        .setEffects(Effects(emptyList(), videoEffects))
        .build()

      val transformer = Transformer.Builder(context)
        .setVideoMimeType(MimeTypes.VIDEO_H264)
        .addListener(
          object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
              if (continuation.isActive) continuation.resume(Unit)
            }

            override fun onError(
              composition: Composition,
              exportResult: ExportResult,
              exportException: ExportException,
            ) {
              if (continuation.isActive) continuation.resumeWithException(exportException)
            }
          },
        )
        .build()

      continuation.invokeOnCancellation {
        mainHandler.post { runCatching { transformer.cancel() } }
      }
      transformer.start(editedMediaItem, outputFile.absolutePath)
    }
  }

  @OptIn(UnstableApi::class)
  private class TimedFaceMaskOverlay(
    private val timeline: List<TimestampedNormalizedFaces>,
  ) : BitmapOverlay() {

    private var configuredVideoWidth = 480
    private var configuredVideoHeight = 640
    private var cachedBitmap: Bitmap? = null
    private val maskBasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
      color = Color.argb(242, 24, 31, 28)
    }
    private val mosaicTilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
      color = Color.argb(190, 52, 66, 60)
    }

    override fun configure(videoSize: Media3Size) {
      super.configure(videoSize)
      val nextWidth = videoSize.width.coerceAtLeast(2)
      val nextHeight = videoSize.height.coerceAtLeast(2)
      if (nextWidth != configuredVideoWidth || nextHeight != configuredVideoHeight) {
        cachedBitmap?.recycle()
        cachedBitmap = null
        configuredVideoWidth = nextWidth
        configuredVideoHeight = nextHeight
      }
    }

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
      val width = configuredVideoWidth
      val height = configuredVideoHeight
      val bitmap = cachedBitmap ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
        cachedBitmap = it
      }
      bitmap.eraseColor(Color.TRANSPARENT)

      val timestampMs = presentationTimeUs / 1000L
      val activeBoxes = timeline
        .filter { abs(it.elapsedMs - timestampMs) <= 450L }
        .flatMap { it.normalizedBoxes }

      if (activeBoxes.isNotEmpty()) {
        val canvas = Canvas(bitmap)
        for (normalizedBox in activeBoxes) {
          val pixelRect = RectF(
            normalizedBox.left * width,
            normalizedBox.top * height,
            normalizedBox.right * width,
            normalizedBox.bottom * height,
          )
          val cornerRadius = (pixelRect.width() * 0.22f).coerceAtLeast(10f)
          canvas.drawRoundRect(pixelRect, cornerRadius, cornerRadius, maskBasePaint)
          // Draw a clean frosted mosaic grid inside the masked face rectangle.
          val stepX = (pixelRect.width() / 4f).coerceAtLeast(8f)
          val stepY = (pixelRect.height() / 4f).coerceAtLeast(8f)
          var row = 0
          var y = pixelRect.top
          while (y < pixelRect.bottom - 2f) {
            var col = 0
            var x = pixelRect.left
            while (x < pixelRect.right - 2f) {
              if ((row + col) % 2 == 0) {
                canvas.drawRect(
                  x,
                  y,
                  (x + stepX).coerceAtMost(pixelRect.right),
                  (y + stepY).coerceAtMost(pixelRect.bottom),
                  mosaicTilePaint,
                )
              }
              x += stepX
              col++
            }
            y += stepY
            row++
          }
        }
      }
      return bitmap
    }

    override fun release() {
      super.release()
      cachedBitmap?.recycle()
      cachedBitmap = null
    }
  }
}
