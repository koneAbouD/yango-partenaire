package ci.tmk.partenaire.application.domain.comptabilite;

import java.util.Optional;
import java.util.UUID;

/** Plan de comptes minimal (section 4.5). */
public final class Comptes {

    public static final String PREFIXE_CREANCE_CHAUFFEUR = "411-";
    public static final String YANGO = "512-YANGO";
    public static final String FRAIS = "706-FRAIS";
    public static final String REMISES = "654-REMISES";
    public static final String PROMOTIONS = "623-PROMOTIONS";
    public static final String PROSPECTION = "622-PROSPECTION";

    public enum OperateurMobileMoney { WAVE, ORANGE, MTN, MOOV }

    private Comptes() {
    }

    public static String creanceChauffeur(UUID chauffeurId) {
        return PREFIXE_CREANCE_CHAUFFEUR + chauffeurId;
    }

    public static String caisse(String gestionnaire) {
        return "531-CAISSE-" + gestionnaire;
    }

    public static String mobileMoney(OperateurMobileMoney operateur) {
        return "512-MM-" + operateur.name();
    }

    /** Chauffeur concerné si le compte est une créance {@code 411-<uuid>}. */
    public static Optional<UUID> chauffeurDeCreance(String compte) {
        if (compte == null || !compte.startsWith(PREFIXE_CREANCE_CHAUFFEUR)) {
            return Optional.empty();
        }
        return Optional.of(UUID.fromString(compte.substring(PREFIXE_CREANCE_CHAUFFEUR.length())));
    }
}
