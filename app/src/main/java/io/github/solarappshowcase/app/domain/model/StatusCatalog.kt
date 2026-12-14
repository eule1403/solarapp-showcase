package io.github.solarappshowcase.app.domain.model

enum class StatusSeverity {
    INFO_GRAY,
    WARNING_YELLOW,
    CRITICAL_RED
}

data class StatusInfo(
    val code: String,
    val title: String,
    val description: String,
    val severity: StatusSeverity
)

/** Generic demo status codes – no references to real hardware or manufacturers. */
object StatusCatalog {

    private val entries = listOf(
        StatusInfo("S00", "Kein aktiver Status", "Keine Statusmeldung vorhanden.", StatusSeverity.INFO_GRAY),
        StatusInfo("S01", "Normalbetrieb", "Die Anlage arbeitet im Normalbetrieb.", StatusSeverity.INFO_GRAY),
        StatusInfo("S02", "Anlage gestartet", "Regulärer Startvorgang der Anlage.", StatusSeverity.INFO_GRAY),
        StatusInfo("S03", "Standby / Nacht", "Keine PV-Einspeisung (z. B. nachts oder bei Bewölkung).", StatusSeverity.INFO_GRAY),
        StatusInfo("W01", "Netzspannungsabweichung", "Netzspannung außerhalb des Toleranzbereichs.", StatusSeverity.WARNING_YELLOW),
        StatusInfo("W02", "Netzfrequenzabweichung", "Netzfrequenz außerhalb des Toleranzbereichs.", StatusSeverity.WARNING_YELLOW),
        StatusInfo("I01", "Leistungsreduzierung aktiv", "Einspeisung wird aufgrund von Netzbedingungen gedrosselt.", StatusSeverity.WARNING_YELLOW),
        StatusInfo("I02", "Leistungsbegrenzung aktiv", "Maximale Ausgangsleistung ist auf einen Schwellenwert begrenzt.", StatusSeverity.WARNING_YELLOW),
        StatusInfo("E01", "Übertemperatur", "Kritische Betriebstemperatur erreicht; Belüftung prüfen.", StatusSeverity.CRITICAL_RED),
        StatusInfo("E02", "Kommunikationsfehler", "Keine Verbindung zum Datenpfad der Anlage.", StatusSeverity.CRITICAL_RED)
    ).associateBy { it.code }

    fun lookup(code: String): StatusInfo =
        entries[code] ?: StatusInfo(
            code = code,
            title = "Unbekannter Status $code",
            description = "Nicht dokumentierter Statuscode. Solange die Anlage normal einspeist, besteht kein akuter Handlungsbedarf.",
            severity = StatusSeverity.WARNING_YELLOW
        )
}
