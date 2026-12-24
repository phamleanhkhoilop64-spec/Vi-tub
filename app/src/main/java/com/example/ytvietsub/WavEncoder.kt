package com.example.ytvietsub

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Chuyển đổi mảng mẫu PCM 16-bit mono thành tệp WAV chuẩn trong bộ nhớ.
 */
object WavEncoder {
    fun encodePcm16ToWav(pcmSamples: ShortArray, sampleRate: Int = 16000): ByteArray {
        val byteDataSize = pcmSamples.size * 2
        val totalDataLen = byteDataSize + 36
        val channels = 1
        val byteRate = sampleRate * channels * 2

        val out = ByteArrayOutputStream(byteDataSize + 44)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(totalDataLen)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16) // PCM chunk size
        header.putShort(1.toShort()) // Audio format = PCM
        header.putShort(channels.toShort())
        header.putInt(sampleRate)
        header.putInt(byteRate)
        header.putShort((channels * 2).toShort()) // Block align
        header.putShort(16.toShort()) // Bits per sample
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(byteDataSize)
        out.write(header.array())

        val dataBuf = ByteBuffer.allocate(byteDataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (s in pcmSamples) dataBuf.putShort(s)
        out.write(dataBuf.array())
        return out.toByteArray()
    }

    /** Tính biên độ RMS để bỏ qua các đoạn im lặng, tránh tốn dữ liệu/API. */
    fun computeRms(samples: ShortArray): Double {
        if (samples.isEmpty()) return 0.0
        var sum = 0.0
        for (s in samples) {
            val d = s.toDouble()
            sum += d * d
        }
        return kotlin.math.sqrt(sum / samples.size)
    }
}
