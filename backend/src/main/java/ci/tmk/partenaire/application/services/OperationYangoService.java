package ci.tmk.partenaire.application.services;

import java.util.UUID;

import ci.tmk.partenaire.application.domain.yango.EcritureSoldeYango;
import ci.tmk.partenaire.application.domain.yango.JetonIdempotence;
import ci.tmk.partenaire.application.domain.yango.OperationYango;
import ci.tmk.partenaire.application.domain.yango.StatutOperationYango;
import ci.tmk.partenaire.application.domain.yango.TypeOperationYango;
import ci.tmk.partenaire.application.ports.persistence.OperationYangoRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.transaction.annotation.Transactional;

/**
 * Entrée de l'outbox Yango (section 7) : un cas d'usage planifie une écriture dans <b>sa</b> transaction SQL ;
 * l'appel réseau est fait plus tard par un job, jamais dans une transaction ouverte.
 */
public class OperationYangoService {

    private final OperationYangoRepository operations;
    private final ObjectMapper objectMapper;

    public OperationYangoService(OperationYangoRepository operations, ObjectMapper objectMapper) {
        this.operations = operations;
        this.objectMapper = objectMapper;
    }

    /**
     * Idempotent : planifier deux fois la même ({@code type}, {@code refInterne}) renvoie la même opération.
     *
     * @return l'identifiant de l'opération à stocker côté métier (ex. {@code avance.operation_yango_id})
     */
    @Transactional
    public UUID planifierEcriture(TypeOperationYango type, UUID chauffeurId, String refInterne,
                                  EcritureSoldeYango ecriture, String creePar) {
        if (type == TypeOperationYango.CREATION_PROFIL || type == TypeOperationYango.CHANGEMENT_REGLE) {
            throw new IllegalArgumentException("Le type " + type + " n'est pas une écriture sur le solde");
        }
        String jeton = JetonIdempotence.pour(type, refInterne, 0);
        operations.inserer(new OperationYango(UUID.randomUUID(), type, chauffeurId, ecriture.yangoDriverId(),
                ecriture.montant(), jeton, refInterne, null, null, StatutOperationYango.A_ENVOYER,
                0, 0, 0, null, false, null, null, versJson(ecriture), null, creePar));
        return operations.findByJeton(jeton).orElseThrow().id();
    }

    /**
     * Planifie la création du profil Yango d'une inscription validée. Le jeton dérive de l'inscription
     * ({@code inscription-<uuid>}) : une relance réseau ne crée jamais deux profils.
     */
    @Transactional
    public UUID planifierCreationProfil(UUID inscriptionId, String creePar) {
        String jeton = JetonIdempotence.pour(TypeOperationYango.CREATION_PROFIL, inscriptionId.toString(), 0);
        operations.inserer(new OperationYango(UUID.randomUUID(), TypeOperationYango.CREATION_PROFIL, null, null,
                null, jeton, inscriptionId.toString(), null, null, StatutOperationYango.A_ENVOYER,
                0, 0, 0, null, false, null, null, "{\"inscriptionId\": \"" + inscriptionId + "\"}", null, creePar));
        return operations.findByJeton(jeton).orElseThrow().id();
    }

    /**
     * Planifie la création du véhicule d'un dossier dans le parc puis sa liaison au chauffeur (ADR 0019). La
     * référence est l'inscription : un dossier ne crée qu'un véhicule.
     */
    @Transactional
    public UUID planifierCreationVehicule(UUID inscriptionId, UUID chauffeurId, String yangoDriverId, String creePar) {
        String jeton = JetonIdempotence.pour(TypeOperationYango.CREATION_VEHICULE, inscriptionId.toString(), 0);
        operations.inserer(new OperationYango(UUID.randomUUID(), TypeOperationYango.CREATION_VEHICULE, chauffeurId,
                yangoDriverId, null, jeton, inscriptionId.toString(), null, null, StatutOperationYango.A_ENVOYER,
                0, 0, 0, null, false, null, null, "{\"inscriptionId\": \"" + inscriptionId + "\"}", null, creePar));
        return operations.findByJeton(jeton).orElseThrow().id();
    }

    /**
     * Planifie le changement de règle de travail d'un chauffeur (niveau, fin d'offre de bienvenue). La référence
     * porte le motif (ex. {@code niveau-<chauffeur>-2026-11}) : une même décision n'est envoyée qu'une fois.
     */
    @Transactional
    public UUID planifierChangementRegle(UUID chauffeurId, String yangoDriverId, String workRuleId, String refInterne,
                                         String creePar) {
        String jeton = JetonIdempotence.pour(TypeOperationYango.CHANGEMENT_REGLE, refInterne, 0);
        operations.inserer(new OperationYango(UUID.randomUUID(), TypeOperationYango.CHANGEMENT_REGLE, chauffeurId,
                yangoDriverId, null, jeton, refInterne, null, null, StatutOperationYango.A_ENVOYER,
                0, 0, 0, null, false, null, null, versJson(new ChangementRegle(workRuleId)), null, creePar));
        return operations.findByJeton(jeton).orElseThrow().id();
    }

    public String lireRegleCible(OperationYango operation) {
        try {
            return objectMapper.readValue(operation.payload(), ChangementRegle.class).workRuleId();
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Payload illisible pour l'opération " + operation.id(), e);
        }
    }

    record ChangementRegle(String workRuleId) {
    }

    public EcritureSoldeYango lireEcriture(OperationYango operation) {
        try {
            return objectMapper.readValue(operation.payload(), EcritureSoldeYango.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Payload illisible pour l'opération " + operation.id(), e);
        }
    }

    private String versJson(Object valeur) {
        try {
            return objectMapper.writeValueAsString(valeur);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String entite(OperationYango operation) {
        return "operation_yango:" + operation.id();
    }
}
