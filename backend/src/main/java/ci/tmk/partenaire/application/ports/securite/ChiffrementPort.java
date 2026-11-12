package ci.tmk.partenaire.application.ports.securite;

/**
 * Chiffrement des données personnelles et empreintes d'unicité (section 6.6, loi 2013-450). Les clés ne
 * quittent jamais l'adaptateur.
 */
public interface ChiffrementPort {

    String chiffrer(String valeur);

    String dechiffrer(String valeurChiffree);

    byte[] chiffrer(byte[] contenu);

    byte[] dechiffrer(byte[] contenuChiffre);

    /** HMAC-SHA256 hexadécimal : comparable entre dossiers sans révéler la valeur. */
    String empreinte(String valeurNormalisee);
}
