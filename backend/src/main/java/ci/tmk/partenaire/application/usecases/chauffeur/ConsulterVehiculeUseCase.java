package ci.tmk.partenaire.application.usecases.chauffeur;

import java.time.Clock;
import java.util.List;
import java.util.Optional;

import ci.tmk.partenaire.application.domain.yango.DetailVehiculeYango;
import ci.tmk.partenaire.application.domain.yango.FicheVehicule;
import ci.tmk.partenaire.application.domain.yango.VehiculeDuParc;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.exception.SaisieManuelleRequiseException;
import ci.tmk.partenaire.application.exception.YangoApiException;
import ci.tmk.partenaire.application.ports.persistence.VehiculeParcRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.ports.yango.YangoFleetClient;

/**
 * Fiche d'un véhicule du parc (ADR 0031) : lue chez Yango, qui fait foi, et reportée dans la copie locale ; si Yango
 * ne répond pas (ou en mode manuel), la copie locale suffit à la consultation. Appel hors transaction.
 */
public class ConsulterVehiculeUseCase {

    private final VehiculeParcRepository parc;
    private final YangoFleetClient yango;
    private final ExecuteurTransactionnel transaction;
    private final Clock horloge;

    public ConsulterVehiculeUseCase(VehiculeParcRepository parc, YangoFleetClient yango,
                                    ExecuteurTransactionnel transaction, Clock horloge) {
        this.parc = parc;
        this.yango = yango;
        this.transaction = transaction;
        this.horloge = horloge;
    }

    public FicheVehicule executer(String yangoCarId) {
        DetailVehiculeYango detail;
        try {
            detail = yango.lireVehicule(yangoCarId);
        } catch (SaisieManuelleRequiseException | YangoApiException e) {
            if (e instanceof YangoApiException y && y.statut() == 404) {
                throw new RessourceIntrouvableException("Véhicule", yangoCarId);
            }
            return copieLocale(yangoCarId).map(FicheVehicule::depuisCopie).orElseThrow(() ->
                    e instanceof YangoApiException y && !y.transitoire()
                            ? new ExceptionMetier("VEHICULE_ILLISIBLE", "Yango n'a pas rendu le véhicule : "
                                    + y.getMessage())
                            : new ExceptionMetier("YANGO_INDISPONIBLE",
                                    "Yango ne répond pas. Réessayez dans quelques minutes."));
        }
        return enregistrer(detail);
    }

    /** Reporte {@code detail} dans la copie locale et renvoie la fiche, avec les chauffeurs liés. */
    FicheVehicule enregistrer(DetailVehiculeYango detail) {
        List<String> conducteurs = transaction.executer(() -> {
            parc.enregistrer(List.of(detail.versParc()), horloge.instant());
            return parc.parId(detail.yangoCarId()).map(VehiculeDuParc::conducteurs).orElse(List.of());
        });
        return new FicheVehicule(detail, conducteurs, true);
    }

    private Optional<VehiculeDuParc> copieLocale(String yangoCarId) {
        return transaction.executer(() -> parc.parId(yangoCarId));
    }
}
