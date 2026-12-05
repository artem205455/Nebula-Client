package com.nebula.client.cosmetics;

import com.nebula.client.core.Log;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The one thread that does the cosmetics work: every request and every image.
 *
 * <p>It is a daemon thread with a bounded queue, so the work never runs on the
 * thread that draws the world and a server list never waits for it: joining a
 * server is the game's own network, and this service being down cannot delay
 * it. A task that is submitted while the queue is full is dropped rather than
 * queued behind a slower one — the next tick asks again.</p>
 *
 * <p>A task that throws is logged and the loop goes on: one image that cannot
 * be read must not stop the skins of twenty other players.</p>
 */
final class CosmeticsWorker {

    private static final int MAX_TASKS = 256;

    private final BlockingQueue<Runnable> tasks = new ArrayBlockingQueue<Runnable>(MAX_TASKS);
    private final AtomicBoolean busy = new AtomicBoolean();
    private final Thread thread;

    CosmeticsWorker() {
        this.thread = new Thread(new Runnable() {
            @Override
            public void run() {
                loop();
            }
        }, "nebula-cosmetics");
        this.thread.setDaemon(true);
        this.thread.start();
    }

    /**
     * Queues one task, or reports that the queue was full. The caller must know:
     * a request that was dropped here was never asked for, and a marker it set
     * to remember that would otherwise keep the image from ever being fetched.
     */
    boolean submit(Runnable task) {
        if (task == null) {
            return false;
        }
        return tasks.offer(task);
    }

    /** True while a task runs, which is how a round waits for the one before it. */
    boolean busy() {
        return busy.get();
    }

    private void loop() {
        while (true) {
            Runnable task;
            try {
                task = tasks.take();
            } catch (InterruptedException stop) {
                Thread.currentThread().interrupt();
                return;
            }
            busy.set(true);
            try {
                task.run();
            } catch (Throwable error) {
                Log.error("[nebula] cosmetics: a task failed", error);
            } finally {
                busy.set(false);
            }
        }
    }
}
