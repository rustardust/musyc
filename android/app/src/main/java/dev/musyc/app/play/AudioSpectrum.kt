package dev.musyc.app.play

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger

/**
 * Real-time audio spectrum levels shared between the Media3 audio pipeline and Compose UI.
 * Adapted from Sublaky (MIT License, Copyright (c) 2026 Sublaky contributors).
 */
object AudioSpectrum {
    const val BAND_COUNT = 32

    val observers = AtomicInteger(0)
    private val levels = FloatArray(BAND_COUNT)

    fun publish(source: FloatArray) {
        synchronized(this) {
            for (i in 0 until BAND_COUNT) {
                levels[i] = if (i < source.size) source[i].coerceIn(0f, 1f) else 0f
            }
        }
    }

    fun copyInto(dest: FloatArray) {
        synchronized(this) {
            for (i in 0 until minOf(dest.size, BAND_COUNT)) dest[i] = levels[i]
        }
    }

    fun clear() {
        synchronized(this) {
            levels.fill(0f)
        }
    }
}

/**
 * TeeAudioProcessor sink that converts decoded PCM into mono samples and runs FFT analysis.
 * Adapted from Sublaky (MIT License, Copyright (c) 2026 Sublaky contributors).
 */
@OptIn(UnstableApi::class)
class SpectrumSink : TeeAudioProcessor.AudioBufferSink {
    private val analyzer = SpectrumAnalyzer(fftSize = FFT_SIZE, bandCount = AudioSpectrum.BAND_COUNT)
    private val accumulator = FloatArray(FFT_SIZE)
    private val mono = FloatArray(FFT_SIZE)
    private val bands = FloatArray(AudioSpectrum.BAND_COUNT)
    private var accumulated = 0
    private var sampleRate = 44100
    private var channelCount = 2
    private var encoding = C.ENCODING_PCM_16BIT

    override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
        this.sampleRate = sampleRateHz
        this.channelCount = channelCount.coerceAtLeast(1)
        this.encoding = encoding
        this.accumulated = 0
        analyzer.setSampleRate(sampleRateHz)
    }

    override fun handleBuffer(buffer: ByteBuffer) {
        if (encoding != C.ENCODING_PCM_16BIT) {
            buffer.position(buffer.limit())
            return
        }
        val shorts = buffer.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val frames = shorts.remaining() / channelCount
        if (frames <= 0) {
            buffer.position(buffer.limit())
            return
        }
        for (f in 0 until frames) {
            var sum = 0f
            for (c in 0 until channelCount) {
                sum += shorts.get().toFloat() / 32768f
            }
            accumulator[accumulated++] = sum / channelCount
            if (accumulated == FFT_SIZE) {
                System.arraycopy(accumulator, 0, mono, 0, FFT_SIZE)
                analyzer.analyze(mono, FFT_SIZE)
                analyzer.copyBands(bands)
                AudioSpectrum.publish(bands)
                accumulated = 0
            }
        }
        buffer.position(buffer.limit())
    }

    companion object {
        const val FFT_SIZE = 2048
    }
}
