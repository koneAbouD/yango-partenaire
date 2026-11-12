package ci.tmk.partenaire.application.usecases.yango;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import ci.tmk.partenaire.application.domain.yango.EtatIntegration;
import ci.tmk.partenaire.application.domain.yango.FluxSync;
import ci.tmk.partenaire.application.domain.yango.OperationYango;
import ci.tmk.partenaire.application.domain.yango.StatutOperationYango;
import ci.tmk.partenaire.application.domain.yango.SyncEtat;
import ci.tmk.partenaire.application.ports.persistence.OperationYangoRepository;
import ci.tmk.partenaire.application.ports.persistence.SyncEtatRepository;
import org.springframework.transaction.annotation.Transactional;

/** État des synchronisations (tous les flux) et opérations en échec, en saisie manuelle ou en alerte. */
public class GetEtatIntegrationUseCase {

    private final SyncEtatRepository syncEtat;
    private final OperationYangoRepository operations;

    public GetEtatIntegrationUseCase(SyncEtatRepository syncEtat, OperationYangoRepository operations) {
        this.syncEtat = syncEtat;
        this.operations = operations;
    }

    @Transactional(readOnly = true)
    public EtatIntegration executer(int limite) {
        Map<FluxSync, SyncEtat> existants = syncEtat.findAll().stream()
                .collect(Collectors.toMap(SyncEtat::flux, Function.identity()));
        List<SyncEtat> flux = Arrays.stream(FluxSync.values())
                .map(f -> existants.getOrDefault(f, SyncEtat.vierge(f)))
                .toList();
        return new EtatIntegration(flux, operationsAQuestionner(limite));
    }

    @Transactional(readOnly = true)
    public List<OperationYango> operationsAQuestionner(int limite) {
        List<OperationYango> resultat = new ArrayList<>(operations.parStatuts(
                List.of(StatutOperationYango.ECHEC, StatutOperationYango.SAISIE_MANUELLE), limite));
        resultat.addAll(operations.alertesEnCours(limite));
        return resultat;
    }

    @Transactional(readOnly = true)
    public SyncEtat flux(FluxSync flux) {
        return syncEtat.findByFlux(flux).orElse(SyncEtat.vierge(flux));
    }
}
