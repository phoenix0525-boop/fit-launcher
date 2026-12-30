package tw.fitcar.launcher.ui

import android.Manifest
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import tw.fitcar.launcher.lyrics.LyricsResult
import tw.fitcar.launcher.media.MediaUiState
import kotlin.coroutines.coroutineContext
import kotlin.math.ln
import kotlin.math.sqrt

internal fun shouldShowMechaEnergyBars(result: LyricsResult): Boolean =
    !result.loading && result.lines.none { it.text.isNotBlank() } && result.plain.isNullOrBlank()

internal object MechaEnergyFrameGate {
    const val MIN_FRAME_NANOS = 33_333_334L
    fun shouldAdvance(previous: Long, now: Long): Boolean = now - previous >= MIN_FRAME_NANOS
    fun shouldAnimate(isPlaying: Boolean, visible: Boolean): Boolean = isPlaying && visible
}

internal object FftBands {
    fun levels(fft: ByteArray, bandCount: Int): List<Float> {
        require(bandCount > 0)
        val levels = FloatArray(bandCount)
        val maxBin = (fft.size / 2 - 1).coerceAtLeast(1)
        val logMax = ln(maxBin.toDouble().coerceAtLeast(2.0))
        for (bin in 1..maxBin) {
            val realIndex = bin * 2
            if (realIndex + 1 >= fft.size) break
            val real = fft[realIndex].toInt()
            val imaginary = fft[realIndex + 1].toInt()
            val magnitude = (sqrt((real * real + imaginary * imaginary).toDouble()) / 181.0).toFloat()
            val position = (ln(bin.toDouble()) / logMax).coerceIn(0.0, 0.999999)
            val band = (position * bandCount).toInt().coerceIn(0, bandCount - 1)
            levels[band] = maxOf(levels[band], magnitude.coerceIn(0f, 1f))
        }
        return levels.toList()
    }

    fun smooth(previous: List<Float>, next: List<Float>): List<Float> = next.mapIndexed { index, value ->
        val old = previous.getOrElse(index) { 0f }
        val factor = if (value >= old) 0.72f else 0.24f
        (old + (value - old) * factor).coerceIn(0f, 1f)
    }
}

/** Each band holds its genuine FFT peak briefly, then falls at a bounded rate. */
internal class SpectrumPeakHold(private val bandCount: Int = 12, private val holdFrames: Int = 12) {
    private val peaks = FloatArray(bandCount)
    private val remaining = IntArray(bandCount)
    fun advance(levels: List<Float>): List<Float> {
        for (i in peaks.indices) {
            val level = levels.getOrElse(i) { 0f }.coerceIn(0f, 1f)
            if (level >= peaks[i]) {
                peaks[i] = level
                remaining[i] = holdFrames
            } else if (remaining[i] > 0) {
                remaining[i]--
            } else peaks[i] = maxOf(level, peaks[i] - 0.045f)
        }
        return peaks.toList()
    }
}

internal object SpectrumDisplayPolicy {
    fun levels(isPlaying: Boolean, captureAvailable: Boolean, captured: List<Float>): List<Float> =
        if (isPlaying && captureAvailable) captured else List(captured.size) { 0f }
}

private enum class SpectrumStatus { ACTIVE, PERMISSION_REQUIRED, UNAVAILABLE, PAUSED }

private data class SpectrumFrame(
    val levels: List<Float> = List(12) { 0f },
    val status: SpectrumStatus = SpectrumStatus.PAUSED,
    val peaks: List<Float> = List(12) { 0f },
)

