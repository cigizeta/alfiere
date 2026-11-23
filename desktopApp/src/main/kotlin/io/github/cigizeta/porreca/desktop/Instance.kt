package io.github.cigizeta.porreca.desktop

import java.io.File
import java.io.RandomAccessFile
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.channels.FileLock
import kotlin.concurrent.thread

/**
 * One porreca window at a time. The first one holds a lock on `instance.lock` and listens on a
 * loopback port written to `instance.port`. Others send it one byte there: a later window start
 * (a second launch, or a toast click) sends [RAISE] and exits; the background `--check` sends
 * [UPDATE] after recording alerts, and takes a successful connection as "porreca is open", in
 * which case it shows no toast.
 */
class Instance private constructor(private val lock: FileLock, private val server: ServerSocket) {
    /** Calls [onMessage] on a background thread with each byte another porreca sends. */
    fun listen(onMessage: (Int) -> Unit) {
        thread(isDaemon = true, name = "porreca-instance") {
            while (!server.isClosed) {
                runCatching { server.accept().use { onMessage(it.getInputStream().read()) } }
            }
        }
    }

    fun close() {
        runCatching { server.close() }
        runCatching { lock.release() }
    }

    companion object {
        /** Bring the window to the front and check. */
        const val RAISE = 'R'.code

        /** The database changed: reread it. Also used as a probe, harmless on its own. */
        const val UPDATE = 'U'.code

        /** The lock if this is the first porreca window; otherwise the first is raised and null returned. */
        fun acquire(dir: File): Instance? {
            dir.mkdirs()
            val channel = RandomAccessFile(File(dir, "instance.lock"), "rw").channel
            val lock = runCatching { channel.tryLock() }.getOrNull()
            if (lock == null) {
                channel.close()
                send(dir, RAISE)
                return null
            }
            val server = ServerSocket(0, 4, InetAddress.getLoopbackAddress())
            File(dir, "instance.port").writeText(server.localPort.toString())
            return Instance(lock, server)
        }

        /** Sends [message] to the open porreca window; false when none answers. */
        fun send(dir: File, message: Int): Boolean =
            runCatching {
                val port = File(dir, "instance.port").readText().trim().toInt()
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(InetAddress.getLoopbackAddress(), port), 2_000)
                    socket.getOutputStream().write(message)
                }
                true
            }.getOrDefault(false)
    }
}
