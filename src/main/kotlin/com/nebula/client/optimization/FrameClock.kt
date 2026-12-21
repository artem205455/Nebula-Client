package com.nebula.client.optimization

import java.util.function.LongSupplier

/**
 * Frames per second measured from rendered frames with a monotonic clock.
 * Wall-clock corrections must never make FPS negative or freeze its update.
 */
class FrameClock(private val clock: LongSupplier) {

    constructor() : this(LongSupplier { System.nanoTime() })

    private var lastSample: Long = clock.asLong
    private var frames: Int = 0
    private var fps: Int = 0

    fun frame() {
        val now = clock.asLong
        frames++
        val elapsed = now - lastSample
        if (elapsed >= SECOND_NANOS) {
            fps = minOf(
                Int.MAX_VALUE.toLong(),
                Math.round((frames.toDouble() * SECOND_NANOS) / elapsed),
            ).toInt()
            frames = 0
            lastSample = now
        }
    }

    fun fps(): Int {
        return fps
    }

    private companion object {
        private const val SECOND_NANOS = 1_000_000_000L
    }
}
