package at.sellemond.software.rechnung_generator_spring.termination.email

import model.Unternehmen
import org.slf4j.LoggerFactory
import java.nio.file.Path

/**
 * Fallback for operating systems without a desktop mail integration (e.g. Linux, CI containers).
 * Does not launch anything; it only logs (to STDERR, see logback-spring.xml) what draft would have
 * been prepared, so the run still succeeds and the invoice PDF is produced.
 */
class LoggingEmailInitiator : EmailInitiator {

    private val log = LoggerFactory.getLogger(LoggingEmailInitiator::class.java)

    override fun initiateEmail(kunde: Unternehmen, zeitraum: String, attachments: List<Path>) {
        log.info(
            "No mail client integration on this OS; skipping draft to {} for {} (attachments: {})",
            kunde.contact.email, zeitraum, attachments.ifEmpty { "none" }
        )
    }
}