@Composable
private fun rememberSpectrumFrame(isPlaying: Boolean, permissionGranted: Boolean, homeVisible: Boolean): State<SpectrumFrame> {
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumed by remember { mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME || event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                resumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 0.4.41：回傳 State，30 FPS 的頻譜只在 Canvas 繪製階段讀取，不讓整個區塊每秒重組 30 次
    val frameState = remember { mutableStateOf(SpectrumFrame()) }
    var frame by frameState
    LaunchedEffect(isPlaying, permissionGranted, resumed, homeVisible) {
        if (!MechaEnergyFrameGate.shouldAnimate(isPlaying, resumed && homeVisible)) {
            frame = SpectrumFrame(status = SpectrumStatus.PAUSED)
            return@LaunchedEffect
        }
        if (!permissionGranted) {
            frame = SpectrumFrame(status = SpectrumStatus.PERMISSION_REQUIRED)
            return@LaunchedEffect
        }

        delay(300) // Stagger FFT initialization after foreground resumes.
        withContext(Dispatchers.Default) {
            val visualizer = runCatching {
                Visualizer(0).apply {
                    val range = Visualizer.getCaptureSizeRange()
                    captureSize = 256.coerceIn(range[0], range[1])
                    scalingMode = Visualizer.SCALING_MODE_NORMALIZED
                    enabled = true
                }
            }.getOrNull()
            if (visualizer == null) {
                frame = SpectrumFrame(status = SpectrumStatus.UNAVAILABLE)
                return@withContext
            }
            val bytes = ByteArray(visualizer.captureSize)
            var smoothed = List(12) { 0f }
            val peakHold = SpectrumPeakHold()
            try {
                while (coroutineContext.isActive) {
                    if (visualizer.getFft(bytes) == Visualizer.SUCCESS) {
                        smoothed = FftBands.smooth(smoothed, FftBands.levels(bytes, 12))
                        frame = SpectrumFrame(smoothed, SpectrumStatus.ACTIVE, peakHold.advance(smoothed))
                    } else {
                        frame = SpectrumFrame(status = SpectrumStatus.UNAVAILABLE)
                    }
                    delay((MechaEnergyFrameGate.MIN_FRAME_NANOS + 999_999L) / 1_000_000L)
                }
            } catch (_: IllegalStateException) {
                frame = SpectrumFrame(status = SpectrumStatus.UNAVAILABLE)
            } finally {
                runCatching { visualizer.enabled = false }
                visualizer.release()
            }
        }
    }
    return frameState
}

@Composable
internal fun MechaEnergyBars(media: MediaUiState, statusText: String) {
    val palette = LocalPalette.current
    val context = androidx.compose.ui.platform.LocalContext.current
    var permissionGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permissionGranted = it
    }
    val driving = LocalDriving.current
    val spectrumState = rememberSpectrumFrame(media.isPlaying && !driving, permissionGranted, LocalHomeVisible.current && !driving)
    // 文字與按鈕只跟著狀態（播放中／需權限／不支援／暫停）改變才重組
    val status by remember(spectrumState) { derivedStateOf { spectrumState.value.status } }
    val isPlaying = media.isPlaying
    val spectrumLabel = when (status) {
        SpectrumStatus.ACTIVE -> "真實 FFT，播放中"
        SpectrumStatus.PERMISSION_REQUIRED -> "需要音訊權限才能同步節奏"
        SpectrumStatus.UNAVAILABLE -> "此播放器或車機未提供可讀取的頻譜，靜態待命"
        SpectrumStatus.PAUSED -> "已暫停，能量柱歸零"
    }
    Column(
        Modifier.fillMaxWidth().semantics {
            contentDescription = "機甲能量柱，$spectrumLabel"
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (!driving) {
            Hint(statusText, size = 14, essential = true)
            Hint(spectrumLabel, size = 14, essential = true)
        }
        if (!driving && status == SpectrumStatus.PERMISSION_REQUIRED) {
            SecondaryButton("允許音訊頻譜", { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) })
        }
        Canvas(Modifier.width(220.dp).height(92.dp).padding(vertical = 4.dp)) {
            val spectrum = spectrumState.value
            val visibleLevels = SpectrumDisplayPolicy.levels(isPlaying, spectrum.status == SpectrumStatus.ACTIVE, spectrum.levels)
            val count = visibleLevels.size
            val gap = 5.dp.toPx()
            val barWidth = (size.width - gap * (count - 1)) / count
            repeat(count) { index ->
                val height = size.height * visibleLevels[index].coerceIn(0f, 1f)
                val color = when {
                    index % 4 == 0 -> palette.accentStrong
                    index % 2 == 0 -> palette.accent
                    else -> palette.accentSub ?: palette.accentStrong
                }
                val x = index * (barWidth + gap)
                drawRect(color, Offset(x, size.height - height), Size(barWidth, height))
                val peak = spectrum.peaks.getOrElse(index) { 0f }
                if (isPlaying && spectrum.status == SpectrumStatus.ACTIVE && peak > 0f) {
                    val y = (size.height * (1f - peak)).coerceIn(0f, size.height)
                    drawLine(color, Offset(x, y), Offset(x + barWidth, y), strokeWidth = 2.dp.toPx())
                }
            }
        }
    }
}
