package io.github.boulea7.focusspace.core

/** Mutable [Clock] for deterministic JVM tests. */
class FakeClock(var now: Long = 0L) : Clock {
    override fun nowMillis(): Long = now

    fun advance(deltaMs: Long) {
        now += deltaMs
    }

    fun set(value: Long) {
        now = value
    }
}
