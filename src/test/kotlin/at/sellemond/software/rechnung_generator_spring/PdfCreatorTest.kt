package at.sellemond.software.rechnung_generator_spring

import RechnungenFolderCreator
import at.sellemond.software.rechnung_generator_spring.model.AbrechnungProperties
import at.sellemond.software.rechnung_generator_spring.prompt.LeistungszeitraumFactory
import at.sellemond.software.rechnung_generator_spring.prompt.UnternehmenPromptResult
import com.itextpdf.kernel.pdf.PdfDocument
import com.itextpdf.kernel.pdf.PdfReader
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import java.io.File
import java.math.BigDecimal
import java.util.Properties

internal class PdfCreatorTest {

    private val kundeShortName = "junit-pdfcreator"

    private val abrechnungProperties = AbrechnungProperties(
        stundensatz = 100.0,
        einheit = "Stunden",
        taetigkeit = "Softwareentwicklung",
        ust = 20,
        iban = "AT12 3456 7890 1234 5678",
        zahlungsbedingungen = "14 Tage netto",
    )

    private val pdfCreator = PdfCreator(abrechnungProperties)

    @AfterEach
    internal fun tearDown() {
        File(RechnungenFolderCreator.getFileDestination(kundeShortName)).deleteRecursively()
    }

    @Test
    internal fun `creates pdf in the customer folder with the expected file name`() {
        val pdfFileName = createRechnung(hours = BigDecimal("12.5"))

        assertThat(pdfFileName)
            .isEqualTo("rechnungen/$kundeShortName/rechnung_${kundeShortName}_3_2025.pdf")
        assertThat(File(pdfFileName)).exists().isFile
        assertThat(File(pdfFileName).length()).isGreaterThan(0)
    }

    @Test
    internal fun `pdf contains issuer, customer, period, invoice number and totals`() {
        val text = extractText(createRechnung(hours = BigDecimal("12.5")))

        assertThat(text)
            .contains("Aussteller GmbH")
            .contains("Ausstellerweg 1")
            .contains("Kunde AG")
            .contains("Kundenstrasse 2")
            .contains("Rechnung $kundeShortName-2025/03")
            .contains("Leistungszeitraum 1.-31.03.2025")
            .contains("Ihre (Kunden) UID Nr.: ATU22222222")
            .contains("Softwareentwicklung")
            .contains("20% Ust: 250.00")
            .contains("Gesamtbetrag inkl. Ust: 1500.00")
            .contains("Zahlungsbedingungen: 14 Tage netto")
            .contains("IBAN: AT12 3456 7890 1234 5678")
            .contains("UID NR.: ATU11111111")
    }

    @Test
    internal fun `totals are rounded to two decimals`() {
        val text = extractText(createRechnung(hours = BigDecimal("0.333")))

        // net = 0.333 * 100 = 33.30, USt 20 % = 6.66, gross = 39.96
        assertThat(text)
            .contains("20% Ust: 6.66")
            .contains("Gesamtbetrag inkl. Ust: 39.96")
    }

    @Test
    internal fun `overwrites an existing invoice for the same period`() {
        val first = createRechnung(hours = BigDecimal("1"))
        val second = createRechnung(hours = BigDecimal("2"))

        assertThat(second).isEqualTo(first)
        assertThat(extractText(second)).contains("Gesamtbetrag inkl. Ust: 240.00")
    }

    @Test
    internal fun `reverse charge invoice has no USt, net total and the transfer-of-liability notice`() {
        val kunde = kundenProperties().apply {
            setProperty("land", "Deutschland")
            setProperty("uid", "DE123456789")
            setProperty("steuer-modus", "reverse-charge")
        }

        val text = extractText(createRechnung(hours = BigDecimal("12.5"), kunde = kunde))

        assertThat(text)
            .contains("Ihre (Kunden) UID Nr.: DE123456789")
            .contains("UID NR.: ATU11111111")
            .contains("Gesamtbetrag: 1250.00")
            .contains("Übergang der Steuerschuld auf den Leistungsempfänger (Reverse Charge).")
            .doesNotContain("Ust: ")
            .doesNotContain("inkl. Ust")
    }

    @Test
    internal fun `customer specific stundensatz overrides the global one`() {
        val kunde = kundenProperties().apply { setProperty("stundensatz", "120.50") }

        val text = extractText(createRechnung(hours = BigDecimal("10"), kunde = kunde))

        // net = 10 * 120.50 = 1205.00, USt 20 % = 241.00, gross = 1446.00
        assertThat(text)
            .contains("120.50")
            .contains("1205.00")
            .contains("20% Ust: 241.00")
            .contains("Gesamtbetrag inkl. Ust: 1446.00")
    }

    @Test
    internal fun `sub-cent stundensatz is shown exactly and full days stay exact`() {
        val kunde = kundenProperties().apply { setProperty("stundensatz", "88.125") }

        val text = extractText(createRechnung(hours = BigDecimal("16"), kunde = kunde))

        // 2 days of 8 h at 705 €/day = 1410.00
        assertThat(text)
            .contains("88.125")
            .contains("1410.00")
    }

    @Test
    internal fun `reverse charge notice text is configurable`() {
        val creator = PdfCreator(abrechnungProperties.copy(reverseChargeHinweis = "Reverse Charge – Steuerschuldnerschaft des Leistungsempfängers"))
        val kunde = kundenProperties().apply {
            setProperty("uid", "DE123456789")
            setProperty("steuer-modus", "reverse-charge")
        }

        val pdf = creator.createRechnung(
            UnternehmenPromptResult(kunde, unternehmenProperties()),
            LeistungszeitraumFactory.create(2025, 3),
            BigDecimal("1"),
        )

        assertThat(extractText(pdf)).contains("Steuerschuldnerschaft des Leistungsempfängers")
    }

    private fun createRechnung(hours: BigDecimal, kunde: Properties = kundenProperties()): String = pdfCreator.createRechnung(
        UnternehmenPromptResult(kunde, unternehmenProperties()),
        LeistungszeitraumFactory.create(2025, 3),
        hours,
    )

    private fun extractText(pdfFileName: String): String =
        PdfDocument(PdfReader(pdfFileName)).use { pdf ->
            (1..pdf.numberOfPages).joinToString("\n") { PdfTextExtractor.getTextFromPage(pdf.getPage(it)) }
        }

    private fun kundenProperties() = Properties().apply {
        setProperty("short-name", kundeShortName)
        setProperty("name", "Kunde AG")
        setProperty("strasse", "Kundenstrasse 2")
        setProperty("stadt", "1020 Wien")
        setProperty("land", "Oesterreich")
        setProperty("uid", "ATU22222222")
        setProperty("email", "kunde@example.com")
    }

    private fun unternehmenProperties() = Properties().apply {
        setProperty("short-name", "aussteller")
        setProperty("name", "Aussteller GmbH")
        setProperty("strasse", "Ausstellerweg 1")
        setProperty("stadt", "1010 Wien")
        setProperty("land", "Oesterreich")
        setProperty("telNr", "+43 1 234567")
        setProperty("website", "www.aussteller.example")
        setProperty("uid", "ATU11111111")
        setProperty("email", "aussteller@example.com")
    }
}
