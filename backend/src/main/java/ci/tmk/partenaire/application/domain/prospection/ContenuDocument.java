package ci.tmk.partenaire.application.domain.prospection;

/** Document d'un dossier et son contenu déchiffré. */
public record ContenuDocument(DocumentInscription document, byte[] octets) {
}
