package model

data class Unternehmen(
    val shortName: String,
    val name: String,
    val adresse: Adresse,
    val uid: String,
    val contact: Contact,
    val steuermodus: Steuermodus = Steuermodus.INLAND,
    /** Stundensatz dieses Kunden; `null` heißt: `abrechnung.stundensatz` aus der application.yaml. */
    val stundensatz: Double? = null
) {
    override fun toString(): String =
        "$name\n${adresse.strasse}\n${adresse.stadt}\n${adresse.land}\n${contact.telNr}\n${contact.website}"
}

data class Adresse(val strasse: String, val stadt: String, val land: String) {
    override fun toString(): String {
        return "$strasse, $stadt, $land"
    }
}

data class Contact(val telNr: String, val website: String, val email: String)
