package ci.tmk.partenaire.application.ports.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.auth.SessionAppareil;

/** Sessions d'appareil (ADR 0029) ; les jetons n'y passent que sous forme d'empreinte. */
public interface SessionAppareilRepository {

    /** Session portant cette empreinte (courante, proposée ou retirée), verrouillée jusqu'à la fin de la transaction. */
    Optional<SessionAppareil.Presentation> parEmpreinteVerrouillee(String empreinte);

    void inserer(SessionAppareil session, String empreinteCourante);

    /**
     * Après une réouverture : pose un nouveau jeton proposé et repousse l'échéance. Si [promouvoir], le jeton
     * proposé présenté devient courant et l'ancien courant est retiré.
     */
    void renouveler(UUID id, boolean promouvoir, String empreinteProposee, Instant utiliseeLe, Instant expireLe);

    void revoquer(UUID id, Instant date, SessionAppareil.MotifRevocation motif, String par);

    /** Révoque les sessions encore ouvertes de ce numéro ; renvoie leur nombre. */
    int revoquerOuvertes(String telephone, Instant date, SessionAppareil.MotifRevocation motif, String par);

    Optional<SessionAppareil> parId(UUID id);

    /** Les plus récentes d'abord. */
    List<SessionAppareil> parTelephone(String telephone, int limite);

    /** Le numéro change de titulaire (ADR 0037) : les jetons émis jusque-là ne valent plus rien. */
    void fermerNumero(String telephone, Instant date);

    Optional<Instant> numeroFermeLe(String telephone);

    /** Un autre téléphone a pris le compte (ADR 0042) : les jetons émis avant cette date ne valent plus rien. */
    void remplacerTelephone(String telephone, Instant jetonsDepuis);

    Optional<Instant> jetonsDepuis(String telephone);
}
