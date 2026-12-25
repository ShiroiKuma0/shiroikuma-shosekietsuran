package com.aryan.reader

import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream

/**
 * 白い熊, 2026-12-25: reads single entries of a zip through its central directory, straight from
 * their place in the file. A [java.util.zip.ZipInputStream] has to unpack everything stored before
 * the entry it is asked for, which made a pass over the whole library cost minutes of CPU.
 *
 * It needs a file it can position in; [open] answers null for anything else, and for every zip it
 * does not fully understand (zip64, data in front of the archive, a damaged directory). The caller
 * then reads the stream from the start as before.
 */
internal class WhiteBearZipIndex private constructor(
    private val channel: FileChannel,
    private val entries: List<Entry>,
) {
    private class Entry(
        val name: String,
        val encrypted: Boolean,
        val method: Int,
        val compressedSize: Long,
        val headerOffset: Long,
    )

    class Found(val name: String, val bytes: ByteArray?)

    /**
     * The first entry, in the order of the file, whose name [matches]. Its bytes are null when it
     * unpacks to more than [maxBytes].
     */
    fun readFirst(maxBytes: Int, matches: (String) -> Boolean): Found? {
        val entry = entries.firstOrNull { !it.name.endsWith('/') && matches(it.name) } ?: return null
        return Found(entry.name, read(entry, maxBytes))
    }

    private fun read(entry: Entry, maxBytes: Int): ByteArray? {
        if (entry.encrypted) throw IOException("Encrypted zip entry")
        val header = channel.readAt(entry.headerOffset, LOCAL_HEADER_SIZE)
        if (header.getInt(0) != LOCAL_HEADER_SIGNATURE) throw IOException("No local zip header")
        val start = entry.headerOffset + LOCAL_HEADER_SIZE + header.u16(26) + header.u16(28)
        val raw = ChannelRange(channel, start, start + entry.compressedSize)
        return when (entry.method) {
            METHOD_STORED -> raw.readLimited(maxBytes)
            METHOD_DEFLATED -> {
                val inflater = Inflater(true)
                try {
                    InflaterInputStream(raw, inflater, BUFFER_SIZE).readLimited(maxBytes)
                } finally {
                    inflater.end()
                }
            }
            else -> throw IOException("Unsupported zip method ${entry.method}")
        }
    }

    private class ChannelRange(
        private val channel: FileChannel,
        private var position: Long,
        private val end: Long,
    ) : InputStream() {
        override fun read(): Int {
            val one = ByteArray(1)
            return if (read(one, 0, 1) == 1) one[0].toInt() and 0xFF else -1
        }

        override fun read(target: ByteArray, offset: Int, length: Int): Int {
            if (length == 0) return 0
            if (position >= end) return -1
            val wanted = minOf(length.toLong(), end - position).toInt()
            val count = channel.read(ByteBuffer.wrap(target, offset, wanted), position)
            if (count <= 0) throw IOException("Zip entry ends early")
            position += count
            return count
        }
    }

    companion object {
        private const val LOCAL_HEADER_SIGNATURE = 0x04034b50
        private const val DIRECTORY_SIGNATURE = 0x02014b50
        private const val END_SIGNATURE = 0x06054b50
        private const val LOCAL_HEADER_SIZE = 30
        private const val DIRECTORY_HEADER_SIZE = 46
        private const val END_SIZE = 22
        private const val MAX_COMMENT_SIZE = 0xFFFF
        private const val MAX_DIRECTORY_SIZE = 16L * 1024 * 1024
        private const val METHOD_STORED = 0
        private const val METHOD_DEFLATED = 8
        private const val BUFFER_SIZE = 8 * 1024

        /** Does not close [stream]; the index can be used for as long as it stays open. */
        fun open(stream: InputStream): WhiteBearZipIndex? {
            if (stream !is FileInputStream) return null
            return try {
                // A pipe from a cloud provider is a FileInputStream too: its size is no use, or
                // asking for it throws.
                val channel = stream.channel ?: return null
                readEntries(channel)?.let { WhiteBearZipIndex(channel, it) }
            } catch (_: Exception) {
                null
            }
        }

        private fun readEntries(channel: FileChannel): List<Entry>? {
            val size = channel.size()
            if (size < END_SIZE) return null
            // Hardly any archive carries a comment, so the end record is nearly always the tail.
            val (endOffset, end) = findEnd(channel, size, END_SIZE)
                ?: findEnd(channel, size, END_SIZE + MAX_COMMENT_SIZE)
                ?: return null
            val count = end.u16(10)
            val directorySize = end.u32(12)
            val directoryOffset = end.u32(16)
            if (count == 0xFFFF || directorySize == 0xFFFFFFFFL || directoryOffset == 0xFFFFFFFFL) return null
            if (directorySize > MAX_DIRECTORY_SIZE || directoryOffset + directorySize > endOffset) return null

            val directory = channel.readAt(directoryOffset, directorySize.toInt())
            val entries = ArrayList<Entry>(count)
            var at = 0
            repeat(count) {
                if (at + DIRECTORY_HEADER_SIZE > directory.limit()) return null
                if (directory.getInt(at) != DIRECTORY_SIGNATURE) return null
                val nameLength = directory.u16(at + 28)
                val next = at + DIRECTORY_HEADER_SIZE + nameLength + directory.u16(at + 30) + directory.u16(at + 32)
                if (next > directory.limit()) return null
                val compressedSize = directory.u32(at + 20)
                val headerOffset = directory.u32(at + 42)
                if (compressedSize == 0xFFFFFFFFL || headerOffset == 0xFFFFFFFFL) return null
                entries += Entry(
                    name = String(directory.array(), at + DIRECTORY_HEADER_SIZE, nameLength, Charsets.UTF_8),
                    encrypted = directory.u16(at + 8) and 1 != 0,
                    method = directory.u16(at + 10),
                    compressedSize = compressedSize,
                    headerOffset = headerOffset,
                )
                at = next
            }
            return entries.sortedBy { it.headerOffset }
        }

        private fun findEnd(channel: FileChannel, size: Long, tailSize: Int): Pair<Long, ByteBuffer>? {
            val length = minOf(size, tailSize.toLong()).toInt()
            val tail = channel.readAt(size - length, length)
            for (at in length - END_SIZE downTo 0) {
                if (tail.getInt(at) == END_SIGNATURE && at + END_SIZE + tail.u16(at + 20) == length) {
                    val end = ByteBuffer.wrap(tail.array().copyOfRange(at, at + END_SIZE))
                        .order(ByteOrder.LITTLE_ENDIAN)
                    return size - length + at to end
                }
            }
            return null
        }

        private fun FileChannel.readAt(offset: Long, length: Int): ByteBuffer {
            val buffer = ByteBuffer.allocate(length).order(ByteOrder.LITTLE_ENDIAN)
            while (buffer.hasRemaining()) {
                if (read(buffer, offset + buffer.position()) <= 0) throw IOException("Zip ends early")
            }
            buffer.flip()
            return buffer
        }

        private fun ByteBuffer.u16(at: Int): Int = getShort(at).toInt() and 0xFFFF

        private fun ByteBuffer.u32(at: Int): Long = getInt(at).toLong() and 0xFFFFFFFFL

        private fun InputStream.readLimited(maxBytes: Int): ByteArray? {
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                val count = read(buffer)
                if (count == -1) return output.toByteArray()
                if (output.size() + count > maxBytes) return null
                output.write(buffer, 0, count)
            }
        }
    }
}
