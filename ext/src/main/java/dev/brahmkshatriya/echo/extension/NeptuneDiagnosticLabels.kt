package dev.brahmkshatriya.echo.extension

import java.util.Locale

internal class NeptuneDiagnosticLabels(locale: Locale) {
    private val italian = locale.language == "it"
    private fun label(en: String, it: String) = if (italian) it else en
    val developer = label("Developer", "Sviluppatore")
    val mode = label("Enable diagnostics", "Abilita diagnostica")
    val help = label("Record catalog and audio checks, timings and errors locally.", "Registra localmente controlli del catalogo e audio, tempi ed errori.")
    val report = label("Diagnostic report", "Report diagnostico")
    val reportHelp = label("Select the report text to copy it manually.", "Seleziona il testo del report per copiarlo manualmente.")
    val refresh = label("Refresh report", "Aggiorna report")
    val refreshHelp = label("Update the report with current session data.", "Aggiorna il report con i dati della sessione corrente.")
    val refreshed = label("Report refreshed", "Report aggiornato")
    val copy = label("Copy report", "Copia report")
    val copyHelp = label("Copy the latest diagnostic report to clipboard.", "Copia negli appunti il report diagnostico aggiornato.")
    val copied = label("Report copied", "Report copiato")
    val copyFailed = label("Clipboard unavailable; select report text manually.", "Appunti non disponibili; seleziona il testo manualmente.")
    val export = label("Export report (.txt)", "Esporta report (.txt)")
    val exportHelp = label("Save a text report in Downloads/Neptune-Diagnostics (Android 10+).", "Salva il report in Download/Neptune-Diagnostics (Android 10+).")
    val exported = label("Report exported:", "Report esportato:")
    val exportFailed = label("Export unavailable; copy the report instead.", "Esportazione non disponibile; copia il report.")
    val reset = label("Reset diagnostics", "Azzera diagnostica")
    val resetHelp = label("Clear diagnostic counters and recent events.", "Azzera contatori ed eventi recenti.")
    val resetDone = label("Diagnostics reset", "Diagnostica azzerata")
}
