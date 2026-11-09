package ci.tmk.keycloak.otp;

/** Fournisseur SMS (le fournisseur local est à retenir avant le lot 1, section 12). */
interface EnvoyeurSms {

    void envoyer(String telephone, String message);
}
