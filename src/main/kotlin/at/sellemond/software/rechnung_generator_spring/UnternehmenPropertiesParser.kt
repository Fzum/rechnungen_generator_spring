import model.Adresse
import model.Contact
import model.Steuermodus
import model.Unternehmen
import java.util.*

class UnternehmenPropertiesParser {
    companion object {
        fun parse(properties: Properties): Unternehmen {
            val unternehmen = Unternehmen(
                properties.getProperty("short-name"),
                properties.getProperty("name"),
                getAdresse(properties),
                properties.getProperty("uid"),
                getContact(properties),
                Steuermodus.fromProperty(properties.getProperty("steuer-modus")),
                parseStundensatz(properties)
            )
            require(unternehmen.steuermodus != Steuermodus.REVERSE_CHARGE || !unternehmen.uid.isNullOrBlank()) {
                "Kunde '${unternehmen.shortName}': steuer-modus=reverse-charge braucht eine uid (UID des Kunden)"
            }
            return unternehmen
        }

        private fun parseStundensatz(properties: Properties): Double? {
            val raw = properties.getProperty("stundensatz")?.trim()
            if (raw.isNullOrEmpty()) return null
            val value = raw.replace(',', '.').toDoubleOrNull()
            require(value != null && value > 0) {
                "Kunde '${properties.getProperty("short-name")}': ungültiger stundensatz '$raw' (erwartet z. B. 96.82)"
            }
            return value
        }

        private fun getAdresse(properties: Properties) = Adresse(
            properties.getProperty("strasse"),
            properties.getProperty("stadt"),
            properties.getProperty("land")
        )

        private fun getContact(properties: Properties) = Contact(
            properties.getProperty("telNr", ""),
            properties.getProperty("website", ""),
            properties.getProperty("email")
        )
    }
}