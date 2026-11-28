package at.sellemond.software.rechnung_generator_spring

import model.Steuermodus
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.io.InputStream
import java.util.*

internal class UnternehmenPropertiesParserTest {
    @Test
    internal fun `should read properties without contact data`() {
        val properties = Properties()
        val propertyStream = getResourceAsStream("kunden/kunde.properties")
        properties.load(propertyStream)

        val unternehmen = UnternehmenPropertiesParser.parse(properties)

        assertThat(unternehmen.uid).isEqualTo("uid")
        assertThat(unternehmen.name).isEqualTo("name")

        assertThat(unternehmen.contact.telNr).isEmpty()
        assertThat(unternehmen.contact.website).isEmpty()

        assertThat(unternehmen.adresse.land).isEqualTo("land")
        assertThat(unternehmen.adresse.stadt).isEqualTo("stadt")
        assertThat(unternehmen.adresse.strasse).isEqualTo("strasse")
    }

    @Test
    internal fun `should read properties with contact data`() {
        val properties = Properties()
        val propertyStream = getResourceAsStream("unternehmen/unternehmen.properties")
        properties.load(propertyStream)

        val unternehmen = UnternehmenPropertiesParser.parse(properties)

        assertThat(unternehmen.uid).isEqualTo("uid")
        assertThat(unternehmen.name).isEqualTo("name")
        assertThat(unternehmen.shortName).isEqualTo("short-name")

        assertThat(unternehmen.contact.telNr).isEqualTo("telNr")
        assertThat(unternehmen.contact.website).isEqualTo("website")

        assertThat(unternehmen.adresse.land).isEqualTo("land")
        assertThat(unternehmen.adresse.stadt).isEqualTo("stadt")
        assertThat(unternehmen.adresse.strasse).isEqualTo("strasse")
    }

    @Test
    internal fun `steuer-modus defaults to inland`() {
        assertThat(UnternehmenPropertiesParser.parse(minimalProperties()).steuermodus).isEqualTo(Steuermodus.INLAND)
    }

    @Test
    internal fun `should read steuer-modus reverse-charge`() {
        val properties = minimalProperties().apply { setProperty("steuer-modus", "Reverse-Charge") }

        assertThat(UnternehmenPropertiesParser.parse(properties).steuermodus).isEqualTo(Steuermodus.REVERSE_CHARGE)
    }

    @Test
    internal fun `reverse-charge without uid is rejected`() {
        val properties = minimalProperties().apply {
            setProperty("steuer-modus", "reverse-charge")
            setProperty("uid", " ")
        }

        assertThatThrownBy { UnternehmenPropertiesParser.parse(properties) }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("uid")
    }

    @Test
    internal fun `unknown steuer-modus is rejected`() {
        val properties = minimalProperties().apply { setProperty("steuer-modus", "steuerfrei") }

        assertThatThrownBy { UnternehmenPropertiesParser.parse(properties) }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("reverse-charge")
    }

    @Test
    internal fun `stundensatz is optional`() {
        assertThat(UnternehmenPropertiesParser.parse(minimalProperties()).stundensatz).isNull()
    }

    @Test
    internal fun `should read stundensatz with dot or comma`() {
        val dot = minimalProperties().apply { setProperty("stundensatz", "96.82") }
        val comma = minimalProperties().apply { setProperty("stundensatz", " 110,5 ") }

        assertThat(UnternehmenPropertiesParser.parse(dot).stundensatz).isEqualTo(96.82)
        assertThat(UnternehmenPropertiesParser.parse(comma).stundensatz).isEqualTo(110.5)
    }

    @Test
    internal fun `invalid stundensatz is rejected`() {
        val properties = minimalProperties().apply { setProperty("stundensatz", "viel") }

        assertThatThrownBy { UnternehmenPropertiesParser.parse(properties) }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("stundensatz")
    }

    private fun minimalProperties() = Properties().apply {
        load(getResourceAsStream("kunden/kunde.properties"))
    }

    private fun getResourceAsStream(path: String): InputStream? =
        UnternehmenPropertiesParserTest::class.java.classLoader.getResourceAsStream(path)
}