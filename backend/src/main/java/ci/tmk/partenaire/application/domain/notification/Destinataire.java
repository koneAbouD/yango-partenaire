package ci.tmk.partenaire.application.domain.notification;

import java.util.UUID;

/**
 * Chauffeur (push/SMS/WhatsApp vers son téléphone) ou rôle du back-office (alerte).
 */
public record Destinataire(Type type, String id, String telephone) {

    public enum Type { CHAUFFEUR, ROLE }

    public static Destinataire chauffeur(UUID chauffeurId, String telephone) {
        return new Destinataire(Type.CHAUFFEUR, chauffeurId.toString(), telephone);
    }

    public static Destinataire role(String role) {
        return new Destinataire(Type.ROLE, role, null);
    }
}
