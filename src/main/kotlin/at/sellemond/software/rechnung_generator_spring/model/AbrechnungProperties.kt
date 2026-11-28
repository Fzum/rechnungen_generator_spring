package at.sellemond.software.rechnung_generator_spring.model

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "abrechnung")
data class AbrechnungProperties(
    val stundensatz: Double,
    val einheit: String,
    val taetigkeit: String,
    val ust: Int,
    val iban: String,
    val zahlungsbedingungen: String,
    /** Pflichthinweis auf Rechnungen an Kunden mit `steuer-modus=reverse-charge`. */
    val reverseChargeHinweis: String = DEFAULT_REVERSE_CHARGE_HINWEIS
) {
    companion object {
        const val DEFAULT_REVERSE_CHARGE_HINWEIS =
            "Übergang der Steuerschuld auf den Leistungsempfänger (Reverse Charge)."
    }
}
