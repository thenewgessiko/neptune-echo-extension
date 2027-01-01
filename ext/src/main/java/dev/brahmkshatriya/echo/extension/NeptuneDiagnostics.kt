package dev.brahmkshatriya.echo.extension

import kotlinx.coroutines.CancellationException

/** Standalone equivalent of Core's bounded, in-memory Neptune observer. No request URLs or user data. */
internal class NeptuneDiagnostics {
    private val lock = Any()
    private var started = System.nanoTime()
    private var enabled = false
    private var generation = 0L
    private val counts = linkedMapOf<String, Long>()
    private val events = ArrayDeque<String>()
    private var active = 0
    private var peak = 0

    fun setEnabled(value: Boolean) = synchronized(lock) {
        if (enabled != value) {
            enabled = value
            resetLocked()
        }
    }

    fun reset() = synchronized(lock) { resetLocked() }

    private fun resetLocked() {
        generation++
        started = System.nanoTime()
        counts.clear()
        events.clear()
        active = 0
        peak = 0
    }

    private fun count(key: String) {
        counts[key] = (counts[key] ?: 0L) + 1L
    }

    suspend fun <T> observe(stage: String, detail: String, block: suspend () -> T): T {
        val safeStage = if (stage == "catalog" || stage == "audio") stage else "unknown"
        val safeDetail = if (detail in listOf("official", "upcoming", "spoilers", "FLAC", "MP3-320", "MP3-128")) detail else "unknown"
        val startedAt = System.nanoTime()
        val epoch = synchronized(lock) {
            if (!enabled) null else {
                count("$safeStage requests")
                active++
                peak = maxOf(peak, active)
                generation
            }
        }
        if (epoch == null) return block()
        var outcome = "success"
        try {
            return block()
        } catch (e: CancellationException) {
            outcome = "cancelled"
            throw e
        } catch (e: Exception) {
            outcome = "errors"
            throw e
        } finally {
            synchronized(lock) {
                if (generation == epoch) {
                    active--
                    count("$safeStage $outcome")
                    if (events.size >= 100) events.removeFirst()
                    events.addLast("$safeStage $safeDetail $outcome elapsedMs=${(System.nanoTime() - startedAt) / 1000000}")
                }
            }
        }
    }

    fun report(previewsEnabled: Boolean = false): String = synchronized(lock) {
        buildString {
            appendLine("Neptune Diagnostic Report v1.0.1")
            appendLine("Diagnostics schema: 1")
            appendLine("Diagnostics: ${if (enabled) "enabled" else "disabled"}")
            appendLine("Session seconds: ${(System.nanoTime() - started) / 1000000000}")
            appendLine("Upcoming / Spoilers: ${if (previewsEnabled) "enabled" else "disabled"}")
            appendLine("Active observations: $active; peak: $peak")
            for (stage in listOf("catalog", "audio")) {
                for (field in listOf("requests", "success", "errors", "cancelled")) {
                    val key = "$stage $field"
                    appendLine("$key: ${counts[key] ?: 0L}")
                }
            }
            appendLine("Recent events (${events.size}/100)")
            events.forEach { appendLine(it) }
        }
    }
}
