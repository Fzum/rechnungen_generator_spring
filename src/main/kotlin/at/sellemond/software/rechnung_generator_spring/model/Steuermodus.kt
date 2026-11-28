package model

/**
 * Steuerliche Behandlung eines Kunden.
 *
 * - [INLAND]: normale Rechnung mit dem in `abrechnung.ust` konfigurierten Steuersatz.
 * - [REVERSE_CHARGE]: B2B-Dienstleistung an einen Unternehmer in einem anderen EU-Mitgliedstaat.
 *   Die Steuerschuld geht auf den Leistungsempfänger über, daher 0 % USt, kein USt-Betrag und ein
 *   Hinweis auf den Übergang der Steuerschuld auf der Rechnung. Die UID des Kunden ist Pflicht.
 */
enum class Steuermodus(val propertyValue: String) {
    INLAND("inland"),
    REVERSE_CHARGE("reverse-charge");

    companion object {
        fun fromProperty(value: String?): Steuermodus {
            if (value.isNullOrBlank()) return INLAND
            return values().firstOrNull { it.propertyValue.equals(value.trim(), ignoreCase = true) }
                ?: throw IllegalArgumentException(
                    "Unbekannter steuer-modus '$value'. Erlaubt: ${values().joinToString { it.propertyValue }}"
                )
        }
    }
}
