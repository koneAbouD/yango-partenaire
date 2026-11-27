package ci.tmk.partenaire.application.ports.persistence;

import java.time.Instant;

/** Tentatives de connexion par numéro, pour le plafond par numéro et par adresse IP. */
public interface TentativeConnexionRepository {

    long compterParTelephone(String telephone, Instant depuis);

    long compterParIp(String ip, Instant depuis);

    /** @param telephone numéro normalisé, {@code null} s'il était invalide */
    void enregistrer(String telephone, String ip, Instant date);

    /** Supprime les tentatives sorties de la fenêtre. */
    void purgerAvant(Instant date);
}
