package com.mochi.emulator

import androidx.annotation.Keep
import java.io.Closeable
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/** One outstanding request. Discard the connection on malformed or late replies. */
@Keep
internal class Cable(
    val host: Boolean,
    private val input: DataInputStream,
    private val output: DataOutputStream,
    private val socket: Closeable
) : Closeable {
    private val incoming = ArrayBlockingQueue<Int>(1)
    private val replies = ArrayBlockingQueue<Int>(1)
    private val stopped = AtomicBoolean()
    val connected get() = !stopped.get()

    init {
        thread(isDaemon = true, name = "Mochi cable") {
            try {
                while (connected) {
                    val queue = when (input.readUnsignedByte()) {
                        1 -> incoming
                        2 -> replies
                        else -> break
                    }
                    if (!queue.offer(input.readUnsignedShort())) break
                }
            } catch (_: IOException) {
                // EOF and cancellation both stop the session.
            } finally { close() }
        }
    }

    private fun send(tag: Int, word: Int): Boolean {
        if (!connected) return false
        return try {
            output.write(byteArrayOf(tag.toByte(), (word ushr 8).toByte(), word.toByte()))
            output.flush()
            true
        } catch (_: IOException) { close(); false }
    }

    // Called by both native cores on their emulation thread.
    fun exchange(word: Int): Int {
        if (!send(1, word)) return -1
        val reply = try { replies.poll(3, TimeUnit.SECONDS) }
            catch (_: InterruptedException) { Thread.currentThread().interrupt(); null }
        if (reply == null) close()
        return reply ?: -1
    }

    fun answer(word: Int): Int {
        val request = incoming.poll() ?: return -1
        return if (request >= 0 && send(2, word)) request else -1
    }

    override fun close() {
        if (stopped.compareAndSet(false, true)) {
            replies.offer(-1)
            try { socket.close() } catch (_: IOException) { /* already disconnected */ }
        }
    }
}
