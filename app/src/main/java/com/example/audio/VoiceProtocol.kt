package com.example.audio

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets

/**
 * Lightweight binary framing protocol shared between Bluetooth RFCOMM and Wi-Fi TCP sockets.
 * Frame layout: [1-byte type] [4-byte big-endian payload length] [payload bytes]
 */
object VoiceProtocol {
    const val TYPE_RING: Byte = 1
    const val TYPE_ACCEPT: Byte = 2
    const val TYPE_REJECT: Byte = 3
    const val TYPE_HANGUP: Byte = 4
    const val TYPE_AUDIO: Byte = 5
    const val TYPE_PING: Byte = 6

    private const val MAX_PAYLOAD_BYTES = 64 * 1024

    data class Frame(val type: Byte, val payload: ByteArray) {
        fun payloadAsString(): String = String(payload, StandardCharsets.UTF_8)

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Frame) return false
            return type == other.type && payload.contentEquals(other.payload)
        }

        override fun hashCode(): Int = 31 * type + payload.contentHashCode()
    }

    class Writer(outputStream: OutputStream) {
        private val dos = DataOutputStream(outputStream)
        private val lock = Any()

        fun writeControl(type: Byte, text: String = "") {
            val bytes = text.toByteArray(StandardCharsets.UTF_8)
            writeFrame(type, bytes, bytes.size)
        }

        fun writeAudio(pcmBytes: ByteArray, length: Int) {
            writeFrame(TYPE_AUDIO, pcmBytes, length)
        }

        private fun writeFrame(type: Byte, data: ByteArray, length: Int) {
            synchronized(lock) {
                dos.writeByte(type.toInt())
                dos.writeInt(length)
                if (length > 0) {
                    dos.write(data, 0, length)
                }
                dos.flush()
            }
        }
    }

    class Reader(inputStream: InputStream) {
        private val dis = DataInputStream(inputStream)

        fun readFrame(): Frame {
            val type = dis.readByte()
            val length = dis.readInt()
            if (length < 0 || length > MAX_PAYLOAD_BYTES) {
                throw IllegalStateException("Invalid frame length: $length")
            }
            val payload = ByteArray(length)
            if (length > 0) {
                dis.readFully(payload)
            }
            return Frame(type, payload)
        }
    }
}
