package at.sellemond.software.rechnung_generator_spring

import LeistungsaufstellungTable
import RechnungenFolderCreator
import UnternehmenPropertiesParser
import at.sellemond.software.rechnung_generator_spring.model.AbrechnungProperties
import at.sellemond.software.rechnung_generator_spring.prompt.LeistungszeitraumPromptResult
import at.sellemond.software.rechnung_generator_spring.prompt.UnternehmenPromptResult
import at.sellemond.software.rechnung_generator_spring.util.RechnungUidGenerator
import at.sellemond.software.rechnung_generator_spring.util.alignToBottom
import at.sellemond.software.rechnung_generator_spring.util.calculateNettobetrag
import at.sellemond.software.rechnung_generator_spring.util.calculateUstBetrag
import at.sellemond.software.rechnung_generator_spring.util.effectiveStundensatz
import at.sellemond.software.rechnung_generator_spring.util.effectiveUst
import at.sellemond.software.rechnung_generator_spring.util.formatCurrency
import at.sellemond.software.rechnung_generator_spring.util.toEuroFormat
import com.itextpdf.kernel.pdf.PdfDocument
import com.itextpdf.kernel.pdf.PdfWriter
import com.itextpdf.layout.Document
import com.itextpdf.layout.element.Paragraph
import com.itextpdf.layout.properties.TextAlignment
import model.Steuermodus
import model.Unternehmen
import org.springframework.stereotype.Component
import java.math.BigDecimal
import java.time.LocalDateTime

@Component
class PdfCreator(private val abrechnungProperties: AbrechnungProperties) {
    fun createRechnung(
        unternehmenPromptResult: UnternehmenPromptResult,
        leistungszeitraumPromptResult: LeistungszeitraumPromptResult,
        stundenleistungPromptResult: BigDecimal
    ): String {
        val kunde = UnternehmenPropertiesParser.parse(unternehmenPromptResult.kundenProperties)
        RechnungenFolderCreator.createFolderIfNotPresent(kunde.shortName)

        val pdfFileName = getPdfFileName(kunde, leistungszeitraumPromptResult)
        val writer = PdfWriter(pdfFileName)
        val pdf = PdfDocument(writer)
        val document = Document(pdf)

        val unternehmen = UnternehmenPropertiesParser.parse(unternehmenPromptResult.unternehmenProperties)

        val reverseCharge = kunde.steuermodus == Steuermodus.REVERSE_CHARGE
        val ust = effectiveUst(kunde.steuermodus, abrechnungProperties.ust)
        val stundensatz = effectiveStundensatz(kunde, abrechnungProperties.stundensatz)
        val nettobetrag = calculateNettobetrag(stundenleistungPromptResult, stundensatz)
        val ustBetrag = calculateUstBetrag(nettobetrag, ust)

        document
            .add(Paragraph(unternehmen.toString()))
            .add(Paragraph("An die:\n$kunde"))
            .add(getAusstellungsdatumParagraph())
            .add(getLeistungszeitraumParagraph(kunde, leistungszeitraumPromptResult))
            .add(Paragraph("Leistungszeitraum ${leistungszeitraumPromptResult.zeitraum}"))
            .add(Paragraph("Ihre (Kunden) UID Nr.: ${kunde.uid}"))
            .add(getTable(stundenleistungPromptResult, abrechnungProperties, stundensatz, ust))

        if (reverseCharge) {
            document
                .add(getGesamtbetragParagraph(nettobetrag))
                .add(Paragraph(abrechnungProperties.reverseChargeHinweis).setBold())
        } else {
            document
                .add(getUstBetragParagraph(ust, ustBetrag))
                .add(getGesamtbetragWithUstParagraph(ustBetrag, nettobetrag))
        }

        document
            .add(getZahlungsbedingungenParagraph(abrechnungProperties))
            .add(getZahlungsaufforderungParagraph(abrechnungProperties))
            .add(getImpressumParagraph(unternehmen).alignToBottom(pdf, document))

        document.close()

        return pdfFileName
    }

    private fun getPdfFileName(kunde: Unternehmen, leistungszeitraumPromptResult: LeistungszeitraumPromptResult) =
        "${RechnungenFolderCreator.destination}/${kunde.shortName}/rechnung_${kunde.shortName}" +
                "_${leistungszeitraumPromptResult.month}_${leistungszeitraumPromptResult.year}.pdf"

    private fun getLeistungszeitraumParagraph(
        kunde: Unternehmen,
        leistungszeitraumPromptResult: LeistungszeitraumPromptResult
    ) = Paragraph(
        RechnungUidGenerator.getUid(
            kunde.shortName,
            leistungszeitraumPromptResult.year,
            leistungszeitraumPromptResult.month
        )
    )

    private fun getAusstellungsdatumParagraph(): Paragraph =
        Paragraph("Wien, ${toEuroFormat(LocalDateTime.now())}").setTextAlignment(TextAlignment.RIGHT)

    private fun getTable(
        stundenLeistung: BigDecimal,
        abrechnungProperties: AbrechnungProperties,
        stundensatz: Double,
        ust: Int
    ) =
        LeistungsaufstellungTable()
            .addMenge(stundenLeistung)
            .addEinheit(abrechnungProperties.einheit)
            .addStundensatz(stundensatz)
            .addUst(ust)
            .addTaetigkeit(abrechnungProperties.taetigkeit)
            .addBetrag(calculateNettobetrag(stundenLeistung, stundensatz))

    private fun getUstBetragParagraph(ust: Int, ustBetrag: BigDecimal): Paragraph =
        Paragraph("$ust% Ust: ${formatCurrency(ustBetrag)}")
            .setTextAlignment(TextAlignment.RIGHT)
            .setUnderline()

    private fun getGesamtbetragParagraph(nettobetrag: BigDecimal): Paragraph =
        Paragraph("Gesamtbetrag: ${formatCurrency(nettobetrag)}")
            .setTextAlignment(TextAlignment.RIGHT)
            .setUnderline()

    private fun getGesamtbetragWithUstParagraph(ustBetrag: BigDecimal, nettobetrag: BigDecimal): Paragraph =
        Paragraph("Gesamtbetrag inkl. Ust: ${formatCurrency(ustBetrag.add(nettobetrag))}")
            .setTextAlignment(TextAlignment.RIGHT)
            .setUnderline()

    private fun getZahlungsbedingungenParagraph(abrechnungProperties: AbrechnungProperties): Paragraph =
        Paragraph("Zahlungsbedingungen: ${abrechnungProperties.zahlungsbedingungen}")

    private fun getZahlungsaufforderungParagraph(abrechnungProperties: AbrechnungProperties): Paragraph = Paragraph(
        "Ich bedanke mich für Ihren Auftrag und ersuche um Überweisung des Betrags auf das Konto der " +
                "Musterbank, IBAN: ${abrechnungProperties.iban}."
    )

    private fun getImpressumParagraph(unternehmen: Unternehmen): Paragraph =
        Paragraph("UID NR.: ${unternehmen.uid}\nSitz in ${unternehmen.adresse}")
            .setUnderline()
            .setTextAlignment(TextAlignment.CENTER)

}
