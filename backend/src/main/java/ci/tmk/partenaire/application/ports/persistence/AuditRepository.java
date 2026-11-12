package ci.tmk.partenaire.application.ports.persistence;

/** Traçabilité des actions sensibles (section 11) ; avant/après sérialisés en JSON par l'adaptateur. */
public interface AuditRepository {

    void tracer(String utilisateur, String action, String entite, Object avant, Object apres);
}
