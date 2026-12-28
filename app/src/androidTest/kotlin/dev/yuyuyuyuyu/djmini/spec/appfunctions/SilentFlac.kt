package dev.yuyuyuyuyu.djmini.spec.appfunctions

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.ceil

private const val SAMPLE_RATE = 16_000
private const val FLAC_BLOCK_SIZE = 4096
private const val MAX_FLAC_FRAMES = 128

fun silentFlac(
    tags: Map<String, String>,
    seconds: Int = 1,
): ByteArray {
    val frames = ceil(seconds.toDouble() * SAMPLE_RATE / FLAC_BLOCK_SIZE).toInt()
    require(frames <= MAX_FLAC_FRAMES) { "A silent FLAC file can have up to $MAX_FLAC_FRAMES frames, but $seconds seconds need $frames." }
    val streamInfo =
        ByteBuffer
            .allocate(34)
            .putShort(FLAC_BLOCK_SIZE.toShort())
            .putShort(FLAC_BLOCK_SIZE.toShort())
            .put(ByteArray(6))
            .putLong((SAMPLE_RATE.toLong() shl 44) or (15L shl 36) or frames.toLong() * FLAC_BLOCK_SIZE)
            .put(ByteArray(16))
            .array()
    val vendor = "DJ Mini Test".toByteArray()
    val comments = tags.map { (key, value) -> "$key=$value".toByteArray() }
    val vorbisComment =
        ByteBuffer
            .allocate(8 + vendor.size + comments.sumOf { 4 + it.size })
            .order(ByteOrder.LITTLE_ENDIAN)
            .putInt(vendor.size)
            .put(vendor)
            .putInt(comments.size)
            .apply { comments.forEach { putInt(it.size).put(it) } }
            .array()
    return ByteArrayOutputStream()
        .apply {
            write("fLaC".toByteArray())
            write(flacMetadataBlockHeader(type = 0, isLast = false, length = streamInfo.size))
            write(streamInfo)
            write(flacMetadataBlockHeader(type = 4, isLast = true, length = vorbisComment.size))
            write(vorbisComment)
            repeat(frames) { write(silentFlacFrame(number = it)) }
        }
        .toByteArray()
}

private fun flacMetadataBlockHeader(
    type: Int,
    isLast: Boolean,
    length: Int,
): ByteArray = byteArrayOf((type or if (isLast) 0x80 else 0).toByte(), (length shr 16).toByte(), (length shr 8).toByte(), length.toByte())

private fun silentFlacFrame(number: Int): ByteArray {
    val header = byteArrayOf(0xFF.toByte(), 0xF8.toByte(), 0xC5.toByte(), 0x08, number.toByte())
    val verbatimSubframe = byteArrayOf(0x02) + ByteArray(FLAC_BLOCK_SIZE * Short.SIZE_BYTES)
    val frame = header + crc8(header) + verbatimSubframe
    val crc = crc16(frame)
    return frame + byteArrayOf((crc shr 8).toByte(), crc.toByte())
}

private fun crc8(bytes: ByteArray): Byte {
    var crc = 0
    bytes.forEach { byte ->
        crc = crc xor (byte.toInt() and 0xFF)
        repeat(8) { crc = if (crc and 0x80 != 0) (crc shl 1) xor 0x07 else crc shl 1 }
        crc = crc and 0xFF
    }
    return crc.toByte()
}

private fun crc16(bytes: ByteArray): Int {
    var crc = 0
    bytes.forEach { byte ->
        crc = crc xor ((byte.toInt() and 0xFF) shl 8)
        repeat(8) { crc = if (crc and 0x8000 != 0) (crc shl 1) xor 0x8005 else crc shl 1 }
        crc = crc and 0xFFFF
    }
    return crc
}
