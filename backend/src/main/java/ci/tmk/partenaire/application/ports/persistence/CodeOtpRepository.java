package ci.tmk.partenaire.application.ports.persistence;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.auth.CodeOtp;

public interface CodeOtpRepository {

    long compterEmisDepuis(String telephone, Instant depuis);

    /** Les codes encore valables du numéro deviennent inutilisables (un seul code actif à la fois). */
    void invaliderActifs(String telephone);

    void inserer(CodeOtp code);

    /** Dernier code non consommé du numéro, verrouillé jusqu'à la fin de la transaction. */
    Optional<CodeOtp> dernierActif(String telephone);

    void enregistrerTentative(UUID id, int tentatives);

    void consommer(UUID id);
}
