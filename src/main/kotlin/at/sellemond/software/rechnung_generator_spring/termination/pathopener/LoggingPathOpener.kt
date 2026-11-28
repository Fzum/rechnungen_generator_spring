package at.sellemond.software.rechnung_generator_spring.termination.pathopener

import at.sellemond.software.rechnung_generator_spring.util.removeLastPathComponent
import org.slf4j.LoggerFactory

/**
 * Fallback for operating systems without a supported file-manager integration (e.g. Linux,
 * CI containers). Does not launch anything; it only logs the paths to STDERR.
 */
class LoggingPathOpener : PathOpener {

    private val log = LoggerFactory.getLogger(LoggingPathOpener::class.java)

    override fun openRechnungFile(pdfFileName: String) {
        log.info("No file opener on this OS; invoice written to {}", pdfFileName)
    }

    override fun openRechnungFolder(pdfFileName: String) {
        log.info("No file opener on this OS; invoice folder is {}", removeLastPathComponent(pdfFileName))
    }
}
