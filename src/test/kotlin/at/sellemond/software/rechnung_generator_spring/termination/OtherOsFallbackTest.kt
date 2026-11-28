package at.sellemond.software.rechnung_generator_spring.termination

import at.sellemond.software.rechnung_generator_spring.termination.email.EmailInitiatorConfiguration
import at.sellemond.software.rechnung_generator_spring.termination.email.EmailProperties
import at.sellemond.software.rechnung_generator_spring.termination.email.LoggingEmailInitiator
import at.sellemond.software.rechnung_generator_spring.termination.pathopener.LoggingPathOpener
import at.sellemond.software.rechnung_generator_spring.termination.pathopener.PathOpenerConfiguration
import model.Adresse
import model.Contact
import model.Unternehmen
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatCode
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.nio.file.Path

class OtherOsFallbackTest {

    private lateinit var originalOsName: String

    @BeforeEach
    fun pretendLinux() {
        originalOsName = System.getProperty("os.name")
        System.setProperty("os.name", "Linux")
    }

    @AfterEach
    fun restoreOsName() {
        System.setProperty("os.name", originalOsName)
    }

    @Test
    fun `linux is detected as OTHER`() {
        assertThat(getOperatingSystem()).isEqualTo(OperatingSystem.OTHER)
    }

    @Test
    fun `OTHER gets logging implementations instead of failing startup`() {
        assertThat(EmailInitiatorConfiguration().emailInitiator(EmailProperties("s", "b")))
            .isInstanceOf(LoggingEmailInitiator::class.java)
        assertThat(PathOpenerConfiguration().pathOpener()).isInstanceOf(LoggingPathOpener::class.java)
    }

    @Test
    fun `logging implementations do not throw`() {
        val kunde = Unternehmen(
            "kunde", "Kunde GmbH", Adresse("Str 1", "Wien", "AT"), "ATU0", Contact("0", "web", "kunde@example.com")
        )
        assertThatCode {
            LoggingEmailInitiator().initiateEmail(kunde, "05/2026", listOf(Path.of("/tmp/rechnung.pdf")))
            LoggingPathOpener().openRechnungFile("rechnungen/test/rechnung.pdf")
            LoggingPathOpener().openRechnungFolder("rechnungen/test/rechnung.pdf")
        }.doesNotThrowAnyException()
    }
}
