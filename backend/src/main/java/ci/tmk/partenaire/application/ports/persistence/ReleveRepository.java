package ci.tmk.partenaire.application.ports.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.prospection.ChauffeurApporte;
import ci.tmk.partenaire.application.domain.prospection.CommissionAReprendre;
import ci.tmk.partenaire.application.domain.prospection.LigneCommission;
import ci.tmk.partenaire.application.domain.prospection.Releve;

/** Relevés mensuels, lignes de commission et données de calcul. */
public interface ReleveRepository {

    /**
     * Chauffeurs créés (ou déclarés frauduleux) apportés par le prospecteur, avec leur activité ; les commissions
     * du mois recalculé ne comptent pas comme déjà attribuées.
     */
    List<ChauffeurApporte> chauffeursApportes(UUID prospecteurId, java.time.YearMonth mois, int joursSuivis);

    /** Commissions des chauffeurs frauduleux pas encore reprises (hors relevé du mois recalculé). */
    List<CommissionAReprendre> aReprendre(UUID prospecteurId, String mois);

    Optional<Releve> findByProspecteurEtMois(UUID prospecteurId, String mois);

    Optional<Releve> findByIdPourMiseAJour(UUID id);

    /** Remplace un relevé {@code CALCULE} (lignes comprises) par le nouveau calcul. */
    Releve remplacer(UUID prospecteurId, String mois, List<LigneCommission> lignes, Instant maintenant);

    List<Releve> findByMois(String mois);

    List<Releve> findByProspecteur(UUID prospecteurId, int limite);

    void valider(UUID id, String par, Instant le);

    void marquerPaye(UUID id, String canal, String reference, Instant le);
}
