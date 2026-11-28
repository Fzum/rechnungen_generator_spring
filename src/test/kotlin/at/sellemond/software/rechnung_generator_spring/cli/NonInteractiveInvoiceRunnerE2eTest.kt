package at.sellemond.software.rechnung_generator_spring.cli

import RechnungenFolderCreator
import at.sellemond.software.rechnung_generator_spring.termination.email.EmailInitiator
import at.sellemond.software.rechnung_generator_spring.termination.pathopener.PathOpener
import com.itextpdf.kernel.pdf.PdfDocument
import com.itextpdf.kernel.pdf.PdfReader
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor
import model.Unternehmen
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mockito.mockingDetails
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.boot.test.mock.mockito.MockReset
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import java.io.File
import java.nio.file.Path

/**
 * Boots the whole application with non-interactive arguments, exactly as
 * `java -jar app.jar --issuer=... --customer=...` would, and checks the outcome: the
 * [at.sellemond.software.rechnung_generator_spring.RechnungGeneratorCommandLineRunner] dispatches to
 * [NonInteractiveInvoiceRunner], a real PDF is written, the JSON result is printed, and the mail
 * draft / Finder side effects are requested with the right data.
 *
 * Only the OS-specific side effects ([EmailInitiator], [PathOpener]) are mocked, so the test runs
 * headless on any OS, including the Linux CI runner.
 */
@SpringBootTest(
    args = [
        "--issuer=test-unternehmen",
        "--customer=test-kunde",
        "--period=2025-02",
        "--hours=10.5",
        "--report-pdf=src/test/resources/fixtures/harvest-report.pdf",
        "--format=json",
    ]
)
@ExtendWith(OutputCaptureExtension::class)
internal class NonInteractiveInvoiceRunnerE2eTest {

    // Replace the OS-selected beans by name; the Mac/Windows implementations are also registered as
    // @Components, so a by-type replacement would be ambiguous. The run happens once at context
    // start-up, so the recorded invocations must not be reset between test methods.
    @MockBean(name = "emailInitiator", reset = MockReset.NONE)
    private lateinit var emailInitiator: EmailInitiator

    @MockBean(name = "pathOpener", reset = MockReset.NONE)
    private lateinit var pathOpener: PathOpener

    private val expectedPdf = File("rechnungen/test-kunde/rechnung_test-kunde_2_2025.pdf")

    companion object {
        @JvmStatic
        @AfterAll
        fun cleanUp() {
            val folder = File(RechnungenFolderCreator.getFileDestination("test-kunde"))
            File(folder, "rechnung_test-kunde_2_2025.pdf").delete()
            folder.delete() // only succeeds if no other invoices live there
            File(RechnungenFolderCreator.destination).delete()
        }
    }

    @Test
    internal fun `writes the invoice pdf with the expected content`() {
        assertThat(expectedPdf).exists().isFile

        val text = PdfDocument(PdfReader(expectedPdf)).use { pdf ->
            (1..pdf.numberOfPages).joinToString("\n") { PdfTextExtractor.getTextFromPage(pdf.getPage(it)) }
        }
        assertThat(text)
            .contains("Test Unternehmen GmbH")
            .contains("Test Kunde GmbH")
            .contains("Rechnung test-kunde-2025/02")
            .contains("Leistungszeitraum 1.-28.02.2025")
            .contains("20% Ust: 210.00")
            .contains("Gesamtbetrag inkl. Ust: 1260.00")
    }

    @Test
    internal fun `prints a single json result with totals and attachments`(output: CapturedOutput) {
        val json = output.out.lines().single { it.startsWith("{") }

        val pdfPath = expectedPdf.absolutePath
        val reportPath = File("src/test/resources/fixtures/harvest-report.pdf").absolutePath
        assertThat(json)
            .contains("\"invoiceNumber\":\"Rechnung test-kunde-2025/02\"")
            .contains("\"pdfPath\":\"$pdfPath\"")
            .contains("\"customer\":\"test-kunde\"")
            .contains("\"issuer\":\"test-unternehmen\"")
            .contains("\"period\":\"2025-02\"")
            .contains("\"hours\":10.5")
            .contains("\"net\":1050.00")
            .contains("\"vat\":210.00")
            .contains("\"gross\":1260.00")
            .contains("\"attachments\":[\"$pdfPath\",\"$reportPath\"]")
            .contains("\"warnings\":[]")
    }

    @Test
    internal fun `requests a mail draft with invoice and report attached`() {
        val calls = mockingDetails(emailInitiator).invocations.filter { it.method.name == "initiateEmail" }
        assertThat(calls).hasSize(1)

        val (kunde, zeitraum, attachments) = calls.single().arguments
        assertThat((kunde as Unternehmen).shortName).isEqualTo("test-kunde")
        assertThat(zeitraum).isEqualTo("1.-28.02.2025")
        assertThat(attachments as List<*>).containsExactly(
            Path.of(expectedPdf.absolutePath),
            Path.of("src/test/resources/fixtures/harvest-report.pdf").toAbsolutePath(),
        )
    }

    @Test
    internal fun `opens the generated pdf and its folder`() {
        val calls = mockingDetails(pathOpener).invocations.map { it.method.name to it.arguments.single() }
        assertThat(calls).containsExactly(
            "openRechnungFile" to "rechnungen/test-kunde/rechnung_test-kunde_2_2025.pdf",
            "openRechnungFolder" to "rechnungen/test-kunde/rechnung_test-kunde_2_2025.pdf",
        )
    }
}
