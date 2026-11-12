package ci.tmk.partenaire.application.ports.persistence;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.activite.ActiviteJour;
import ci.tmk.partenaire.application.domain.yango.CommandeYango;
import ci.tmk.partenaire.application.domain.yango.TransactionParcYango;

/** Commandes et transactions brutes de Yango (upsert) et agrégat {@code activite_journaliere}. */
public interface ActiviteRepository {

    void enregistrerCommande(CommandeYango commande);

    void enregistrerTransaction(TransactionParcYango transaction);

    /** Recalcule une journée (heure d'Abidjan) depuis les données brutes ; idempotent. */
    void recalculerJournee(String yangoDriverId, LocalDate date);

    List<ActiviteJour> activite(UUID chauffeurId, LocalDate du, LocalDate au);

    ActiviteJour cumul(UUID chauffeurId, LocalDate du, LocalDate au);
}
