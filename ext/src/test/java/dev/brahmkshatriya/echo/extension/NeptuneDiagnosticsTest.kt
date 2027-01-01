package dev.brahmkshatriya.echo.extension

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class NeptuneDiagnosticsTest {
    @Test fun disabledDoesNotCollect() = runBlocking {
        val diagnostics = NeptuneDiagnostics()
        assertEquals(42, diagnostics.observe("catalog", "official") { 42 })
        assertTrue(diagnostics.report().contains("catalog requests: 0"))
    }

    @Test fun countsSuccessErrorAndCancellation() = runBlocking {
        val diagnostics = NeptuneDiagnostics()
        diagnostics.setEnabled(true)
        assertEquals("ok", diagnostics.observe("catalog", "official") { "ok" })
        val error = IllegalStateException("private URL")
        try {
            diagnostics.observe("audio", "FLAC") { throw error }
            fail("Expected the original exception")
        } catch (caught: IllegalStateException) { assertSame(error, caught) }
        try {
            diagnostics.observe("audio", "MP3-320") { throw CancellationException("private data") }
            fail("Expected cancellation")
        } catch (_: CancellationException) {}
        val report = diagnostics.report()
        assertTrue(report.contains("catalog success: 1"))
        assertTrue(report.contains("audio requests: 2"))
        assertTrue(report.contains("audio errors: 1"))
        assertTrue(report.contains("audio cancelled: 1"))
        assertTrue(report.contains("Active observations: 0; peak: 1"))
        assertFalse(report.contains("private"))
    }

    @Test fun eventLimitAndReset() = runBlocking {
        val diagnostics = NeptuneDiagnostics()
        diagnostics.setEnabled(true)
        repeat(110) { diagnostics.observe("catalog", "official") {} }
        assertTrue(diagnostics.report().contains("Recent events (100/100)"))
        assertTrue(diagnostics.report().contains("catalog requests: 110"))
        diagnostics.reset()
        assertTrue(diagnostics.report().contains("Recent events (0/100)"))
        assertTrue(diagnostics.report().contains("catalog requests: 0"))
    }

    @Test fun resetDuringObservationDoesNotCorruptNewSession() = runBlocking {
        val diagnostics = NeptuneDiagnostics()
        diagnostics.setEnabled(true)
        val entered = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        val job = launch {
            diagnostics.observe("audio", "FLAC") {
                entered.complete(Unit)
                finish.await()
            }
        }
        entered.await()
        assertTrue(diagnostics.report().contains("Active observations: 1; peak: 1"))
        diagnostics.reset()
        finish.complete(Unit)
        job.join()
        assertTrue(diagnostics.report().contains("Active observations: 0; peak: 0"))
        assertTrue(diagnostics.report().contains("audio success: 0"))
    }

    @Test fun disablingClearsExistingDataAndDoesNotCollect() = runBlocking {
        val diagnostics = NeptuneDiagnostics()
        diagnostics.setEnabled(true)
        diagnostics.observe("catalog", "upcoming") {}
        diagnostics.setEnabled(false)
        diagnostics.observe("catalog", "spoilers") {}
        assertTrue(diagnostics.report().contains("catalog requests: 0"))
        assertTrue(diagnostics.report().contains("Recent events (0/100)"))
    }
}
