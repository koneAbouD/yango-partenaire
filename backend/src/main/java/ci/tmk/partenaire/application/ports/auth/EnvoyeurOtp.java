package ci.tmk.partenaire.application.ports.auth;

/** Canal d'envoi des codes de connexion (WhatsApp Cloud API, ou journal en développement). */
public interface EnvoyeurOtp {

    void envoyer(String telephone, String code);
}
