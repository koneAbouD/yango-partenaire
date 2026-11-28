package ci.tmk.partenaire.application.usecases.fidelite;

import java.util.List;

import ci.tmk.partenaire.application.domain.fidelite.ParametresNiveau;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.NiveauFideliteRepository;
import org.springframework.transaction.annotation.Transactional;

/** Grille des niveaux (section 5.2), modifiable depuis le back-office ; les seuils restent croissants. */
public class GererNiveauxUseCase {

    private final NiveauFideliteRepository niveaux;
    private final AuditRepository audit;

    public GererNiveauxUseCase(NiveauFideliteRepository niveaux, AuditRepository audit) {
        this.niveaux = niveaux;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<ParametresNiveau> lister() {
        return niveaux.findAll();
    }

    @Transactional
    public ParametresNiveau modifier(ParametresNiveau modifie, String par) {
        ParametresNiveau actuel = niveaux.findByCode(modifie.code())
                .orElseThrow(() -> new RessourceIntrouvableException("Niveau", modifie.code()));
        ParametresNiveau niveau = new ParametresNiveau(actuel.code(), actuel.ordre(), modifie.libelle(),
                modifie.seuilCourses(), modifie.plafondCredit(), modifie.delai(), modifie.nombreVersements(),
                modifie.validationAuto(), modifie.multiplicateurPoints(), modifie.workRuleId());
        List<ParametresNiveau> grille = niveaux.findAll().stream()
                .map(n -> n.code().equals(niveau.code()) ? niveau : n).toList();
        for (int i = 1; i < grille.size(); i++) {
            if (grille.get(i).seuilCourses() <= grille.get(i - 1).seuilCourses()) {
                throw new ExceptionMetier("SEUILS_NON_CROISSANTS", "Le seuil de " + grille.get(i).libelle()
                        + " doit dépasser celui de " + grille.get(i - 1).libelle());
            }
        }
        if (grille.getFirst().seuilCourses() != 0) {
            throw new ExceptionMetier("SEUIL_INITIAL", "Le premier niveau doit commencer à 0 course");
        }
        niveaux.modifier(niveau);
        audit.tracer(par, "NIVEAU_MODIFIE", "niveau_fidelite:" + niveau.code(), actuel, niveau);
        return niveaux.findByCode(niveau.code()).orElseThrow();
    }
}
