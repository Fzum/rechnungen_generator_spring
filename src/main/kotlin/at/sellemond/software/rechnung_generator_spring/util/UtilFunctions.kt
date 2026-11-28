package at.sellemond.software.rechnung_generator_spring.util

import java.math.BigDecimal
import java.math.RoundingMode.HALF_UP
import java.net.URLEncoder
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

fun toEuroFormat(localDateTime: LocalDateTime): String = DateTimeFormatter
    .ofPattern("dd.MM.yyyy")
    .format(localDateTime)

fun calculateNettobetrag(stundenleistung: BigDecimal, stundensatz: Double): BigDecimal =
    stundenleistung.multiply(BigDecimal.valueOf(stundensatz)).setScale(2, HALF_UP)

fun formatCurrency(amount: BigDecimal): String = amount.setScale(2, HALF_UP).toString()

fun replaceUmlauts(s: String): String =
    s.replace("ue", "ü")
        .replace("ae", "ä")
        .replace("oe", "ö")
        .replace("Ue", "Ü")
        .replace("Ae", "Ä")
        .replace("Oe", "Ö")
        .replace("ss", "ß")

fun sanitizeUrl(s: String) = URLEncoder.encode(replaceUmlauts(s), "UTF-8").replace("+", "%20")

fun calculateUstBetrag(nettobetrag: BigDecimal, ust: Int): BigDecimal =
    nettobetrag.times(BigDecimal(ust).divide(BigDecimal(100)))

fun replacePlaceholder(input: String, placeholder: String, replacement: String) =
    input.replace("{{$placeholder}}", replacement)

fun removeLastPathComponent(path: String): String {
    val lastSlashIndex = path.lastIndexOf("/")
    return if (lastSlashIndex >= 0) path.substring(0, lastSlashIndex) else path
}
/** Stundensatz, der für [kunde] gilt: der eigene aus der Kunden-Datei, sonst der globale. */
fun effectiveStundensatz(kunde: model.Unternehmen, globalerStundensatz: Double): Double =
    kunde.stundensatz ?: globalerStundensatz

/** Steuersatz in Prozent, der für [steuermodus] tatsächlich gilt (0 bei Reverse Charge). */
fun effectiveUst(steuermodus: model.Steuermodus, konfigurierteUst: Int): Int =
    if (steuermodus == model.Steuermodus.REVERSE_CHARGE) 0 else konfigurierteUst
