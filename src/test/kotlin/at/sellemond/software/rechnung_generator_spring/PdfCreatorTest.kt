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

    private fun createRechnung(hours: BigDecimal): String = pdfCreator.createRechnung(
        UnternehmenPromptResult(kundenProperties(), unternehmenProperties()),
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
