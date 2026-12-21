package com.nebula.client.cosmetics

import com.nebula.client.core.Log
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.BlockingQueue
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The one thread that does the cosmetics work: every request and every image.
 *
 * It is a daemon thread with a bounded queue, so the work never runs on the
 * thread that draws the world and a server list never waits for it: joining a
 * server is the game's own network, and this service being down cannot delay
 * it. A task that is submitted while the queue is full is dropped rather than
 * queued behind a slower one — the next tick asks again.
 *
 * A task that throws is logged and the loop goes on: one image that cannot be
 * read must not stop the skins of twenty other players.
 */
class CosmeticsWorker {

    private val tasks: BlockingQueue<Runnable> = ArrayBlockingQueue<Runnable>(MAX_TASKS)
    private val busy = AtomicBoolean()
    private val thread: Thread = Thread(Runnable { loop() }, "nebula-cosmetics").apply {
        isDaemon = true
        start()
    }

    /**
     * Queues one task, or reports that the queue was full. The caller must
     * know: a request that was dropped here was never asked for, and a marker
     * it set to remember that would otherwise keep the image from ever being
     * fetched.
     */
    fun submit(task: Runnable?): Boolean {
        if (task == null) {
            return false
        }
        return tasks.offer(task)
    }

    /** True while a task runs, which is how a round waits for the one before it. */
    fun busy(): Boolean = busy.get()

    private fun loop() {
        while (true) {
            val task = try {
                tasks.take()
            } catch (stop: InterruptedException) {
                Thread.currentThread().interrupt()
                return
            }
            busy.set(true)
            try {
                task.run()
            } catch (error: Throwable) {
                Log.error("[nebula] cosmetics: a task failed", error)
            } finally {
                busy.set(false)
            }
        }
    }

    private companion object {
        private const val MAX_TASKS = 256
    }
}
