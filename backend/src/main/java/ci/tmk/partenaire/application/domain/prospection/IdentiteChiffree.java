package ci.tmk.partenaire.application.domain.prospection;

/** Données personnelles chiffrées et leurs empreintes d'unicité (section 6.6). */
public record IdentiteChiffree(String telephoneChiffre, String permisChiffre, String pieceChiffree,
                               String empreinteTelephone, String empreintePermis, String empreintePiece,
                               String telephoneMasque) {
}
