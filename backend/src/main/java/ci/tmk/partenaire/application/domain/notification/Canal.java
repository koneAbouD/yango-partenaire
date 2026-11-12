package ci.tmk.partenaire.application.domain.notification;

public enum Canal {
    PUSH,
    SMS,
    WHATSAPP,
    /** Alerte affichée dans le back-office (gestionnaires, administrateurs). */
    BACKOFFICE
}
