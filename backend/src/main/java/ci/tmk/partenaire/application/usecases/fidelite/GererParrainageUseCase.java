package ci.tmk.partenaire.application.usecases.fidelite;

import java.util.Map;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.application.domain.fidelite.ParametresFidelite;
import ci.tmk.partenaire.application.domain.fidelite.ParrainageEligible;
import ci.tmk.partenaire.application.domain.fidelite.Recompense;
import ci.tmk.partenaire.application.domain.fidelite.TypeRecompense;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.FideliteRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.services.PolitiqueCreditService;
import ci.tmk.partenaire.application.services.RecompenseService;
import org.springframework.transaction.annotation.Transactional;

/**
 * Parrainage (section 5.1) : le parrain reçoit une prime quand son filleul atteint N courses dans ses premiers
 * jours. La prime est versée par une transaction Yango {@code referal} (parent / filleul), une seule fois par
 * filleul.
 */
public class GererParrainageUseCase {

    private final FideliteRepository fidelite;
    private final PolitiqueCreditService politique;
    private final RecompenseService service;
    private final AuditRepository audit;
    private final ParametresFidelite conf;
    private final ExecuteurTransactionnel transaction;

    public GererParrainageUseCase(FideliteRepository fidelite, PolitiqueCreditService politique,
                                  RecompenseService service, AuditRepository audit, ParametresFidelite conf,
                                  ExecuteurTransactionnel transaction) {
        this.fidelite = fidelite;
        this.politique = politique;
        this.service = service;
        this.audit = audit;
        this.conf = conf;
        this.transaction = transaction;
    }

    /** Rattache un filleul à son parrain à partir du code de parrainage communiqué par ce dernier. */
    @Transactional
    public FicheChauffeur definirParrain(UUID filleulId, String code, String par) {
        FicheChauffeur filleul = politique.chauffeur(filleulId);
        if (filleul.parrainId() != null) {
            throw new ExceptionMetier("PARRAIN_DEJA_DEFINI", "Ce chauffeur a déjà un parrain");
        }
        UUID parrainId = fidelite.chauffeurParCodeParrainage(code == null ? "" : code.trim())
                .orElseThrow(() -> new ExceptionMetier("CODE_PARRAINAGE_INCONNU", "Code de parrainage inconnu"));
        if (parrainId.equals(filleulId)) {
            throw new ExceptionMetier("AUTO_PARRAINAGE", "Un chauffeur ne peut pas être son propre parrain");
        }
        fidelite.definirParrain(filleulId, parrainId);
        audit.tracer(par, "PARRAIN_DEFINI", "chauffeur:" + filleulId, null, Map.of("parrain", parrainId));
        return politique.chauffeur(filleulId);
    }

    /** @return nombre de primes attribuées */
    public int detecter() {
        int primes = 0;
        for (ParrainageEligible p : transaction.executer(
                () -> fidelite.parrainagesEligibles(conf.coursesParrainage(), conf.joursParrainage()))) {
            Recompense r = transaction.executer(() -> service.attribuer(new Recompense(UUID.randomUUID(),
                    p.parrainId(), null, TypeRecompense.PARRAINAGE, "filleul-" + p.filleulId(), p.inscritLe(),
                    p.inscritLe().plusDays(conf.joursParrainage() - 1L), conf.primeParrainage(), 0, true, null,
                    p.filleulId(), "Parrainage de " + p.filleulNom(), null, null, null, null, null)));
            primes += r == null ? 0 : 1;
        }
        return primes;
    }

    /** Code à communiquer aux filleuls : 8 premiers caractères de l'identifiant interne. */
    public static String code(UUID chauffeurId) {
        return chauffeurId.toString().substring(0, 8).toUpperCase(java.util.Locale.ROOT);
    }
}
