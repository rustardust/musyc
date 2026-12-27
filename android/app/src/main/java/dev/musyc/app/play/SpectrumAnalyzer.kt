package dev.musyc.app.play

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Small real-time friendly FFT spectrum analyzer.
 * Adapted from Sublaky (MIT License, Copyright (c) 2026 Sublaky contributors).
 */
class SpectrumAnalyzer(
    private val fftSize: Int = 2048,
    private val bandCount: Int = 32,
) {
    private val window = FloatArray(fftSize) { i ->
        (0.5 - 0.5 * cos(2.0 * PI * i / (fftSize - 1))).toFloat()
    }
    private val re = FloatArray(fftSize)
    private val im = FloatArray(fftSize)
    private val samples = FloatArray(fftSize)
    private val bands = FloatArray(bandCount)

    @Volatile
    private var sampleRate: Int = 44100

    fun setSampleRate(rate: Int) {
        if (rate > 0) sampleRate = rate
    }

    fun analyze(input: FloatArray, count: Int) {
        if (count <= 0) return
        val n = minOf(count, fftSize)
        // Use the latest n samples.
        val offset = count - n
        for (i in 0 until fftSize) {
            val s = if (i < n) input[offset + i] else 0f
            samples[i] = s * window[i]
            re[i] = samples[i]
            im[i] = 0f
        }
        fft(re, im)

        val nyquist = sampleRate / 2f
        val maxFreq = minOf(16000f, nyquist)
        val minFreq = 60f
        val binHz = sampleRate.toFloat() / fftSize
        for (b in 0 until bandCount) {
            val f0 = minFreq * (maxFreq / minFreq).pow(b.toFloat() / bandCount)
            val f1 = minFreq * (maxFreq / minFreq).pow((b + 1).toFloat() / bandCount)
            var lo = (f0 / binHz).toInt().coerceIn(1, fftSize / 2 - 1)
            var hi = (f1 / binHz).toInt().coerceIn(lo, fftSize / 2 - 1)
            if (hi <= lo) hi = minOf(lo + 1, fftSize / 2)
            var sum = 0f
            var peak = 0f
            for (k in lo until hi) {
                val power = (re[k] * re[k] + im[k] * im[k]) / fftSize
                sum += power
                if (power > peak) peak = power
            }
            val avg = sqrt(sum / maxOf(1, hi - lo))
            val mag = avg * 0.65f + sqrt(peak) * 0.35f
            val db = 20f * log10((mag * 2f + 1e-9f).toDouble()).toFloat()
            val normalized = ((db + 72f) / 72f).coerceIn(0f, 1f)
            bands[b] = normalized.pow(0.8f)
        }
    }

    fun copyBands(dest: FloatArray) {
        for (i in 0 until minOf(dest.size, bandCount)) dest[i] = bands[i]
    }

    private fun fft(real: FloatArray, imag: FloatArray) {
        val n = real.size
        // Bit reversal.
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wRe = cos(ang).toFloat()
            val wIm = sin(ang.toFloat())
            var i = 0
            while (i < n) {
                var curRe = 1f
                var curIm = 0f
                val half = len / 2
                for (k in 0 until half) {
                    val uRe = real[i + k]
                    val uIm = imag[i + k]
                    val vRe = real[i + k + half] * curRe - imag[i + k + half] * curIm
                    val vIm = real[i + k + half] * curIm + imag[i + k + half] * curRe
                    real[i + k] = uRe + vRe
                    imag[i + k] = uIm + vIm
                    real[i + k + half] = uRe - vRe
                    imag[i + k + half] = uIm - vIm
                    val nextRe = curRe * wRe - curIm * wIm
                    curIm = curRe * wIm + curIm * wRe
                    curRe = nextRe
                }
                i += len
            }
            len = len shl 1
        }
    }

    private fun sin(x: Float): Float = kotlin.math.sin(x.toDouble()).toFloat()
}
